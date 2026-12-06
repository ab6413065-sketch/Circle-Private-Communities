package com.example.core

/**
 * 100% Free, Legally Safe Royalty-Free / CC0 Original Music Catalog for CIRCLE Stories & Reels.
 *
 * All tracks are original procedural royalty-free compositions (CC0 / Public Domain) synthesized
 * locally into cached PCM WAV clips on-device via [CircleMusicPlayer] — zero copyright risk,
 * zero paid third-party music APIs, zero streaming bandwidth costs, and 100% offline/online reliability.
 */
data class CircleMusicTrack(
    val id: String,
    val title: String,
    val artist: String,
    val genre: String,
    val durationSec: Int,
    val bpm: Int,
    val license: String = "CC0 Royalty-Free",
    val rootMidi: Int,
    val chordOffsets: List<List<Int>>, // 4-bar chord intervals relative to rootMidi
    val melodyOffsets: List<Int>,      // 8-step melodic motif
    val hasBeat: Boolean = true,
    val waveform: String = "WARM_PAD"  // WARM_PAD, PLUCK, SYNTH, PIANO
)

data class SelectedMusicClip(
    val track: CircleMusicTrack,
    val startSec: Int = 0,
    val clipDurationSec: Int = 15
)

object CircleMusicLibrary {

    val genres: List<String> = listOf(
        "All",
        "Lo-Fi",
        "Upbeat",
        "Cinematic",
        "Ambient",
        "Synthwave",
        "Acoustic"
    )

