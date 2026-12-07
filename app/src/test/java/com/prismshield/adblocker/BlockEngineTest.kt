package com.prismshield.adblocker

import com.prismshield.adblocker.data.BlockEngine
import com.prismshield.adblocker.data.DomainRule
import com.prismshield.adblocker.data.RuleAction
import com.prismshield.adblocker.data.RuleCategory
import com.prismshield.adblocker.data.ShieldLevel
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlockEngineTest {

    @Test
    fun `blocks built-in ads and subdomains, respects whitelist precedence`() {
        val engine = BlockEngine()
        engine.updateConfiguration(
            customRules = listOf(
                DomainRule(
                    id = "1",
                    domain = "pagead2.googlesyndication.com",
                    action = RuleAction.ALLOW
                ),
                DomainRule(
                    id = "2",
                    domain = "*.customad.org",
                    action = RuleAction.BLOCK
                )
            ),
            enabledCategories = setOf(RuleCategory.ADS, RuleCategory.TRACKERS),
            shieldLevel = ShieldLevel.AGGRESSIVE
        )

        assertTrue(engine.evaluateDomain("pubads.g.doubleclick.net").isBlocked)
        assertTrue(engine.evaluateDomain("sub.customad.org").isBlocked)

        val whitelisted = engine.evaluateDomain("pagead2.googlesyndication.com")
        assertFalse(whitelisted.isBlocked)
        assertTrue(whitelisted.isWhitelisted)

        assertFalse(engine.evaluateDomain("en.wikipedia.org").isBlocked)
    }

    @Test
    fun `aggressive mode blocks heuristic ad subdomains and brave URL patterns`() {
        val engine = BlockEngine()
        engine.updateConfiguration(
            customRules = emptyList(),
            enabledCategories = emptySet(),
            shieldLevel = ShieldLevel.AGGRESSIVE
        )

        assertTrue(engine.evaluateDomain("ads.somepublisher.com").isBlocked)
        assertTrue(engine.evaluateDomain("telemetry.example.org").isBlocked)
        assertTrue(engine.evaluateUrl("https://news.site.com/pagead/banner.js").isBlocked)

        // Standard disables heuristics when categories are off
        engine.updateConfiguration(
            customRules = emptyList(),
            enabledCategories = emptySet(),
            shieldLevel = ShieldLevel.STANDARD
        )
        assertFalse(engine.evaluateDomain("ads.somepublisher.com").isBlocked)
        assertFalse(engine.evaluateUrl("https://news.site.com/pagead/banner.js").isBlocked)
    }
}
