package com.example.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cake
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.DataObject
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.Email
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FormatAlignLeft
import androidx.compose.material.icons.rounded.Html
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MergeType
import androidx.compose.material.icons.rounded.MonitorWeight
import androidx.compose.material.icons.rounded.Percent
import androidx.compose.material.icons.rounded.PhotoSizeSelectLarge
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.SpaceBar
import androidx.compose.material.icons.rounded.Subject
import androidx.compose.material.icons.rounded.Summarize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.TextFormat
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Immutable metadata record describing a single utility tool in ToolBoxHub.
 * Used as the single source of truth for search, category grouping, cards, and navigation.
 */
data class ToolMetadata(
    val id: ToolId,
    val name: String,
    val description: String,
    val category: ToolCategory,
    val icon: ImageVector,
    val route: String = "tool/${id.routeId}",
    val keywords: List<String> = emptyList(),
    val isPopular: Boolean = false,
    val isRecentlyAdded: Boolean = false,
    val badgeText: String? = null,
) {
    /** Convenience alias matching Compose UI labels. */
    val title: String get() = name

    /**
     * Scores how well this tool matches a normalized lowercase search query.
     * Returns 0 when there is no match; higher scores indicate stronger relevance.
     */
    fun relevanceScore(normalizedQuery: String): Int {
        if (normalizedQuery.isEmpty()) return 1
        val lowerName = name.lowercase()
        val lowerDesc = description.lowercase()
        val lowerCat = category.title.lowercase()
        val lowerShortCat = category.shortTitle.lowercase()

        return when {
            lowerName == normalizedQuery -> 100
            lowerName.startsWith(normalizedQuery) -> 85
            lowerName.contains(normalizedQuery) -> 70
            keywords.any { it.lowercase() == normalizedQuery } -> 60
            keywords.any { it.lowercase().startsWith(normalizedQuery) } -> 50
            lowerCat.contains(normalizedQuery) || lowerShortCat.contains(normalizedQuery) -> 40
            keywords.any { it.lowercase().contains(normalizedQuery) } -> 30
            lowerDesc.contains(normalizedQuery) -> 20
            else -> 0
        }
    }
}

/**
 * Central registry holding the canonical list of all ToolBoxHub tools along with
 * pre-indexed lookup maps and ranked search helpers for UI navigation.
 */
