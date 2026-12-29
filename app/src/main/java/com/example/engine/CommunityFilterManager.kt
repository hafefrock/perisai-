package com.example.engine

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class CommunityFilterStatus(
    val adDomainCount: Int = 0,
    val trackerDomainCount: Int = 0,
    val lastUpdatedMs: Long = 0L,
    val isUpdating: Boolean = false,
    val lastError: String? = null
) {
    val totalDomainCount: Int get() = adDomainCount + trackerDomainCount
}

/**
 * Downloads, parses, and caches domain-blocking rules from open-source community filter lists
 * (EasyList for ads, EasyPrivacy for trackers) inside app-private internal storage.
 * Zero extra Android permissions required.
 */
class CommunityFilterManager(context: Context) {

    private val filtersDir = File(context.applicationContext.filesDir, "filters")
    private val easyListCache = File(filtersDir, "easylist_domains.txt")
    private val easyPrivacyCache = File(filtersDir, "easyprivacy_domains.txt")
    private val metaFile = File(filtersDir, "meta.txt")

    private val _status = MutableStateFlow(CommunityFilterStatus())
    val status: StateFlow<CommunityFilterStatus> = _status.asStateFlow()

    suspend fun loadCachedRules(): Pair<Set<String>, Set<String>> = withContext(Dispatchers.IO) {
        val ads = readDomainCache(easyListCache)
        val trackers = readDomainCache(easyPrivacyCache)
        val lastUpdated = readLastUpdatedMs()
        _status.value = CommunityFilterStatus(
            adDomainCount = ads.size,
            trackerDomainCount = trackers.size,
            lastUpdatedMs = lastUpdated,
            isUpdating = false,
            lastError = null
        )
        ads to trackers
    }

    fun isStale(nowMs: Long = System.currentTimeMillis()): Boolean {
        val last = _status.value.lastUpdatedMs
        return last <= 0L || (nowMs - last) > REFRESH_INTERVAL_MS
    }

    suspend fun refreshFromNetwork(): Result<Pair<Set<String>, Set<String>>> = withContext(Dispatchers.IO) {
        if (_status.value.isUpdating) {
            return@withContext Result.failure(IllegalStateException("Pembaruan sedang berjalan."))
        }
        _status.value = _status.value.copy(isUpdating = true, lastError = null)
        runCatching {
            filtersDir.mkdirs()
            val ads = downloadAndParseAbp(EASYLIST_URL)
            val trackers = downloadAndParseAbp(EASYPRIVACY_URL)

            if (ads.isEmpty() && trackers.isEmpty()) {
                throw IllegalStateException("Daftar filter kosong atau gagal diproses.")
            }

            if (ads.isNotEmpty()) {
                writeDomainCache(easyListCache, ads)
            }
            if (trackers.isNotEmpty()) {
                writeDomainCache(easyPrivacyCache, trackers)
            }

            val finalAds = if (ads.isNotEmpty()) ads else readDomainCache(easyListCache)
            val finalTrackers = if (trackers.isNotEmpty()) trackers else readDomainCache(easyPrivacyCache)
            val now = System.currentTimeMillis()
            writeLastUpdatedMs(now)

            _status.value = CommunityFilterStatus(
                adDomainCount = finalAds.size,
                trackerDomainCount = finalTrackers.size,
                lastUpdatedMs = now,
                isUpdating = false,
                lastError = null
            )
            finalAds to finalTrackers
        }.onFailure { err ->
            _status.value = _status.value.copy(
                isUpdating = false,
                lastError = err.localizedMessage?.take(80) ?: "Gagal mengunduh filter."
            )
        }
    }

