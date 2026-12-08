package com.prismshield.adblocker.data

import java.util.concurrent.atomic.AtomicReference

/**
 * High-speed, lock-free snapshot-based domain & URL blocking engine.
 *
 * Evaluation precedence (same as Brave Shields & AdGuard):
 * 1. Custom ALLOW (whitelist) rules (exact or parent-domain match)
 * 2. Custom BLOCK rules (exact, parent-domain, or *.wildcard match)
 * 3. Enabled Built-in Category blocklists (exact or subdomain match)
 * 4. Heuristic subdomain/URL checks (in AGGRESSIVE or STRICT shield levels)
 */
class BlockEngine {

    data class MatchResult(
        val isBlocked: Boolean,
        val isWhitelisted: Boolean = false,
        val reason: String = "Allowed",
        val matchedRule: String? = null
    )

    private data class Snapshot(
        val customAllowExact: Set<String>,
        val customAllowWildcard: Set<String>,
        val customBlockExact: Set<String>,
        val customBlockWildcard: Set<String>,
        val enabledCategories: Set<RuleCategory>,
        val shieldLevel: ShieldLevel,
        val blockYtVideos: Boolean,
        val blockYtShorts: Boolean,
        val bundled500kEnabled: Boolean
    )

    private val bundledSetRef = AtomicReference<PackedSortedDomainSet?>(null)
    private val adsDomainListSetRef = AtomicReference<PackedSortedDomainSet?>(null)
    private val adUrlPatternsRef = AtomicReference<List<String>>(emptyList())
    private val serviceMonitorRef = AtomicReference<ServiceMonitorEngine?>(null)
    private val firewallEngineRef = AtomicReference<FirewallEngine?>(null)

    private val snapshotRef = AtomicReference(
        Snapshot(
            customAllowExact = emptySet(),
            customAllowWildcard = emptySet(),
            customBlockExact = emptySet(),
            customBlockWildcard = emptySet(),
            enabledCategories = setOf(
                RuleCategory.ADS,
                RuleCategory.TRACKERS,
                RuleCategory.MALWARE,
                RuleCategory.OEM_TELEMETRY
            ),
            shieldLevel = ShieldLevel.AGGRESSIVE,
            blockYtVideos = false,
            blockYtShorts = false,
            bundled500kEnabled = true
        )
    )

    fun setBundledDomainSet(set: PackedSortedDomainSet?) {
        bundledSetRef.set(set)
    }

    fun setAdsDomainListSet(set: PackedSortedDomainSet?) {
        adsDomainListSetRef.set(set)
    }

    fun setAdUrlPatterns(patterns: List<String>) {
        adUrlPatternsRef.set(patterns)
    }

    fun attachServiceMonitor(monitor: ServiceMonitorEngine?) {
        serviceMonitorRef.set(monitor)
    }

    fun attachFirewallEngine(firewall: FirewallEngine?) {
        firewallEngineRef.set(firewall)
    }

    fun updateConfiguration(
        customRules: List<DomainRule>,
        enabledCategories: Set<RuleCategory>,
        shieldLevel: ShieldLevel,
        blockYtVideos: Boolean = false,
        blockYtShorts: Boolean = false,
        bundled500kEnabled: Boolean = true
    ) {
        val allowExact = HashSet<String>()
        val allowWildcard = HashSet<String>()
        val blockExact = HashSet<String>()
        val blockWildcard = HashSet<String>()

        for (rule in customRules) {
            if (!rule.enabled) continue
            val clean = rule.domain.trim().trimEnd('.').lowercase()
            if (clean.isEmpty()) continue

            if (clean.startsWith("*.")) {
                val base = clean.removePrefix("*.")
                if (rule.action == RuleAction.ALLOW) allowWildcard.add(base) else blockWildcard.add(base)
            } else {
                if (rule.action == RuleAction.ALLOW) allowExact.add(clean) else blockExact.add(clean)
            }
        }

        snapshotRef.set(
            Snapshot(
                customAllowExact = allowExact,
                customAllowWildcard = allowWildcard,
                customBlockExact = blockExact,
                customBlockWildcard = blockWildcard,
                enabledCategories = enabledCategories.toSet(),
                shieldLevel = shieldLevel,
                blockYtVideos = blockYtVideos,
                blockYtShorts = blockYtShorts,
                bundled500kEnabled = bundled500kEnabled
            )
        )
    }

