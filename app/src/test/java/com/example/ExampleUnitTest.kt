package com.example

import com.example.data.AiBackendContract
import com.example.data.AiBackendNotConfiguredException
import com.example.data.AiRequest
import com.example.data.AiToolType
import com.example.data.SecureBackendAiRepository
import com.example.engine.ApiKeyFormat
import com.example.engine.CalculatorEngine
import com.example.engine.CodeFormattersEngine
import com.example.engine.DeveloperToolsEngine
import com.example.engine.DomainCheckerEngine
import kotlinx.coroutines.runBlocking
import com.example.engine.ImageOutputFormat
import com.example.engine.ImageStatsMath
import com.example.engine.PdfProcessor
import com.example.engine.PdfUtils
import com.example.engine.PercentageMode
import com.example.engine.QrCodeGenerator
import com.example.engine.TextCaseOption
import com.example.engine.TextToolsEngine
import com.example.engine.UrlEncodingMode
import com.example.engine.WifiEncryption
import com.example.model.ToolCatalog
import com.example.model.ToolCategory
import com.example.model.ToolId
import com.example.model.ToolRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun pdfToolsMetadataValidationSplitAndReorderWork() {
        val pdfTools = ToolRegistry.toolsInCategory(ToolCategory.PDF)
        assertEquals(5, pdfTools.size)
        assertEquals(
            listOf(
                ToolId.MERGE_PDF,
                ToolId.SPLIT_PDF,
                ToolId.JPG_TO_PDF,
                ToolId.PDF_PAGE_EXTRACTOR,
                ToolId.PDF_COMPRESSOR,
            ),
            pdfTools.map { it.id },
        )
        assertEquals(5, pdfTools.map { it.route }.toSet().size)
        assertEquals(ToolId.MERGE_PDF, ToolRegistry.search("Merge PDF").first().id)
        assertEquals(ToolId.SPLIT_PDF, ToolRegistry.search("Split PDF").first().id)
        assertEquals(ToolId.JPG_TO_PDF, ToolRegistry.search("JPG to PDF").first().id)
        assertEquals(ToolId.PDF_PAGE_EXTRACTOR, ToolRegistry.search("PDF Page Extractor").first().id)
        assertEquals(ToolId.PDF_COMPRESSOR, ToolRegistry.search("PDF Compressor").first().id)

        // PDF header validation detects valid vs invalid files
        assertTrue(PdfUtils.hasPdfMagicHeader("%PDF-1.7\n...".toByteArray()))
        assertFalse(PdfUtils.hasPdfMagicHeader("<html>not a pdf</html>".toByteArray()))
        assertFalse(PdfUtils.hasPdfMagicHeader(ByteArray(0)))

        // Page range parsing & clear invalid-input errors
        assertEquals(listOf(0, 1, 2, 4), PdfUtils.parsePageRange("1-3, 5", totalPages = 6).getOrThrow())
        assertTrue(PdfUtils.parsePageRange("4-2", totalPages = 6).isFailure)
        assertTrue(PdfUtils.parsePageRange("1-9", totalPages = 6).isFailure)
        assertTrue(PdfUtils.parsePageRange("abc", totalPages = 6).isFailure)
        assertTrue(PdfUtils.parsePageRange("   ", totalPages = 6).isFailure)

        // Split into two parts
        val (part1, part2) = PdfUtils.splitAtPage(splitAfterOneBased = 2, totalPages = 5).getOrThrow()
        assertEquals(listOf(0, 1), part1)
        assertEquals(listOf(2, 3, 4), part2)
        assertTrue(PdfUtils.splitAtPage(splitAfterOneBased = 5, totalPages = 5).isFailure)
        assertTrue(PdfUtils.splitAtPage(splitAfterOneBased = 1, totalPages = 1).isFailure)

        // Page selection formatting & reordering
        assertEquals("1-3, 5", PdfUtils.formatSelectedPagesLabel(setOf(4, 0, 2, 1)))
        assertEquals(listOf("B", "A", "C"), PdfUtils.moveItem(listOf("A", "B", "C"), 1, 0))
        assertEquals(listOf("A", "C", "B"), PdfUtils.moveItem(listOf("A", "B", "C"), 1, 2))
    }

    @Test
    fun imageToolsSectionMetadataAndStatsMathWork() {
        val imageTools = ToolRegistry.toolsInCategory(ToolCategory.IMAGE)
        assertEquals(5, imageTools.size)
        assertEquals(
            listOf(
                ToolId.IMAGE_COMPRESSOR,
                ToolId.IMAGE_RESIZER,
                ToolId.JPG_TO_PNG,
                ToolId.PNG_TO_JPG,
                ToolId.WEBP_CONVERTER,
            ),
            imageTools.map { it.id },
        )

        // Verify distinct routes and exact search hits for all 5 image tools
        assertEquals(5, imageTools.map { it.route }.toSet().size)
        assertEquals(ToolId.IMAGE_COMPRESSOR, ToolRegistry.search("Image Compressor").first().id)
        assertEquals(ToolId.IMAGE_RESIZER, ToolRegistry.search("Image Resizer").first().id)
        assertEquals(ToolId.JPG_TO_PNG, ToolRegistry.search("JPG to PNG Converter").first().id)
        assertEquals(ToolId.PNG_TO_JPG, ToolRegistry.search("PNG to JPG Converter").first().id)
        assertEquals(ToolId.WEBP_CONVERTER, ToolRegistry.search("Image to WebP Converter").first().id)

        // Verify compression percentage calculation
        val smaller = ImageStatsMath.computeCompressionMetrics(originalBytes = 1_000_000L, finalBytes = 350_000L)
        assertTrue(smaller.isSmaller)
        assertEquals(650_000L, smaller.savedBytes)
        assertEquals(65.0, smaller.reductionPercent, 0.01)
        assertEquals("-65%", smaller.formattedSummary)

        val larger = ImageStatsMath.computeCompressionMetrics(originalBytes = 200_000L, finalBytes = 250_000L)
        assertFalse(larger.isSmaller)
        assertEquals(-50_000L, larger.savedBytes)
        assertEquals("+25%", larger.formattedSummary)

        // Verify aspect-locked & freeform custom dimension scaling
        assertEquals(800 to 600, ImageStatsMath.calculateScaledDimensions(1600, 1200, 800, null, lockAspect = true))
        assertEquals(1024 to 512, ImageStatsMath.calculateScaledDimensions(1600, 1200, 1024, 512, lockAspect = false))
        assertEquals(16 to 16, ImageStatsMath.calculateScaledDimensions(100, 100, 4, 4, lockAspect = false))

        // Verify JPG, JPEG, PNG, WebP format detection & output filenames
        assertEquals("JPG", ImageStatsMath.detectSourceFormatLabel("image/jpeg", "photo.jpeg"))
        assertEquals("PNG", ImageStatsMath.detectSourceFormatLabel("image/png", "logo.png"))
        assertEquals("WebP", ImageStatsMath.detectSourceFormatLabel("image/webp", "banner.webp"))
        assertEquals(
            "vacation_photo_compressed.webp",
            ImageStatsMath.suggestOutputFileName("vacation photo.JPG", ImageOutputFormat.WEBP, "compressed"),
        )
    }

    @Test
    fun catalogHasAll7CategoriesSearchByNameAnd40Tools() {
        assertEquals(7, ToolCategory.entries.size)
        assertEquals(40, ToolRegistry.allTools.size)
        assertEquals(40, ToolRegistry.byId.size)
        assertEquals(40, ToolRegistry.byRouteId.size)

        // Verify all 7 category pages have tools
        ToolCategory.entries.forEach { category ->
            val toolsInCategory = ToolRegistry.byCategory[category].orEmpty()
            assertTrue("Category ${category.title} should have tools", toolsInCategory.isNotEmpty())
        }

        // Verify searching the 5 priority tools by name returns exact top match
        assertEquals(ToolId.WORD_COUNTER, ToolRegistry.search("Word Counter").first().id)
        assertEquals(ToolId.PERCENTAGE_CALCULATOR, ToolRegistry.search("Percentage Calculator").first().id)
        assertEquals(ToolId.AGE_CALCULATOR, ToolRegistry.search("Age Calculator").first().id)
        assertEquals(ToolId.URL_QR_CODE, ToolRegistry.search("URL QR Code Generator").first().id)
        assertEquals(ToolId.JSON_FORMATTER, ToolRegistry.search("JSON Formatter").first().id)

        val jsonTool = ToolRegistry.findById(ToolId.JSON_FORMATTER)
        assertEquals("JSON Formatter", jsonTool.name)
        assertEquals(ToolCategory.DEVELOPER, jsonTool.category)
        assertEquals("tool/json-formatter", jsonTool.route)
        assertNotNull(ToolRegistry.findByRouteId("json-formatter"))

        assertTrue(ToolCatalog.search("pdf").size >= 4)
        assertTrue(ToolCatalog.search("qr").size >= 3)
        assertEquals(7, ToolRegistry.searchCategories("").size)
        assertEquals(listOf(ToolCategory.QR_CODE), ToolRegistry.searchCategories("wifi"))
        assertEquals(listOf(ToolCategory.DEVELOPER), ToolRegistry.searchCategories("json"))
    }

    @Test
    fun wordCounterAndTextToolsWorkAccurately() {
        val empty = TextToolsEngine.analyzeWords("")
        assertEquals(0, empty.words)
        assertEquals(0, empty.characters)
        assertEquals(0, empty.sentences)
        assertEquals(0, empty.paragraphs)

        val sample = "ToolBoxHub builds fast tools. Tools work locally!\n\nSecond paragraph here."
        val stats = TextToolsEngine.analyzeWords(sample)
        assertEquals(10, stats.words)
        assertEquals(sample.length, stats.characters)
        assertEquals(sample.count { !it.isWhitespace() }, stats.charactersNoSpaces)
        assertEquals(3, stats.sentences)
        assertEquals(2, stats.paragraphs)
        assertTrue(stats.topWords.any { it.first == "tools" && it.second == 2 })

        assertEquals("hello_world_tool", TextToolsEngine.convertCase("Hello World Tool", TextCaseOption.SNAKE))
        assertEquals("helloWorldTool", TextToolsEngine.convertCase("hello_world_tool", TextCaseOption.CAMEL))

        val cleaned = TextToolsEngine.cleanWhitespace(
            text = "  Hello    world \n\n  again  ",
            collapseMultipleSpaces = true,
            trimEachLine = true,
            removeBlankLines = true,
            removeAllLineBreaks = false,
            replaceTabsWithSpaces = true,
        )
        assertEquals("Hello world\nagain", cleaned)
    }

    @Test
    fun percentageAndAgeCalculatorsWorkAccurately() {
        // Percentage Calculator: all 3 modes + zero-division guards
        val percentOf = CalculatorEngine.calculatePercentage(PercentageMode.PERCENT_OF, 20.0, 250.0)!!
        assertEquals(50.0, percentOf.first, 0.001)

        val isWhatPercent = CalculatorEngine.calculatePercentage(PercentageMode.IS_WHAT_PERCENT, 45.0, 180.0)!!
        assertEquals(25.0, isWhatPercent.first, 0.001)
        assertNull(CalculatorEngine.calculatePercentage(PercentageMode.IS_WHAT_PERCENT, 45.0, 0.0))

        val percentIncrease = CalculatorEngine.calculatePercentage(PercentageMode.PERCENT_CHANGE, 80.0, 100.0)!!
        assertEquals(25.0, percentIncrease.first, 0.001)
        assertTrue(percentIncrease.second.contains("increase"))

        val percentDecrease = CalculatorEngine.calculatePercentage(PercentageMode.PERCENT_CHANGE, 100.0, 75.0)!!
        assertEquals(-25.0, percentDecrease.first, 0.001)
        assertTrue(percentDecrease.second.contains("decrease"))
        assertNull(CalculatorEngine.calculatePercentage(PercentageMode.PERCENT_CHANGE, 0.0, 50.0))

        // Age Calculator: exact anniversary, leap day, and invalid date rejection
        val exactAnniversary = CalculatorEngine.calculateAge(2000, 1, 1, 2026, 1, 1).getOrThrow()
        assertEquals(26, exactAnniversary.years)
        assertEquals(0, exactAnniversary.months)
        assertEquals(0, exactAnniversary.days)
        assertEquals(365L, exactAnniversary.daysUntilNextBirthday)
        assertEquals("Saturday", exactAnniversary.birthDayOfWeek)

        val midYear = CalculatorEngine.calculateAge(1995, 5, 15, 2026, 3, 10).getOrThrow()
        assertEquals(30, midYear.years)
        assertEquals(9, midYear.months)
        assertEquals(23, midYear.days)
        assertTrue(midYear.totalDays > 11_000L)
        assertEquals(midYear.totalDays * 24L, midYear.totalHours)
        assertEquals(66L, midYear.daysUntilNextBirthday)

        val leapBirth = CalculatorEngine.calculateAge(2000, 2, 29, 2025, 3, 1).getOrThrow()
        assertEquals(25, leapBirth.years)
        assertTrue(leapBirth.daysUntilNextBirthday in 364L..366L)

        // Future birth date or invalid calendar day must fail cleanly
        assertTrue(CalculatorEngine.calculateAge(2030, 1, 1, 2026, 1, 1).isFailure)
        assertTrue(CalculatorEngine.calculateAge(2025, 2, 30, 2026, 1, 1).isFailure)

        // BMI & GST sanity checks
        val bmi = CalculatorEngine.calculateBmi(70.0, 175.0)!!
        assertEquals(22.86, bmi.bmi, 0.05)

        val gstExcl = CalculatorEngine.calculateGst(1000.0, 18.0, isInclusive = false)!!
        assertEquals(180.0, gstExcl.gstAmount, 0.01)
        assertEquals(1180.0, gstExcl.totalAmount, 0.01)

        val gstIncl = CalculatorEngine.calculateGst(1180.0, 18.0, isInclusive = true)!!
        assertEquals(1000.0, gstIncl.baseAmount, 0.01)
        assertEquals(180.0, gstIncl.gstAmount, 0.01)
    }

    @Test
    fun qrCodeToolsMetadataPayloadsColorsAndHighResWork() {
        val qrTools = ToolRegistry.toolsInCategory(ToolCategory.QR_CODE)
        assertEquals(5, qrTools.size)
        assertEquals(
            listOf(
                ToolId.URL_QR_CODE,
                ToolId.WIFI_QR_CODE,
                ToolId.WHATSAPP_QR_CODE,
                ToolId.TEXT_QR_CODE,
                ToolId.EMAIL_QR_CODE,
            ),
            qrTools.map { it.id },
        )
        assertEquals(5, qrTools.map { it.route }.toSet().size)
        assertEquals(ToolId.URL_QR_CODE, ToolRegistry.search("URL QR Code Generator").first().id)
        assertEquals(ToolId.WIFI_QR_CODE, ToolRegistry.search("Wi-Fi QR Code Generator").first().id)
        assertEquals(ToolId.WHATSAPP_QR_CODE, ToolRegistry.search("WhatsApp QR Code Generator").first().id)
        assertEquals(ToolId.TEXT_QR_CODE, ToolRegistry.search("Text QR Code Generator").first().id)
        assertEquals(ToolId.EMAIL_QR_CODE, ToolRegistry.search("Email QR Code Generator").first().id)

        // Standard & High-Resolution (2048px) matrix encoding
        val urlMatrix = QrCodeGenerator.encodeMatrix("https://toolboxhub.app", sizePx = 384)
        assertEquals(384, urlMatrix.width)
        assertEquals(384, urlMatrix.height)

        val hiResMatrix = QrCodeGenerator.encodeMatrix("https://toolboxhub.app", sizePx = 2048)
        assertEquals(2048, hiResMatrix.width)
        assertEquals(2048, hiResMatrix.height)

        var darkCount = 0
        var lightCount = 0
        for (y in 0 until urlMatrix.height step 4) {
            for (x in 0 until urlMatrix.width step 4) {
                if (urlMatrix.get(x, y)) darkCount++ else lightCount++
            }
        }
        assertTrue("QR matrix should contain dark modules", darkCount > 100)
        assertTrue("QR matrix should contain light modules", lightCount > 100)

        // Wi-Fi, WhatsApp, Text, and Email payloads
        val wifiPayload = QrCodeGenerator.buildWifiPayload("HomeNet", "secret123", WifiEncryption.WPA, false)
        assertEquals("WIFI:T:WPA;S:HomeNet;P:secret123;H:false;;", wifiPayload)
        assertEquals(256, QrCodeGenerator.encodeMatrix(wifiPayload, sizePx = 256).width)

        val waPayload = QrCodeGenerator.buildWhatsAppPayload("+1", "555-1234", "Hi there")
        assertEquals("https://wa.me/15551234?text=Hi%20there", waPayload)
        assertEquals(256, QrCodeGenerator.encodeMatrix(waPayload, sizePx = 256).width)

        val textPayload = QrCodeGenerator.buildTextPayload("  Hello QR World!  ")
        assertEquals("Hello QR World!", textPayload)
        assertEquals(256, QrCodeGenerator.encodeMatrix(textPayload, sizePx = 256).width)

        val emailPayload = QrCodeGenerator.buildEmailPayload("team@example.com", "Hello", "Let's chat")
        assertEquals("mailto:team@example.com?subject=Hello&body=Let%27s%20chat", emailPayload)
        assertEquals("mailto:team@example.com", QrCodeGenerator.buildEmailPayload("team@example.com", "", ""))
        assertEquals("", QrCodeGenerator.buildEmailPayload("   ", "Hi", "Body"))
        assertEquals(256, QrCodeGenerator.encodeMatrix(emailPayload, sizePx = 256).width)

        // Custom Hex color parsing & WCAG contrast check
        assertEquals(0xFF1D4ED8.toInt(), QrCodeGenerator.parseHexColorOrNull("#1D4ED8"))
        assertEquals(0xFFFFFFFF.toInt(), QrCodeGenerator.parseHexColorOrNull("ffffff"))
        assertNull(QrCodeGenerator.parseHexColorOrNull("#12345"))
        assertEquals("#1D4ED8", QrCodeGenerator.formatHexColor(0xFF1D4ED8.toInt()))
        assertTrue(QrCodeGenerator.contrastRatio(0xFF000000.toInt(), 0xFFFFFFFF.toInt()) > 20.0)
        assertTrue(QrCodeGenerator.contrastRatio(0xFFEEEEEE.toInt(), 0xFFFFFFFF.toInt()) < 2.0)
    }

    @Test
    fun jsonFormatterMinifierAndValidatorWorkStrictly() {
        val raw = """{"app":"ToolBoxHub","free":true,"count":31,"tags":["qr","json"],"meta":{"version":2.5,"beta":null}}"""

        val formatted2 = DeveloperToolsEngine.formatJson(raw, indentSpaces = 2).getOrThrow()
        assertTrue(formatted2.contains("\n  \"app\": \"ToolBoxHub\","))
        assertTrue(formatted2.contains("\n  \"meta\": {\n    \"version\": 2.5,"))

        val formatted4 = DeveloperToolsEngine.formatJson(raw, indentSpaces = 4).getOrThrow()
        assertTrue(formatted4.contains("\n    \"app\": \"ToolBoxHub\","))

        val minified = DeveloperToolsEngine.minifyJson(formatted2).getOrThrow()
        assertEquals(raw, minified)

        val valid = DeveloperToolsEngine.validateJson(formatted2)
        assertTrue(valid.isValid)
        assertEquals("Object { }", valid.rootType)
        assertEquals(5, valid.topLevelCount)
        assertEquals(2, valid.maxDepth)
        assertEquals(7, valid.totalKeys)

        val arrayValid = DeveloperToolsEngine.validateJson("""[1, {"ok": true}, "hi"]""")
        assertTrue(arrayValid.isValid)
        assertEquals("Array [ ]", arrayValid.rootType)
        assertEquals(3, arrayValid.topLevelCount)
        assertEquals(2, arrayValid.maxDepth)
        assertEquals(1, arrayValid.totalKeys)

        // Trailing comma & broken syntax must be rejected with clear error messages
        val trailingComma = DeveloperToolsEngine.validateJson("""{"a": 1,}""")
        assertFalse(trailingComma.isValid)
        assertTrue(trailingComma.errorMessage.orEmpty().contains("Trailing comma"))

        val broken = DeveloperToolsEngine.formatJson("""{"a": [1, 2}""")
        assertTrue(broken.isFailure)
    }

    @Test
    fun developerDomainApiKeyAndPdfEnginesWork() {
        val uuids = DeveloperToolsEngine.generateUuids(3, uppercase = true, removeHyphens = true)
        assertEquals(3, uuids.size)
        assertTrue(uuids.all { it.length == 32 && !it.contains("-") })

        val htmlFormatted = DeveloperToolsEngine.formatHtml("<div><p>Hi</p></div>", 2)
        assertTrue(htmlFormatted.contains("  <p>"))

        val pages = PdfProcessor.parsePageRange("1-3, 5", totalPages = 6).getOrThrow()
        assertEquals(listOf(0, 1, 2, 4), pages)

        assertEquals("toolbox-hub", DomainCheckerEngine.sanitizeSlug("  ToolBox Hub!! "))
        val freeDomains = DomainCheckerEngine.buildFreeSubdomainCandidates("ToolBoxHub")
        assertTrue(freeDomains.any { it.fullDomain == "toolboxhub.pages.dev" && it.isFreeSubdomain })
        assertTrue(freeDomains.any { it.fullDomain == "toolboxhub.github.io" && it.isFreeSubdomain })

        val apiKeys = DeveloperToolsEngine.generateApiKeys(
            count = 5,
            length = 32,
            format = ApiKeyFormat.BASE64_URL,
            prefix = "sk_live_",
        )
        assertEquals(5, apiKeys.size)
        assertEquals(5, apiKeys.toSet().size)
        assertTrue(apiKeys.all { it.startsWith("sk_live_") && it.length == 40 })
        assertEquals(192, DeveloperToolsEngine.estimateEntropyBits(32, ApiKeyFormat.BASE64_URL))
    }

    @Test
    fun allNineDeveloperToolsCodecsAndJsFormatterWork() {
        val devTools = ToolRegistry.toolsInCategory(ToolCategory.DEVELOPER)
        assertEquals(11, devTools.size)
        assertEquals(11, devTools.map { it.route }.toSet().size)

        // Exact search hits for all 9 requested Developer tools
        assertEquals(ToolId.JSON_FORMATTER, ToolRegistry.search("JSON Formatter").first().id)
        assertEquals(ToolId.JSON_VALIDATOR, ToolRegistry.search("JSON Validator").first().id)
        assertEquals(ToolId.JSON_MINIFIER, ToolRegistry.search("JSON Minifier").first().id)
        assertEquals(ToolId.BASE64_TOOL, ToolRegistry.search("Base64 Encoder").first().id)
        assertEquals(ToolId.BASE64_DECODER, ToolRegistry.search("Base64 Decoder").first().id)
        assertEquals(ToolId.UUID_GENERATOR, ToolRegistry.search("UUID Generator").first().id)
        assertEquals(ToolId.HTML_FORMATTER, ToolRegistry.search("HTML Formatter").first().id)
        assertEquals(ToolId.URL_ENCODER_DECODER, ToolRegistry.search("URL Encoder and Decoder").first().id)
        assertEquals(ToolId.JS_FORMATTER, ToolRegistry.search("JavaScript Formatter").first().id)

        // Base64 Encoder & Decoder (standard, URL-safe, UTF-8, and invalid input error)
        val b64 = CodeFormattersEngine.encodeBase64("Hello ToolBoxHub!", urlSafe = false)
        assertEquals("SGVsbG8gVG9vbEJveEh1YiE=", b64)
        assertEquals("Hello ToolBoxHub!", CodeFormattersEngine.decodeBase64(b64, urlSafe = false).getOrThrow())

        val b64Url = CodeFormattersEngine.encodeBase64("a?b/c+d>e", urlSafe = true, omitPadding = true)
        assertFalse(b64Url.contains("+") || b64Url.contains("/") || b64Url.contains("="))
        assertEquals("a?b/c+d>e", CodeFormattersEngine.decodeBase64(b64Url, urlSafe = true).getOrThrow())
        assertTrue(CodeFormattersEngine.decodeBase64("!!!not-valid-base64!!!", urlSafe = false).isFailure)

        // URL Encoder & Decoder (RFC 3986 component & form modes + malformed %XX rejection)
        val encodedComp = CodeFormattersEngine.encodeUrl("hello world & dev=100%", UrlEncodingMode.COMPONENT)
        assertEquals("hello%20world%20%26%20dev%3D100%25", encodedComp)
        assertEquals("hello world & dev=100%", CodeFormattersEngine.decodeUrl(encodedComp, UrlEncodingMode.COMPONENT).getOrThrow())

        val encodedForm = CodeFormattersEngine.encodeUrl("hello world", UrlEncodingMode.FORM)
        assertEquals("hello+world", encodedForm)
        assertEquals("hello world", CodeFormattersEngine.decodeUrl(encodedForm, UrlEncodingMode.FORM).getOrThrow())
        assertTrue(CodeFormattersEngine.decodeUrl("bad%ZZvalue", UrlEncodingMode.COMPONENT).isFailure)

        // JavaScript Formatter & Minifier + bracket/string validation
        val rawJs = """function greet(n){for(let i=0;i<n;i++){console.log("Hi; {world}");}return n;}"""
        val formattedJs = CodeFormattersEngine.formatJavaScript(rawJs, indentSpaces = 2).getOrThrow()
        assertTrue(formattedJs.contains("function greet(n) {\n  for(let i=0; i<n; i++) {"))
        assertTrue(formattedJs.contains("\"Hi; {world}\""))

        val minifiedJs = CodeFormattersEngine.minifyJavaScript(formattedJs).getOrThrow()
        assertFalse(minifiedJs.contains("\n"))
        assertTrue(minifiedJs.contains("\"Hi; {world}\""))

        // Invalid JS syntax (unclosed brace / unterminated string) must fail clearly
        assertTrue(CodeFormattersEngine.formatJavaScript("function broken() { return 1;").isFailure)
        assertTrue(CodeFormattersEngine.formatJavaScript("const s = \"unterminated;").isFailure)
    }

    @Test
    fun aiToolsMetadataAndSecureBackendContractWork() {
        val aiTools = ToolRegistry.toolsInCategory(ToolCategory.AI)
        assertEquals(6, aiTools.size)
        assertEquals(
            listOf(
                ToolId.AI_TEXT_REWRITER,
                ToolId.AI_EMAIL_WRITER,
                ToolId.AI_PARAGRAPH_GENERATOR,
                ToolId.AI_SUMMARIZER,
                ToolId.AI_GRAMMAR_CHECKER,
                ToolId.AI_SOCIAL_CAPTION_GENERATOR,
            ),
            aiTools.map { it.id },
        )
        assertEquals(6, aiTools.map { it.route }.toSet().size)

        // Exact search hits for all 6 AI tools
        assertEquals(ToolId.AI_TEXT_REWRITER, ToolRegistry.search("AI Text Rewriter").first().id)
        assertEquals(ToolId.AI_EMAIL_WRITER, ToolRegistry.search("AI Email Writer").first().id)
        assertEquals(ToolId.AI_PARAGRAPH_GENERATOR, ToolRegistry.search("AI Paragraph Generator").first().id)
        assertEquals(ToolId.AI_SUMMARIZER, ToolRegistry.search("AI Text Summarizer").first().id)
        assertEquals(ToolId.AI_GRAMMAR_CHECKER, ToolRegistry.search("AI Grammar Checker").first().id)
        assertEquals(ToolId.AI_SOCIAL_CAPTION_GENERATOR, ToolRegistry.search("AI Social Media Caption Generator").first().id)

        // HTTPS backend endpoint validation (strictly rejects HTTP, blank, or malformed URLs)
        assertEquals(
            "https://api.example.com/v1/ai-generate",
            AiBackendContract.validateEndpointUrl("  https://api.example.com/v1/ai-generate  ").getOrThrow(),
        )
        assertTrue(AiBackendContract.validateEndpointUrl("http://api.example.com/v1/ai").isFailure)
        assertTrue(AiBackendContract.validateEndpointUrl("").isFailure)
        assertTrue(AiBackendContract.validateEndpointUrl("https://localhost/ai").isFailure)
        assertTrue(AiBackendContract.validateEndpointUrl("not a url").isFailure)

        // Request JSON payload formatting (never embeds API keys, includes language & tool options)
        val captionRequest = AiRequest(
            type = AiToolType.SOCIAL_CAPTION_GENERATOR,
            primaryInput = "Launching \"ToolBoxHub\" v2\nToday!",
            toneOrStyle = "Engaging",
            language = "Spanish",
            platform = "Instagram",
            includeHashtags = true,
            includeEmojis = false,
        )
        val jsonPayload = AiBackendContract.buildRequestJson(captionRequest)
        assertTrue(jsonPayload.contains("\"tool\":\"social_caption_generator\""))
        assertTrue(jsonPayload.contains("\"language\":\"Spanish\""))
        assertTrue(jsonPayload.contains("\"platform\":\"Instagram\""))
        assertTrue(jsonPayload.contains("\"includeHashtags\":true"))
        assertTrue(jsonPayload.contains("\"includeEmojis\":false"))
        assertTrue(jsonPayload.contains("Launching \\\"ToolBoxHub\\\" v2\\nToday!"))
        assertFalse(jsonPayload.contains("apiKey", ignoreCase = true))

        // Backend response JSON parsing
        val parsed = AiBackendContract.parseBackendResponseJson(
            """{"output":"Line 1\nLine 2 \"quoted\"","model":"server-model-v1"}""",
        ).getOrThrow()
        assertEquals("Line 1\nLine 2 \"quoted\"", parsed.output)
        assertEquals("server-model-v1", parsed.modelName)
        assertTrue(AiBackendContract.parseBackendResponseJson("""{"status":"ok"}""").isFailure)
        assertTrue(AiBackendContract.parseBackendResponseJson("").isFailure)

        // Without a configured backend endpoint, repository refuses to fake AI output
        val repo = SecureBackendAiRepository()
        val unconfiguredResult = runBlocking {
            repo.generate(
                endpointUrl = "",
                request = AiRequest(
                    type = AiToolType.GRAMMAR_CHECKER,
                    primaryInput = "She go to market yesterday.",
                    toneOrStyle = "Fix Grammar & Spelling",
                    language = "English",
                ),
            )
        }
        assertTrue(unconfiguredResult.isFailure)
        assertTrue(unconfiguredResult.exceptionOrNull() is AiBackendNotConfiguredException)
    }

    @Test
    fun all40ToolsCategoriesAndInfoPagesHaveValidRoutesAndExactSearchHits() {
        // Every ToolId enum entry must be registered with a unique route
        assertEquals(ToolId.entries.size, ToolRegistry.allTools.size)
        assertEquals(ToolId.entries.size, ToolRegistry.allTools.map { it.route }.toSet().size)

        // Every tool must round-trip by routeId and appear first when searched by exact name
        ToolRegistry.allTools.forEach { tool ->
            assertTrue("Tool ${tool.id} name must not be blank", tool.name.isNotBlank())
            assertTrue("Tool ${tool.id} description must not be blank", tool.description.isNotBlank())
            assertEquals(tool.id, ToolRegistry.findByRouteId(tool.id.routeId)?.id)
            val searchHits = ToolRegistry.search(tool.name)
            assertTrue("Search for '${tool.name}' must return results", searchHits.isNotEmpty())
            assertEquals("Exact search for '${tool.name}' should rank it first", tool.id, searchHits.first().id)
        }

        // Every category must round-trip by ID and contain at least 4 tools
        ToolCategory.entries.forEach { category ->
            assertEquals(category, ToolCategory.fromId(category.id))
            assertTrue(
                "Category ${category.title} should have at least 4 tools",
                ToolRegistry.toolsInCategory(category).size >= 4,
            )
        }

        // Every footer InfoPage must round-trip cleanly by routeId
        com.example.model.InfoPage.entries.forEach { page ->
            assertEquals(page, com.example.model.InfoPage.fromRouteId(page.routeId))
        }
    }
}
