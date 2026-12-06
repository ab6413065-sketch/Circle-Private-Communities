package com.example.core

import android.content.Context
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.pow
import kotlin.math.sin

/**
 * Lightweight, 100% free on-device royalty-free audio synthesizer & player.
 *
 * Renders each [CircleMusicTrack] once into a cached 16-bit PCM WAV file inside `cacheDir/circle_music`
 * and plays the requested clip window (`startSec` .. `startSec + clipDurationSec`) cleanly via
 * Android [MediaPlayer] with smooth looping, mute toggle, and deterministic lifecycle cleanup.
 */
object CircleMusicPlayer {

    private const val TAG = "CircleMusicPlayer"
    private const val SAMPLE_RATE = 22050
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var mediaPlayer: MediaPlayer? = null
    private var clipLoopJob: Job? = null
    private var activeTrackId: String? = null
    private var isMutedState: Boolean = false

    fun playClip(
        context: Context,
        trackId: String,
        startSec: Int = 0,
        clipDurationSec: Int = 15,
        muted: Boolean = false
    ) {
        val track = CircleMusicLibrary.findById(trackId) ?: return
        val safeStartSec = CircleMusicLibrary.clampStartSec(track, startSec, clipDurationSec)
        val safeDurationMs = clipDurationSec.coerceIn(5, track.durationSec) * 1000L

        stop()
        activeTrackId = track.id
        isMutedState = muted

        clipLoopJob = scope.launch {
            val wavFile = withContext(Dispatchers.IO) {
                runCatching { ensureTrackWav(context.applicationContext, track) }.getOrNull()
            } ?: return@launch

            if (!isActive || activeTrackId != track.id) return@launch

            runCatching {
                val player = MediaPlayer().apply {
                    setAudioAttributes(
                        AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_MEDIA)
                            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                            .build()
                    )
                    setDataSource(wavFile.absolutePath)
                    isLooping = true
                    prepare()
                    val startMs = (safeStartSec * 1000).coerceIn(0, (duration - 1000).coerceAtLeast(0))
                    seekTo(startMs)
                    val vol = if (isMutedState) 0f else 0.72f
                    setVolume(vol, vol)
                    start()
                }
                mediaPlayer = player

                val startMs = safeStartSec * 1000
                val endMs = (startMs + safeDurationMs).toInt()
                while (isActive && mediaPlayer === player) {
                    delay(350L)
                    runCatching {
                        if (player.isPlaying && player.currentPosition >= endMs) {
                            player.seekTo(startMs)
                        }
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Unable to start royalty-free music playback: ${err.message}")
            }
        }
    }

    fun setMuted(muted: Boolean) {
        isMutedState = muted
        runCatching {
            val vol = if (muted) 0f else 0.72f
            mediaPlayer?.setVolume(vol, vol)
        }
    }

    fun pause() {
        runCatching {
            if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause()
        }
    }

    fun resume() {
        runCatching {
            mediaPlayer?.let { if (!it.isPlaying) it.start() }
        }
    }

    fun stop() {
        activeTrackId = null
        clipLoopJob?.cancel()
        clipLoopJob = null
        runCatching {
            mediaPlayer?.stop()
        }
        runCatching {
            mediaPlayer?.release()
        }
        mediaPlayer = null
    }

    internal fun ensureTrackWav(context: Context, track: CircleMusicTrack): File {
        val dir = File(context.cacheDir, "circle_music").apply { mkdirs() }
        val outFile = File(dir, "${track.id}_v1.wav")
        if (outFile.exists() && outFile.length() > 44_000L) {
            return outFile
        }
        val tmpFile = File(dir, "${track.id}_v1.tmp")
        synthesizeWav(track, tmpFile)
        if (outFile.exists()) outFile.delete()
        tmpFile.renameTo(outFile)
        return outFile
    }

    private fun midiToHz(midi: Int): Double = 440.0 * 2.0.pow((midi - 69) / 12.0)

    private fun synthesizeWav(track: CircleMusicTrack, destination: File) {
        val totalSamples = track.durationSec * SAMPLE_RATE
        val dataBytes = totalSamples * 2 // 16-bit mono PCM
        val beatSec = 60.0 / track.bpm.coerceIn(60, 140)
        val barSec = beatSec * 4.0
        val stepSec = beatSec * 0.5 // eighth-note grid

        val chordFreqs = track.chordOffsets.map { chord ->
            chord.map { offset -> midiToHz(track.rootMidi + offset) }
        }
        val melodyFreqs = track.melodyOffsets.map { offset -> midiToHz(track.rootMidi + offset) }

        BufferedOutputStream(FileOutputStream(destination), 32 * 1024).use { out ->
            // Write 44-byte RIFF/WAVE header
            writeWavHeader(out, dataBytes, SAMPLE_RATE, channels = 1, bitsPerSample = 16)

            val buffer = ByteArray(4096)
            var bufIdx = 0

            for (i in 0 until totalSamples) {
                val t = i.toDouble() / SAMPLE_RATE
                val barIndex = ((t / barSec).toInt()) % chordFreqs.size
                val barLocal = t % barSec
                val beatLocal = t % beatSec
                val stepIndex = ((t / stepSec).toInt()) % melodyFreqs.size
                val stepLocal = t % stepSec

                // Chord pad / harmony layer
                val chordEnv = when (track.waveform) {
                    "WARM_PAD" -> (1.0 - exp(-barLocal * 3.0)) * (0.85 + 0.15 * sin(2.0 * PI * 0.5 * t))
                    "PIANO" -> exp(-barLocal * 1.1)
                    "PLUCK" -> exp(-beatLocal * 4.0)
                    else -> exp(-barLocal * 0.85)
                }
                var chordSum = 0.0
                val activeChord = chordFreqs[barIndex]
                for (f in activeChord) {
                    val phase = 2.0 * PI * f * t
                    chordSum += when (track.waveform) {
                        "SYNTH" -> 0.7 * sin(phase) + 0.25 * sin(2.0 * phase)
                        "PIANO" -> 0.8 * sin(phase) + 0.2 * sin(2.0 * phase)
                        else -> sin(phase)
                    }
                }
                chordSum = (chordSum / activeChord.size.coerceAtLeast(1)) * 0.34 * chordEnv

                // Soft bass root
                val bassHz = midiToHz(track.rootMidi - 12 + (track.chordOffsets[barIndex].firstOrNull() ?: 0))
                val bassEnv = exp(-barLocal * 1.3)
                val bass = sin(2.0 * PI * bassHz * t) * 0.22 * bassEnv

                // Melody motif
                val melHz = melodyFreqs[stepIndex]
                val melEnv = exp(-stepLocal * if (track.waveform == "WARM_PAD") 2.2 else 4.8)
                val melody = (0.78 * sin(2.0 * PI * melHz * t) + 0.22 * sin(4.0 * PI * melHz * t)) * 0.24 * melEnv

                // Subtle lo-fi / pop pulse kick
                var drum = 0.0
                if (track.hasBeat) {
                    val kickEnv = exp(-beatLocal * 22.0)
                    val kickFreq = 58.0 + 95.0 * exp(-beatLocal * 35.0)
                    drum = sin(2.0 * PI * kickFreq * beatLocal) * 0.26 * kickEnv
                }

                // Smooth fade-in and fade-out at track edges to eliminate clicks
                val edgeGain = when {
                    t < 0.08 -> t / 0.08
                    t > track.durationSec - 0.12 -> ((track.durationSec - t) / 0.12).coerceAtLeast(0.0)
                    else -> 1.0
                }

                val mixed = ((chordSum + bass + melody + drum) * edgeGain).coerceIn(-0.95, 0.95)
                val pcm = (mixed * Short.MAX_VALUE).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt())

                buffer[bufIdx++] = (pcm and 0xFF).toByte()
                buffer[bufIdx++] = ((pcm shr 8) and 0xFF).toByte()
                if (bufIdx >= buffer.size) {
                    out.write(buffer, 0, bufIdx)
                    bufIdx = 0
                }
            }
            if (bufIdx > 0) out.write(buffer, 0, bufIdx)
        }
    }