object ToolRegistry {
    val allTools: List<ToolMetadata> = listOf(
        // IMAGE (5)
        ToolMetadata(
            id = ToolId.IMAGE_COMPRESSOR,
            name = "Image Compressor",
            description = "Compress JPG, PNG & WebP images locally with custom quality and live savings stats.",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.Compress,
            keywords = listOf("compress", "compressor", "shrink", "reduce", "photo", "jpg", "jpeg", "png", "webp", "optimize", "size"),
            isPopular = true,
        ),
        ToolMetadata(
            id = ToolId.IMAGE_RESIZER,
            name = "Image Resizer",
            description = "Resize images to exact custom dimensions with aspect-ratio lock and format options.",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.PhotoSizeSelectLarge,
            keywords = listOf("resize", "resizer", "dimensions", "width", "height", "scale", "px", "photo"),
            isPopular = true,
        ),
        ToolMetadata(
            id = ToolId.JPG_TO_PNG,
            name = "JPG to PNG Converter",
            description = "Convert JPG and JPEG photos into crisp lossless PNG images privately on-device.",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.SwapHoriz,
            keywords = listOf("jpg", "jpeg", "png", "jpg to png", "convert", "converter", "lossless"),
        ),
        ToolMetadata(
            id = ToolId.PNG_TO_JPG,
            name = "PNG to JPG Converter",
            description = "Convert PNG images to compact JPG with customizable background matte and quality.",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.Transform,
            keywords = listOf("png", "jpg", "jpeg", "png to jpg", "convert", "converter", "transparent", "background"),
        ),
        ToolMetadata(
            id = ToolId.WEBP_CONVERTER,
            name = "Image to WebP Converter",
            description = "Convert JPG, PNG & images into modern lossy or lossless WebP for faster loading.",
            category = ToolCategory.IMAGE,
            icon = Icons.Rounded.Image,
            keywords = listOf("webp", "image to webp", "webp converter", "convert", "converter", "modern", "compress", "web"),
            isRecentlyAdded = true,
            badgeText = "New",
        ),

        // PDF (5)
        ToolMetadata(
            id = ToolId.MERGE_PDF,
            name = "Merge PDF",
            description = "Upload multiple PDFs, reorder them, and combine into a single downloadable PDF.",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.MergeType,
            keywords = listOf("merge", "combine", "join", "reorder", "pdf", "documents"),
            isPopular = true,
        ),
        ToolMetadata(
            id = ToolId.SPLIT_PDF,
            name = "Split PDF",
            description = "Split any PDF by custom page ranges or divide into two separate PDF parts.",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.ContentCut,
            keywords = listOf("split", "divide", "pages", "range", "separate", "pdf"),
        ),
        ToolMetadata(
            id = ToolId.JPG_TO_PDF,
            name = "JPG to PDF",
            description = "Convert one or more JPG/PNG images into a neatly formatted multi-page PDF.",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.DocumentScanner,
            keywords = listOf("jpg", "jpeg", "image", "photo", "pdf", "convert", "a4"),
            isPopular = true,
        ),
        ToolMetadata(
            id = ToolId.PDF_PAGE_EXTRACTOR,
            name = "PDF Page Extractor",
            description = "Preview PDF page thumbnails and extract only the exact pages you want.",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.FormatAlignLeft,
            keywords = listOf("extract", "extractor", "page", "pages", "select", "pdf", "pick"),
            isPopular = true,
            isRecentlyAdded = true,
            badgeText = "New",
        ),
        ToolMetadata(
            id = ToolId.PDF_COMPRESSOR,
            name = "PDF Compressor",
            description = "Reduce PDF file size using balanced, compact, or maximum compression presets.",
            category = ToolCategory.PDF,
            icon = Icons.Rounded.PictureAsPdf,
            keywords = listOf("compress", "compressor", "shrink", "pdf", "optimize", "size"),
            isRecentlyAdded = true,
        ),

        // TEXT (4)
        ToolMetadata(
            id = ToolId.WORD_COUNTER,
            name = "Word Counter",
            description = "Live count of words, sentences, paragraphs, reading time & top terms.",
            category = ToolCategory.TEXT,
            icon = Icons.Rounded.FormatAlignLeft,
            keywords = listOf("word", "count", "reading", "time", "sentences", "essay"),
            isPopular = true,
        ),
        ToolMetadata(
            id = ToolId.CHARACTER_COUNTER,
            name = "Character Counter",
            description = "Track characters with/without spaces, UTF-8 bytes & social limits.",
            category = ToolCategory.TEXT,
            icon = Icons.Rounded.TextFields,
            keywords = listOf("character", "length", "twitter", "sms", "meta", "bytes"),
        ),
        ToolMetadata(
            id = ToolId.CASE_CONVERTER,
            name = "Case Converter",
            description = "Transform text between UPPER, lower, Title, camelCase, snake_case & more.",
            category = ToolCategory.TEXT,
            icon = Icons.Rounded.TextFormat,
            keywords = listOf("case", "uppercase", "lowercase", "title", "camel", "snake"),
        ),
        ToolMetadata(
            id = ToolId.REMOVE_EXTRA_SPACES,
            name = "Remove Extra Spaces",
            description = "Clean messy whitespace, double spaces, tabs & blank lines in one tap.",
            category = ToolCategory.TEXT,
            icon = Icons.Rounded.SpaceBar,
            keywords = listOf("spaces", "whitespace", "trim", "clean", "lines", "tabs"),
        ),

        // CALCULATOR (4)
        ToolMetadata(
            id = ToolId.PERCENTAGE_CALCULATOR,
            name = "Percentage Calculator",
            description = "Calculate percentages, ratios, and percentage increases or decreases.",
            category = ToolCategory.CALCULATOR,
            icon = Icons.Rounded.Percent,
            keywords = listOf("percent", "percentage", "discount", "increase", "ratio"),
            isPopular = true,
        ),
        ToolMetadata(
            id = ToolId.AGE_CALCULATOR,
            name = "Age Calculator",
            description = "Find exact age in years, months, days, total weeks & next birthday.",
            category = ToolCategory.CALCULATOR,
            icon = Icons.Rounded.Cake,
            keywords = listOf("age", "birthday", "date", "years", "days"),
        ),
        ToolMetadata(
            id = ToolId.BMI_CALCULATOR,
            name = "BMI Calculator",
            description = "Check Body Mass Index in Metric or Imperial with visual health gauge.",
            category = ToolCategory.CALCULATOR,
            icon = Icons.Rounded.MonitorWeight,
            keywords = listOf("bmi", "weight", "height", "health", "fitness"),
        ),
        ToolMetadata(
            id = ToolId.GST_CALCULATOR,
            name = "GST Calculator",
            description = "Add or remove GST with automatic CGST/SGST split and quick tax slabs.",
            category = ToolCategory.CALCULATOR,
            icon = Icons.Rounded.ReceiptLong,
            keywords = listOf("gst", "tax", "vat", "cgst", "sgst", "invoice"),
            isRecentlyAdded = true,
        ),

        // QR CODE (5)
        ToolMetadata(
            id = ToolId.URL_QR_CODE,
            name = "URL QR Code Generator",
            description = "Create custom-colored high-res scannable QR codes for any website link or URL.",
            category = ToolCategory.QR_CODE,
            icon = Icons.Rounded.Link,
            keywords = listOf("qr", "qr code generator", "url qr code", "generator", "url", "link", "website", "barcode", "scan", "png"),
            isPopular = true,
        ),
        ToolMetadata(
            id = ToolId.WIFI_QR_CODE,
            name = "Wi-Fi QR Code Generator",
            description = "Share your Wi-Fi network name and password instantly with a scannable QR code.",
            category = ToolCategory.QR_CODE,
            icon = Icons.Rounded.Wifi,
            keywords = listOf("wifi", "wi-fi", "qr", "qr code generator", "network", "password", "wpa", "ssid"),
            isRecentlyAdded = true,
            badgeText = "New",
        ),
        ToolMetadata(
            id = ToolId.WHATSAPP_QR_CODE,
            name = "WhatsApp QR Code Generator",
            description = "Generate a click-to-chat WhatsApp QR code with phone number and pre-filled message.",
            category = ToolCategory.QR_CODE,
            icon = Icons.Rounded.Chat,
            keywords = listOf("whatsapp", "qr", "qr code generator", "chat", "phone", "message"),
        ),
        ToolMetadata(
            id = ToolId.TEXT_QR_CODE,
            name = "Text QR Code Generator",
            description = "Encode plain text, notes, coupons, or instructions into a custom PNG QR code.",
            category = ToolCategory.QR_CODE,
            icon = Icons.Rounded.Subject,
            keywords = listOf("text", "plain text", "note", "qr", "qr code generator", "message", "png"),
            isRecentlyAdded = true,
            badgeText = "New",
        ),
        ToolMetadata(
            id = ToolId.EMAIL_QR_CODE,
            name = "Email QR Code Generator",
            description = "Create a mailto QR code with recipient address, subject line, and message body.",
            category = ToolCategory.QR_CODE,
            icon = Icons.Rounded.Email,
            keywords = listOf("email", "mail", "mailto", "qr", "qr code generator", "contact", "subject"),
            isRecentlyAdded = true,
            badgeText = "New",
        ),

        // DEVELOPER (11)
        ToolMetadata(
            id = ToolId.JSON_FORMATTER,
            name = "JSON Formatter",
            description = "Beautify JSON instantly with 2-space or 4-space indentation and syntax error hints.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.DataObject,
            keywords = listOf("json", "format", "formatter", "pretty", "beautify", "api"),
            isPopular = true,
        ),
        ToolMetadata(
            id = ToolId.JSON_VALIDATOR,
            name = "JSON Validator",
            description = "Verify strict RFC-8259 JSON syntax with line/column errors, key counts & nesting depth.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Verified,
            keywords = listOf("json", "validate", "validator", "lint", "syntax", "check"),
        ),
        ToolMetadata(
            id = ToolId.JSON_MINIFIER,
            name = "JSON Minifier",
            description = "Compress JSON into compact single-line payloads and see exact bytes saved.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Compress,
            keywords = listOf("json", "minify", "minifier", "compact", "compress", "uglify"),
            isRecentlyAdded = true,
            badgeText = "New",
        ),
        ToolMetadata(
            id = ToolId.BASE64_TOOL,
            name = "Base64 Encoder",
            description = "Encode UTF-8 text instantly into Standard or URL-safe Base64 strings.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Code,
            keywords = listOf("base64", "encode", "encoder", "utf8", "url-safe", "convert"),
        ),
        ToolMetadata(
            id = ToolId.BASE64_DECODER,
            name = "Base64 Decoder",
            description = "Decode Standard or URL-safe Base64 strings back into readable UTF-8 text.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Transform,
            keywords = listOf("base64", "decode", "decoder", "utf8", "url-safe", "convert"),
            isRecentlyAdded = true,
            badgeText = "New",
        ),
        ToolMetadata(
            id = ToolId.UUID_GENERATOR,
            name = "UUID Generator",
            description = "Generate cryptographically random UUID v4 strings in bulk with copy & export.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Fingerprint,
            keywords = listOf("uuid", "guid", "v4", "random", "id", "generator"),
            isRecentlyAdded = true,
        ),
        ToolMetadata(
            id = ToolId.HTML_FORMATTER,
            name = "HTML Formatter",
            description = "Beautify messy HTML markup with clean indentation or minify for production.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Html,
            keywords = listOf("html", "format", "formatter", "beautify", "minify", "markup", "web"),
        ),
        ToolMetadata(
            id = ToolId.URL_ENCODER_DECODER,
            name = "URL Encoder and Decoder",
            description = "Percent-encode or decode URLs, query parameters, and form strings safely.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Link,
            keywords = listOf("url", "uri", "encode", "decode", "encoder", "decoder", "percent", "query"),
            isRecentlyAdded = true,
            badgeText = "New",
        ),
        ToolMetadata(
            id = ToolId.JS_FORMATTER,
            name = "JavaScript Formatter",
            description = "Beautify or minify JavaScript code with bracket validation and clean indentation.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Code,
            keywords = listOf("javascript", "js", "format", "formatter", "beautify", "minify", "code"),
            isPopular = true,
            isRecentlyAdded = true,
            badgeText = "New",
        ),
        ToolMetadata(
            id = ToolId.FREE_DOMAIN_FINDER,
            name = "Free Domain Finder",
            description = "Generate free subdomains (.pages.dev, .github.io, .is-a.dev) & run live DNS checks.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Public,
            keywords = listOf("domain", "free", "subdomain", "dns", "hosting", "cloudflare", "github", "url"),
            isPopular = true,
            isRecentlyAdded = true,
            badgeText = "New",
        ),
        ToolMetadata(
            id = ToolId.API_KEY_GENERATOR,
            name = "API Key Generator",
            description = "Generate cryptographically secure API keys and bearer tokens with custom prefixes.",
            category = ToolCategory.DEVELOPER,
            icon = Icons.Rounded.Key,
            keywords = listOf("api", "key", "token", "secret", "bearer", "auth", "random", "entropy"),
            isPopular = true,
            isRecentlyAdded = true,
            badgeText = "New",
        ),

        // AI (6)
        ToolMetadata(
            id = ToolId.AI_TEXT_REWRITER,
            name = "AI Text Rewriter",
            description = "Rewrite drafts in professional, concise, friendly, or academic tone across languages.",
            category = ToolCategory.AI,
            icon = Icons.Rounded.EditNote,
            keywords = listOf("ai", "rewrite", "rewriter", "paraphrase", "tone", "polish"),
            isRecentlyAdded = true,
            badgeText = "AI",
        ),
        ToolMetadata(
            id = ToolId.AI_EMAIL_WRITER,
            name = "AI Email Writer",
            description = "Draft structured outreach, follow-up, or business emails in your chosen language.",
            category = ToolCategory.AI,
            icon = Icons.Rounded.Email,
            keywords = listOf("ai", "email", "mail", "write", "writer", "compose"),
            badgeText = "AI",
        ),
        ToolMetadata(
            id = ToolId.AI_PARAGRAPH_GENERATOR,
            name = "AI Paragraph Generator",
            description = "Generate clear, topic-focused paragraphs tailored to your chosen style and length.",
            category = ToolCategory.AI,
            icon = Icons.Rounded.Subject,
            keywords = listOf("ai", "paragraph", "generate", "generator", "content", "writing"),
            badgeText = "AI",
        ),
        ToolMetadata(
            id = ToolId.AI_SUMMARIZER,
            name = "AI Text Summarizer",
            description = "Condense articles, essays, and notes into crisp bullets or executive summaries.",
            category = ToolCategory.AI,
            icon = Icons.Rounded.Summarize,
            keywords = listOf("ai", "summarize", "summarizer", "summary", "tldr", "bullets"),
            badgeText = "AI",
        ),
        ToolMetadata(
            id = ToolId.AI_GRAMMAR_CHECKER,
            name = "AI Grammar Checker",
            description = "Check spelling, punctuation, clarity, and grammar with optional correction explanations.",
            category = ToolCategory.AI,
            icon = Icons.Rounded.Verified,
            keywords = listOf("ai", "grammar", "spell", "spelling", "proofread", "checker", "correct"),
            isRecentlyAdded = true,
            badgeText = "AI",
        ),
        ToolMetadata(
            id = ToolId.AI_SOCIAL_CAPTION_GENERATOR,
            name = "AI Social Media Caption Generator",
            description = "Craft platform-tailored captions for Instagram, LinkedIn, X, TikTok & YouTube Shorts.",
            category = ToolCategory.AI,
            icon = Icons.Rounded.Chat,
            keywords = listOf("ai", "social", "media", "caption", "instagram", "linkedin", "tiktok", "hashtags"),
            isRecentlyAdded = true,
            badgeText = "AI",
        ),
    )

