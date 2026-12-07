package com.example.engine

import android.util.Base64
import java.security.SecureRandom
import java.util.UUID
import kotlin.math.log2
import kotlin.math.roundToInt

enum class ApiKeyFormat(val label: String, val alphabetSize: Int) {
    BASE64_URL("Base64URL", 64),
    ALPHANUMERIC("Alphanumeric", 62),
    HEX("Hexadecimal", 16),
    UUID_TOKEN("UUID Token", 16),
}

data class JsonValidationResult(
    val isValid: Boolean,
    val rootType: String = "",
    val topLevelCount: Int = 0,
    val maxDepth: Int = 0,
    val totalKeys: Int = 0,
    val errorMessage: String? = null,
)

private sealed interface JsonNode {
    data class Obj(val entries: LinkedHashMap<String, JsonNode>) : JsonNode
    data class Arr(val elements: List<JsonNode>) : JsonNode
    data class Str(val value: String) : JsonNode
    data class Num(val raw: String) : JsonNode
    data class Bool(val value: Boolean) : JsonNode
    data object Null : JsonNode
}

private class StrictJsonParser(private val src: String) {
    private var pos = 0
    private var line = 1
    private var col = 1

    fun parse(): JsonNode {
        skipWhitespace()
        if (pos >= src.length) fail("Input is empty.")
        val value = parseValue()
        skipWhitespace()
        if (pos < src.length) {
            fail("Unexpected trailing character '${src[pos]}'")
        }
        return value
    }

    private fun parseValue(): JsonNode {
        skipWhitespace()
        if (pos >= src.length) fail("Unexpected end of JSON input")
        return when (val ch = src[pos]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> JsonNode.Str(parseString())
            't' -> parseLiteral("true", JsonNode.Bool(true))
            'f' -> parseLiteral("false", JsonNode.Bool(false))
            'n' -> parseLiteral("null", JsonNode.Null)
            '-', in '0'..'9' -> parseNumber()
            else -> fail("Unexpected character '$ch'")
        }
    }

    private fun parseObject(): JsonNode.Obj {
        advance() // '{'
        skipWhitespace()
        val map = LinkedHashMap<String, JsonNode>()
        if (pos < src.length && src[pos] == '}') {
            advance()
            return JsonNode.Obj(map)
        }
        while (true) {
            skipWhitespace()
            if (pos >= src.length) fail("Unterminated JSON object")
            if (src[pos] != '"') {
                fail("Expected string key in object, found '${src[pos]}'")
            }
            val key = parseString()
            skipWhitespace()
            if (pos >= src.length || src[pos] != ':') {
                fail("Expected ':' after object key \"$key\"")
            }
            advance() // ':'
            val value = parseValue()
            map[key] = value
            skipWhitespace()
            if (pos >= src.length) fail("Unterminated JSON object")
            when (src[pos]) {
                ',' -> {
                    advance()
                    skipWhitespace()
                    if (pos < src.length && src[pos] == '}') {
                        fail("Trailing comma is not allowed in JSON object")
                    }
                }
                '}' -> {
                    advance()
                    return JsonNode.Obj(map)
                }
                else -> fail("Expected ',' or '}' in object, found '${src[pos]}'")
            }
        }
    }

    private fun parseArray(): JsonNode.Arr {
        advance() // '['
        skipWhitespace()
        val list = mutableListOf<JsonNode>()
        if (pos < src.length && src[pos] == ']') {
            advance()
            return JsonNode.Arr(list)
        }
        while (true) {
            list.add(parseValue())
            skipWhitespace()
            if (pos >= src.length) fail("Unterminated JSON array")
            when (src[pos]) {
                ',' -> {
                    advance()
                    skipWhitespace()
                    if (pos < src.length && src[pos] == ']') {
                        fail("Trailing comma is not allowed in JSON array")
                    }
                }
                ']' -> {
                    advance()
                    return JsonNode.Arr(list)
                }
                else -> fail("Expected ',' or ']' in array, found '${src[pos]}'")
            }
        }
    }