    private fun writeWavHeader(
        out: BufferedOutputStream,
        totalAudioLen: Int,
        sampleRate: Int,
        channels: Int,
        bitsPerSample: Int
    ) {
        val totalDataLen = totalAudioLen + 36
        val byteRate = sampleRate * channels * bitsPerSample / 8
        val header = ByteArray(44)
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte(); header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        writeIntLE(header, 4, totalDataLen)
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte(); header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte(); header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        writeIntLE(header, 16, 16) // PCM chunk size
        writeShortLE(header, 20, 1) // PCM format
        writeShortLE(header, 22, channels)
        writeIntLE(header, 24, sampleRate)
        writeIntLE(header, 28, byteRate)
        writeShortLE(header, 32, channels * bitsPerSample / 8)
        writeShortLE(header, 34, bitsPerSample)
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte(); header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        writeIntLE(header, 40, totalAudioLen)
        out.write(header)
    }

    private fun writeIntLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
        buf[offset + 2] = ((value shr 16) and 0xFF).toByte()
        buf[offset + 3] = ((value shr 24) and 0xFF).toByte()
    }

    private fun writeShortLE(buf: ByteArray, offset: Int, value: Int) {
        buf[offset] = (value and 0xFF).toByte()
        buf[offset + 1] = ((value shr 8) and 0xFF).toByte()
    }
}
