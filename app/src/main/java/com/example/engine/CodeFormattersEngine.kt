package com.example.engine

import java.io.ByteArrayOutputStream
import java.net.URLEncoder

enum class UrlEncodingMode(val label: String) {
    COMPONENT("RFC 3986 (%20 spaces)"),
    FORM("Form Query (+ spaces)"),
}

/**
 * Pure-Kotlin developer codecs and code formatters (RFC-4648 Base64, URL percent-encoding,
 * and JavaScript beautifier/minifier with bracket & literal validation).
 * Runs identically on Android and plain-JVM unit tests with zero external dependencies.
 */
object CodeFormattersEngine {
    private const val STD_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/"
    private const val URL_ALPHABET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"

    fun encodeBase64(input: String, urlSafe: Boolean, omitPadding: Boolean = false): String {
        val bytes = input.toByteArray(Charsets.UTF_8)
        if (bytes.isEmpty()) return ""
        val table = if (urlSafe) URL_ALPHABET else STD_ALPHABET
        val sb = StringBuilder(((bytes.size + 2) / 3) * 4)
        var i = 0
        while (i < bytes.size) {
            val b0 = bytes[i].toInt() and 0xFF
            val hasB1 = i + 1 < bytes.size
            val hasB2 = i + 2 < bytes.size
            val b1 = if (hasB1) bytes[i + 1].toInt() and 0xFF else 0
            val b2 = if (hasB2) bytes[i + 2].toInt() and 0xFF else 0

            val triple = (b0 shl 16) or (b1 shl 8) or b2
            sb.append(table[(triple shr 18) and 0x3F])
            sb.append(table[(triple shr 12) and 0x3F])
            if (hasB1) {
                sb.append(table[(triple shr 6) and 0x3F])
            } else if (!omitPadding) {
                sb.append('=')
            }
            if (hasB2) {
                sb.append(table[triple and 0x3F])
            } else if (!omitPadding) {
                sb.append('=')
            }
            i += 3
        }
        return sb.toString()
    }

    fun decodeBase64(input: String, urlSafe: Boolean): Result<String> = runCatching {
        val cleaned = input.filter { !it.isWhitespace() }
        require(cleaned.isNotEmpty()) { "Enter a Base64 string to decode." }

        val normalized = if (urlSafe) {
            cleaned.replace('-', '+').replace('_', '/')
        } else {
            cleaned
        }

        val padded = when (normalized.length % 4) {
            0 -> normalized
            2 -> "$normalized=="
            3 -> "$normalized="
            else -> error("Invalid Base64 length (${normalized.length} characters). Must be a valid Base64 block.")
        }

        val out = ByteArrayOutputStream((padded.length / 4) * 3)
        var i = 0
        while (i < padded.length) {
            val c0 = decodeBase64Char(padded[i], i, allowPad = false)
            val c1 = decodeBase64Char(padded[i + 1], i + 1, allowPad = false)
            val isPad2 = padded[i + 2] == '='
            val isPad3 = padded[i + 3] == '='

            if (isPad2 && !isPad3) {
                error("Invalid Base64 padding near position ${i + 2}.")
            }
            if ((isPad2 || isPad3) && i + 4 < padded.length) {
                error("Unexpected '=' padding before end of Base64 input.")
            }

            val c2 = if (isPad2) 0 else decodeBase64Char(padded[i + 2], i + 2, allowPad = false)
            val c3 = if (isPad3) 0 else decodeBase64Char(padded[i + 3], i + 3, allowPad = false)

            val triple = (c0 shl 18) or (c1 shl 12) or (c2 shl 6) or c3
            out.write((triple shr 16) and 0xFF)
            if (!isPad2) out.write((triple shr 8) and 0xFF)
            if (!isPad3) out.write(triple and 0xFF)
            i += 4
        }
        String(out.toByteArray(), Charsets.UTF_8)
    }

    private fun decodeBase64Char(ch: Char, index: Int, allowPad: Boolean): Int {
        return when (ch) {
            in 'A'..'Z' -> ch - 'A'
            in 'a'..'z' -> ch - 'a' + 26
            in '0'..'9' -> ch - '0' + 52
            '+' -> 62
            '/' -> 63
            '=' -> if (allowPad) 0 else error("Unexpected '=' at position $index.")
            else -> error("Invalid Base64 character '$ch' at position $index.")
        }
    }

    fun encodeUrl(input: String, mode: UrlEncodingMode = UrlEncodingMode.COMPONENT): String {
        if (input.isEmpty()) return ""
        val formEncoded = URLEncoder.encode(input, "UTF-8")
        return when (mode) {
            UrlEncodingMode.FORM -> formEncoded
            UrlEncodingMode.COMPONENT -> formEncoded
                .replace("+", "%20")
                .replace("%21", "!")
                .replace("%27", "'")
                .replace("%28", "(")
                .replace("%29", ")")
                .replace("%7E", "~")
        }
    }

