package com.example.data.repository

import android.util.Log
import com.example.data.model.AiChatMessage
import com.example.data.model.AiConversationSummary
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withTimeout
import java.io.IOException

private const val AI_ASSISTANT_TAG = "CircleAiAssistant"
private const val AI_PRIMARY_MODEL_ID = "gemini-4-hydrogen"
private const val AI_FALLBACK_MODEL_ID = "gemini-3.5-flash-lite"
private const val AI_PRIMARY_TIMEOUT_MS = 25_000L
private const val AI_FALLBACK_TIMEOUT_MS = 35_000L

/**
 * Real CIRCLE AI Studio conversational assistant powered by Firebase AI Logic (`Firebase.ai`).
 *
 * Spark-plan free-tier compatible:
 * - Primary model: `gemini-4-hydrogen` with bounded `ThinkingLevel.LOW` (25s timeout)
 * - Automatic failover: `gemini-3.5-flash-lite` with `ThinkingLevel.MINIMAL` (35s timeout)
 * - Strict multi-turn role-alternation sanitizer so retries/edits never cause HTTP 400 errors
 * - Per-user conversation persistence in Firestore (`users/{uid}/aiConversations/{threadId}`)
 * - Zero hardcoded API keys; secured by Firebase App Check.
 */
class AiAssistantRepository(
    private val db: FirebaseFirestore? = null
) {

    private val systemPromptText =
        "You are CIRCLE AI Assistant, a smart, friendly, concise assistant built into the " +
            "CIRCLE social media app. You can help with everyday questions, writing captions, " +
            "Reel hooks, hashtags, profile bios, community rules, study/coding help, thoughtful " +
            "replies, and creative ideas. Keep answers clear, helpful, well-formatted, and concise."

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AI_PRIMARY_MODEL_ID,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.LOW
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = AI_FALLBACK_MODEL_ID,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = ThinkingLevel.MINIMAL
                }
            },
            systemInstruction = content { text(systemPromptText) }
        )
    }

    /**
     * Streams real assistant reply chunks for [userPrompt] using sanitized [history] context.
     * Automatically fails over to `gemini-3.5-flash-lite` on timeout, 429, 503, or model error.
     * Never returns fake/mock responses — unrecoverable errors propagate cleanly to the UI.
     */
    fun streamReply(
        history: List<AiChatMessage>,
        userPrompt: String
    ): Flow<String> = flow {
        val cleanPrompt = userPrompt.trim()
        require(cleanPrompt.isNotBlank()) { "Please enter a message for CIRCLE AI." }

        val sanitizedHistory = sanitizeChatHistory(history)
        val chatHistory: List<Content> = sanitizedHistory.map { msg ->
            content(role = if (msg.isUser) "user" else "model") {
                text(msg.text)
            }
        }

        var emittedAny = false
        try {
            withTimeout(AI_PRIMARY_TIMEOUT_MS) {
                val chat = primaryModel.startChat(history = chatHistory)
                var accumulated = ""
                chat.sendMessageStream(cleanPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated += piece
                        emittedAny = true
                        emit(accumulated)
                    }
                }
                if (accumulated.isBlank()) {
                    throw IllegalStateException("Empty primary AI response.")
                }
            }
        } catch (primaryError: CancellationException) {
            if (primaryError is TimeoutCancellationException && !emittedAny) {
                Log.w(AI_ASSISTANT_TAG, "Primary model timed out; failing over to $AI_FALLBACK_MODEL_ID")
                streamFallback(chatHistory, cleanPrompt) { emit(it) }
            } else {
                throw primaryError
            }
        } catch (primaryError: Exception) {
            if (!emittedAny && isTransientAiFailure(primaryError)) {
                Log.w(AI_ASSISTANT_TAG, "Primary model failed (${primaryError.message}); failing over to $AI_FALLBACK_MODEL_ID")
                streamFallback(chatHistory, cleanPrompt) { emit(it) }
            } else {
                Log.e(AI_ASSISTANT_TAG, "AI assistant request failed", primaryError)
                throw IllegalStateException(formatAiError(primaryError), primaryError)
            }
        }
    }

    private suspend fun streamFallback(
        chatHistory: List<Content>,
        cleanPrompt: String,
        onAccumulated: suspend (String) -> Unit
    ) {
        try {
            withTimeout(AI_FALLBACK_TIMEOUT_MS) {
                val chat = fallbackModel.startChat(history = chatHistory)
                var accumulated = ""
                chat.sendMessageStream(cleanPrompt).collect { chunk ->
                    val piece = chunk.text.orEmpty()
                    if (piece.isNotEmpty()) {
                        accumulated += piece
                        onAccumulated(accumulated)
                    }
                }
                if (accumulated.isBlank()) {
                    throw IllegalStateException("CIRCLE AI returned an empty response. Please try again.")
                }
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(AI_ASSISTANT_TAG, "Fallback AI model timed out", e)
            throw IllegalStateException("CIRCLE AI timed out. Please check your internet connection and tap Retry.", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(AI_ASSISTANT_TAG, "Fallback AI model failed", e)
            throw IllegalStateException(formatAiError(e), e)
        }
    }

    fun observeConversations(userId: String): Flow<List<AiConversationSummary>> = callbackFlow {
        val firestore = db
        if (firestore == null || userId.isBlank()) {
            trySend(emptyList())
            close()
            return@callbackFlow
        }
        val reg = firestore.collection("users").document(userId)
            .collection("aiConversations")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .limit(20)
            .addSnapshotListener { snap, err ->
                if (err != null) {
                    Log.w(AI_ASSISTANT_TAG, "Unable to observe AI conversations: ${err.message}")
                    trySend(emptyList())
                    return@addSnapshotListener
                }
                val list = snap?.documents?.mapNotNull { doc ->
                    val rawMessages = (doc.get("messages") as? List<*>)?.mapNotNull { item ->
                        val map = item as? Map<*, *> ?: return@mapNotNull null
                        val id = map["id"] as? String ?: return@mapNotNull null
                        val isUser = map["isUser"] as? Boolean ?: true
                        val text = map["text"] as? String ?: return@mapNotNull null
                        val ts = (map["timestampMs"] as? Number)?.toLong() ?: 0L
                        AiChatMessage(id = id, isUser = isUser, text = text, isStreaming = false, timestampMs = ts)
                    } ?: emptyList()
                    AiConversationSummary(
                        id = doc.id,
                        title = doc.getString("title")?.takeIf { it.isNotBlank() } ?: "CIRCLE AI Chat",
                        preview = doc.getString("preview").orEmpty(),
                        messages = rawMessages,
                        updatedAt = doc.getTimestamp("updatedAt")
                    )
                } ?: emptyList()
                trySend(list)
            }
        awaitClose { reg.remove() }
    }

    suspend fun saveConversation(
        userId: String,
        conversationId: String,
        messages: List<AiChatMessage>
    ): Result<Unit> = runCatching {
        val firestore = db ?: return@runCatching
        if (userId.isBlank() || conversationId.isBlank()) return@runCatching
        val finished = messages.filter { !it.isStreaming && it.text.isNotBlank() }.takeLast(40)
        if (finished.isEmpty()) return@runCatching
        val title = finished.firstOrNull { it.isUser }?.text?.trim()?.take(48) ?: "CIRCLE AI Chat"
        val preview = finished.last().text.trim().take(90)
        val serialized = finished.map { m ->
            mapOf(
                "id" to m.id,
                "isUser" to m.isUser,
                "text" to m.text.take(4000),
                "timestampMs" to m.timestampMs
            )
        }
        firestore.collection("users").document(userId)
            .collection("aiConversations").document(conversationId)
            .set(
                hashMapOf(
                    "title" to title,
                    "preview" to preview,
                    "messages" to serialized,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
    }

    suspend fun deleteConversation(userId: String, conversationId: String): Result<Unit> = runCatching {
        val firestore = db ?: return@runCatching
        if (userId.isBlank() || conversationId.isBlank()) return@runCatching
        firestore.collection("users").document(userId)
            .collection("aiConversations").document(conversationId)
            .delete().await()
    }

    companion object {
        /**
         * Sanitizes multi-turn chat history before passing to `startChat(history = ...)`:
         * - Drops blank or currently-streaming messages
         * - Drops any leading assistant (`model`) turns so history always begins with `"user"`
         * - Merges consecutive same-role messages so turns strictly alternate `user` / `model`
         * - Drops a trailing `"user"` turn because `sendMessageStream(cleanPrompt)` appends the new user turn
         * - Caps to the last 12 turns to stay well inside prompt & latency budgets
         */
        fun sanitizeChatHistory(history: List<AiChatMessage>, maxTurns: Int = 12): List<AiChatMessage> {
            val cleaned = history.filter { it.text.isNotBlank() && !it.isStreaming }
            if (cleaned.isEmpty()) return emptyList()

            val alternating = mutableListOf<AiChatMessage>()
            for (msg in cleaned) {
                if (alternating.isEmpty()) {
                    if (!msg.isUser) continue // Gemini requires history to start with a user turn
                    alternating.add(msg)
                } else {
                    val last = alternating.last()
                    if (last.isUser == msg.isUser) {
                        alternating[alternating.lastIndex] = last.copy(
                            text = "${last.text.trim()}\n\n${msg.text.trim()}"
                        )
                    } else {
                        alternating.add(msg)
                    }
                }
            }
            while (alternating.isNotEmpty() && alternating.last().isUser) {
                alternating.removeAt(alternating.lastIndex)
            }
            if (alternating.size <= maxTurns) return alternating
            val sliced = alternating.takeLast(maxTurns).toMutableList()
            while (sliced.isNotEmpty() && !sliced.first().isUser) {
                sliced.removeAt(0)
            }
            return sliced
        }

        fun isTransientAiFailure(error: Throwable): Boolean {
            if (error is TimeoutCancellationException ||
                error is QuotaExceededException ||
                error is ServerException ||
                error is IOException
            ) {
                return true
            }
            val msg = (error.localizedMessage ?: error.message).orEmpty()
            return msg.contains("429", ignoreCase = true) ||
                msg.contains("500", ignoreCase = true) ||
                msg.contains("503", ignoreCase = true) ||
                msg.contains("504", ignoreCase = true) ||
                msg.contains("timeout", ignoreCase = true) ||
                msg.contains("unavailable", ignoreCase = true) ||
                msg.contains("overloaded", ignoreCase = true) ||
                msg.contains("not found", ignoreCase = true) ||
                msg.contains("not supported", ignoreCase = true) ||
                msg.contains("empty primary", ignoreCase = true)
        }

        fun formatAiError(error: Exception): String {
            val raw = error.localizedMessage ?: error.message ?: "Unknown AI service error."
            return when {
                raw.contains("403", ignoreCase = true) || raw.contains("App Check", ignoreCase = true) ->
                    "Firebase AI security check failed (App Check). Please restart the app or verify App Check setup."
                raw.contains("quota", ignoreCase = true) || raw.contains("429", ignoreCase = true) ->
                    "CIRCLE AI free-tier rate limit reached right now. Wait a few seconds and tap Retry."
                raw.contains("UNAVAILABLE", ignoreCase = true) || raw.contains("Unable to resolve host", ignoreCase = true) ->
                    "No internet connection. Reconnect and tap Retry to talk to CIRCLE AI."
                raw.contains("timeout", ignoreCase = true) ->
                    "CIRCLE AI took too long to respond. Tap Retry to try again."
                else -> "CIRCLE AI error: $raw"
            }
        }
    }
}