    /**
     * Evaluates a domain name (e.g. "pagead2.googlesyndication.com") in O(label_count) time.
     */
    fun evaluateDomain(rawDomain: String): MatchResult {
        val domain = rawDomain.trim().trimEnd('.').lowercase()
        if (domain.isEmpty()) return MatchResult(isBlocked = false)

        val snap = snapshotRef.get()

        // 0. Always-On AdsDomainList Network Blocklist (permanent across all networks)
        adsDomainListSetRef.get()?.findMatchingSuffix(domain)?.let { matched ->
            return MatchResult(
                isBlocked = true,
                reason = "AdsDomainList (Always-On)",
                matchedRule = matched
            )
        }

        // 1. Check Custom Allowlist (exact or wildcard parent match)
        if (snap.customAllowExact.contains(domain)) {
            return MatchResult(
                isBlocked = false,
                isWhitelisted = true,
                reason = "Whitelisted (exact)",
                matchedRule = domain
            )
        }
        findMatchingSuffix(domain, snap.customAllowWildcard)?.let { parent ->
            return MatchResult(
                isBlocked = false,
                isWhitelisted = true,
                reason = "Whitelisted (*.$parent)",
                matchedRule = "*.$parent"
            )
        }
        // Also treat exact allow entries as covering subdomains if user added "example.com"
        findMatchingSuffix(domain, snap.customAllowExact)?.let { parent ->
            return MatchResult(
                isBlocked = false,
                isWhitelisted = true,
                reason = "Whitelisted ($parent)",
                matchedRule = parent
            )
        }

        // 2. Check Custom Blocklist (exact + subdomain + wildcard)
        if (snap.customBlockExact.contains(domain)) {
            return MatchResult(
                isBlocked = true,
                reason = "Custom Blocklist",
                matchedRule = domain
            )
        }
        findMatchingSuffix(domain, snap.customBlockExact)?.let { parent ->
            return MatchResult(
                isBlocked = true,
                reason = "Custom Blocklist ($parent)",
                matchedRule = parent
            )
        }
        findMatchingSuffix(domain, snap.customBlockWildcard)?.let { parent ->
            return MatchResult(
                isBlocked = true,
                reason = "Custom Wildcard (*.$parent)",
                matchedRule = "*.$parent"
            )
        }

        // 2b. YouTube Video Blocker toggle (blocks system-wide YouTube video domains when armed)
        if (snap.blockYtVideos) {
            findMatchingSuffix(domain, BuiltInBlocklists.YOUTUBE_VIDEO_DOMAINS)?.let { matched ->
                return MatchResult(
                    isBlocked = true,
                    reason = "YouTube Video Blocker (Toggle ON)",
                    matchedRule = matched
                )
            }
        }

        // 2c. User Microservice Watch Rules (Observe & Block mode)
        serviceMonitorRef.get()?.findBlockingRule(domain)?.let { rule ->
            return MatchResult(
                isBlocked = true,
                reason = "Service Block: ${rule.name}",
                matchedRule = rule.patterns.firstOrNull()
            )
        }

        // 3. Check Enabled Built-in Category Packs (exact + parent suffix match)
        for (category in snap.enabledCategories) {
            if (category == RuleCategory.CUSTOM) continue
            val set = BuiltInBlocklists.getBuiltInDomainsFor(category)
            findMatchingSuffix(domain, set)?.let { matched ->
                return MatchResult(
                    isBlocked = true,
                    reason = category.label,
                    matchedRule = matched
                )
            }
        }

        // 3b. Check Bundled 500k (5 Lakh) Packed Adblock Set
        if (snap.bundled500kEnabled) {
            bundledSetRef.get()?.findMatchingSuffix(domain)?.let { matched ->
                return MatchResult(
                    isBlocked = true,
                    reason = "5L Mega Blocklist",
                    matchedRule = matched
                )
            }
        }

        // 4. Aggressive / Strict Brave-style heuristic prefix check
        if (snap.shieldLevel == ShieldLevel.AGGRESSIVE || snap.shieldLevel == ShieldLevel.STRICT) {
            for (prefix in BuiltInBlocklists.HEURISTIC_AD_SUBDOMAIN_PREFIXES) {
                if (domain.startsWith(prefix)) {
                    // Only trigger heuristic on subdomains (e.g. ads.site.com, not ads.com)
                    val rest = domain.removePrefix(prefix)
                    if (rest.contains('.')) {
                        return MatchResult(
                            isBlocked = true,
                            reason = "Brave Heuristic (${prefix.trimEnd('.')})",
                            matchedRule = "$prefix*"
                        )
                    }
                }
            }
        }

        if (snap.shieldLevel == ShieldLevel.STRICT) {
            if (domain.contains("adserver") || domain.contains("doubleclick") ||
                domain.contains("telemetry") || domain.contains("adtrack")
            ) {
                return MatchResult(
                    isBlocked = true,
                    reason = "Strict Keyword Shield",
                    matchedRule = domain
                )
            }
        }

        // 5. Global Firewall Rules (Risky TLD / Dynamic DNS / Lockdown Mode)
        firewallEngineRef.get()?.evaluateDomainAgainstFirewall(domain)?.let { fwReason ->
            return MatchResult(
                isBlocked = true,
                reason = fwReason,
                matchedRule = domain
            )
        }

        return MatchResult(isBlocked = false, reason = "Allowed")
    }

