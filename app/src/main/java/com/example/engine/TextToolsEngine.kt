package com.example.engine

import java.util.Locale
import kotlin.math.ceil

data class WordCountStats(
    val words: Int,
    val characters: Int,
    val charactersNoSpaces: Int,
    val sentences: Int,
    val paragraphs: Int,
    val readingTimeLabel: String,
    val speakingTimeLabel: String,
    val topWords: List<Pair<String, Int>>,
)

data class CharacterCountStats(
    val totalChars: Int,
    val noSpaces: Int,
    val letters: Int,
    val digits: Int,
    val utf8Bytes: Int,
    val lines: Int,
)

enum class TextCaseOption(val label: String) {
    UPPER("UPPERCASE"),
    LOWER("lowercase"),
    TITLE("Title Case"),
    SENTENCE("Sentence case"),
    CAMEL("camelCase"),
    SNAKE("snake_case"),
    KEBAB("kebab-case"),
    ALTERNATING("aLtErNaTiNg"),
}

object TextToolsEngine {
    private val stopWords = setOf(
        "the", "and", "for", "that", "with", "this", "from", "are", "was", "were",
        "have", "has", "had", "not", "but", "you", "your", "can", "will", "all",
    )

    fun analyzeWords(text: String): WordCountStats {
        val trimmed = text.trim()
        val wordsList = if (trimmed.isEmpty()) emptyList() else trimmed.split(Regex("\\s+"))
        val wordCount = wordsList.size
        val chars = text.length
        val charsNoSpaces = text.count { !it.isWhitespace() }
        val sentences = if (trimmed.isEmpty()) 0 else {
            trimmed.split(Regex("[.!?]+")).count { it.trim().isNotEmpty() }.coerceAtLeast(1)
        }
        val paragraphs = if (trimmed.isEmpty()) 0 else {
            trimmed.split(Regex("\\n\\s*\\n")).count { it.trim().isNotEmpty() }.coerceAtLeast(1)
        }

        val readSeconds = ceil((wordCount / 225.0) * 60).toInt()
        val speakSeconds = ceil((wordCount / 140.0) * 60).toInt()

        val freq = wordsList
            .map { it.lowercase(Locale.US).replace(Regex("[^a-z0-9']"), "") }
            .filter { it.length >= 3 && it !in stopWords }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .take(6)
            .map { it.key to it.value }

        return WordCountStats(
            words = wordCount,
            characters = chars,
            charactersNoSpaces = charsNoSpaces,
            sentences = sentences,
            paragraphs = paragraphs,
            readingTimeLabel = formatDurationSeconds(readSeconds),
            speakingTimeLabel = formatDurationSeconds(speakSeconds),
            topWords = freq,
        )
    }

    fun analyzeCharacters(text: String): CharacterCountStats {
        return CharacterCountStats(
            totalChars = text.length,
            noSpaces = text.count { !it.isWhitespace() },
            letters = text.count { it.isLetter() },
            digits = text.count { it.isDigit() },
            utf8Bytes = text.toByteArray(Charsets.UTF_8).size,
            lines = if (text.isEmpty()) 0 else text.count { it == '\n' } + 1,
        )
    }

    fun convertCase(text: String, option: TextCaseOption): String {
        if (text.isEmpty()) return ""
        return when (option) {
            TextCaseOption.UPPER -> text.uppercase(Locale.getDefault())
            TextCaseOption.LOWER -> text.lowercase(Locale.getDefault())
            TextCaseOption.TITLE -> text.lowercase(Locale.getDefault())
                .replace(Regex("(^|[\\s\\-_(/\"])(\\p{L})")) { match ->
                    match.groupValues[1] + match.groupValues[2].uppercase(Locale.getDefault())
                }

            TextCaseOption.SENTENCE -> {
                val lower = text.lowercase(Locale.getDefault())
                val sb = StringBuilder(lower.length)
                var capNext = true
                for (ch in lower) {
                    if (capNext && ch.isLetter()) {
                        sb.append(ch.uppercaseChar())
                        capNext = false
                    } else {
                        sb.append(ch)
                        if (ch == '.' || ch == '!' || ch == '?' || ch == '\n') {
                            capNext = true
                        }
                    }
                }
                sb.toString()
            }

            TextCaseOption.CAMEL -> {
                val tokens = splitIdentifierTokens(text)
                tokens.mapIndexed { idx, token ->
                    if (idx == 0) token.lowercase(Locale.US)
                    else token.lowercase(Locale.US).replaceFirstChar { it.uppercaseChar() }
                }.joinToString("")
            }

            TextCaseOption.SNAKE -> splitIdentifierTokens(text)
                .joinToString("_") { it.lowercase(Locale.US) }

            TextCaseOption.KEBAB -> splitIdentifierTokens(text)
                .joinToString("-") { it.lowercase(Locale.US) }

            TextCaseOption.ALTERNATING -> {
                var toggle = false
                buildString(text.length) {
                    for (ch in text) {
                        if (ch.isLetter()) {
                            append(if (toggle) ch.uppercaseChar() else ch.lowercaseChar())
                            toggle = !toggle
                        } else {
                            append(ch)
                        }
                    }
                }
            }
        }
    }

    fun cleanWhitespace(
        text: String,
        collapseMultipleSpaces: Boolean,
        trimEachLine: Boolean,
        removeBlankLines: Boolean,
        removeAllLineBreaks: Boolean,
        replaceTabsWithSpaces: Boolean,
    ): String {
        var result = text.replace("\r\n", "\n").replace("\r", "\n")
        if (replaceTabsWithSpaces) {
            result = result.replace("\t", " ")
        }
        if (removeAllLineBreaks) {
            result = result.replace("\n", " ")
        }
        val lines = result.split("\n").map { line ->
            var processed = line
            if (collapseMultipleSpaces) {
                processed = processed.replace(Regex("[ ]{2,}"), " ")
            }
            if (trimEachLine) {
                processed = processed.trim()
            }
            processed
        }
        val filtered = if (removeBlankLines) lines.filter { it.isNotBlank() } else lines
        return filtered.joinToString("\n").trim()
    }

    private fun splitIdentifierTokens(input: String): List<String> =
        input.replace(Regex("([a-z0-9])([A-Z])"), "$1 $2")
            .split(Regex("[^a-zA-Z0-9]+"))
            .filter { it.isNotBlank() }

    private fun formatDurationSeconds(seconds: Int): String {
        if (seconds <= 0) return "0s"
        if (seconds < 60) return "${seconds}s"
        val mins = seconds / 60
        val rem = seconds % 60
        return if (rem == 0) "${mins}m" else "${mins}m ${rem}s"
    }
}