    private fun parseString(): String {
        advance() // opening '"'
        val sb = StringBuilder()
        while (pos < src.length) {
            val ch = src[pos]
            when {
                ch == '"' -> {
                    advance()
                    return sb.toString()
                }
                ch == '\\' -> {
                    advance()
                    if (pos >= src.length) fail("Unterminated escape sequence in string")
                    when (val esc = src[pos]) {
                        '"' -> { sb.append('"'); advance() }
                        '\\' -> { sb.append('\\'); advance() }
                        '/' -> { sb.append('/'); advance() }
                        'b' -> { sb.append('\b'); advance() }
                        'f' -> { sb.append('\u000C'); advance() }
                        'n' -> { sb.append('\n'); advance() }
                        'r' -> { sb.append('\r'); advance() }
                        't' -> { sb.append('\t'); advance() }
                        'u' -> {
                            advance()
                            if (pos + 4 > src.length) fail("Incomplete Unicode escape sequence")
                            val hex = src.substring(pos, pos + 4)
                            val code = hex.toIntOrNull(16)
                                ?: fail("Invalid Unicode escape \\u$hex")
                            repeat(4) { advance() }
                            sb.append(code.toChar())
                        }
                        else -> fail("Invalid escape character '\\$esc'")
                    }
                }
                ch.code < 0x20 -> fail("Unescaped control character in string")
                else -> {
                    sb.append(ch)
                    advance()
                }
            }
        }
        fail("Unterminated JSON string")
    }

    private fun parseNumber(): JsonNode.Num {
        val start = pos
        if (src[pos] == '-') advance()
        if (pos >= src.length) fail("Incomplete number")
        if (src[pos] == '0') {
            advance()
            if (pos < src.length && src[pos] in '0'..'9') {
                fail("Leading zeros are not allowed in JSON numbers")
            }
        } else if (src[pos] in '1'..'9') {
            while (pos < src.length && src[pos] in '0'..'9') advance()
        } else {
            fail("Invalid number character '${src[pos]}'")
        }
        if (pos < src.length && src[pos] == '.') {
            advance()
            if (pos >= src.length || src[pos] !in '0'..'9') {
                fail("Expected digit after decimal point")
            }
            while (pos < src.length && src[pos] in '0'..'9') advance()
        }
        if (pos < src.length && (src[pos] == 'e' || src[pos] == 'E')) {
            advance()
            if (pos < src.length && (src[pos] == '+' || src[pos] == '-')) advance()
            if (pos >= src.length || src[pos] !in '0'..'9') {
                fail("Expected digit in number exponent")
            }
            while (pos < src.length && src[pos] in '0'..'9') advance()
        }
        return JsonNode.Num(src.substring(start, pos))
    }

    private fun parseLiteral(expected: String, node: JsonNode): JsonNode {
        if (!src.startsWith(expected, pos)) {
            fail("Invalid token; expected '$expected'")
        }
        repeat(expected.length) { advance() }
        return node
    }

    private fun skipWhitespace() {
        while (pos < src.length) {
            when (src[pos]) {
                ' ', '\t', '\r', '\n' -> advance()
                else -> return
            }
        }
    }

    private fun advance() {
        if (src[pos] == '\n') {
            line += 1
            col = 1
        } else {
            col += 1
        }
        pos += 1
    }

    private fun fail(message: String): Nothing {
        throw IllegalArgumentException("$message (line $line, column $col).")
    }
}