    fun decodeUrl(input: String, mode: UrlEncodingMode = UrlEncodingMode.COMPONENT): Result<String> = runCatching {
        require(input.isNotEmpty()) { "Enter URL-encoded text to decode." }
        val bytes = ByteArrayOutputStream(input.length)
        var i = 0
        while (i < input.length) {
            val ch = input[i]
            when {
                ch == '%' -> {
                    require(i + 2 < input.length) {
                        "Incomplete percent-encoding sequence at index $i."
                    }
                    val hex = input.substring(i + 1, i + 3)
                    val value = hex.toIntOrNull(16)
                        ?: error("Invalid percent-encoding '%$hex' at index $i.")
                    bytes.write(value)
                    i += 3
                }
                ch == '+' && mode == UrlEncodingMode.FORM -> {
                    bytes.write(' '.code)
                    i += 1
                }
                else -> {
                    bytes.write(ch.toString().toByteArray(Charsets.UTF_8))
                    i += 1
                }
            }
        }
        String(bytes.toByteArray(), Charsets.UTF_8)
    }

    /**
     * Validates balanced brackets/strings/comments and formats JavaScript code with
     * clean configurable indentation while preserving strings, template literals, and comments.
     */
    fun formatJavaScript(raw: String, indentSpaces: Int = 2): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Paste JavaScript code to format." }
        validateJsStructure(trimmed)

        val indentUnit = " ".repeat(indentSpaces.coerceIn(2, 4))
        val sb = StringBuilder(trimmed.length + 64)
        var indent = 0
        var parenDepth = 0
        var i = 0
        var lineStart = true

        fun appendNewLine() {
            while (sb.isNotEmpty() && (sb.last() == ' ' || sb.last() == '\t')) {
                sb.deleteCharAt(sb.lastIndex)
            }
            if (sb.isNotEmpty() && sb.last() != '\n') {
                sb.append('\n')
            }
            lineStart = true
        }

        fun ensureIndent() {
            if (lineStart) {
                sb.append(indentUnit.repeat(indent.coerceAtLeast(0)))
                lineStart = false
            }
        }

