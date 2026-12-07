package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URI
import java.net.URL

enum class AiToolType(val apiIdentifier: String) {
    REWRITER("text_rewriter"),
    EMAIL_WRITER("email_writer"),
    PARAGRAPH_GENERATOR("paragraph_generator"),
    SUMMARIZER("text_summarizer"),
    GRAMMAR_CHECKER("grammar_checker"),
    SOCIAL_CAPTION_GENERATOR("social_caption_generator"),
}

data class AiRequest(
    val type: AiToolType,
    val primaryInput: String,
    val toneOrStyle: String,
    val language: String = "English",
    val secondaryInput: String = "",
    val lengthOption: String = "Medium",
    val platform: String = "",
    val includeHashtags: Boolean = true,
    val includeEmojis: Boolean = true,
)

data class AiResponse(
    val output: String,
    val modelName: String? = null,
    val notice: String? = null,
)

class AiBackendNotConfiguredException(
    message: String = "No secure AI backend API is connected yet. Connect an optional HTTPS backend endpoint (where your server holds the AI model API key) to run live AI generation.",
) : IllegalStateException(message)

/**
 * Pure-Kotlin HTTPS endpoint validator and JSON serializer/parser for the optional
 * secure backend AI proxy contract. Never stores or sends secret API keys from the client.
 */
object AiBackendContract {
    val supportedLanguages: List<String> = listOf(
        "English",
        "Spanish",
        "French",
        "German",
        "Hindi",
        "Arabic",
        "Portuguese",
        "Japanese",
    )

    fun validateEndpointUrl(rawUrl: String): Result<String> = runCatching {
        val trimmed = rawUrl.trim()
        require(trimmed.isNotEmpty()) { "Enter an HTTPS backend endpoint URL." }
        val uri = try {
            URI(trimmed)
        } catch (_: Exception) {
            error("Invalid URL format. Example: https://api.yourdomain.com/v1/ai-generate")
        }
        require(uri.scheme.equals("https", ignoreCase = true)) {
            "Backend endpoint must use HTTPS so your text is encrypted in transit."
        }
        val host = uri.host.orEmpty()
        require(host.isNotBlank() && host.contains('.')) {
            "Enter a valid HTTPS host name (for example, https://api.yourdomain.com/ai)."
        }
        trimmed
    }

    fun buildRequestJson(request: AiRequest): String {
        val fields = mutableListOf(
            """"tool":${quoteJson(request.type.apiIdentifier)}""",
            """"input":${quoteJson(request.primaryInput.trim())}""",
            """"toneOrStyle":${quoteJson(request.toneOrStyle)}""",
            """"language":${quoteJson(request.language)}""",
            """"length":${quoteJson(request.lengthOption)}""",
        )
        if (request.secondaryInput.isNotBlank()) {
            fields.add(""""secondaryInput":${quoteJson(request.secondaryInput.trim())}""")
        }
        if (request.platform.isNotBlank()) {
            fields.add(""""platform":${quoteJson(request.platform)}""")
        }
        if (request.type == AiToolType.SOCIAL_CAPTION_GENERATOR) {
            fields.add(""""includeHashtags":${request.includeHashtags}""")
            fields.add(""""includeEmojis":${request.includeEmojis}""")
        }
        return "{${fields.joinToString(",")}}"
    }

    /**
     * Extracts `"output"` (or `"text"` / `"result"`) and optional `"model"` string fields
     * from a backend JSON response without requiring Android-only JSON classes.
     */
    fun parseBackendResponseJson(rawBody: String): Result<AiResponse> = runCatching {
        val trimmed = rawBody.trim()
        require(trimmed.isNotEmpty()) { "Backend returned an empty response." }
        val output = extractJsonStringField(trimmed, "output")
            ?: extractJsonStringField(trimmed, "text")
            ?: extractJsonStringField(trimmed, "result")
            ?: error("Backend JSON response must include an \"output\" string field.")
        require(output.isNotBlank()) { "Backend returned blank AI output." }
        val model = extractJsonStringField(trimmed, "model")
        AiResponse(
            output = output,
            modelName = model,
            notice = model?.let { "Generated via your secure backend ($it)." }
                ?: "Generated via your configured secure HTTPS AI backend.",
        )
    }

    private fun quoteJson(value: String): String = buildString(value.length + 2) {
        append('"')
        for (ch in value) {
            when (ch) {
                '"' -> append("\\\"")
                '\\' -> append("\\\\")
                '\b' -> append("\\b")
                '\u000C' -> append("\\f")
                '\n' -> append("\\n")
                '\r' -> append("\\r")
                '\t' -> append("\\t")
                else -> if (ch.code < 0x20) append(String.format("\\u%04x", ch.code)) else append(ch)
            }
        }
        append('"')
    }

    private fun extractJsonStringField(json: String, fieldName: String): String? {
        val keyPattern = Regex(""""$fieldName"\s*:\s*"""")
        val match = keyPattern.find(json) ?: return null
        var i = match.range.last + 1
        val sb = StringBuilder()
        while (i < json.length) {
            val ch = json[i]
            when {
                ch == '"' -> return sb.toString()
                ch == '\\' && i + 1 < json.length -> {
                    when (val esc = json[i + 1]) {
                        '"' -> sb.append('"')
                        '\\' -> sb.append('\\')
                        '/' -> sb.append('/')
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (i + 5 < json.length) {
                                val code = json.substring(i + 2, i + 6).toIntOrNull(16)
                                if (code != null) {
                                    sb.append(code.toChar())
                                    i += 4
                                }
                            }
                        }
                        else -> sb.append(esc)
                    }
                    i += 2
                }
                else -> {
                    sb.append(ch)
                    i += 1
                }
            }
        }
        return null
    }
}

interface AiRepository {
    suspend fun generate(endpointUrl: String, request: AiRequest): Result<AiResponse>
}

/**
 * Optional secure HTTPS backend client.
 * - Never embeds or requests AI provider API keys inside the Android client.
 * - Never fabricates fake AI output when no real AI backend is connected.
 */
class SecureBackendAiRepository : AiRepository {
    override suspend fun generate(endpointUrl: String, request: AiRequest): Result<AiResponse> =
        withContext(Dispatchers.IO) {
            runCatching {
                val trimmedUrl = endpointUrl.trim()
                if (trimmedUrl.isEmpty()) {
                    throw AiBackendNotConfiguredException()
                }
                val validUrl = AiBackendContract.validateEndpointUrl(trimmedUrl).getOrThrow()
                val payloadJson = AiBackendContract.buildRequestJson(request)

                val connection = (URL(validUrl).openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"
                    connectTimeout = 12_000
                    readTimeout = 25_000
                    doOutput = true
                    setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                    setRequestProperty("Accept", "application/json")
                }

                try {
                    connection.outputStream.use { out ->
                        out.write(payloadJson.toByteArray(Charsets.UTF_8))
                        out.flush()
                    }
                    val status = connection.responseCode
                    val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                    val body = stream?.use { input ->
                        BufferedReader(InputStreamReader(input, Charsets.UTF_8)).readText()
                    }.orEmpty()

                    if (status !in 200..299) {
                        val serverErr = Regex(""""error"\s*:\s*"([^"]+)"""").find(body)?.groupValues?.get(1)
                        error(serverErr ?: "Backend AI API returned HTTP $status. Check your server logs and model configuration.")
                    }
                    AiBackendContract.parseBackendResponseJson(body).getOrThrow()
                } finally {
                    connection.disconnect()
                }
            }
        }
}
