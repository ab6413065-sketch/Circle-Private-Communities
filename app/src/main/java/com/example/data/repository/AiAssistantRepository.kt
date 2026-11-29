package com.example.data.repository

import android.util.Log
import com.example.data.model.AiChatMessage
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeout

private const val AI_ASSISTANT_TAG = "CircleAiAssistant"
private const val AI_ASSISTANT_MODEL_ID = "gemini-3.8-flash"
private const val AI_ASSISTANT_TIMEOUT_MS = 60_000L

/**
 * Real CIRCLE AI Studio conversational assistant powered by Firebase AI Logic (`Firebase.ai`).
 * Uses `gemini-3.8-flash` (no hardcoded API keys; secured by Firebase App Check).
 */
class AiAssistantRepository {

    private val model by lazy {
        Firebase.ai.generativeModel(
            modelName = AI_ASSISTANT_MODEL_ID,
            systemInstruction = content {
                text(
                    "You are CIRCLE AI Studio, a friendly, concise, and creative assistant built into the " +
                        "CIRCLE social media app. Help users write engaging post captions, Reel hooks, " +
                        "hashtags, profile bios, community rules, thoughtful replies, and creative ideas. " +
                        "Keep responses crisp, well-structured, and directly ready to copy or post."
                )
            }
        )
    }

    /**
     * Streams real assistant reply chunks for [userPrompt] using prior [history] context.
     * Never returns fake/mock responses — errors propagate cleanly to the UI.
     */
    fun streamReply(
        history: List<AiChatMessage>,
        userPrompt: String
    ): Flow<String> = flow {
        val cleanPrompt = userPrompt.trim()
        require(cleanPrompt.isNotBlank()) { "Please enter a prompt for CIRCLE AI." }

        val chatHistory: List<Content> = history
            .filter { it.text.isNotBlank() && !it.isStreaming }
            .takeLast(12)
            .map { msg ->
                content(role = if (msg.isUser) "user" else "model") {
                    text(msg.text)
                }
            }

        try {
            withTimeout(AI_ASSISTANT_TIMEOUT_MS) {
                val chat = model.startChat(history = chatHistory)
                var accumulated = ""
                chat.sendMessageStream(cleanPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated += piece
                        emit(accumulated)
                    }
                }
                if (accumulated.isBlank()) {
                    throw IllegalStateException("CIRCLE AI returned an empty response. Please try again.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_ASSISTANT_TAG, "AI request timed out", e)
            throw IllegalStateException("AI request timed out. Please check your connection and retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_ASSISTANT_TAG, "AI assistant request failed", e)
            throw IllegalStateException(formatAiError(e), e)
        }
    }

    private fun formatAiError(error: Exception): String {
        val raw = error.localizedMessage ?: error.message ?: "Unknown AI service error."
        return when {
            raw.contains("403", ignoreCase = true) || raw.contains("App Check", ignoreCase = true) ->
                "Firebase AI attestation failed (App Check). Ensure this build's SHA/App Check token is registered in Firebase."
            raw.contains("quota", ignoreCase = true) || raw.contains("429", ignoreCase = true) ->
                "CIRCLE AI rate limit reached. Please wait a moment and try again."
            raw.contains("UNAVAILABLE", ignoreCase = true) || raw.contains("Unable to resolve host", ignoreCase = true) ->
                "No internet connection. Connect to the internet to use CIRCLE AI Studio."
            else -> "CIRCLE AI error: $raw"
        }
    }
}
