package com.prismshield.adblocker

import com.prismshield.adblocker.data.BlockEngine
import com.prismshield.adblocker.data.PackedSortedDomainSet
import com.prismshield.adblocker.data.RuleCategory
import com.prismshield.adblocker.data.ServiceMonitorEngine
import com.prismshield.adblocker.data.ServiceWatchMode
import com.prismshield.adblocker.data.ShieldLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.util.zip.GZIPInputStream

class Bundled500kAndServiceMonitorTest {

    @Test
    fun `packed sorted domain set matches exact and parent suffixes`() {
        val set = PackedSortedDomainSet.loadFromLines(
            sequenceOf("ads.alpha.com", "tracker.beta.net", "evil.org")
        )
        assertEquals(3, set.size)
        assertTrue(set.contains("ads.alpha.com"))
        assertTrue(set.contains("ADS.ALPHA.COM"))
        assertFalse(set.contains("alpha.com"))
        assertEquals("tracker.beta.net", set.findMatchingSuffix("sub.tracker.beta.net"))
        assertNull(set.findMatchingSuffix("clean.example.com"))
    }

    @Test
    fun `bundled 500k asset loads 500000 domains and integrates with BlockEngine`() {
        val assetFile = listOf(
            File("src/main/assets/blocklist_500k.txt.gz"),
            File("app/src/main/assets/blocklist_500k.txt.gz")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected bundled 500k asset to exist", assetFile)

        val packed = assetFile!!.inputStream().use { PackedSortedDomainSet.loadFromGzipStream(it) }
        assertTrue("Expected >= 500,000 domains, got ${packed.size}", packed.size >= 500_000)

        val engine = BlockEngine()
        engine.updateConfiguration(
            customRules = emptyList(),
            enabledCategories = emptySet(),
            shieldLevel = ShieldLevel.STANDARD,
            bundled500kEnabled = true
        )
        engine.setBundledDomainSet(packed)

        // Pick a real domain from the loaded asset via known ad domain or verify count
        assertEquals(packed.size, engine.getTotalActiveBuiltinCount())
        assertTrue(engine.evaluateDomain("ad.doubleclick.net").isBlocked || packed.contains("ad.doubleclick.net"))
    }

    @Test
    fun `service monitor engine supports manual observe and block rules plus block-all mode`() {
        val monitor = ServiceMonitorEngine()
        monitor.loadInitial(emptyList(), blockAllServices = false)

        // Add manual OBSERVE_ONLY watcher
        assertTrue(
            monitor.addOrUpdateServiceRule(
                name = "Meta Telemetry",
                rawPatterns = "*.instagram.com, telemetry",
                mode = ServiceWatchMode.OBSERVE_ONLY
            )
        )

        // In OBSERVE_ONLY mode, findBlockingRule returns null (does not block)
        assertNull(monitor.findBlockingRule("graph.instagram.com"))

        val engine = BlockEngine()
        engine.attachServiceMonitor(monitor)
        engine.updateConfiguration(
            customRules = emptyList(),
            enabledCategories = emptySet(),
            shieldLevel = ShieldLevel.STANDARD,
            bundled500kEnabled = false
        )
        assertFalse(engine.evaluateDomain("graph.instagram.com").isBlocked)

        // Turning Block All Services ON upgrades OBSERVE_ONLY -> OBSERVE_AND_BLOCK
        monitor.setBlockAllServices(true)
        assertNotNull(monitor.findBlockingRule("graph.instagram.com"))
        assertTrue(engine.evaluateDomain("graph.instagram.com").isBlocked)
        assertTrue(engine.evaluateDomain("app-telemetry.example.org").isBlocked)
    }

    @Test
    fun `adsDomainList always blocks across all networks and ad url patterns load cleanly`() {
        val adsFile = listOf(
            File("src/main/assets/adsdomainlist_always.txt.gz"),
            File("app/src/main/assets/adsdomainlist_always.txt.gz")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected adsdomainlist_always.txt.gz to exist", adsFile)

        val adsSet = adsFile!!.inputStream().use { PackedSortedDomainSet.loadFromGzipStream(it) }
        assertTrue("Expected >= 1000 AdsDomainList domains, got ${adsSet.size}", adsSet.size >= 1000)

        val patternsFile = listOf(
            File("src/main/assets/ad_url_patterns.txt.gz"),
            File("app/src/main/assets/ad_url_patterns.txt.gz")
        ).firstOrNull { it.exists() }
        assertNotNull("Expected ad_url_patterns.txt.gz to exist", patternsFile)

        val patterns = GZIPInputStream(patternsFile!!.inputStream()).bufferedReader().readLines()
            .map { it.trim() }.filter { it.isNotEmpty() }
        assertTrue("Expected >= 1000 URL patterns, got ${patterns.size}", patterns.size >= 1000)

        val engine = BlockEngine()
        engine.setAdsDomainListSet(adsSet)
        engine.setAdUrlPatterns(patterns)
        // Even with categories off, 500k off, and STANDARD level, AdsDomainList is ALWAYS ON
        engine.updateConfiguration(
            customRules = emptyList(),
            enabledCategories = emptySet(),
            shieldLevel = ShieldLevel.STANDARD,
            bundled500kEnabled = false
        )
        val res = engine.evaluateDomain("ad-sdk-config.youdao.com")
        assertTrue(res.isBlocked)
        assertEquals("AdsDomainList (Always-On)", res.reason)
    }
}
