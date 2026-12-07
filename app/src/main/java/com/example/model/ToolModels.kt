package com.example.model

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Calculate
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.ui.theme.CategoryAiAccent
import com.example.ui.theme.CategoryCalcAccent
import com.example.ui.theme.CategoryDevAccent
import com.example.ui.theme.CategoryImageAccent
import com.example.ui.theme.CategoryPdfAccent
import com.example.ui.theme.CategoryQrAccent
import com.example.ui.theme.CategoryTextAccent

enum class ToolCategory(
    val id: String,
    val title: String,
    val shortTitle: String,
    val subtitle: String,
    val icon: ImageVector,
    val accentColor: Color,
) {
    IMAGE(
        id = "image",
        title = "Image Tools",
        shortTitle = "Image",
        subtitle = "Compress, resize & convert JPG, PNG, WebP locally",
        icon = Icons.Rounded.Image,
        accentColor = CategoryImageAccent,
    ),
    PDF(
        id = "pdf",
        title = "PDF Tools",
        shortTitle = "PDF",
        subtitle = "Merge, split, convert & compress PDF files on-device",
        icon = Icons.Rounded.PictureAsPdf,
        accentColor = CategoryPdfAccent,
    ),
    TEXT(
        id = "text",
        title = "Text Tools",
        shortTitle = "Text",
        subtitle = "Count words, characters, convert case & clean spacing",
        icon = Icons.Rounded.TextFields,
        accentColor = CategoryTextAccent,
    ),
    CALCULATOR(
        id = "calculator",
        title = "Calculators",
        shortTitle = "Calculators",
        subtitle = "Percentage, age, BMI & GST instant calculators",
        icon = Icons.Rounded.Calculate,
        accentColor = CategoryCalcAccent,
    ),
    QR_CODE(
        id = "qr",
        title = "QR Code Tools",
        shortTitle = "QR Code",
        subtitle = "Generate custom URL, Wi-Fi, WhatsApp, Text & Email QR codes",
        icon = Icons.Rounded.QrCode2,
        accentColor = CategoryQrAccent,
    ),
    DEVELOPER(
        id = "developer",
        title = "Developer Tools",
        shortTitle = "Developer",
        subtitle = "JSON, Base64, UUID, HTML, URL & JavaScript developer utilities",
        icon = Icons.Rounded.Code,
        accentColor = CategoryDevAccent,
    ),
    AI(
        id = "ai",
        title = "AI Tools",
        shortTitle = "AI Tools",
        subtitle = "Rewrite, emails, paragraphs, summaries, grammar & social captions",
        icon = Icons.Rounded.AutoAwesome,
        accentColor = CategoryAiAccent,
    );

    companion object {
        fun fromId(id: String): ToolCategory? = entries.find { it.id == id }
    }
}

enum class ToolId(val routeId: String) {
    // Image (5)
    IMAGE_COMPRESSOR("image-compressor"),
    IMAGE_RESIZER("image-resizer"),
    JPG_TO_PNG("jpg-to-png"),
    PNG_TO_JPG("png-to-jpg"),
    WEBP_CONVERTER("webp-converter"),

    // PDF (5)
    MERGE_PDF("merge-pdf"),
    SPLIT_PDF("split-pdf"),
    JPG_TO_PDF("jpg-to-pdf"),
    PDF_PAGE_EXTRACTOR("pdf-page-extractor"),
    PDF_COMPRESSOR("pdf-compressor"),

    // Text (4)
    WORD_COUNTER("word-counter"),
    CHARACTER_COUNTER("character-counter"),
    CASE_CONVERTER("case-converter"),
    REMOVE_EXTRA_SPACES("remove-extra-spaces"),

    // Calculator (4)
    PERCENTAGE_CALCULATOR("percentage-calculator"),
    AGE_CALCULATOR("age-calculator"),
    BMI_CALCULATOR("bmi-calculator"),
    GST_CALCULATOR("gst-calculator"),

    // QR Code (5)
    URL_QR_CODE("url-qr-code"),
    WIFI_QR_CODE("wifi-qr-code"),
    WHATSAPP_QR_CODE("whatsapp-qr-code"),
    TEXT_QR_CODE("text-qr-code"),
    EMAIL_QR_CODE("email-qr-code"),

