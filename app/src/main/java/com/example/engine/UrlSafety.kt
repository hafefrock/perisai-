package com.example.engine

import com.example.data.local.SearchEngine
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

const val PERISAI_NEWTAB_URL = "perisai://newtab"
const val LOCAL_HTML_BASE_URL = "http://perisai.localhost/"

sealed class ResolvedNavigation {
    data class AllowedUrl(val url: String) : ResolvedNavigation()
    data class BlockedScheme(val scheme: String) : ResolvedNavigation()
}

object UrlSafety {

    private val ALLOWED_SCHEMES = setOf("http", "https")

    fun isLocalHost(host: String?): Boolean {
        val h = host?.trim()?.lowercase()?.removeSurrounding("[", "]") ?: return false
        return h == "localhost" ||
            h.endsWith(".localhost") ||
            h == "127.0.0.1" ||
            h == "::1" ||
            h == "10.0.2.2" ||
            h.startsWith("192.168.")
    }

    fun isLocalHtmlUri(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("content://", ignoreCase = true) ||
            url.equals(LOCAL_HTML_BASE_URL, ignoreCase = true) ||
            url.startsWith(LOCAL_HTML_BASE_URL, ignoreCase = true)
    }

    fun resolveUserInput(
        rawInput: String,
        searchEngine: SearchEngine,
        httpsOnly: Boolean
    ): ResolvedNavigation {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return ResolvedNavigation.AllowedUrl(PERISAI_NEWTAB_URL)
        if (trimmed.equals(PERISAI_NEWTAB_URL, ignoreCase = true)) {
            return ResolvedNavigation.AllowedUrl(PERISAI_NEWTAB_URL)
        }

        // Check if user typed an explicit scheme like javascript:, file:, data:, http:, https:, etc.
        // Note: inputs like "localhost:3000" have ':' as a port separator, so treat local hosts as URLs.
        val hostBeforePort = trimmed.substringBefore('/').substringBefore('?').substringBefore(':')
        if (!trimmed.contains(' ') && isLocalHost(hostBeforePort)) {
            val rest = trimmed.substringAfter(hostBeforePort)
            if (rest.isEmpty() || rest.startsWith(':') || rest.startsWith('/') || rest.startsWith('?')) {
                return ResolvedNavigation.AllowedUrl("http://$trimmed")
            }
        }

        val schemeDelimiter = trimmed.indexOf(':')
        if (schemeDelimiter > 0 && !trimmed.substring(0, schemeDelimiter).contains(' ')) {
            val scheme = trimmed.substring(0, schemeDelimiter).lowercase()
            if (scheme.all { it.isLetterOrDigit() || it == '+' || it == '-' || it == '.' }) {
                if (scheme !in ALLOWED_SCHEMES) {
                    return ResolvedNavigation.BlockedScheme(scheme)
                }
                val candidateHost = runCatching { URI(trimmed).host }.getOrNull()
                val upgraded = if (httpsOnly && scheme == "http" && !isLocalHost(candidateHost)) {
                    "https://" + trimmed.substring(schemeDelimiter + 1).removePrefix("//")
                } else {
                    trimmed
                }
                return ResolvedNavigation.AllowedUrl(upgraded)
            }
        }

        // Detect domain-like inputs (no spaces and has a dot with TLD letters)
        val looksLikeDomain = !trimmed.contains(' ') &&
            trimmed.contains('.') &&
            !trimmed.startsWith(".") &&
            !trimmed.endsWith(".") &&
            trimmed.substringAfterLast('.').substringBefore('/').all { it.isLetter() } &&
            trimmed.substringAfterLast('.').substringBefore('/').length >= 2

        return if (looksLikeDomain) {
            val protocol = if (httpsOnly) "https://" else "http://"
            ResolvedNavigation.AllowedUrl(protocol + trimmed)
        } else {
            val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
            ResolvedNavigation.AllowedUrl(searchEngine.queryPrefix + encoded)
        }
    }

    fun isSafeWebUrl(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        if (url == PERISAI_NEWTAB_URL) return true
        return try {
            val scheme = URI(url).scheme?.lowercase()
            scheme in ALLOWED_SCHEMES
        } catch (_: Exception) {
            false
        }
    }

    fun extractHost(url: String?): String {
        if (url.isNullOrBlank() || url == PERISAI_NEWTAB_URL || isLocalHtmlUri(url)) return ""
        return try {
            val host = URI(url).host.orEmpty()
            host.lowercase().removePrefix("www.")
        } catch (_: Exception) {
            ""
        }
    }

    fun isHttps(url: String?): Boolean {
        if (url.isNullOrBlank()) return false
        return url.startsWith("https://", ignoreCase = true)
    }

    fun displayUrl(url: String?): String {
        if (url.isNullOrBlank() || url == PERISAI_NEWTAB_URL) return ""
        if (isLocalHtmlUri(url)) return "File Lokal"
        val host = extractHost(url)
        return host.ifBlank { url }
    }
}
