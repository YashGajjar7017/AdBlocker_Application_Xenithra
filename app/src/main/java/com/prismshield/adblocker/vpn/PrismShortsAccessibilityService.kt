package com.prismshield.adblocker.vpn

import android.accessibilityservice.AccessibilityService
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.prismshield.adblocker.PrismShieldApp

/**
 * Watches the official YouTube app and mobile browsers when the user enables
 * the "Block YT Shorts" toggle, automatically exiting any Shorts player view
 * while leaving regular YouTube videos untouched.
 */
class PrismShortsAccessibilityService : AccessibilityService() {

    private var lastActionAtMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val repo = runCatching { PrismShieldApp.instance.repository }.getOrNull() ?: return
        if (!repo.blockYtShorts.value && !repo.blockYtVideos.value) return

        val pkg = event?.packageName?.toString() ?: return
        val root = rootInActiveWindow ?: return

        val now = System.currentTimeMillis()
        if (now - lastActionAtMs < 700L) return

        if (pkg == "com.google.android.youtube") {
            if (repo.blockYtVideos.value) {
                lastActionAtMs = now
                performGlobalAction(GLOBAL_ACTION_HOME)
                return
            }
            if (repo.blockYtShorts.value && isInsideYouTubeShorts(root)) {
                lastActionAtMs = now
                performGlobalAction(GLOBAL_ACTION_BACK)
                return
            }
        } else if (pkg == "com.android.chrome" || pkg == "com.brave.browser" || pkg == "org.mozilla.firefox") {
            val urlText = findUrlBarText(root)?.lowercase() ?: return
            if (repo.blockYtShorts.value && (urlText.contains("youtube.com/shorts") || urlText.contains("/shorts/"))) {
                lastActionAtMs = now
                performGlobalAction(GLOBAL_ACTION_BACK)
            } else if (repo.blockYtVideos.value && (urlText.contains("youtube.com") || urlText.contains("youtu.be"))) {
                lastActionAtMs = now
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        }
    }

    override fun onInterrupt() {
    }

    private fun isInsideYouTubeShorts(root: AccessibilityNodeInfo): Boolean {
        val shortsViewIds = listOf(
            "com.google.android.youtube:id/reel_watch_player",
            "com.google.android.youtube:id/reel_recycler",
            "com.google.android.youtube:id/reel_player_page_container",
            "com.google.android.youtube:id/shorts_video_container",
            "com.google.android.youtube:id/reel_progress_bar",
            "com.google.android.youtube:id/reel_vod_player"
        )
        for (viewId in shortsViewIds) {
            val found = runCatching { root.findAccessibilityNodeInfosByViewId(viewId) }.getOrNull()
            if (!found.isNullOrEmpty()) return true
        }
        return false
    }

    private fun findUrlBarText(root: AccessibilityNodeInfo): String? {
        val urlIds = listOf(
            "com.android.chrome:id/url_bar",
            "com.brave.browser:id/url_bar",
            "org.mozilla.firefox:id/mozac_browser_toolbar_url_view"
        )
        for (id in urlIds) {
            val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(id) }.getOrNull()
            val text = nodes?.firstOrNull()?.text?.toString()
            if (!text.isNullOrBlank()) return text
        }
        return null
    }
}
