package com.prismshield.adblocker.browser

import android.graphics.Bitmap
import android.net.Uri
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebView
import android.webkit.WebViewClient
import com.prismshield.adblocker.data.PreferencesRepository
import com.prismshield.adblocker.data.TrafficDecision
import com.prismshield.adblocker.data.TrafficSource
import java.io.ByteArrayInputStream

class ShieldWebViewClient(
    private val repository: PreferencesRepository,
    private val onPageUpdated: (url: String, title: String?, isLoading: Boolean, isHttps: Boolean) -> Unit,
    private val onSiteBlockedItem: (blockedUrl: String, host: String, reason: String) -> Unit,
    private val onPageResetCounts: () -> Unit
) : WebViewClient() {

    @Volatile
    var currentPageHost: String? = null
        private set

    private val transparentGif1x1 = byteArrayOf(
        0x47, 0x49, 0x46, 0x38, 0x39, 0x61, 0x01, 0x00, 0x01, 0x00,
        0x80.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0xFF.toByte(),
        0xFF.toByte(), 0xFF.toByte(), 0x21, 0xF9.toByte(), 0x04, 0x01,
        0x00, 0x00, 0x00, 0x00, 0x2C, 0x00, 0x00, 0x00, 0x00, 0x01,
        0x00, 0x01, 0x00, 0x00, 0x02, 0x02, 0x44, 0x01, 0x00, 0x3B
    )

    private fun buildBlockedSubresourceResponse(url: String): WebResourceResponse {
        val lower = url.substringBefore('?').lowercase()
        val headers = mapOf(
            "X-Shield" to "Blocked",
            "Access-Control-Allow-Origin" to "*"
        )
        return when {
            lower.endsWith(".js") || lower.endsWith(".mjs") -> WebResourceResponse(
                "application/javascript",
                "utf-8",
                200,
                "OK",
                headers,
                ByteArrayInputStream("/* blocked */".toByteArray())
            )
            lower.endsWith(".css") -> WebResourceResponse(
                "text/css",
                "utf-8",
                200,
                "OK",
                headers,
                ByteArrayInputStream("/* blocked */".toByteArray())
            )
            lower.endsWith(".png") || lower.endsWith(".jpg") || lower.endsWith(".jpeg") ||
                lower.endsWith(".gif") || lower.endsWith(".webp") -> WebResourceResponse(
                "image/gif",
                "binary",
                200,
                "OK",
                headers,
                ByteArrayInputStream(transparentGif1x1)
            )
            lower.endsWith(".html") || lower.endsWith(".htm") -> WebResourceResponse(
                "text/html",
                "utf-8",
                200,
                "OK",
                headers,
                ByteArrayInputStream("<!doctype html><html><body></body></html>".toByteArray())
            )
            else -> WebResourceResponse(
                "text/plain",
                "utf-8",
                200,
                "OK",
                headers,
                ByteArrayInputStream(ByteArray(0))
            )
        }
    }

    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
        val rawUrl = request?.url?.toString() ?: return false
        var processed = rawUrl

        if (repository.browserStripTrackingParams.value) {
            processed = CosmeticFilterScripts.stripTrackingParams(processed)
        }
        if (repository.browserUpgradeHttps.value && processed.startsWith("http://")) {
            processed = CosmeticFilterScripts.upgradeToHttps(processed)
        }

        val targetHost = Uri.parse(processed).host ?: ""
        val lowerProcessed = processed.lowercase()

        // Permanent YouTube Shorts block on main frame navigation
        if (request.isForMainFrame && repository.blockEngine.isYouTubeShortsUrl(lowerProcessed)) {
            onSiteBlockedItem(processed, targetHost.ifEmpty { "youtube.com" }, "YouTube Shorts Shield (Permanent)")
            repository.recordTrafficEvent(
                domain = targetHost.ifEmpty { "youtube.com" },
                decision = TrafficDecision.BLOCKED,
                reason = "YouTube Shorts Shield (Permanent)",
                latencyMs = 1,
                source = TrafficSource.PRISM_BROWSER,
                queryType = "SHORTS"
            )
            view?.loadDataWithBaseURL(
                "https://shield.local/blocked",
                CosmeticFilterScripts.buildBlockedNoticeHtml(
                    badge = "PERMANENT FOCUS LOCK",
                    title = "YouTube Shorts Blocked",
                    message = "YouTube Shorts are permanently blocked to keep your browsing focused."
                ),
                "text/html",
                "utf-8",
                null
            )
            return true
        }

        // Toggleable YouTube Video blocker on main frame navigation
        if (request.isForMainFrame && repository.blockYtVideos.value &&
            repository.blockEngine.isYouTubeVideoUrl(lowerProcessed)
        ) {
            onSiteBlockedItem(processed, targetHost.ifEmpty { "youtube.com" }, "YouTube Video Blocker (PIN Locked)")
            repository.recordTrafficEvent(
                domain = targetHost.ifEmpty { "youtube.com" },
                decision = TrafficDecision.BLOCKED,
                reason = "YouTube Video Blocker (ON)",
                latencyMs = 1,
                source = TrafficSource.PRISM_BROWSER,
                queryType = "VIDEO"
            )
            view?.loadDataWithBaseURL(
                "https://shield.local/blocked-video",
                CosmeticFilterScripts.buildBlockedNoticeHtml(
                    badge = "VIDEO SHIELD ACTIVE",
                    title = "YouTube Videos Blocked",
                    message = "YouTube Video Blocker is active. Enter your 10-digit PIN to disable it."
                ),
                "text/html",
                "utf-8",
                null
            )
            return true
        }

        val sitePaused = currentPageHost?.let { repository.isSiteShieldPaused(it) } == true
        if (!sitePaused && targetHost.isNotEmpty()) {
            val eval = repository.blockEngine.evaluateUrl(processed, currentPageHost)
            if (eval.isBlocked && request.isForMainFrame && !request.hasGesture()) {
                onSiteBlockedItem(processed, targetHost, eval.reason)
                repository.recordTrafficEvent(
                    domain = targetHost,
                    decision = TrafficDecision.BLOCKED,
                    reason = "Popup Redirect • ${eval.reason}",
                    latencyMs = 1,
                    source = TrafficSource.PRISM_BROWSER,
                    queryType = "NAV"
                )
                return true
            }
        }

        if (processed != rawUrl) {
            view?.loadUrl(processed)
            return true
        }
        return false
    }

    override fun shouldInterceptRequest(
        view: WebView?,
        request: WebResourceRequest?
    ): WebResourceResponse? {
        val url = request?.url?.toString() ?: return null
        if (!url.startsWith("http://") && !url.startsWith("https://")) return null

        val host = request.url?.host?.lowercase() ?: return null
        val lowerUrl = url.lowercase()
        val pageHost = currentPageHost

        // Permanent YouTube Shorts block even if site shields are paused
        if (repository.blockEngine.isYouTubeShortsUrl(lowerUrl)) {
            onSiteBlockedItem(url, host, "YouTube Shorts Shield (Permanent)")
            repository.recordTrafficEvent(
                domain = host,
                decision = TrafficDecision.BLOCKED,
                reason = "YouTube Shorts Shield (Permanent)",
                latencyMs = 1,
                source = TrafficSource.PRISM_BROWSER,
                queryType = "SHORTS"
            )
            return buildBlockedSubresourceResponse(url)
        }

        // Respect per-site shield pause toggle for regular ads
        if (pageHost != null && repository.isSiteShieldPaused(pageHost)) {
            return null
        }

        val isMainFrame = request.isForMainFrame
        val eval = repository.blockEngine.evaluateUrl(url, pageHost)
        if (eval.isBlocked) {
            if (isMainFrame && !eval.reason.contains("Custom") &&
                !eval.reason.contains("Malware") && !eval.reason.contains("YouTube")
            ) {
                return null
            }
            onSiteBlockedItem(url, host, eval.reason)
            repository.recordTrafficEvent(
                domain = host,
                decision = TrafficDecision.BLOCKED,
                reason = "Browser • ${eval.reason}",
                latencyMs = 1,
                source = TrafficSource.PRISM_BROWSER,
                queryType = if (isMainFrame) "DOC" else "SUB"
            )
            return buildBlockedSubresourceResponse(url)
        }

        // Extra first-party/CDN subresource ad script & ad-click filter
        if (!isMainFrame && isSubresourceAdPath(lowerUrl)) {
            onSiteBlockedItem(url, host, "Ad Script / Subresource")
            repository.recordTrafficEvent(
                domain = host,
                decision = TrafficDecision.BLOCKED,
                reason = "Browser • Ad Subresource",
                latencyMs = 1,
                source = TrafficSource.PRISM_BROWSER,
                queryType = "SUB"
            )
            return buildBlockedSubresourceResponse(url)
        }

        return null
    }

    private fun isSubresourceAdPath(lowerUrl: String): Boolean {
        return lowerUrl.contains("/pagead/") ||
            lowerUrl.contains("adsbygoogle") ||
            lowerUrl.contains("/aclk?") ||
            lowerUrl.contains("/ads/banner") ||
            lowerUrl.contains("/adserver/") ||
            lowerUrl.contains("/adservice/") ||
            lowerUrl.contains("/popunder") ||
            lowerUrl.contains("/prebid") ||
            lowerUrl.contains("/gpt.js") ||
            lowerUrl.contains("/fbevents.js") ||
            lowerUrl.contains("/gtm.js") ||
            lowerUrl.contains("/analytics.js") ||
            lowerUrl.contains("/ads.js")
    }

    override fun doUpdateVisitedHistory(view: WebView?, url: String?, isReload: Boolean) {
        super.doUpdateVisitedHistory(view, url, isReload)
        if (url == null) return
        val lower = url.lowercase()
        val host = Uri.parse(url).host?.lowercase() ?: ""
        currentPageHost = host.ifEmpty { currentPageHost }

        if (repository.blockEngine.isYouTubeShortsUrl(lower)) {
            onSiteBlockedItem(url, host.ifEmpty { "youtube.com" }, "YouTube Shorts Shield (Permanent)")
            view?.loadDataWithBaseURL(
                "https://shield.local/blocked",
                CosmeticFilterScripts.buildBlockedNoticeHtml(
                    badge = "PERMANENT FOCUS LOCK",
                    title = "YouTube Shorts Blocked",
                    message = "YouTube Shorts are permanently blocked to keep your browsing focused."
                ),
                "text/html",
                "utf-8",
                null
            )
            return
        }

        if (repository.blockYtVideos.value && repository.blockEngine.isYouTubeVideoUrl(lower)) {
            onSiteBlockedItem(url, host.ifEmpty { "youtube.com" }, "YouTube Video Blocker (ON)")
            view?.loadDataWithBaseURL(
                "https://shield.local/blocked-video",
                CosmeticFilterScripts.buildBlockedNoticeHtml(
                    badge = "VIDEO SHIELD ACTIVE",
                    title = "YouTube Videos Blocked",
                    message = "YouTube Video Blocker is active. Enter your 10-digit PIN to disable it."
                ),
                "text/html",
                "utf-8",
                null
            )
        }
    }

    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
        super.onPageStarted(view, url, favicon)
        if (url != null) {
            currentPageHost = Uri.parse(url).host?.lowercase()
            onPageResetCounts()
            onPageUpdated(url, view?.title, true, url.startsWith("https://"))

            val paused = currentPageHost?.let { repository.isSiteShieldPaused(it) } == true
            val earlyScript = CosmeticFilterScripts.buildShieldInjectionScript(
                cosmeticFiltering = !paused && repository.browserCosmeticFiltering.value,
                blockPopups = !paused && repository.browserBlockPopups.value,
                antiFingerprint = !paused && repository.browserAntiFingerprint.value,
                blockYtVideos = repository.blockYtVideos.value
            )
            view?.evaluateJavascript(earlyScript, null)
        }
    }

    override fun onPageFinished(view: WebView?, url: String?) {
        super.onPageFinished(view, url)
        if (url != null) {
            currentPageHost = Uri.parse(url).host?.lowercase()
            onPageUpdated(url, view?.title, false, url.startsWith("https://"))

            val paused = currentPageHost?.let { repository.isSiteShieldPaused(it) } == true
            val script = CosmeticFilterScripts.buildShieldInjectionScript(
                cosmeticFiltering = !paused && repository.browserCosmeticFiltering.value,
                blockPopups = !paused && repository.browserBlockPopups.value,
                antiFingerprint = !paused && repository.browserAntiFingerprint.value,
                blockYtVideos = repository.blockYtVideos.value
            )
            view?.evaluateJavascript(script, null)
        }
    }
}
