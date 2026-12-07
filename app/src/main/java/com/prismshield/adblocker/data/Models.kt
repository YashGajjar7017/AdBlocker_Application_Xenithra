package com.prismshield.adblocker.data

enum class RuleAction {
    BLOCK,
    ALLOW
}

enum class RuleCategory(val label: String, val description: String) {
    ADS("Ads & Banners", "Ad networks, popups, promoted placements & video ads"),
    TRACKERS("Trackers & Telemetry", "Cross-app analytics, pixels & behavioral profiling"),
    MALWARE("Malware & Phishing", "Scams, cryptojacking, malicious redirects & spyware"),
    OEM_TELEMETRY("Device Telemetry", "Phone OEM diagnostics, smart TV & OS tracking"),
    SOCIAL("Social Widgets", "Embedded social trackers, share buttons & widgets"),
    ADULT_FOCUS("Focus & Adult Shield", "Adult sites, gambling & high-distraction domains"),
    CUSTOM("Custom List", "User-added and edited domains")
}

enum class ShieldLevel(val label: String, val subtitle: String) {
    STANDARD("Standard", "Blocks major ads, popups & known trackers"),
    AGGRESSIVE("Aggressive", "Brave-like strict blocking: ads, CNAME trackers & telemetry"),
    STRICT("Maximum", "Zero-tolerance shield: aggressive + heuristics & social trackers")
}

data class DomainRule(
    val id: String,
    val domain: String,
    val action: RuleAction = RuleAction.BLOCK,
    val category: RuleCategory = RuleCategory.CUSTOM,
    val enabled: Boolean = true,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

data class DnsProvider(
    val id: String,
    val name: String,
    val ipv4: String,
    val ipv6: String,
    val dohUrl: String,
    val tagline: String
) {
    companion object {
        val PRESETS = listOf(
            DnsProvider(
                id = "cloudflare",
                name = "Cloudflare 1.1.1.1",
                ipv4 = "1.1.1.1",
                ipv6 = "2606:4700:4700::1111",
                dohUrl = "https://1.1.1.1/dns-query",
                tagline = "Fastest global anycast DNS with DoH"
            ),
            DnsProvider(
                id = "adguard",
                name = "AdGuard DNS",
                ipv4 = "94.140.14.14",
                ipv6 = "2a10:50c0::ad1:ff",
                dohUrl = "https://dns.adguard-dns.com/dns-query",
                tagline = "Upstream ad & tracker filtering layer"
            ),
            DnsProvider(
                id = "quad9",
                name = "Quad9 Security",
                ipv4 = "9.9.9.9",
                ipv6 = "2620:fe::fe",
                dohUrl = "https://dns.quad9.net/dns-query",
                tagline = "Threat-intel malware & phishing protection"
            ),
            DnsProvider(
                id = "mullvad",
                name = "Mullvad Adblock",
                ipv4 = "194.242.2.4",
                ipv6 = "2a07:e340::4",
                dohUrl = "https://adblock.dns.mullvad.net/dns-query",
                tagline = "Privacy-first no-logs DNS with adblocking"
            ),
            DnsProvider(
                id = "google",
                name = "Google Public DNS",
                ipv4 = "8.8.8.8",
                ipv6 = "2001:4860:4860::8888",
                dohUrl = "https://dns.google/dns-query",
                tagline = "High-availability global DNS"
            )
        )
    }
}

enum class TrafficDecision {
    BLOCKED,
    ALLOWED,
    CACHED,
    WHITELISTED
}

enum class TrafficSource {
    VPN_DNS,
    PRISM_BROWSER
}

data class TrafficLogEntry(
    val id: Long,
    val timestamp: Long,
    val domain: String,
    val decision: TrafficDecision,
    val reason: String,
    val latencyMs: Int,
    val source: TrafficSource,
    val queryType: String = "A"
)

data class ProtectionStats(
    val totalQueries: Long = 0L,
    val blockedCount: Long = 0L,
    val blockedToday: Long = 0L,
    val cachedCount: Long = 0L,
    val estimatedBytesSaved: Long = 0L,
    val hourlyBuckets: List<Int> = List(24) { 0 },
    val topBlockedDomains: Map<String, Int> = emptyMap()
)

data class RemoteFilterSource(
    val id: String,
    val name: String,
    val url: String,
    val description: String,
    val category: RuleCategory
) {
    companion object {
        val PRESETS = listOf(
            RemoteFilterSource(
                id = "stevenblack",
                name = "StevenBlack Unified Hosts",
                url = "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts",
                description = "Popular unified adware + malware hosts (~130k domains)",
                category = RuleCategory.ADS
            ),
            RemoteFilterSource(
                id = "oisd_small",
                name = "OISD Small Blocklist",
                url = "https://small.oisd.nl/domainswild2",
                description = "Balanced low-breakage ads & trackers list",
                category = RuleCategory.ADS
            ),
            RemoteFilterSource(
                id = "adguard_dns",
                name = "AdGuard Simplified Domain Names",
                url = "https://adguardteam.github.io/AdGuardSDNSFilter/Filters/filter.txt",
                description = "Brave/AdGuard style domain filter rules",
                category = RuleCategory.TRACKERS
            ),
            RemoteFilterSource(
                id = "hagezi_light",
                name = "HaGeZi Multi Light",
                url = "https://cdn.jsdelivr.net/gh/hagezi/dns-blocklists@latest/domains/light.txt",
                description = "Clean protection against ads, telemetry & phishing",
                category = RuleCategory.MALWARE
            )
        )
    }
}

data class AppBypassItem(
    val packageName: String,
    val appName: String,
    val isBypassed: Boolean
)