    val byId: Map<ToolId, ToolMetadata> = allTools.associateBy { it.id }
    val byRouteId: Map<String, ToolMetadata> = allTools.associateBy { it.id.routeId }
    val byCategory: Map<ToolCategory, List<ToolMetadata>> = allTools.groupBy { it.category }

    val popularTools: List<ToolMetadata> = allTools.filter { it.isPopular }
    val recentlyAddedTools: List<ToolMetadata> = allTools.filter { it.isRecentlyAdded }

    fun findById(id: ToolId): ToolMetadata = byId.getValue(id)

    fun findByRouteId(routeId: String): ToolMetadata? = byRouteId[routeId]

    fun toolsInCategory(category: ToolCategory): List<ToolMetadata> =
        byCategory[category].orEmpty()

    fun search(query: String): List<ToolMetadata> {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return allTools
        return allTools
            .mapNotNull { tool ->
                val score = tool.relevanceScore(normalized)
                if (score > 0) tool to score else null
            }
            .sortedByDescending { it.second }
            .map { it.first }
    }

    fun searchCategories(query: String): List<ToolCategory> {
        val normalized = query.trim().lowercase()
        if (normalized.isEmpty()) return ToolCategory.entries
        return ToolCategory.entries.filter { category ->
            category.title.lowercase().contains(normalized) ||
                category.shortTitle.lowercase().contains(normalized) ||
                category.subtitle.lowercase().contains(normalized) ||
                category.id.lowercase().contains(normalized) ||
                toolsInCategory(category).any { it.relevanceScore(normalized) > 0 }
        }
    }
}
