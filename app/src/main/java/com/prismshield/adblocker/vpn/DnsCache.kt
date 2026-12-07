package com.prismshield.adblocker.vpn

/**
 * Thread-safe bounded LRU cache for allowed DNS responses so repeated lookups resolve in <1ms.
 */
class DnsCache(private val maxEntries: Int = 512) {

    private data class CacheEntry(
        val responseWire: ByteArray,
        val expiresAtMs: Long
    )

    private val map = object : LinkedHashMap<String, CacheEntry>(64, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, CacheEntry>?): Boolean {
            return size > maxEntries
        }
    }

    @Synchronized
    fun get(domain: String, qType: Int, txId: Int): ByteArray? {
        val key = "$domain:$qType"
        val entry = map[key] ?: return null
        if (System.currentTimeMillis() > entry.expiresAtMs) {
            map.remove(key)
            return null
        }
        val copy = entry.responseWire.copyOf()
        if (copy.size >= 2) {
            copy[0] = (txId ushr 8).toByte()
            copy[1] = (txId and 0xFF).toByte()
        }
        return copy
    }

    @Synchronized
    fun put(domain: String, qType: Int, responseWire: ByteArray, ttlSeconds: Long = 90L) {
        if (responseWire.size < 12) return
        val key = "$domain:$qType"
        val clampedTtlMs = ttlSeconds.coerceIn(15L, 600L) * 1000L
        map[key] = CacheEntry(
            responseWire = responseWire.copyOf(),
            expiresAtMs = System.currentTimeMillis() + clampedTtlMs
        )
    }

    @Synchronized
    fun clear() {
        map.clear()
    }
}
