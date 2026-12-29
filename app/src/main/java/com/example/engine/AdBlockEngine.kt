package com.example.engine

import android.net.Uri
import android.webkit.WebResourceResponse
import java.io.ByteArrayInputStream
import java.util.concurrent.atomic.AtomicReference

enum class BlockCategory {
    ALLOWED,
    AD,
    TRACKER
}

/**
 * High-speed in-memory ad & tracker blocker used by WebViewClient.shouldInterceptRequest.
 * Matches host suffixes (subdomains included) with O(labels) lookup using HashSet.
 */
class AdBlockEngine {

    private val customBlockedDomains = AtomicReference<Set<String>>(emptySet())
    private val allowlistedSites = AtomicReference<Set<String>>(emptySet())
    private val communityAdDomains = AtomicReference<Set<String>>(emptySet())
    private val communityTrackerDomains = AtomicReference<Set<String>>(emptySet())
    @Volatile
    private var communityFiltersEnabled: Boolean = true

    fun updateCustomRules(blocked: Set<String>, allowlisted: Set<String>) {
        customBlockedDomains.set(blocked.map { normalizeHost(it) }.filter { it.isNotEmpty() }.toSet())
        allowlistedSites.set(allowlisted.map { normalizeHost(it) }.filter { it.isNotEmpty() }.toSet())
    }

    fun updateCommunityRules(ads: Set<String>, trackers: Set<String>) {
        communityAdDomains.set(ads)
        communityTrackerDomains.set(trackers)
    }

    fun setCommunityFiltersEnabled(enabled: Boolean) {
        communityFiltersEnabled = enabled
    }

    fun isSiteAllowlisted(pageHost: String?): Boolean {
        val clean = normalizeHost(pageHost.orEmpty())
        if (clean.isEmpty()) return false
        return matchesDomainSet(clean, allowlistedSites.get())
    }

    fun evaluateRequest(requestUrl: Uri?, pageHost: String?): BlockCategory {
        if (requestUrl == null) return BlockCategory.ALLOWED
        val scheme = requestUrl.scheme?.lowercase()
        if (scheme != "http" && scheme != "https") return BlockCategory.ALLOWED

        val requestHost = normalizeHost(requestUrl.host.orEmpty())
        if (requestHost.isEmpty()) return BlockCategory.ALLOWED

        // Respect per-site allowlist
        if (isSiteAllowlisted(pageHost)) return BlockCategory.ALLOWED

        // Custom user blocklist takes priority
        if (matchesDomainSet(requestHost, customBlockedDomains.get())) {
            return BlockCategory.AD
        }

        // Known advertising networks
        if (matchesDomainSet(requestHost, BUILTIN_AD_DOMAINS)) {
            return BlockCategory.AD
        }

        // Known analytics & behavioral trackers
        if (matchesDomainSet(requestHost, BUILTIN_TRACKER_DOMAINS)) {
            return BlockCategory.TRACKER
        }

        // Community filter lists (EasyList / EasyPrivacy) cached locally
        if (communityFiltersEnabled) {
            if (matchesDomainSet(requestHost, communityAdDomains.get())) {
                return BlockCategory.AD
            }
            if (matchesDomainSet(requestHost, communityTrackerDomains.get())) {
                return BlockCategory.TRACKER
            }
        }

        // Path-based ad heuristics (strictly conservative to avoid breaking sites)
        val path = requestUrl.path?.lowercase().orEmpty()
        if (
            path.contains("/pagead/") ||
            path.contains("/adsense/") ||
            path.contains("/adserver/") ||
            path.contains("/popunder") ||
            path.endsWith("/adsbygoogle.js") ||
            path.endsWith("/prebid.js")
        ) {
            return BlockCategory.AD
        }

        return BlockCategory.ALLOWED
    }

    fun emptyBlockedResponse(): WebResourceResponse {
        return WebResourceResponse(
            "text/plain",
            "UTF-8",
            200,
            "OK",
            mapOf("Cache-Control" to "no-store"),
            ByteArrayInputStream(ByteArray(0))
        )
    }

    private fun normalizeHost(raw: String): String {
        return raw.trim().lowercase().removePrefix("www.").removeSuffix(".")
    }

    private fun matchesDomainSet(host: String, domainSet: Set<String>): Boolean {
        if (domainSet.isEmpty()) return false
        var candidate = host
        while (true) {
            if (domainSet.contains(candidate)) return true
            val dot = candidate.indexOf('.')
            if (dot < 0 || dot == candidate.lastIndex) return false
            candidate = candidate.substring(dot + 1)
        }
    }