    // Developer (11)
    JSON_FORMATTER("json-formatter"),
    JSON_VALIDATOR("json-validator"),
    JSON_MINIFIER("json-minifier"),
    BASE64_TOOL("base64-encoder"),
    BASE64_DECODER("base64-decoder"),
    UUID_GENERATOR("uuid-generator"),
    HTML_FORMATTER("html-formatter"),
    URL_ENCODER_DECODER("url-encoder-decoder"),
    JS_FORMATTER("javascript-formatter"),
    FREE_DOMAIN_FINDER("free-domain-finder"),
    API_KEY_GENERATOR("api-key-generator"),

    // AI (6)
    AI_TEXT_REWRITER("ai-text-rewriter"),
    AI_EMAIL_WRITER("ai-email-writer"),
    AI_PARAGRAPH_GENERATOR("ai-paragraph-generator"),
    AI_SUMMARIZER("ai-summarizer"),
    AI_GRAMMAR_CHECKER("ai-grammar-checker"),
    AI_SOCIAL_CAPTION_GENERATOR("ai-social-caption-generator");

    companion object {
        fun fromRouteId(routeId: String): ToolId? = entries.find { it.routeId == routeId }
    }
}

data class FaqItem(
    val question: String,
    val answer: String,
)

enum class InfoPage(val routeId: String, val title: String) {
    ABOUT("about", "About ToolBoxHub"),
    CONTACT("contact", "Contact Us"),
    PRIVACY("privacy", "Privacy Policy"),
    TERMS("terms", "Terms of Service"),
    DISCLAIMER("disclaimer", "Disclaimer");

    companion object {
        fun fromRouteId(id: String): InfoPage = entries.find { it.routeId == id } ?: ABOUT
    }
}

object ToolCatalog {
    val allTools: List<ToolMetadata> get() = ToolRegistry.allTools
    val popularTools: List<ToolMetadata> get() = ToolRegistry.popularTools
    val recentlyAddedTools: List<ToolMetadata> get() = ToolRegistry.recentlyAddedTools

    fun toolsInCategory(category: ToolCategory): List<ToolMetadata> =
        ToolRegistry.toolsInCategory(category)

    fun findById(id: ToolId): ToolMetadata = ToolRegistry.findById(id)

    fun search(query: String): List<ToolMetadata> = ToolRegistry.search(query)

    fun searchCategories(query: String): List<ToolCategory> = ToolRegistry.searchCategories(query)

    val faqs: List<FaqItem> = listOf(
        FaqItem(
            question = "Is ToolBoxHub really free with no registration?",
            answer = "Yes. Every core tool across Image, PDF, Text, Calculators, QR Codes, and Developer utilities runs immediately without sign-up, accounts, subscriptions, or daily usage limits.",
        ),
        FaqItem(
            question = "Are my images, PDFs, and text files uploaded to a server?",
            answer = "No. All image conversions, PDF merges/splits, QR codes, calculations, and developer formatters execute 100% locally on your device. Your files never leave your phone or tablet.",
        ),
        FaqItem(
            question = "How do the AI writing tools work?",
            answer = "AI tools (Text Rewriter, Email Writer, Paragraph Generator, Text Summarizer, Grammar Checker, and Social Media Caption Generator) connect to an optional secure HTTPS backend API you control, where your server securely holds any AI provider API keys. AI model usage may incur provider API costs. Without a connected backend, ToolBoxHub honestly informs you instead of pretending to generate AI output, while all local tools remain free and unlimited.",
        ),
        FaqItem(
            question = "Why doesn't ToolBoxHub request broad storage permissions?",
            answer = "ToolBoxHub uses the privacy-preserving Android Photo Picker and System Document Picker, so it only accesses the exact files you explicitly choose to edit or export.",
        ),
        FaqItem(
            question = "Can I save and share generated results?",
            answer = "Yes. Every tool provides direct Save/Download to your chosen folder as well as one-tap Share or Copy actions.",
        ),
    )
}
