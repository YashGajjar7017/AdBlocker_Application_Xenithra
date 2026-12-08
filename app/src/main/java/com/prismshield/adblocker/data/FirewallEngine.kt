package com.prismshield.adblocker.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicReference

enum class NetworkTransport(val label: String) {
    WIFI("Wi-Fi"),
    CELLULAR("Cellular"),
    OTHER("Ethernet / Other"),
    OFFLINE("Offline")
}

data class AppFirewallRule(
    val packageName: String,
    val appName: String,
    val uid: Int,
    val blockWifi: Boolean = false,
    val blockCellular: Boolean = false,
    val blockAll: Boolean = false,
    val blockedCount: Long = 0L
)

data class FirewallConfig(
    val lockdownMode: Boolean = false,
    val blockRiskyTlds: Boolean = true,
    val blockDynamicDnsC2: Boolean = false
)

/**
 * Per-app & global network Firewall Engine.
 * Enforces Wi-Fi / Cellular / Lockdown / Risky TLD / Dynamic-DNS rules.
 */
class FirewallEngine(
    private val onPersist: () -> Unit = {},
    private val onSyncBlockEngine: () -> Unit = {}
) {
    private val _config = MutableStateFlow(FirewallConfig())
    val config: StateFlow<FirewallConfig> = _config.asStateFlow()

    private val _appRules = MutableStateFlow<List<AppFirewallRule>>(emptyList())
    val appRules: StateFlow<List<AppFirewallRule>> = _appRules.asStateFlow()

    private val _currentNetwork = MutableStateFlow(NetworkTransport.WIFI)
    val currentNetwork: StateFlow<NetworkTransport> = _currentNetwork.asStateFlow()

    private val uidRuleMap = ConcurrentHashMap<Int, AppFirewallRule>()
    private val configRef = AtomicReference(FirewallConfig())

    fun loadInitial(config: FirewallConfig, rules: List<AppFirewallRule>) {
        _config.value = config
        configRef.set(config)
        _appRules.value = rules
        rebuildUidMap(rules)
        onSyncBlockEngine()
    }

    fun updateNetworkTransport(context: Context): NetworkTransport {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val active = cm?.activeNetwork
        val caps = if (active != null) cm.getNetworkCapabilities(active) else null
        val transport = when {
            caps == null -> NetworkTransport.OFFLINE
            caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) -> NetworkTransport.WIFI
            caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> NetworkTransport.CELLULAR
            else -> NetworkTransport.OTHER
        }
        _currentNetwork.value = transport
        return transport
    }

    fun setConfig(
        lockdownMode: Boolean? = null,
        blockRiskyTlds: Boolean? = null,
        blockDynamicDnsC2: Boolean? = null
    ) {
        val next = _config.value.copy(
            lockdownMode = lockdownMode ?: _config.value.lockdownMode,
            blockRiskyTlds = blockRiskyTlds ?: _config.value.blockRiskyTlds,
            blockDynamicDnsC2 = blockDynamicDnsC2 ?: _config.value.blockDynamicDnsC2
        )
        _config.value = next
        configRef.set(next)
        onPersist()
        onSyncBlockEngine()
    }

    fun upsertAppRule(
        packageName: String,
        appName: String,
        uid: Int,
        blockWifi: Boolean,
        blockCellular: Boolean,
        blockAll: Boolean
    ) {
        val list = _appRules.value.toMutableList()
        val idx = list.indexOfFirst { it.packageName == packageName }
        val existingCount = if (idx >= 0) list[idx].blockedCount else 0L
        val rule = AppFirewallRule(
            packageName = packageName,
            appName = appName,
            uid = uid,
            blockWifi = blockWifi,
            blockCellular = blockCellular,
            blockAll = blockAll,
            blockedCount = existingCount
        )
        if (!blockWifi && !blockCellular && !blockAll) {
            if (idx >= 0) list.removeAt(idx)
        } else {
            if (idx >= 0) list[idx] = rule else list.add(0, rule)
        }
        _appRules.value = list
        rebuildUidMap(list)
        onPersist()
    }

    fun blockAppCompletely(packageName: String, appName: String, uid: Int) {
        upsertAppRule(
            packageName = packageName,
            appName = appName,
            uid = uid,
            blockWifi = true,
            blockCellular = true,
            blockAll = true
        )
    }

    /**
     * Checks whether a packet belonging to [uid] should be blocked under current network conditions.
     */
    fun checkAppBlockedByUid(uid: Int, transport: NetworkTransport = _currentNetwork.value): AppFirewallRule? {
        if (uid <= 0) return null
        val rule = uidRuleMap[uid] ?: return null
        val blocked = rule.blockAll ||
            (transport == NetworkTransport.WIFI && rule.blockWifi) ||
            (transport == NetworkTransport.CELLULAR && rule.blockCellular)
        if (!blocked) return null

        val updated = rule.copy(blockedCount = rule.blockedCount + 1)
        uidRuleMap[uid] = updated
        return updated
    }

    fun evaluateDomainAgainstFirewall(domain: String): String? {
        val cfg = configRef.get()
        if (cfg.blockRiskyTlds) {
            val tld = domain.substringAfterLast('.', "")
            if (tld in RISKY_TLDS) {
                return "Firewall: High-Risk TLD (.$tld)"
            }
        }
        if (cfg.blockDynamicDnsC2) {
            for (ddns in DYNAMIC_DNS_C2_DOMAINS) {
                if (domain == ddns || domain.endsWith(".$ddns")) {
                    return "Firewall: Dynamic DNS Guard ($ddns)"
                }
            }
        }
        if (cfg.lockdownMode) {
            return "Firewall: Strict Lockdown Mode"
        }
        return null
    }

    private fun rebuildUidMap(rules: List<AppFirewallRule>) {
        uidRuleMap.clear()
        for (r in rules) {
            if (r.uid > 0 && (r.blockAll || r.blockWifi || r.blockCellular)) {
                uidRuleMap[r.uid] = r
            }
        }
    }

    companion object {
        val RISKY_TLDS = setOf("zip", "mov", "tk", "ml", "ga", "cf", "gq", "cfd", "sbs", "quest")
        val DYNAMIC_DNS_C2_DOMAINS = setOf("duckdns.org", "no-ip.com", "no-ip.org", "ddns.net", "serveo.net")
    }
}