object DeveloperToolsEngine {
    fun formatJson(raw: String, indentSpaces: Int = 2): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Paste JSON text to format." }
        val root = StrictJsonParser(trimmed).parse()
        require(root is JsonNode.Obj || root is JsonNode.Arr) {
            "Root value must be a JSON object {...} or array [...]."
        }
        val sb = StringBuilder()
        writeJson(root, sb, indentUnit = " ".repeat(indentSpaces.coerceIn(1, 8)), depth = 0, pretty = true)
        sb.toString()
    }

    fun minifyJson(raw: String): Result<String> = runCatching {
        val trimmed = raw.trim()
        require(trimmed.isNotEmpty()) { "Paste JSON text to minify." }
        val root = StrictJsonParser(trimmed).parse()
        require(root is JsonNode.Obj || root is JsonNode.Arr) {
            "Root value must be a JSON object {...} or array [...]."
        }
        val sb = StringBuilder()
        writeJson(root, sb, indentUnit = "", depth = 0, pretty = false)
        sb.toString()
    }

    fun validateJson(raw: String): JsonValidationResult {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) {
            return JsonValidationResult(isValid = false, errorMessage = "Input is empty.")
        }
        return try {
            val root = StrictJsonParser(trimmed).parse()
            when (root) {
                is JsonNode.Obj -> {
                    val (depth, keys) = inspectNode(root, 1)
                    JsonValidationResult(
                        isValid = true,
                        rootType = "Object { }",
                        topLevelCount = root.entries.size,
                        maxDepth = depth,
                        totalKeys = keys,
                    )
                }

                is JsonNode.Arr -> {
                    val (depth, keys) = inspectNode(root, 1)
                    JsonValidationResult(
                        isValid = true,
                        rootType = "Array [ ]",
                        topLevelCount = root.elements.size,
                        maxDepth = depth,
                        totalKeys = keys,
                    )
                }

                else -> JsonValidationResult(
                    isValid = false,
                    errorMessage = "JSON root must be an object or array.",
                )
            }
        } catch (e: Exception) {
            JsonValidationResult(
                isValid = false,
                errorMessage = e.message ?: "Invalid JSON syntax.",
            )
        }
    }

    private fun writeJson(
        node: JsonNode,
        sb: StringBuilder,
        indentUnit: String,
        depth: Int,
        pretty: Boolean,
    ) {
        when (node) {
            is JsonNode.Obj -> {
                if (node.entries.isEmpty()) {
                    sb.append("{}")
                    return
                }
                sb.append('{')
                if (pretty) sb.append('\n')
                val iter = node.entries.entries.iterator()
                while (iter.hasNext()) {
                    val (key, value) = iter.next()
                    if (pretty) sb.append(indentUnit.repeat(depth + 1))
                    appendEscapedJsonString(key, sb)
                    sb.append(if (pretty) ": " else ":")
                    writeJson(value, sb, indentUnit, depth + 1, pretty)
                    if (iter.hasNext()) sb.append(',')
                    if (pretty) sb.append('\n')
                }
                if (pretty) sb.append(indentUnit.repeat(depth))
                sb.append('}')
            }

            is JsonNode.Arr -> {
                if (node.elements.isEmpty()) {
                    sb.append("[]")
                    return
                }
                sb.append('[')
                if (pretty) sb.append('\n')
                node.elements.forEachIndexed { index, element ->
                    if (pretty) sb.append(indentUnit.repeat(depth + 1))
                    writeJson(element, sb, indentUnit, depth + 1, pretty)
                    if (index < node.elements.lastIndex) sb.append(',')
                    if (pretty) sb.append('\n')
                }
                if (pretty) sb.append(indentUnit.repeat(depth))
                sb.append(']')
            }

            is JsonNode.Str -> appendEscapedJsonString(node.value, sb)
            is JsonNode.Num -> sb.append(node.raw)
            is JsonNode.Bool -> sb.append(if (node.value) "true" else "false")
            JsonNode.Null -> sb.append("null")
        }
    }

    private fun appendEscapedJsonString(value: String, sb: StringBuilder) {
        sb.append('"')
        for (ch in value) {
            when (ch) {
                '"' -> sb.append("\\\"")
                '\\' -> sb.append("\\\\")
                '\b' -> sb.append("\\b")
                '\u000C' -> sb.append("\\f")
                '\n' -> sb.append("\\n")
                '\r' -> sb.append("\\r")
                '\t' -> sb.append("\\t")
                else -> if (ch.code < 0x20) {
                    sb.append(String.format("\\u%04x", ch.code))
                } else {
                    sb.append(ch)
                }
            }
        }
        sb.append('"')
    }

    private fun inspectNode(node: JsonNode, currentDepth: Int): Pair<Int, Int> {
        return when (node) {
            is JsonNode.Obj -> {
                var maxD = currentDepth
                var keys = node.entries.size
                for (child in node.entries.values) {
                    val (d, k) = inspectNode(child, currentDepth + 1)
                    if (d > maxD) maxD = d
                    keys += k
                }
                maxD to keys
            }

            is JsonNode.Arr -> {
                var maxD = currentDepth
                var keys = 0
                for (child in node.elements) {
                    val (d, k) = inspectNode(child, currentDepth + 1)
                    if (d > maxD) maxD = d
                    keys += k
                }
                maxD to keys
            }

            else -> (currentDepth - 1).coerceAtLeast(1) to 0
        }
    }

    fun encodeBase64(input: String, urlSafe: Boolean): String {
        val flags = if (urlSafe) Base64.URL_SAFE or Base64.NO_WRAP else Base64.NO_WRAP
        return Base64.encodeToString(input.toByteArray(Charsets.UTF_8), flags)
    }

    fun decodeBase64(input: String, urlSafe: Boolean): Result<String> = runCatching {
        val trimmed = input.trim()
        require(trimmed.isNotEmpty()) { "Enter Base64 text to decode." }
        val flags = if (urlSafe) Base64.URL_SAFE else Base64.DEFAULT
        val bytes = Base64.decode(trimmed, flags)
        String(bytes, Charsets.UTF_8)
    }

    private val secureRandom = SecureRandom()
    private val base64UrlAlphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789-_"
    private val alphanumericAlphabet = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
    private val hexAlphabet = "0123456789abcdef"

    fun generateApiKeys(
        count: Int,
        length: Int,
        format: ApiKeyFormat,
        prefix: String = "",
        uppercase: Boolean = false,
    ): List<String> {
        val safeCount = count.coerceIn(1, 20)
        val safeLength = length.coerceIn(16, 64)
        val cleanPrefix = prefix.trim().replace(Regex("\\s+"), "")

        return List(safeCount) {
            val tokenBody = when (format) {
                ApiKeyFormat.BASE64_URL -> randomFromAlphabet(base64UrlAlphabet, safeLength)
                ApiKeyFormat.ALPHANUMERIC -> randomFromAlphabet(alphanumericAlphabet, safeLength)
                ApiKeyFormat.HEX -> randomFromAlphabet(hexAlphabet, safeLength)
                ApiKeyFormat.UUID_TOKEN -> buildString {
                    while (length < safeLength) {
                        append(UUID.randomUUID().toString().replace("-", ""))
                    }
                }.take(safeLength)
            }
            val formattedBody = if (uppercase && (format == ApiKeyFormat.HEX || format == ApiKeyFormat.UUID_TOKEN)) {
                tokenBody.uppercase()
            } else {
                tokenBody
            }
            "$cleanPrefix$formattedBody"
        }
    }

    fun estimateEntropyBits(length: Int, format: ApiKeyFormat): Int {
        val safeLength = length.coerceIn(16, 64)
        return (safeLength * log2(format.alphabetSize.toDouble())).roundToInt()
    }

    private fun randomFromAlphabet(alphabet: String, length: Int): String = buildString(length) {
        val max = alphabet.length
        repeat(length) {
            append(alphabet[secureRandom.nextInt(max)])
        }
    }

    fun generateUuids(count: Int, uppercase: Boolean, removeHyphens: Boolean): List<String> {
        val safeCount = count.coerceIn(1, 50)
        return List(safeCount) {
            var uuid = UUID.randomUUID().toString()
            if (removeHyphens) uuid = uuid.replace("-", "")
            if (uppercase) uuid = uuid.uppercase()
            uuid
        }
    }

    private val voidHtmlTags = setOf(
        "area", "base", "br", "col", "embed", "hr", "img", "input",
        "link", "meta", "param", "source", "track", "wbr", "!doctype",
    )

    fun formatHtml(raw: String, indentSpaces: Int = 2): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val indentUnit = " ".repeat(indentSpaces.coerceIn(2, 4))
        val tokenRegex = Regex("(<!--.*?-->|<[^>]+>|[^<]+)", RegexOption.DOT_MATCHES_ALL)
        val tokens = tokenRegex.findAll(trimmed)
            .map { it.value.trim() }
            .filter { it.isNotEmpty() }
            .toList()

        val sb = StringBuilder()
        var depth = 0
        for (token in tokens) {
            val isClosing = token.startsWith("</")
            val isCommentOrDecl = token.startsWith("<!--") || token.startsWith("<!")
            val isSelfClosing = token.endsWith("/>")
            val isTag = token.startsWith("<") && token.endsWith(">")

            if (isClosing) {
                depth = (depth - 1).coerceAtLeast(0)
            }
            if (sb.isNotEmpty()) sb.append('\n')
            sb.append(indentUnit.repeat(depth)).append(token)

            if (isTag && !isClosing && !isCommentOrDecl && !isSelfClosing) {
                val tagName = token.removePrefix("<")
                    .takeWhile { !it.isWhitespace() && it != '>' && it != '/' }
                    .lowercase()
                if (tagName !in voidHtmlTags) {
                    depth += 1
                }
            }
        }
        return sb.toString()
    }

    fun minifyHtml(raw: String): String {
        return raw
            .replace(Regex("<!--.*?-->", RegexOption.DOT_MATCHES_ALL), "")
            .replace(Regex(">\\s+<"), "><")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }
}
