package com.example.engine

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class DomainCandidate(
    val fullDomain: String,
    val suffix: String,
    val providerName: String,
    val providerUrl: String,
    val isFreeSubdomain: Boolean,
    val note: String,
)

sealed interface DomainLookupStatus {
    data object Idle : DomainLookupStatus
    data object Checking : DomainLookupStatus
    data object LikelyAvailable : DomainLookupStatus
    data object InUse : DomainLookupStatus
    data class Error(val message: String) : DomainLookupStatus
}

object DomainCheckerEngine {
    fun sanitizeSlug(rawInput: String): String {
        val cleaned = rawInput
            .trim()
            .lowercase(Locale.US)
            .replace(Regex("[^a-z0-9-]+"), "-")
            .replace(Regex("-{2,}"), "-")
            .trim('-')
        return cleaned.take(63)
    }

    fun buildFreeSubdomainCandidates(rawInput: String): List<DomainCandidate> {
        val slug = sanitizeSlug(rawInput)
        if (slug.isEmpty()) return emptyList()
        return listOf(
            DomainCandidate(
                fullDomain = "$slug.pages.dev",
                suffix = ".pages.dev",
                providerName = "Cloudflare Pages",
                providerUrl = "https://pages.cloudflare.com/",
                isFreeSubdomain = true,
                note = "Free global CDN + SSL",
            ),
            DomainCandidate(
                fullDomain = "$slug.github.io",
                suffix = ".github.io",
                providerName = "GitHub Pages",
                providerUrl = "https://pages.github.com/",
                isFreeSubdomain = true,
                note = "Free static hosting via GitHub",
            ),
            DomainCandidate(
                fullDomain = "$slug.vercel.app",
                suffix = ".vercel.app",
                providerName = "Vercel",
                providerUrl = "https://vercel.com/",
                isFreeSubdomain = true,
                note = "Free hobby deployments + HTTPS",
            ),
            DomainCandidate(
                fullDomain = "$slug.netlify.app",
                suffix = ".netlify.app",
                providerName = "Netlify",
                providerUrl = "https://www.netlify.com/",
                isFreeSubdomain = true,
                note = "Free static & form hosting",
            ),
            DomainCandidate(
                fullDomain = "$slug.is-a.dev",
                suffix = ".is-a.dev",
                providerName = "is-a.dev (Open Source)",
                providerUrl = "https://is-a.dev/",
                isFreeSubdomain = true,
                note = "Free developer subdomain via GitHub PR",
            ),
            DomainCandidate(
                fullDomain = "$slug.eu.org",
                suffix = ".eu.org",
                providerName = "EU.org",
                providerUrl = "https://nic.eu.org/",
                isFreeSubdomain = true,
                note = "Free domain since 1996",
            ),
        )
    }

    fun buildStandardTldCandidates(rawInput: String): List<DomainCandidate> {
        val slug = sanitizeSlug(rawInput)
        if (slug.isEmpty()) return emptyList()
        val registrarsUrl = "https://www.cloudflare.com/products/registrar/"
        return listOf(
            DomainCandidate("$slug.com", ".com", "Standard TLD", registrarsUrl, false, "Most recognized global TLD"),
            DomainCandidate("$slug.app", ".app", "Standard TLD", registrarsUrl, false, "Built for web & mobile apps (HTTPS)"),
            DomainCandidate("$slug.dev", ".dev", "Standard TLD", registrarsUrl, false, "Popular for developer tools"),
            DomainCandidate("$slug.io", ".io", "Standard TLD", registrarsUrl, false, "Common for SaaS startups"),
            DomainCandidate("$slug.org", ".org", "Standard TLD", registrarsUrl, false, "Ideal for open-source projects"),
        )
    }

    /**
     * Checks live public DNS records via Google Public DNS-over-HTTPS (no API key required).
     * Status 3 (NXDOMAIN) indicates no DNS record exists; Status 0 with Answer indicates active DNS.
     */
    suspend fun checkLiveDns(domain: String): DomainLookupStatus = withContext(Dispatchers.IO) {
        var connection: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode(domain, "UTF-8")
            val url = URL("https://dns.google/resolve?name=$encoded&type=A")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 6_000
                readTimeout = 6_000
                setRequestProperty("Accept", "application/dns-json")
            }
            val code = connection.responseCode
            if (code !in 200..299) {
                return@withContext DomainLookupStatus.Error("DNS lookup HTTP $code")
            }
            val body = connection.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val status = json.optInt("Status", -1)
            val hasAnswers = json.has("Answer") && json.getJSONArray("Answer").length() > 0

            when {
                status == 3 -> DomainLookupStatus.LikelyAvailable
                status == 0 && hasAnswers -> DomainLookupStatus.InUse
                status == 0 -> DomainLookupStatus.LikelyAvailable
                else -> DomainLookupStatus.Error("DNS status $status")
            }
        } catch (e: Exception) {
            DomainLookupStatus.Error("Offline or lookup timed out")
        } finally {
            connection?.disconnect()
        }
    }
}
