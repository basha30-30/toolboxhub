package com.example.firebase

import android.util.Log
import com.example.data.AiRequest
import com.example.data.AiResponse
import com.example.data.AiToolType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "FirebaseAiRepo"
private const val PRIMARY_MODEL_NAME = "gemini-4-hydrogen"
private const val FALLBACK_MODEL_NAME = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class FirebaseAiRepository {

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = content {
                text(
                    "You are ToolBoxHub's concise, high-precision writing assistant. " +
                        "Follow the user's requested tool, tone, length, and output language accurately. " +
                        "Return clean, ready-to-use text without unnecessary preamble.",
                )
            },
        )

    private val primaryModel by lazy {
        createModel(modelName = PRIMARY_MODEL_NAME, level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = FALLBACK_MODEL_NAME, level = ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel, String) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel, PRIMARY_MODEL_NAME) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel, FALLBACK_MODEL_NAME) }
    }

    suspend fun generateStream(
        request: AiRequest,
        onResetAttempt: () -> Unit,
        onChunk: (String) -> Unit,
    ): Result<AiResponse> {
        val prompt = buildPrompt(request)
        return try {
            val (fullText, usedModel) = runWithFallback { model, modelName ->
                onResetAttempt()
                val accumulated = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        accumulated.append(delta)
                        onChunk(accumulated.toString())
                    }
                }
                accumulated.toString().trim() to modelName
            }
            if (fullText.isBlank()) {
                Result.failure(IllegalStateException("Gemini returned an empty response. Please try again."))
            } else {
                Result.success(
                    AiResponse(
                        output = fullText,
                        modelName = usedModel,
                        notice = "Generated with Firebase AI Logic ($usedModel).",
                    ),
                )
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Firebase AI generation timed out after fallback attempt", e)
            Result.failure(IllegalStateException("Generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Firebase AI generation failed", e)
            Result.failure(e)
        }
    }

    private fun buildPrompt(request: AiRequest): String = when (request.type) {
        AiToolType.REWRITER -> buildString {
            appendLine("Task: Rewrite the following text.")
            appendLine("Tone/Style: ${request.toneOrStyle}")
            appendLine("Output Language: ${request.language}")
            appendLine("Preserve the original meaning while improving clarity and flow.")
            appendLine()
            appendLine("Original text:")
            append(request.primaryInput.trim())
        }

        AiToolType.EMAIL_WRITER -> buildString {
            appendLine("Task: Write a complete, well-structured email including a Subject line.")
            appendLine("Style: ${request.toneOrStyle}")
            appendLine("Output Language: ${request.language}")
            if (request.secondaryInput.isNotBlank()) {
                appendLine("Recipient: ${request.secondaryInput.trim()}")
            }
            appendLine()
            appendLine("Key points & purpose:")
            append(request.primaryInput.trim())
        }

        AiToolType.PARAGRAPH_GENERATOR -> buildString {
            appendLine("Task: Write a cohesive paragraph on the following topic.")
            appendLine("Style: ${request.toneOrStyle}")
            appendLine("Target Length: ${request.lengthOption}")
            appendLine("Output Language: ${request.language}")
            appendLine()
            appendLine("Topic or key idea:")
            append(request.primaryInput.trim())
        }

        AiToolType.SUMMARIZER -> buildString {
            appendLine("Task: Summarize the following text accurately.")
            appendLine("Format: ${request.toneOrStyle}")
            appendLine("Target Length: ${request.lengthOption}")
            appendLine("Output Language: ${request.language}")
            appendLine()
            appendLine("Source text:")
            append(request.primaryInput.trim())
        }

        AiToolType.GRAMMAR_CHECKER -> buildString {
            appendLine("Task: Proofread and correct the following text.")
            appendLine("Focus: ${request.toneOrStyle}")
            appendLine("Output Language: ${request.language}")
            if (request.toneOrStyle.contains("Explain", ignoreCase = true)) {
                appendLine("Provide the corrected text first, followed by a brief bullet list of key corrections.")
            } else {
                appendLine("Return the polished, corrected version of the text.")
            }
            appendLine()
            appendLine("Text to check:")
            append(request.primaryInput.trim())
        }

        AiToolType.SOCIAL_CAPTION_GENERATOR -> buildString {
            appendLine("Task: Write a compelling social media caption.")
            appendLine("Platform: ${request.platform.ifBlank { "Instagram" }}")
            appendLine("Tone: ${request.toneOrStyle}")
            appendLine("Output Language: ${request.language}")
            appendLine("Include hashtags: ${if (request.includeHashtags) "Yes (3-6 relevant hashtags)" else "No"}")
            appendLine("Include emojis: ${if (request.includeEmojis) "Yes (tasteful)" else "No"}")
            appendLine()
            appendLine("Post topic:")
            append(request.primaryInput.trim())
        }
    }
}
