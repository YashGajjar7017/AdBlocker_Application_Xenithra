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

    private val emptyResponse: WebResourceResponse
        get() = WebResourceResponse(
            "text/plain",
            "utf-8",
            204,
            "Blocked by PrismShield",
            mapOf("X-PrismShield" to "Blocked"),
            ByteArrayInputStream(ByteArray(0))
        )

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
                "https://prismshield.local/blocked",
                CosmeticFilterScripts.buildBlockedNoticeHtml(
                    badge = "PERMANENT FOCUS LOCK",
                    title = "YouTube Shorts Blocked",
                    message = "PrismShield permanently blocks YouTube Shorts so distraction reels never load."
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
            onSiteBlockedItem(processed, targetHost.ifEmpty { "youtube.com" }, "YouTube Video Blocker (Toggle ON)")
            repository.recordTrafficEvent(
                domain = targetHost.ifEmpty { "youtube.com" },
                decision = TrafficDecision.BLOCKED,
                reason = "YouTube Video Blocker (Toggle ON)",
                latencyMs = 1,
                source = TrafficSource.PRISM_BROWSER,
                queryType = "VIDEO"
            )
            view?.loadDataWithBaseURL(
                "https://prismshield.local/blocked-video",
                CosmeticFilterScripts.buildBlockedNoticeHtml(
                    badge = "VIDEO SHIELD ON",
                    title = "YouTube Videos Blocked",
                    message = "YouTube Video Blocker is toggled ON. Turn the toggle OFF on the Shield or Browser menu to watch regular videos."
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
            if (eval.isBlocked && request.isForMainFrame) {
                // Block malicious/ad redirect tabs unless main domain itself is intentionally visited?
                // Allow main frame if it's user navigation, block popup ad redirects if sub-navigation
                if (!request.hasGesture()) {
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
        val pageHost = currentPageHost

        // Permanent YouTube Shorts block even if site shields are paused
        if (repository.blockEngine.isYouTubeShortsUrl(url.lowercase())) {
            onSiteBlockedItem(url, host, "YouTube Shorts Shield (Permanent)")
            repository.recordTrafficEvent(
                domain = host,
                decision = TrafficDecision.BLOCKED,
                reason = "YouTube Shorts Shield (Permanent)",
                latencyMs = 1,
                source = TrafficSource.PRISM_BROWSER,
                queryType = "SHORTS"
            )
            return emptyResponse
        }

        // Respect per-site Brave shield pause toggle
        if (pageHost != null && repository.isSiteShieldPaused(pageHost)) {
            return null
        }

        // Never block main frame document unless it's explicitly in Malware, Custom Blocklist, or YT Video Shield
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
            return emptyResponse
        }

        return null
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
                "https://prismshield.local/blocked",
                CosmeticFilterScripts.buildBlockedNoticeHtml(
                    badge = "PERMANENT FOCUS LOCK",
                    title = "YouTube Shorts Blocked",
                    message = "PrismShield permanently blocks YouTube Shorts so distraction reels never load."
                ),
                "text/html",
                "utf-8",
                null
            )
            return
        }

        if (repository.blockYtVideos.value && repository.blockEngine.isYouTubeVideoUrl(lower)) {
            onSiteBlockedItem(url, host.ifEmpty { "youtube.com" }, "YouTube Video Blocker (Toggle ON)")
            view?.loadDataWithBaseURL(
                "https://prismshield.local/blocked-video",
                CosmeticFilterScripts.buildBlockedNoticeHtml(
                    badge = "VIDEO SHIELD ON (PIN LOCKED)",
                    title = "YouTube Videos Blocked",
                    message = "YouTube Video Blocker is ON. Enter your 10-digit Focus PIN to turn it off."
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
