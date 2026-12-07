package com.example.ui.home

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import com.example.model.InfoPage
import com.example.model.ToolRegistry
import com.example.ui.components.ToolContentContainer
import com.example.ui.components.ToolScreenTopBar
import com.example.ui.components.ToolSectionCard

@Composable
fun InfoScreen(
    page: InfoPage,
    isDarkTheme: Boolean,
    onBack: () -> Unit,
    onToggleTheme: () -> Unit,
) {
    val totalTools = ToolRegistry.allTools.size
    val sections: List<Pair<String, String>> = remember(page, totalTools) {
        when (page) {
            InfoPage.ABOUT -> listOf(
                "Our Mission" to "ToolBoxHub brings $totalTools practical everyday tools together in one fast, clean, distraction-free workspace. Anyone worldwide can compress images, organize PDFs, create QR codes, analyze text, run financial and health calculations, and format developer code without creating an account.",
                "On-Device First" to "All Image, PDF, Text, Calculator, QR Code, and core Developer tools run directly on your device using native Android and open-source libraries. There are no artificial daily limits, paywalls, or forced server uploads.",
                "Transparent AI & Network Tools" to "AI writing tools require connecting your own optional secure HTTPS backend API connected to an AI model (provider API usage costs may apply, and API keys are never stored in this app). ToolBoxHub never pretends AI generation works without a live model.",
            )

            InfoPage.CONTACT -> listOf(
                "Support & Feedback" to "Have a suggestion for a new utility tool or found a formatting edge case? Reach out to the ToolBoxHub team at support@toolboxhub.example.",
                "Open-Source Spirit" to "ToolBoxHub is built around accessible, zero-barrier tooling. Feature requests that benefit everyday students, creators, and developers are prioritized.",
                "Response Window" to "General inquiries and bug reports are reviewed regularly. Please include your device model and which tool you were using when reporting an issue.",
            )

            InfoPage.PRIVACY -> listOf(
                "Zero Registration Required" to "ToolBoxHub does not require user accounts, sign-in, email addresses, or personal profiles for any local utility.",
                "Local File Processing" to "Photos, PDF documents, QR payloads, JSON/HTML/JS code, and text inputs stay strictly on your device. ToolBoxHub uses the Android Photo Picker and System Document Picker so it only accesses the exact files you select.",
                "Optional Network Features" to "Two features intentionally use the internet when triggered by you: (1) Free Domain Finder queries public DNS-over-HTTPS records (dns.google) to check domain availability, and (2) AI Tools send prompts only to an optional HTTPS backend endpoint you explicitly configure. No AI API keys are ever stored in this app.",
                "Local Preferences Only" to "Only your Light/Dark theme preference, recently opened tool shortcuts, and optional HTTPS AI backend URL are stored locally via Android DataStore on your device.",
            )

            InfoPage.TERMS -> listOf(
                "Free Personal & Commercial Use" to "All local utilities in ToolBoxHub are provided free of charge for both personal and professional workflows with no artificial daily limits.",
                "User Responsibility" to "Always review converted PDFs, formatted code, QR codes, and tax/health calculations before using them in critical production, legal, medical, or financial contexts.",
                "No Warranty" to "ToolBoxHub is provided on an \"as is\" basis without warranties of any kind. We continuously strive for accuracy and reliability across all $totalTools utilities.",
            )

            InfoPage.DISCLAIMER -> listOf(
                "Calculator Accuracy" to "BMI, Age, Percentage, and GST calculators are designed for informational and planning purposes. BMI does not constitute medical advice, and GST breakdowns should be verified against local tax regulations.",
                "External AI API & Usage Costs" to "AI Tools (Text Rewriter, Email Writer, Paragraph Generator, Text Summarizer, Grammar Checker, and Social Media Caption Generator) require an optional secure HTTPS backend connected to an AI model and may incur third-party AI API usage costs.",
                "Third-Party Standards" to "QR codes conform to standard ISO/IEC 18004 specifications and standard Wi-Fi, WhatsApp, and mailto URI schemas, though scanner behavior may vary across older camera apps.",
            )
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom),
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            ToolScreenTopBar(
                title = page.title,
                subtitle = "ToolBoxHub Information",
                isDarkTheme = isDarkTheme,
                onBack = onBack,
                onToggleTheme = onToggleTheme,
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState()),
        ) {
            ToolContentContainer {
                sections.forEach { (heading, body) ->
                    ToolSectionCard(title = heading) {
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