    val tracks: List<CircleMusicTrack> = listOf(
        CircleMusicTrack(
            id = "cc0_midnight_lofi",
            title = "Midnight Lo-Fi Breeze",
            artist = "Circle Sound Lab",
            genre = "Lo-Fi",
            durationSec = 45,
            bpm = 82,
            rootMidi = 57, // A3
            chordOffsets = listOf(
                listOf(0, 3, 7, 10),
                listOf(-4, 0, 3, 7),
                listOf(-2, 2, 5, 9),
                listOf(-5, -1, 2, 7)
            ),
            melodyOffsets = listOf(12, 15, 19, 17, 15, 14, 12, 10),
            hasBeat = true,
            waveform = "PIANO"
        ),
        CircleMusicTrack(
            id = "cc0_golden_hour",
            title = "Golden Hour Glow",
            artist = "Aurora Studio (CC0)",
            genre = "Upbeat",
            durationSec = 45,
            bpm = 114,
            rootMidi = 60, // C4
            chordOffsets = listOf(
                listOf(0, 4, 7, 11),
                listOf(7, 11, 14, 19),
                listOf(9, 12, 16, 19),
                listOf(5, 9, 12, 16)
            ),
            melodyOffsets = listOf(12, 16, 19, 24, 19, 16, 14, 12),
            hasBeat = true,
            waveform = "PLUCK"
        ),
        CircleMusicTrack(
            id = "cc0_neon_skyline",
            title = "Neon Skyline Drive",
            artist = "SynthCraft CC0",
            genre = "Synthwave",
            durationSec = 45,
            bpm = 108,
            rootMidi = 53, // F3
            chordOffsets = listOf(
                listOf(0, 4, 7, 12),
                listOf(2, 5, 9, 14),
                listOf(4, 7, 11, 16),
                listOf(7, 11, 14, 19)
            ),
            melodyOffsets = listOf(12, 14, 16, 19, 21, 19, 16, 14),
            hasBeat = true,
            waveform = "SYNTH"
        ),
        CircleMusicTrack(
            id = "cc0_velvet_horizon",
            title = "Velvet Horizon",
            artist = "OpenScore Collective",
            genre = "Cinematic",
            durationSec = 50,
            bpm = 74,
            rootMidi = 55, // G3
            chordOffsets = listOf(
                listOf(0, 7, 12, 16),
                listOf(-3, 4, 9, 12),
                listOf(-5, 2, 7, 11),
                listOf(-7, 0, 5, 9)
            ),
            melodyOffsets = listOf(16, 19, 23, 24, 19, 16, 14, 12),
            hasBeat = false,
            waveform = "WARM_PAD"
        ),
        CircleMusicTrack(
            id = "cc0_cafe_rain",
            title = "Rainy Cafe Window",
            artist = "Circle Sound Lab",
            genre = "Lo-Fi",
            durationSec = 45,
            bpm = 78,
            rootMidi = 58, // Bb3
            chordOffsets = listOf(
                listOf(0, 4, 7, 11),
                listOf(2, 5, 9, 12),
                listOf(-3, 0, 4, 7),
                listOf(-5, -1, 2, 5)
            ),
            melodyOffsets = listOf(14, 12, 11, 7, 9, 11, 12, 14),
            hasBeat = true,
            waveform = "PIANO"
        ),
        CircleMusicTrack(
            id = "cc0_sunset_pulse",
            title = "Sunset Bounce",
            artist = "FreeWave Beats",
            genre = "Upbeat",
            durationSec = 45,
            bpm = 122,
            rootMidi = 62, // D4
            chordOffsets = listOf(
                listOf(0, 4, 7, 12),
                listOf(-3, 0, 4, 9),
                listOf(-5, -1, 2, 7),
                listOf(-7, -3, 0, 5)
            ),
            melodyOffsets = listOf(12, 12, 16, 19, 16, 14, 12, 16),
            hasBeat = true,
            waveform = "PLUCK"
        ),
        CircleMusicTrack(
            id = "cc0_morning_acoustic",
            title = "Morning Dew Guitar",
            artist = "Meadow Folk CC0",
            genre = "Acoustic",
            durationSec = 45,
            bpm = 96,
            rootMidi = 59, // B3
            chordOffsets = listOf(
                listOf(0, 4, 7, 12),
                listOf(5, 9, 12, 17),
                listOf(7, 11, 14, 19),
                listOf(0, 4, 7, 12)
            ),
            melodyOffsets = listOf(12, 16, 19, 16, 14, 11, 12, 16),
            hasBeat = false,
            waveform = "PLUCK"
        ),
        CircleMusicTrack(
            id = "cc0_cloud_drift",
            title = "Cloud Drift Meditation",
            artist = "Ambient Commons",
            genre = "Ambient",
            durationSec = 50,
            bpm = 66,
            rootMidi = 52, // E3
            chordOffsets = listOf(
                listOf(0, 7, 11, 16),
                listOf(2, 9, 14, 17),
                listOf(4, 11, 16, 19),
                listOf(0, 7, 12, 16)
            ),
            melodyOffsets = listOf(16, 19, 21, 19, 16, 14, 12, 11),
            hasBeat = false,
            waveform = "WARM_PAD"
        ),
        CircleMusicTrack(
            id = "cc0_retro_arcade",
            title = "Retro Arcade Lights",
            artist = "SynthCraft CC0",
            genre = "Synthwave",
            durationSec = 45,
            bpm = 118,
            rootMidi = 57, // A3
            chordOffsets = listOf(
                listOf(0, 3, 7, 12),
                listOf(-2, 2, 5, 10),
                listOf(-4, 0, 3, 8),
                listOf(-5, -1, 2, 7)
            ),
            melodyOffsets = listOf(12, 15, 19, 22, 19, 15, 14, 12),
            hasBeat = true,
            waveform = "SYNTH"
        ),
        CircleMusicTrack(
            id = "cc0_starlight_story",
            title = "Starlight Storyline",
            artist = "OpenScore Collective",
            genre = "Cinematic",
            durationSec = 50,
            bpm = 86,
            rootMidi = 60, // C4
            chordOffsets = listOf(
                listOf(0, 4, 7, 14),
                listOf(9, 12, 16, 21),
                listOf(5, 9, 12, 16),
                listOf(7, 11, 14, 19)
            ),
            melodyOffsets = listOf(19, 16, 14, 12, 14, 16, 19, 24),
            hasBeat = true,
            waveform = "PIANO"
        )
    )

    fun findById(id: String?): CircleMusicTrack? {
        if (id.isNullOrBlank()) return null
        return tracks.firstOrNull { it.id == id }
    }

    fun search(query: String, genre: String = "All"): List<CircleMusicTrack> {
        val q = query.trim().lowercase()
        return tracks.filter { track ->
            val genreMatch = genre == "All" || track.genre.equals(genre, ignoreCase = true)
            val textMatch = q.isBlank() ||
                track.title.lowercase().contains(q) ||
                track.artist.lowercase().contains(q) ||
                track.genre.lowercase().contains(q)
            genreMatch && textMatch
        }
    }

    fun clampStartSec(track: CircleMusicTrack, requestedStartSec: Int, clipDurationSec: Int): Int {
        val maxStart = (track.durationSec - clipDurationSec.coerceAtLeast(5)).coerceAtLeast(0)
        return requestedStartSec.coerceIn(0, maxStart)
    }
}