        while (i < trimmed.length) {
            val ch = trimmed[i]
            val next = trimmed.getOrNull(i + 1)

            // Single-line comment // ...
            if (ch == '/' && next == '/') {
                if (!lineStart && sb.isNotEmpty() && sb.last() != ' ') sb.append(' ')
                ensureIndent()
                while (i < trimmed.length && trimmed[i] != '\n') {
                    sb.append(trimmed[i])
                    i++
                }
                appendNewLine()
                if (i < trimmed.length && trimmed[i] == '\n') i++
                continue
            }

            // Multi-line comment /* ... */
            if (ch == '/' && next == '*') {
                ensureIndent()
                val end = trimmed.indexOf("*/", i + 2)
                val comment = trimmed.substring(i, end + 2)
                sb.append(comment)
                i = end + 2
                if (comment.contains('\n')) appendNewLine() else sb.append(' ')
                continue
            }

            // Strings & template literals
            if (ch == '"' || ch == '\'' || ch == '`') {
                ensureIndent()
                val quote = ch
                sb.append(quote)
                i++
                while (i < trimmed.length) {
                    val c = trimmed[i]
                    sb.append(c)
                    if (c == '\\' && i + 1 < trimmed.length) {
                        i++
                        sb.append(trimmed[i])
                    } else if (c == quote) {
                        i++
                        break
                    }
                    i++
                }
                continue
            }

            when (ch) {
                ' ', '\t', '\r', '\n' -> {
                    if (!lineStart && sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '(' && sb.last() != '[') {
                        sb.append(' ')
                    }
                    i++
                }

                '(' -> {
                    ensureIndent()
                    parenDepth++
                    sb.append('(')
                    i++
                }

                ')' -> {
                    if (sb.isNotEmpty() && sb.last() == ' ') sb.deleteCharAt(sb.lastIndex)
                    ensureIndent()
                    parenDepth = (parenDepth - 1).coerceAtLeast(0)
                    sb.append(')')
                    i++
                }

                '{' -> {
                    if (!lineStart && sb.isNotEmpty() && sb.last() != ' ' && sb.last() != '(' && sb.last() != '[') {
                        sb.append(' ')
                    }
                    ensureIndent()
                    sb.append('{')
                    // Peek if immediately closed as "{}"
                    var look = i + 1
                    while (look < trimmed.length && trimmed[look].isWhitespace()) look++
                    if (look < trimmed.length && trimmed[look] == '}') {
                        sb.append('}')
                        i = look + 1
                    } else {
                        indent++
                        appendNewLine()
                        i++
                    }
                }

                '}' -> {
                    indent = (indent - 1).coerceAtLeast(0)
                    appendNewLine()
                    ensureIndent()
                    sb.append('}')
                    i++
                    var look = i
                    while (look < trimmed.length && trimmed[look].isWhitespace()) look++
                    val nextToken = trimmed.getOrNull(look)
                    val followsElseOrCatch = trimmed.startsWith("else", look) ||
                        trimmed.startsWith("catch", look) ||
                        trimmed.startsWith("finally", look)
                    when {
                        nextToken == ';' || nextToken == ',' || nextToken == ')' -> {
                            // Keep trailing punctuation attached to closing brace
                        }
                        followsElseOrCatch -> sb.append(' ')
                        else -> appendNewLine()
                    }
                }

                ';' -> {
                    if (sb.isNotEmpty() && sb.last() == ' ') sb.deleteCharAt(sb.lastIndex)
                    ensureIndent()
                    sb.append(';')
                    if (parenDepth > 0) {
                        sb.append(' ')
                    } else {
                        appendNewLine()
                    }
                    i++
                }

                ',' -> {
                    if (sb.isNotEmpty() && sb.last() == ' ') sb.deleteCharAt(sb.lastIndex)
                    ensureIndent()
                    sb.append(", ")
                    i++
                }

                else -> {
                    ensureIndent()
                    sb.append(ch)
                    i++
                }
            }
        }
        sb.toString().trimEnd()
    }

    fun minifyJavaScript(raw: String): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Paste JavaScript code to minify." }
        validateJsStructure(trimmed)

        val sb = StringBuilder(trimmed.length)
        var i = 0
        while (i < trimmed.length) {
            val ch = trimmed[i]
            val next = trimmed.getOrNull(i + 1)

            // Strip single-line comments
            if (ch == '/' && next == '/') {
                while (i < trimmed.length && trimmed[i] != '\n') i++
                continue
            }
            // Strip block comments
            if (ch == '/' && next == '*') {
                val end = trimmed.indexOf("*/", i + 2)
                i = end + 2
                continue
            }
            // Preserve string / template literals
            if (ch == '"' || ch == '\'' || ch == '`') {
                val quote = ch
                sb.append(quote)
                i++
                while (i < trimmed.length) {
                    val c = trimmed[i]
                    sb.append(c)
                    if (c == '\\' && i + 1 < trimmed.length) {
                        i++
                        sb.append(trimmed[i])
                    } else if (c == quote) {
                        i++
                        break
                    }
                    i++
                }
                continue
            }
            if (ch.isWhitespace()) {
                val prevChar = sb.lastOrNull()
                var look = i + 1
                while (look < trimmed.length && trimmed[look].isWhitespace()) look++
                val nextChar = trimmed.getOrNull(look)
                if (prevChar != null && nextChar != null &&
                    isJsWordChar(prevChar) && isJsWordChar(nextChar)
                ) {
                    sb.append(' ')
                }
                i = look
                continue
            }
            sb.append(ch)
            i++
        }
        sb.toString().trim()
    }

    private fun isJsWordChar(ch: Char): Boolean =
        ch.isLetterOrDigit() || ch == '_' || ch == '$'

    private fun validateJsStructure(src: String) {
        val stack = ArrayDeque<Pair<Char, Int>>()
        var line = 1
        var i = 0
        while (i < src.length) {
            val ch = src[i]
            val next = src.getOrNull(i + 1)

            if (ch == '\n') {
                line++
                i++
                continue
            }
            if (ch == '/' && next == '/') {
                while (i < src.length && src[i] != '\n') i++
                continue
            }
            if (ch == '/' && next == '*') {
                val end = src.indexOf("*/", i + 2)
                require(end != -1) { "Unterminated block comment starting at line $line." }
                line += src.substring(i, end + 2).count { it == '\n' }
                i = end + 2
                continue
            }
            if (ch == '"' || ch == '\'' || ch == '`') {
                val startLine = line
                val quote = ch
                i++
                var closed = false
                while (i < src.length) {
                    val c = src[i]
                    if (c == '\n') {
                        require(quote == '`') { "Unterminated string literal at line $startLine." }
                        line++
                    }
                    if (c == '\\' && i + 1 < src.length) {
                        i += 2
                        continue
                    }
                    if (c == quote) {
                        closed = true
                        i++
                        break
                    }
                    i++
                }
                require(closed) { "Unterminated string literal starting at line $startLine." }
                continue
            }
            when (ch) {
                '{', '(', '[' -> stack.addLast(ch to line)
                '}', ')', ']' -> {
                    require(stack.isNotEmpty()) { "Unexpected closing '$ch' at line $line." }
                    val (open, openLine) = stack.removeLast()
                    val expected = when (open) {
                        '{' -> '}'
                        '(' -> ')'
                        else -> ']'
                    }
                    require(ch == expected) {
                        "Mismatched '$ch' at line $line (expected '$expected' to close '$open' from line $openLine)."
                    }
                }
            }
            i++
        }
        if (stack.isNotEmpty()) {
            val (open, openLine) = stack.last()
            error("Unclosed '$open' from line $openLine.")
        }
    }
}