    /**
     * Evaluates a full HTTP/HTTPS request URL (used by the Brave-style Prism Browser).
     */
    fun evaluateUrl(rawUrl: String, pageHost: String? = null): MatchResult {
        val lowerUrl = rawUrl.lowercase()
        val host = extractHost(lowerUrl) ?: return MatchResult(isBlocked = false)

        val snap = snapshotRef.get()
        if (snap.blockYtShorts && isYouTubeShortsUrl(lowerUrl)) {
            return MatchResult(
                isBlocked = true,
                reason = "YouTube Shorts Shield (Toggle ON)",
                matchedRule = "yt-shorts"
            )
        }

        if (snap.blockYtVideos && isYouTubeVideoUrl(lowerUrl)) {
            return MatchResult(
                isBlocked = true,
                reason = "YouTube Video Blocker (Toggle ON)",
                matchedRule = "yt-video-shield"
            )
        }

        // If the user explicitly whitelisted the page site itself, respect per-domain allow
        if (!pageHost.isNullOrBlank()) {
            val pageCheck = evaluateDomain(pageHost)
            if (pageCheck.isWhitelisted) {
                return MatchResult(isBlocked = false, isWhitelisted = true, reason = "Site Shield Paused")
            }
        }

        val domainMatch = evaluateDomain(host)
        if (domainMatch.isBlocked || domainMatch.isWhitelisted) {
            return domainMatch
        }

        if (snap.shieldLevel != ShieldLevel.STANDARD) {
            for (pattern in BuiltInBlocklists.BRAVE_URL_AD_PATTERNS) {
                if (lowerUrl.contains(pattern)) {
                    return MatchResult(
                        isBlocked = true,
                        reason = "Ad URL Rule ($pattern)",
                        matchedRule = pattern
                    )
                }
            }
            val dumpedPatterns = adUrlPatternsRef.get()
            for (pattern in dumpedPatterns) {
                if (lowerUrl.contains(pattern)) {
                    return MatchResult(
                        isBlocked = true,
                        reason = "EasyList URL Rule",
                        matchedRule = pattern
                    )
                }
            }
        }

        return MatchResult(isBlocked = false, reason = "Allowed")
    }

    fun isYouTubeShortsUrl(lowerUrl: String): Boolean {
        return BuiltInBlocklists.YOUTUBE_SHORTS_URL_PATTERNS.any { lowerUrl.contains(it) }
    }

    fun isYouTubeVideoUrl(lowerUrl: String): Boolean {
        return BuiltInBlocklists.YOUTUBE_VIDEO_URL_PATTERNS.any { lowerUrl.contains(it) }
    }

    fun getTotalActiveBuiltinCount(): Int {
        val snap = snapshotRef.get()
        val categoryCount = snap.enabledCategories.sumOf { BuiltInBlocklists.getBuiltInDomainsFor(it).size }
        val megaCount = if (snap.bundled500kEnabled) bundledSetRef.get()?.size ?: 0 else 0
        val adsFolderCount = adsDomainListSetRef.get()?.size ?: 0
        return categoryCount + megaCount + adsFolderCount
    }

    private fun extractHost(lowerUrl: String): String? {
        if (!lowerUrl.startsWith("http://") && !lowerUrl.startsWith("https://")) return null
        val withoutScheme = lowerUrl.substringAfter("://")
        return withoutScheme.substringBefore('/')
            .substringBefore('?')
            .substringBefore('#')
            .substringBefore(':')
            .takeIf { it.isNotEmpty() }
    }

    /**
     * Checks `domain` and every parent domain suffix (e.g. a.b.c.com -> b.c.com -> c.com)
     * against [set]. Returns the matching entry or null.
     */
    private fun findMatchingSuffix(domain: String, set: Set<String>): String? {
        if (set.isEmpty()) return null
        if (set.contains(domain)) return domain
        var idx = domain.indexOf('.')
        while (idx != -1 && idx + 1 < domain.length) {
            val suffix = domain.substring(idx + 1)
            if (set.contains(suffix)) {
                return suffix
            }
            idx = domain.indexOf('.', idx + 1)
        }
        return null
    }
}
