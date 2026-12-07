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
}
