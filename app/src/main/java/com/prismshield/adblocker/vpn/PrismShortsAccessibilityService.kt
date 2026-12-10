package com.prismshield.adblocker.vpn

import android.accessibilityservice.AccessibilityService
import android.content.Intent
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.prismshield.adblocker.PrismShieldApp
import com.prismshield.adblocker.ui.MainActivity

/**
 * Multi-purpose Accessibility Guard:
 * 1) Enforces Per-App Screen Time Limits (immediately blocks exceeded apps until 3x PIN unlock)
 * 2) Auto-skips YouTube in-app video ads when "Auto-Skip YT Ads" is enabled
 * 3) Blocks YouTube Shorts or full YouTube in official YT app & mobile browsers
 */
class PrismShortsAccessibilityService : AccessibilityService() {

    private var lastNavActionAtMs = 0L
    private var lastSkipClickAtMs = 0L

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val repo = runCatching { PrismShieldApp.instance.repository }.getOrNull() ?: return
        val pkg = event?.packageName?.toString() ?: return
        if (pkg == packageName || pkg == "com.android.systemui") return

        val now = System.currentTimeMillis()

        // 0. Full Phone Screen Time Respawn Lock (prevents switching to ANY other app while locked)
        if (repo.screenTimeLockUntilMs.value > now) {
            if (now - lastNavActionAtMs > 600L) {
                lastNavActionAtMs = now
                PrismScreenLockOverlayService.start(this)
                runCatching {
                    val intent = Intent(this, MainActivity::class.java).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    }
                    startActivity(intent)
                }
            }
            return
        }

        // 1. Per-App Time Limit Enforcement across ALL installed apps
        val exceededRule = repo.findExceededRuleForPackage(pkg)
        if (exceededRule != null) {
            if (now - lastNavActionAtMs > 800L) {
                lastNavActionAtMs = now
                performGlobalAction(GLOBAL_ACTION_HOME)
                repo.triggerBlockedAppLock(exceededRule)
            }
            return
        }

        val root = rootInActiveWindow ?: return

        // 2. YouTube Guard (Block All YT, Block Shorts, Auto-Skip YT In-Video Ads)
        if (pkg == "com.google.android.youtube") {
            if (repo.blockYtVideos.value) {
                if (now - lastNavActionAtMs > 700L) {
                    lastNavActionAtMs = now
                    performGlobalAction(GLOBAL_ACTION_HOME)
                }
                return
            }
            if (repo.blockYtShorts.value && isInsideYouTubeShorts(root)) {
                if (now - lastNavActionAtMs > 700L) {
                    lastNavActionAtMs = now
                    performGlobalAction(GLOBAL_ACTION_BACK)
                }
                return
            }
            if (repo.autoSkipYtAds.value && now - lastSkipClickAtMs > 900L) {
                if (tryClickSkipAdButton(root)) {
                    lastSkipClickAtMs = now
                }
            }
        } else if (pkg == "com.android.chrome" || pkg == "com.brave.browser" || pkg == "org.mozilla.firefox") {
            val urlText = findUrlBarText(root)?.lowercase() ?: return
            if (now - lastNavActionAtMs < 700L) return
            if (repo.blockYtShorts.value && (urlText.contains("youtube.com/shorts") || urlText.contains("/shorts/"))) {
                lastNavActionAtMs = now
                performGlobalAction(GLOBAL_ACTION_BACK)
            } else if (repo.blockYtVideos.value && (urlText.contains("youtube.com") || urlText.contains("youtu.be"))) {
                lastNavActionAtMs = now
                performGlobalAction(GLOBAL_ACTION_BACK)
            }
        }
    }

    override fun onInterrupt() {
    }

    private fun tryClickSkipAdButton(root: AccessibilityNodeInfo): Boolean {
        val skipIds = listOf(
            "com.google.android.youtube:id/skip_ad_button",
            "com.google.android.youtube:id/skip_ad_button_container",
            "com.google.android.youtube:id/modern_skip_ad_button",
            "com.google.android.youtube:id/skip_ad_text"
        )
        for (id in skipIds) {
            val nodes = runCatching { root.findAccessibilityNodeInfosByViewId(id) }.getOrNull()
            val target = nodes?.firstOrNull { it.isVisibleToUser && it.isClickable }
                ?: nodes?.firstOrNull { it.isVisibleToUser }?.parent
            if (target != null && target.performAction(AccessibilityNodeInfo.ACTION_CLICK)) {
                return true
            }
        }
        val byText = runCatching { root.findAccessibilityNodeInfosByText("Skip") }.getOrNull().orEmpty()
        for (node in byText) {
            val txt = node.text?.toString()?.trim()?.lowercase().orEmpty()
            if (txt == "skip" || txt == "skip ad" || txt == "skip ads") {
                val clickTarget = if (node.isClickable) node else node.parent
                if (clickTarget != null && clickTarget.isVisibleToUser &&
                    clickTarget.performAction(AccessibilityNodeInfo.ACTION_CLICK)
                ) {
                    return true
                }
            }
        }
        return false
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