    private fun downloadAndParseAbp(urlString: String): Set<String> {
        val conn = (URL(urlString).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 15_000
            readTimeout = 25_000
            instanceFollowRedirects = true
            setRequestProperty("User-Agent", "PerisaiBrowser/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val result = HashSet<String>(16_384)
            BufferedReader(InputStreamReader(conn.inputStream, Charsets.UTF_8)).use { reader ->
                var bytesApprox = 0L
                while (true) {
                    val line = reader.readLine() ?: break
                    bytesApprox += line.length + 1
                    if (bytesApprox > MAX_RAW_CHARS_PER_LIST) break
                    val domain = extractPureDomainRule(line) ?: continue
                    result.add(domain)
                    if (result.size >= MAX_DOMAINS_PER_LIST) break
                }
            }
            return result
        } finally {
            conn.disconnect()
        }
    }

    /**
     * Parses strict host-only ABP blocking rules such as:
     *   ||doubleclick.net^
     *   ||analytics.example.com^$third-party
     * Ignores allowlists (@@), comments (!), cosmetic rules (##), regexes, paths, and wildcards.
     */
    private fun extractPureDomainRule(rawLine: String): String? {
        val line = rawLine.trim()
        if (line.length < 6 || !line.startsWith("||")) return null

        val afterPrefix = line.substring(2)
        val caretIdx = afterPrefix.indexOf('^')
        if (caretIdx <= 0) return null

        // If there is a path before '^', skip to avoid over-blocking whole domains
        val candidate = afterPrefix.substring(0, caretIdx).lowercase()
        if (!isValidPublicDomain(candidate)) return null

        // Skip rules with strict resource-type/domain scoping options we don't evaluate
        val tail = afterPrefix.substring(caretIdx + 1)
        if (tail.isNotEmpty()) {
            if (!tail.startsWith("$")) return null
            val opts = tail.substring(1).lowercase()
            // Only keep simple network rules without domain=/popup/document/badfilter restrictions
            if (opts.contains("domain=") ||
                opts.contains("badfilter") ||
                opts.contains("popup") ||
                opts.contains("document") ||
                opts.contains("elemhide") ||
                opts.contains("generichide") ||
                opts.contains("redirect") ||
                opts.contains("csp=")
            ) {
                return null
            }
        }

        val normalized = candidate.removePrefix("www.")
        if (normalized.isEmpty() || UrlSafety.isLocalHost(normalized)) return null
        return normalized
    }

    private fun isValidPublicDomain(domain: String): Boolean {
        if (domain.length < 4 || domain.length > 180) return false
        if (!domain.contains('.') || domain.startsWith('.') || domain.endsWith('.')) return false
        if (domain.contains("..") || domain.contains('*') || domain.contains('/') || domain.contains(':')) {
            return false
        }
        var hasLetter = false
        for (ch in domain) {
            when {
                ch in 'a'..'z' -> hasLetter = true
                ch in '0'..'9' || ch == '.' || ch == '-' -> Unit
                else -> return false
            }
        }
        return hasLetter
    }

    private fun readDomainCache(file: File): Set<String> {
        if (!file.exists()) return emptySet()
        return runCatching {
            val set = HashSet<String>(16_384)
            file.forEachLine(Charsets.UTF_8) { raw ->
                val clean = raw.trim()
                if (clean.isNotEmpty()) set.add(clean)
            }
            set
        }.getOrDefault(emptySet())
    }

    private fun writeDomainCache(file: File, domains: Set<String>) {
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.bufferedWriter(Charsets.UTF_8).use { writer ->
            domains.forEach { d ->
                writer.write(d)
                writer.newLine()
            }
        }
        if (file.exists()) file.delete()
        tmp.renameTo(file)
    }

    private fun readLastUpdatedMs(): Long {
        if (!metaFile.exists()) return 0L
        return runCatching { metaFile.readText(Charsets.UTF_8).trim().toLong() }.getOrDefault(0L)
    }

    private fun writeLastUpdatedMs(timestamp: Long) {
        runCatching { metaFile.writeText(timestamp.toString(), Charsets.UTF_8) }
    }

    companion object {
        const val EASYLIST_URL = "https://easylist.to/easylist/easylist.txt"
        const val EASYPRIVACY_URL = "https://easylist.to/easylist/easyprivacy.txt"
        private const val REFRESH_INTERVAL_MS = 7L * 24L * 60L * 60L * 1000L
        private const val MAX_DOMAINS_PER_LIST = 60_000
        private const val MAX_RAW_CHARS_PER_LIST = 16L * 1024L * 1024L
    }
}
