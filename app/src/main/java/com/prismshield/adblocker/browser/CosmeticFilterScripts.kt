package com.prismshield.adblocker.browser

import android.net.Uri
import com.prismshield.adblocker.data.BuiltInBlocklists

object CosmeticFilterScripts {

    /**
     * Strips Brave-style tracking query parameters (utm_*, fbclid, gclid, igshid, si, etc.)
     */
    fun stripTrackingParams(rawUrl: String): String {
        return try {
            val uri = Uri.parse(rawUrl)
            val queryNames = uri.queryParameterNames
            if (queryNames.isEmpty()) return rawUrl

            val hasTrackers = queryNames.any { name ->
                val lower = name.lowercase()
                lower in BuiltInBlocklists.TRACKING_QUERY_PARAMS || lower.startsWith("utm_")
            }
            if (!hasTrackers) return rawUrl

            val builder = uri.buildUpon().clearQuery()
            for (name in queryNames) {
                val lower = name.lowercase()
                if (lower !in BuiltInBlocklists.TRACKING_QUERY_PARAMS && !lower.startsWith("utm_")) {
                    for (value in uri.getQueryParameters(name)) {
                        builder.appendQueryParameter(name, value)
                    }
                }
            }
            builder.build().toString()
        } catch (_: Exception) {
            rawUrl
        }
    }

    fun upgradeToHttps(rawUrl: String): String {
        val lower = rawUrl.lowercase()
        if (!lower.startsWith("http://")) return rawUrl
        val host = lower.substringAfter("http://").substringBefore('/').substringBefore(':')
        if (host == "localhost" || host == "127.0.0.1" || host.startsWith("192.168.") || host.startsWith("10.")) {
            return rawUrl
        }
        return "https://" + rawUrl.substring(7)
    }

    /**
     * Builds the Brave-style cosmetic CSS + anti-popup + anti-fingerprint JS payload injected into pages.
     */
    fun buildShieldInjectionScript(
        cosmeticFiltering: Boolean,
        blockPopups: Boolean,
        antiFingerprint: Boolean
    ): String {
        val sb = StringBuilder()
        sb.append("(function(){ if(window.__prismShieldInjected) return; window.__prismShieldInjected = true;\n")

        if (cosmeticFiltering) {
            sb.append(
                """
                try {
                    const css = `
                        ins.adsbygoogle,
                        [id^="google_ads_"],
                        [id^="div-gpt-ad"],
                        [class*="ad-banner"],
                        [class*="ad_banner"],
                        [class*="sponsored-post"],
                        [data-ad-slot],
                        [data-ad-unit],
                        .taboola-container, #taboola-below-article-thumbnails,
                        .OUTBRAIN, [data-widget-id^="outbrain"],
                        ytd-ad-slot-renderer,
                        ytm-promoted-sparkles-web-renderer,
                        ytm-companion-ad-renderer,
                        .ytp-ad-module,
                        .ad-container, .adsbox, .ad-wrapper {
                            display: none !important;
                            visibility: hidden !important;
                            height: 0 !important;
                            min-height: 0 !important;
                            opacity: 0 !important;
                            pointer-events: none !important;
                        }
                    `;
                    const style = document.createElement('style');
                    style.id = 'prism-cosmetic-shield';
                    style.textContent = css;
                    (document.head || document.documentElement).appendChild(style);
                } catch(e) {}
                """.trimIndent()
            )
            sb.append('\n')
        }

        if (blockPopups) {
            sb.append(
                """
                try {
                    const origOpen = window.open;
                    window.open = function(url) {
                        if (!url || String(url).includes('ad') || String(url).includes('pop')) return null;
                        return origOpen.apply(this, arguments);
                    };
                    if (navigator.sendBeacon) {
                        const origBeacon = navigator.sendBeacon.bind(navigator);
                        navigator.sendBeacon = function(url, data) {
                            const u = String(url || '').toLowerCase();
                            if (u.includes('analytics') || u.includes('telemetry') || u.includes('pixel') || u.includes('doubleclick')) {
                                return true;
                            }
                            return origBeacon(url, data);
                        };
                    }
                } catch(e) {}
                """.trimIndent()
            )
            sb.append('\n')
        }

        if (antiFingerprint) {
            sb.append(
                """
                try {
                    const origToDataURL = HTMLCanvasElement.prototype.toDataURL;
                    HTMLCanvasElement.prototype.toDataURL = function() {
                        const ctx = this.getContext && this.getContext('2d');
                        if (ctx && this.width > 0 && this.height > 0) {
                            try {
                                const img = ctx.getImageData(0, 0, 1, 1);
                                img.data[0] = img.data[0] ^ 1;
                                ctx.putImageData(img, 0, 0);
                            } catch(_) {}
                        }
                        return origToDataURL.apply(this, arguments);
                    };
                    Object.defineProperty(navigator, 'doNotTrack', { get: () => '1', configurable: true });
                } catch(e) {}
                """.trimIndent()
            )
            sb.append('\n')
        }

        sb.append("})();")
        return sb.toString()
    }
}
