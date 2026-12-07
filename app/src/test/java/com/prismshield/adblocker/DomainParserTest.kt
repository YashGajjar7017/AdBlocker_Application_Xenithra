package com.prismshield.adblocker.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DomainParserTest {

    @Test
    fun `normalizes urls, hosts entries, wildcards, and adblock rules`() {
        assertEquals(
            DomainParser.ParsedEntry("ads.example.com", RuleAction.BLOCK),
            DomainParser.normalizeSingle("https://ADS.Example.com/banner?id=1")
        )
        assertEquals(
            DomainParser.ParsedEntry("tracker.net", RuleAction.BLOCK),
            DomainParser.normalizeSingle("0.0.0.0 tracker.net # comment")
        )
        assertEquals(
            DomainParser.ParsedEntry("doubleclick.net", RuleAction.BLOCK),
            DomainParser.normalizeSingle("||doubleclick.net^")
        )
        assertEquals(
            DomainParser.ParsedEntry("safe.example.com", RuleAction.ALLOW),
            DomainParser.normalizeSingle("@@||safe.example.com^")
        )
        assertEquals(
            DomainParser.ParsedEntry("*.adservice.com", RuleAction.BLOCK),
            DomainParser.normalizeSingle("*.adservice.com")
        )
        assertNull(DomainParser.normalizeSingle("# comment line"))
        assertNull(DomainParser.normalizeSingle("0.0.0.0 localhost"))
        assertNull(DomainParser.normalizeSingle("not a valid domain"))
    }

    @Test
    fun `bulk parse deduplicates, counts comments and invalid lines`() {
        val raw = """
            # Header comment
            ! Adblock comment
            0.0.0.0 ads.alpha.com
            https://ads.alpha.com/test
            ||beta.tracker.io^
            @@||beta.tracker.io^
            gamma.one,gamma.two
            invalid_token
        """.trimIndent()

        val res = DomainParser.parseBulk(raw)
        assertNotNull(res)
        assertEquals(2, res.commentCount)
        assertEquals(2, res.duplicateCount)
        assertEquals(1, res.invalidLines.size)
        assertEquals(4, res.entries.size)

        val beta = res.entries.first { it.domain == "beta.tracker.io" }
        assertEquals(RuleAction.ALLOW, beta.action)
    }
}
