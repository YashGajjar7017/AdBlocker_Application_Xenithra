package com.prismshield.adblocker.data

enum class ServiceWatchMode(val label: String) {
    OBSERVE_ONLY("Observe"),
    OBSERVE_AND_BLOCK("Block"),
    PAUSED("Paused")
}

data class ServiceWatchRule(
    val id: String,
    val name: String,
    val patterns: List<String>,
    val mode: ServiceWatchMode = ServiceWatchMode.OBSERVE_ONLY,
    val observedHits: Long = 0L,
    val blockedHits: Long = 0L,
    val lastMatchedDomain: String = "",
    val lastSeenAt: Long = 0L,
    val recentDomains: List<String> = emptyList(),
    val note: String = ""
)

data class DiscoveredService(
    val rootDomain: String,
    val totalHits: Long,
    val blockedHits: Long,
    val allowedHits: Long,
    val lastSeenAt: Long,
    val sampleSubdomains: List<String>
)

data class MonitorTelemetry(
    val isMonitorActive: Boolean = true,
    val totalInspected: Long = 0L,
    val totalRuleMatches: Long = 0L,
    val totalBlockedByServices: Long = 0L,
    val blockAllServices: Boolean = false
)
