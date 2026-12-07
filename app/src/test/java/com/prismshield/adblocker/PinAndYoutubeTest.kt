package com.prismshield.adblocker

import com.prismshield.adblocker.data.BlockEngine
import com.prismshield.adblocker.data.PreferencesRepository
import com.prismshield.adblocker.data.ShieldLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PinAndYoutubeTest {

    @Test
    fun `validates exact 10 digit numeric focus pin`() {
        assertTrue(PreferencesRepository.isValidTenDigitPin("1234567890"))
        assertTrue(PreferencesRepository.isValidTenDigitPin("0000000000"))

        assertFalse(PreferencesRepository.isValidTenDigitPin("123456789"))    // 9 digits
        assertFalse(PreferencesRepository.isValidTenDigitPin("12345678901"))  // 11 digits
        assertFalse(PreferencesRepository.isValidTenDigitPin("12345abcde"))   // non-digits
        assertFalse(PreferencesRepository.isValidTenDigitPin(""))
    }

    @Test
    fun `sha256 pin hashing is deterministic and distinguishes pins`() {
        val h1 = PreferencesRepository.sha256Hex("1234567890")
        val h2 = PreferencesRepository.sha256Hex("1234567890")
        val h3 = PreferencesRepository.sha256Hex("0987654321")

        assertEquals(64, h1.length)
        assertEquals(h1, h2)
        assertNotEquals(h1, h3)
    }

    @Test
    fun `youtube video blocker blocks all video domains and live or player urls when armed`() {
        val engine = BlockEngine()
        engine.updateConfiguration(
            customRules = emptyList(),
            enabledCategories = emptySet(),
            shieldLevel = ShieldLevel.STANDARD,
            blockYtVideos = true
        )

        assertTrue(engine.evaluateDomain("www.youtube.com").isBlocked)
        assertTrue(engine.evaluateDomain("m.youtube.com").isBlocked)
        assertTrue(engine.evaluateDomain("i.ytimg.com").isBlocked)
        assertTrue(engine.evaluateDomain("youtubei.googleapis.com").isBlocked)
        assertTrue(engine.evaluateDomain("manifest.googlevideo.com").isBlocked)
        assertTrue(engine.evaluateUrl("https://m.youtube.com/youtubei/v1/player?key=123").isBlocked)
        assertTrue(engine.evaluateUrl("https://www.youtube.com/live/xyz123").isBlocked)
    }
}