    companion object {
        /**
         * Static constant JS cosmetic filter — collapses empty ad slots cleanly without
         * interpolating any external or user-controlled data.
         */
        const val COSMETIC_FILTER_JS: String = """
            (function() {
                if (document.getElementById('perisai-cosmetic-style')) return;
                var style = document.createElement('style');
                style.id = 'perisai-cosmetic-style';
                style.textContent = [
                    'ins.adsbygoogle',
                    '[id^="div-gpt-ad"]',
                    '[id^="google_ads_iframe"]',
                    '[class*="ad-banner"]',
                    '[class*="ad-container"]',
                    '[class*="sponsored-banner"]',
                    '[class*="taboola"]',
                    '[class*="outbrain"]',
                    '[class*="mgid-"]',
                    'iframe[src*="doubleclick.net"]',
                    'iframe[src*="googlesyndication.com"]',
                    'iframe[src*="adnxs.com"]'
                ].join(',') + ' { display: none !important; visibility: hidden !important; height: 0 !important; min-height: 0 !important; }';
                (document.head || document.documentElement).appendChild(style);
            })();
        """

        /**
         * Static cosmetic filter that hides common cookie/GDPR consent banners & overlays.
         */
        const val COOKIE_BANNER_COSMETIC_JS: String = """
            (function() {
                if (document.getElementById('perisai-cookie-banner-style')) return;
                var style = document.createElement('style');
                style.id = 'perisai-cookie-banner-style';
                style.textContent = [
                    '#onetrust-consent-sdk',
                    '#CybotCookiebotDialog',
                    '#CybotCookiebotDialogBodyUnderlay',
                    '.qc-cmp2-container',
                    '.fc-consent-root',
                    '.truste_box_overlay',
                    '.truste_overlay',
                    '#usercentrics-root',
                    '.cc-window',
                    '.cc-banner',
                    '.osano-cm-window',
                    '.didomi-popup-container',
                    '#didomi-host',
                    '.sp_message_container',
                    '[id^="sp_message_container"]',
                    '[id*="cookie-banner"]',
                    '[class*="cookie-banner"]',
                    '[id*="cookie-consent"]',
                    '[class*="cookie-consent"]',
                    '[id*="cookie-notice"]',
                    '[class*="cookie-notice"]',
                    '[id*="gdpr-banner"]',
                    '[class*="gdpr-banner"]',
                    '[aria-label*="cookie consent" i]',
                    '[aria-label*="cookie banner" i]'
                ].join(',') + ' { display: none !important; visibility: hidden !important; pointer-events: none !important; }';
                (document.head || document.documentElement).appendChild(style);
            })();
        """

        private val BUILTIN_AD_DOMAINS: Set<String> = hashSetOf(
            "doubleclick.net",
            "googlesyndication.com",
            "googleadservices.com",
            "adservice.google.com",
            "adservice.google.co.id",
            "pagead2.googlesyndication.com",
            "tpc.googlesyndication.com",
            "adnxs.com",
            "adsrvr.org",
            "adroll.com",
            "adform.net",
            "advertising.com",
            "amazon-adsystem.com",
            "aaxads.com",
            "bidswitch.net",
            "casalemedia.com",
            "contextweb.com",
            "criteo.com",
            "criteo.net",
            "dotomi.com",
            "exoclick.com",
            "exosrv.com",
            "juicyads.com",
            "lijit.com",
            "media.net",
            "mgid.com",
            "moatads.com",
            "mopub.com",
            "openx.net",
            "outbrain.com",
            "popads.net",
            "popcash.net",
            "propellerads.com",
            "pubmatic.com",
            "revcontent.com",
            "rubiconproject.com",
            "sharethrough.com",
            "smaato.net",
            "smartadserver.com",
            "spotxchange.com",
            "taboola.com",
            "teads.tv",
            "trafficjunky.com",
            "tribalfusion.com",
            "turn.com",
            "unityads.unity3d.com",
            "vungle.com",
            "yieldmo.com",
            "zedo.com",
            "adcolony.com",
            "admob.com",
            "adpushup.com",
            "adsterra.com",
            "highperformanceformat.com",
            "hilltopads.net",
            "onclickads.net",
            "pushwoosh.com",
            "adblade.com",
            "bidvertiser.com",
            "buysellads.com",
            "carbonads.net",
            "clickadu.com",
            "doubleverify.com",
            "exponential.com",
            "gumgum.com",
            "indexww.com",
            "inmobi.com",
            "kargo.com",
            "mediavine.com",
            "nativenetwork.io",
            "richaudience.com",
            "rhythmone.com",
            "sovrn.com",
            "triplelift.com",
            "undertone.com",
            "33across.com"
        )

        private val BUILTIN_TRACKER_DOMAINS: Set<String> = hashSetOf(
            "google-analytics.com",
            "analytics.google.com",
            "googletagmanager.com",
            "googletagservices.com",
            "connect.facebook.net",
            "pixel.facebook.com",
            "an.facebook.com",
            "analytics.tiktok.com",
            "ads-twitter.com",
            "analytics.twitter.com",
            "bat.bing.com",
            "clarity.ms",
            "scorecardresearch.com",
            "quantserve.com",
            "hotjar.com",
            "hotjar.io",
            "mixpanel.com",
            "amplitude.com",
            "segment.io",
            "segment.com",
            "heap.io",
            "fullstory.com",
            "crazyegg.com",
            "mouseflow.com",
            "luckyorange.com",
            "newrelic.com",
            "nr-data.net",
            "sentry.io",
            "branch.io",
            "appsflyer.com",
            "adjust.com",
            "onesignal.com",
            "chartbeat.com",
            "chartbeat.net",
            "omtrdc.net",
            "demdex.net",
            "everesttech.net",
            "krxd.net",
            "bluekai.com",
            "tapad.com",
            "lotame.com",
            "crwdcntrl.net",
            "rlcdn.com",
            "pippio.com",
            "agkn.com",
            "mathtag.com",
            "serving-sys.com",
            "eyeota.net",
            "histats.com",
            "statcounter.com",
            "yandex.ru",
            "mc.yandex.ru"
        )
    }
}
