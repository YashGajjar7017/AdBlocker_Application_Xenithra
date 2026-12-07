package com.prismshield.adblocker.data

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

/**
 * Dedicated real-time traffic monitoring microservice.
 *
 * Observes every DNS and Browser request asynchronously via a lock-free Channel,
 * groups traffic into auto-discovered vendor services, evaluates user-defined
 * Service Watch Rules (Observe Only / Observe & Block / Paused), and supports a
 * "Block All Services" mode.
 */
class ServiceMonitorEngine(
    private val onPersistRules: (List<ServiceWatchRule>) -> Unit = {},
    private val onSyncBlockEngine: () -> Unit = {}
) {

    data class ObservedEvent(
        val domain: String,
        val wasBlocked: Boolean,
        val timestamp: Long = System.currentTimeMillis()
    )

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val eventChannel = Channel<ObservedEvent>(capacity = 2048)

    private val _serviceRules = MutableStateFlow<List<ServiceWatchRule>>(emptyList())
    val serviceRules: StateFlow<List<ServiceWatchRule>> = _serviceRules.asStateFlow()

    private val _discoveredServices = MutableStateFlow<List<DiscoveredService>>(emptyList())
    val discoveredServices: StateFlow<List<DiscoveredService>> = _discoveredServices.asStateFlow()

    private val _telemetry = MutableStateFlow(MonitorTelemetry())
    val telemetry: StateFlow<MonitorTelemetry> = _telemetry.asStateFlow()

    private val rulesSnapshot = AtomicReference<List<ServiceWatchRule>>(emptyList())
    private val blockAllRef = AtomicReference(false)

    private data class MutableDiscovered(
        var totalHits: Long = 0,
        var blockedHits: Long = 0,
        var allowedHits: Long = 0,
        var lastSeenAt: Long = 0,
        val subdomains: LinkedHashSet<String> = LinkedHashSet()
    )

    private val discoveredMap = ConcurrentHashMap<String, MutableDiscovered>()
    private var lastDiscoveredEmitMs = 0L

    init {
        scope.launch {
            for (event in eventChannel) {
                processEvent(event)
            }
        }
    }

    fun loadInitial(rules: List<ServiceWatchRule>, blockAllServices: Boolean) {
        _serviceRules.value = rules
        rulesSnapshot.set(rules)
        blockAllRef.set(blockAllServices)
        _telemetry.value = _telemetry.value.copy(blockAllServices = blockAllServices)
        onSyncBlockEngine()
    }

    fun enqueueObservation(domain: String, wasBlocked: Boolean) {
        eventChannel.trySend(ObservedEvent(domain = domain.lowercase(), wasBlocked = wasBlocked))
    }

    /**
     * Synchronous fast-path check called by BlockEngine for every domain/URL.
     * Returns the matching blocking ServiceWatchRule if it should block, or null otherwise.
     */
    fun findBlockingRule(rawDomain: String): ServiceWatchRule? {
        val domain = rawDomain.trim().trimEnd('.').lowercase()
        if (domain.isEmpty()) return null
        val rules = rulesSnapshot.get()
        val blockAll = blockAllRef.get()

        for (rule in rules) {
            if (rule.mode == ServiceWatchMode.PAUSED) continue
            if (matchesAnyPattern(domain, rule.patterns)) {
                if (rule.mode == ServiceWatchMode.OBSERVE_AND_BLOCK || blockAll) {
                    return rule
                }
            }
        }
        return null
    }

    fun setBlockAllServices(enabled: Boolean) {
        blockAllRef.set(enabled)
        _telemetry.value = _telemetry.value.copy(blockAllServices = enabled)
        if (enabled) {
            // Upgrade any OBSERVE_ONLY rules to OBSERVE_AND_BLOCK as well
            val updated = _serviceRules.value.map { rule ->
                if (rule.mode == ServiceWatchMode.OBSERVE_ONLY) {
                    rule.copy(mode = ServiceWatchMode.OBSERVE_AND_BLOCK)
                } else rule
            }
            updateRulesInternal(updated)
        } else {
            onSyncBlockEngine()
        }
    }

    fun addOrUpdateServiceRule(
        name: String,
        rawPatterns: String,
        mode: ServiceWatchMode,
        note: String = "",
        existingId: String? = null
    ): Boolean {
        val patterns = parsePatterns(rawPatterns)
        if (name.isBlank() || patterns.isEmpty()) return false

        val current = _serviceRules.value.toMutableList()
        if (existingId != null) {
            val idx = current.indexOfFirst { it.id == existingId }
            if (idx >= 0) {
                current[idx] = current[idx].copy(
                    name = name.trim(),
                    patterns = patterns,
                    mode = mode,
                    note = note.trim()
                )
            }
        } else {
            current.add(
                0,
                ServiceWatchRule(
                    id = UUID.randomUUID().toString(),
                    name = name.trim(),
                    patterns = patterns,
                    mode = mode,
                    note = note.trim()
                )
            )
        }
        updateRulesInternal(current)
        return true
    }

    fun setRuleMode(ruleId: String, mode: ServiceWatchMode) {
        val updated = _serviceRules.value.map {
            if (it.id == ruleId) it.copy(mode = mode) else it
        }
        updateRulesInternal(updated)
    }

    fun deleteServiceRule(ruleId: String) {
        updateRulesInternal(_serviceRules.value.filterNot { it.id == ruleId })
    }

    fun promoteDiscoveredService(rootDomain: String, mode: ServiceWatchMode) {
        val existing = _serviceRules.value.firstOrNull { rule ->
            rule.patterns.any { it == rootDomain || it == "*.$rootDomain" }
        }
        if (existing != null) {
            setRuleMode(existing.id, mode)
        } else {
            addOrUpdateServiceRule(
                name = "Service: $rootDomain",
                rawPatterns = "*.$rootDomain, $rootDomain",
                mode = mode,
                note = "Added from live traffic monitor"
            )
        }
    }

    fun clearDiscovered() {
        discoveredMap.clear()
        _discoveredServices.value = emptyList()
    }

    private fun updateRulesInternal(next: List<ServiceWatchRule>) {
        _serviceRules.value = next
        rulesSnapshot.set(next)
        onPersistRules(next)
        onSyncBlockEngine()
    }

    private fun processEvent(event: ObservedEvent) {
        val domain = event.domain
        if (domain.isEmpty()) return

        // 1. Update Auto-Discovered Service Group (grouped by eTLD+1 root domain)
        val root = extractRootDomain(domain)
        val disc = discoveredMap.getOrPut(root) { MutableDiscovered() }
        synchronized(disc) {
            disc.totalHits++
            if (event.wasBlocked) disc.blockedHits++ else disc.allowedHits++
            disc.lastSeenAt = event.timestamp
            if (disc.subdomains.size < 8) {
                disc.subdomains.add(domain)
            }
        }

        // 2. Match against every ServiceWatchRule
        val currentRules = _serviceRules.value
        var anyRuleMatched = false
        var blockedByRule = false
        val blockAll = blockAllRef.get()

        val nextRules = currentRules.map { rule ->
            if (rule.mode != ServiceWatchMode.PAUSED && matchesAnyPattern(domain, rule.patterns)) {
                anyRuleMatched = true
                val isBlocking = rule.mode == ServiceWatchMode.OBSERVE_AND_BLOCK || blockAll
                if (isBlocking) blockedByRule = true
                val updatedRecent = (listOf(domain) + rule.recentDomains).distinct().take(10)
                rule.copy(
                    observedHits = rule.observedHits + 1,
                    blockedHits = if (isBlocking || event.wasBlocked) rule.blockedHits + 1 else rule.blockedHits,
                    lastMatchedDomain = domain,
                    lastSeenAt = event.timestamp,
                    recentDomains = updatedRecent
                )
            } else {
                rule
            }
        }

        if (anyRuleMatched) {
            _serviceRules.value = nextRules
            rulesSnapshot.set(nextRules)
        }

        val prevTel = _telemetry.value
        _telemetry.value = prevTel.copy(
            totalInspected = prevTel.totalInspected + 1,
            totalRuleMatches = if (anyRuleMatched) prevTel.totalRuleMatches + 1 else prevTel.totalRuleMatches,
            totalBlockedByServices = if (blockedByRule) prevTel.totalBlockedByServices + 1 else prevTel.totalBlockedByServices
        )

        val now = System.currentTimeMillis()
        if (now - lastDiscoveredEmitMs > 400L) {
            lastDiscoveredEmitMs = now
            emitDiscoveredSnapshot()
        }
    }

    private fun emitDiscoveredSnapshot() {
        val list = discoveredMap.entries.map { (root, d) ->
            synchronized(d) {
                DiscoveredService(
                    rootDomain = root,
                    totalHits = d.totalHits,
                    blockedHits = d.blockedHits,
                    allowedHits = d.allowedHits,
                    lastSeenAt = d.lastSeenAt,
                    sampleSubdomains = d.subdomains.toList()
                )
            }
        }
            .sortedByDescending { it.totalHits }
            .take(60)
        _discoveredServices.value = list
    }

    companion object {
        fun parsePatterns(raw: String): List<String> {
            return raw.split(',', '\n', ';')
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() }
                .distinct()
        }

        fun matchesAnyPattern(domain: String, patterns: List<String>): Boolean {
            for (rawPattern in patterns) {
                val pattern = rawPattern.trim().lowercase()
                if (pattern.isEmpty()) continue
                when {
                    pattern.startsWith("*.") -> {
                        val base = pattern.removePrefix("*.")
                        if (domain == base || domain.endsWith(".$base")) return true
                    }
                    pattern.contains('.') -> {
                        if (domain == pattern || domain.endsWith(".$pattern")) return true
                    }
                    else -> {
                        // Keyword / microservice substring match (e.g. "telemetry", "tiktok", "ads")
                        if (domain.contains(pattern)) return true
                    }
                }
            }
            return false
        }

        fun extractRootDomain(domain: String): String {
            val parts = domain.split('.')
            if (parts.size <= 2) return domain
            val lastTwo = "${parts[parts.size - 2]}.${parts[parts.size - 1]}"
            return if (parts[parts.size - 2].length <= 3 && parts.size >= 3) {
                "${parts[parts.size - 3]}.$lastTwo"
            } else {
                lastTwo
            }
        }

        fun defaultServiceWatchRules(): List<ServiceWatchRule> = listOf(
            ServiceWatchRule(
                id = "svc-meta",
                name = "Meta / Facebook / Instagram Telemetry",
                patterns = listOf("*.facebook.com", "*.fbcdn.net", "*.instagram.com", "graph.instagram.com", "pixel.facebook.com"),
                mode = ServiceWatchMode.OBSERVE_ONLY,
                note = "Observe Meta SDKs; tap Block to cut off all Meta tracking"
            ),
            ServiceWatchRule(
                id = "svc-google-ads",
                name = "Google Ads & Measurement",
                patterns = listOf("*.doubleclick.net", "*.googlesyndication.com", "*.googleadservices.com", "app-measurement.com"),
                mode = ServiceWatchMode.OBSERVE_AND_BLOCK,
                note = "Active ad & measurement microservice blocker"
            ),
            ServiceWatchRule(
                id = "svc-tiktok",
                name = "TikTok / ByteDance Trackers",
                patterns = listOf("*.tiktokv.com", "*.byteoversea.com", "pangle.io", "tiktok"),
                mode = ServiceWatchMode.OBSERVE_AND_BLOCK,
                note = "Blocks ByteDance telemetry & Pangle ad SDK"
            ),
            ServiceWatchRule(
                id = "svc-telemetry",
                name = "App Analytics & Telemetry Keywords",
                patterns = listOf("telemetry", "analytics", "crashlytics", "metrics", "beacon"),
                mode = ServiceWatchMode.OBSERVE_ONLY,
                note = "Observes any service domain containing telemetry keywords"
            )
        )
    }
}
