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
     * Builds the Brave-style cosmetic CSS + anti-popup + anti-fingerprint + permanent YT Shorts
     * (+ optional YT Video blocker) JS payload injected into pages.
     */
    fun buildShieldInjectionScript(
        cosmeticFiltering: Boolean,
        blockPopups: Boolean,
        antiFingerprint: Boolean,
        blockYtVideos: Boolean = false
    ): String {
        val sb = StringBuilder()
        sb.append("(function(){\n")
        sb.append("window.__prismBlockYtVideos = ${blockYtVideos};\n")

        // Dynamic YouTube Video Blocker state update + immediate enforcement (re-entrant)
        sb.append(
            """
            window.__prismEnforceYtVideo = function() {
                try {
                    if (!window.__prismBlockYtVideos) return;
                    const host = (location.hostname || '').toLowerCase();
                    if (!host.includes('youtube.com') && !host.includes('youtu.be') && !host.includes('youtube-nocookie.com')) return;

                    // Pause and strip any playing <video> or <audio> elements
                    document.querySelectorAll('video, audio').forEach(m => {
                        try {
                            m.pause();
                            m.muted = true;
                            m.removeAttribute('src');
                            m.srcObject = null;
                            m.load();
                        } catch(_) {}
                    });

                    const path = (location.pathname || '').toLowerCase();
                    if (path.startsWith('/watch') || path.startsWith('/embed') || path.startsWith('/live') || host === 'youtu.be') {
                        document.documentElement.innerHTML = `<body style="margin:0;background:#050711;color:#f6f8ff;font-family:sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;text-align:center;padding:24px;">
                            <div style="background:rgba(255,255,255,0.08);border:1px solid rgba(241,91,181,0.55);border-radius:24px;padding:28px;max-width:360px;">
                                <div style="color:#f15bb5;font-weight:800;font-size:12px;letter-spacing:1.4px;">VIDEO SHIELD ACTIVE (PIN LOCKED)</div>
                                <h2 style="margin:10px 0 8px;">YouTube Videos Blocked</h2>
                                <p style="color:#a8b3cf;font-size:13px;line-height:1.5;">YouTube Video Blocker is ON. Enter your 10-digit PIN to turn it off.</p>
                                <button onclick="history.back()" style="margin-top:14px;background:linear-gradient(90deg,#f15bb5,#9b5de5);border:none;color:#fff;font-weight:700;padding:10px 18px;border-radius:14px;">Go Back</button>
                            </div>
                        </body>`;
                    }
                } catch(e) {}
            };
            window.__prismEnforceYtVideo();
            """.trimIndent()
        )
        sb.append('\n')

        sb.append("if(window.__prismShieldInjected) return; window.__prismShieldInjected = true;\n")

        // Hook HTMLMediaElement.play + fetch + XMLHttpRequest + History API once per page
        sb.append(
            """
            try {
                const origPlay = HTMLMediaElement.prototype.play;
                HTMLMediaElement.prototype.play = function() {
                    const host = (location.hostname || '').toLowerCase();
                    const isYt = host.includes('youtube.com') || host.includes('youtu.be') || host.includes('youtube-nocookie.com');
                    if (window.__prismBlockYtVideos && isYt) {
                        try { this.pause(); this.removeAttribute('src'); } catch(_) {}
                        window.__prismEnforceYtVideo();
                        return Promise.reject(new DOMException('Blocked by PrismShield Video Lock', 'NotAllowedError'));
                    }
                    return origPlay.apply(this, arguments);
                };

                const origFetch = window.fetch;
                if (origFetch) {
                    window.fetch = function(input) {
                        const u = (typeof input === 'string' ? input : (input && input.url) || '').toLowerCase();
                        if (u.includes('/youtubei/v1/reel/') || (window.__prismBlockYtVideos && (u.includes('/youtubei/v1/player') || u.includes('googlevideo.com')))) {
                            return Promise.reject(new Error('Blocked by PrismShield'));
                        }
                        return origFetch.apply(this, arguments);
                    };
                }

                ['pushState', 'replaceState'].forEach(fn => {
                    const orig = history[fn];
                    history[fn] = function() {
                        const res = orig.apply(this, arguments);
                        setTimeout(() => {
                            if (window.__prismPurgeShorts) window.__prismPurgeShorts();
                            if (window.__prismEnforceYtVideo) window.__prismEnforceYtVideo();
                        }, 10);
                        return res;
                    };
                });
            } catch(e) {}
            """.trimIndent()
        )
        sb.append('\n')

        // Permanent YouTube Shorts Blocker (CSS + MutationObserver + SPA URL guard)
        sb.append(
            """
            try {
                const ytShortsCss = `
                    ytd-reel-shelf-renderer,
                    ytm-reel-shelf-renderer,
                    ytd-rich-shelf-renderer[is-shorts],
                    ytm-rich-section-renderer:has(a[href*="/shorts/"]),
                    ytm-pivot-bar-item-renderer:has(.pivot-shorts),
                    ytd-mini-guide-entry-renderer[aria-label="Shorts"],
                    ytd-guide-entry-renderer:has(a[title="Shorts"]),
                    a[href^="/shorts/"],
                    a[href*="youtube.com/shorts/"],
                    [is-shorts],
                    reel-item-wrapper,
                    ytm-shorts-lockup-view-model,
                    ytm-shorts-lockup-view-model-v2 {
                        display: none !important;
                        visibility: hidden !important;
                        height: 0 !important;
                        max-height: 0 !important;
                        overflow: hidden !important;
                        pointer-events: none !important;
                    }
                `;
                const ytStyle = document.createElement('style');
                ytStyle.id = 'prism-yt-shorts-permanent';
                ytStyle.textContent = ytShortsCss;
                (document.head || document.documentElement).appendChild(ytStyle);

                const purgeShorts = () => {
                    try {
                        if (location.hostname.includes('youtube.com') && location.pathname.startsWith('/shorts')) {
                            document.documentElement.innerHTML = `<body style="margin:0;background:#050711;color:#f6f8ff;font-family:sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;text-align:center;padding:24px;">
                                <div style="background:rgba(255,255,255,0.08);border:1px solid rgba(0,245,212,0.45);border-radius:24px;padding:28px;max-width:360px;">
                                    <div style="color:#00f5d4;font-weight:800;font-size:12px;letter-spacing:1.4px;">PERMANENT FOCUS LOCK</div>
                                    <h2 style="margin:10px 0 8px;">YouTube Shorts Blocked</h2>
                                    <p style="color:#a8b3cf;font-size:13px;line-height:1.5;">PrismShield permanently blocks YouTube Shorts to protect your focus.</p>
                                    <button onclick="history.back()" style="margin-top:14px;background:linear-gradient(90deg,#00f5d4,#9b5de5);border:none;color:#050711;font-weight:700;padding:10px 18px;border-radius:14px;">Go Back</button>
                                </div>
                            </body>`;
                            return;
                        }
                        document.querySelectorAll('ytm-pivot-bar-item-renderer, ytd-guide-entry-renderer, ytd-mini-guide-entry-renderer').forEach(el => {
                            const txt = (el.innerText || el.getAttribute('aria-label') || '').trim().toLowerCase();
                            if (txt === 'shorts' || txt.includes('shorts')) {
                                el.style.setProperty('display', 'none', 'important');
                            }
                        });
                        document.querySelectorAll('a[href*="/shorts/"]').forEach(a => {
                            const card = a.closest('ytm-video-with-context-renderer, ytd-rich-item-renderer, ytd-grid-video-renderer, ytd-compact-video-renderer');
                            if (card) card.style.setProperty('display', 'none', 'important');
                        });
                    } catch(_) {}
                };
                window.__prismPurgeShorts = purgeShorts;
                purgeShorts();
                const obs = new MutationObserver(() => {
                    purgeShorts();
                    if (window.__prismEnforceYtVideo) window.__prismEnforceYtVideo();
                });
                obs.observe(document.documentElement, { childList: true, subtree: true });
                window.addEventListener('yt-navigate-start', () => { purgeShorts(); if (window.__prismEnforceYtVideo) window.__prismEnforceYtVideo(); });
                window.addEventListener('yt-navigate-finish', () => { purgeShorts(); if (window.__prismEnforceYtVideo) window.__prismEnforceYtVideo(); });
                window.addEventListener('popstate', () => { purgeShorts(); if (window.__prismEnforceYtVideo) window.__prismEnforceYtVideo(); });
            } catch(e) {}
            """.trimIndent()
        )
        sb.append('\n')

        if (cosmeticFiltering) {
            sb.append(
                """
                try {
                    const css = `
                        ins.adsbygoogle,
                        iframe[src*="doubleclick"],
                        iframe[src*="googlesyndication"],
                        iframe[src*="adnxs"],
                        iframe[src*="taboola"],
                        iframe[src*="outbrain"],
                        iframe[id^="google_ads"],
                        [id^="google_ads_"],
                        [id^="div-gpt-ad"],
                        [data-ad-slot],
                        [data-ad-unit],
                        [data-google-query-id],
                        [data-text-ad],
                        [aria-label="Ads"],
                        #tads, #tadsb, #bottomads,
                        .commercial-unit-desktop-top,
                        .pla-unit,
                        [class*="ad-banner"],
                        [class*="ad_banner"],
                        [class*="ad-container"],
                        [class*="ad-wrapper"],
                        [class*="sticky-ad"],
                        [id*="sticky-ad"],
                        [class*="sponsored-post"],
                        .advertisement, .ad-slot, .adsbox,
                        .taboola-container, #taboola-below-article-thumbnails,
                        .OUTBRAIN, [data-widget-id^="outbrain"],
                        amp-ad, amp-embed, amp-sticky-ad,
                        ytd-ad-slot-renderer,
                        ytm-promoted-sparkles-web-renderer,
                        ytm-companion-ad-renderer,
                        .ytp-ad-module {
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

    fun buildBlockedNoticeHtml(badge: String, title: String, message: String): String {
        return """
            <!DOCTYPE html>
            <html>
            <head>
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <style>
                body {
                  margin: 0;
                  min-height: 100vh;
                  display: flex;
                  align-items: center;
                  justify-content: center;
                  background: radial-gradient(circle at 20% 20%, rgba(10,132,255,0.16), transparent 50%),
                              #0B0D12;
                  color: #F4F6FA;
                  font-family: -apple-system, BlinkMacSystemFont, "Inter", sans-serif;
                  padding: 24px;
                }
                .card {
                  max-width: 380px;
                  width: 100%;
                  background: rgba(24,28,38,0.88);
                  border: 1px solid rgba(255,255,255,0.12);
                  border-radius: 22px;
                  padding: 28px 24px;
                  text-align: center;
                  box-shadow: 0 20px 60px rgba(0,0,0,0.55);
                }
                .badge {
                  display: inline-block;
                  padding: 5px 12px;
                  border-radius: 999px;
                  font-size: 11px;
                  font-weight: 700;
                  letter-spacing: 0.8px;
                  color: #0A84FF;
                  background: rgba(10,132,255,0.14);
                  border: 1px solid rgba(10,132,255,0.35);
                }
                h1 { font-size: 21px; margin: 14px 0 8px; }
                p { font-size: 13px; color: #8E95A5; line-height: 1.55; margin: 0 0 18px; }
                button {
                  background: #0A84FF;
                  color: #FFFFFF;
                  border: none;
                  border-radius: 12px;
                  padding: 11px 20px;
                  font-weight: 600;
                  font-size: 13px;
                }
              </style>
            </head>
            <body>
              <div class="card">
                <div class="badge">$badge</div>
                <h1>$title</h1>
                <p>$message</p>
                <button onclick="history.back()">Go Back</button>
              </div>
            </body>
            </html>
        """.trimIndent()
    }
}
