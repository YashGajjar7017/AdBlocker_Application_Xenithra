package com.prismshield.adblocker

import com.prismshield.adblocker.data.AppTimeLimitRule
import com.prismshield.adblocker.data.CalendarJournalEntry
import com.prismshield.adblocker.data.JournalEntryType
import com.prismshield.adblocker.data.ScreenTimeMonitor
import com.prismshield.adblocker.data.TodoItem
import com.prismshield.adblocker.data.TodoPriority
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenTimeAndPlannerTest {

    @Test
    fun `pin unlock with baseline and bypass window prevents blackhole re-lock deadlock`() {
        val now = 1_700_000_000_000L

        // Step 1: OS cumulative usage reaches 1800s with 15 min (900s) limit and baseline 0
        val beforeUnlock = ScreenTimeMonitor.evaluateScreenTimeProgress(
            rawTotalTodaySeconds = 1800,
            baselineSeconds = 0,
            limitMinutes = 15,
            bypassUntilMs = 0L,
            nowMs = now
        )
        assertEquals(1800, beforeUnlock.effectiveUsedSeconds)
        assertTrue(beforeUnlock.isLimitReached)
        assertFalse(beforeUnlock.isBypassActive)

        // Step 2: User enters 10-digit PIN -> baseline snapshots OS counter (1800) & adds +15m bypass
        val bypassUntil = now + 15 * 60_000L
        val immediatelyAfterUnlock = ScreenTimeMonitor.evaluateScreenTimeProgress(
            rawTotalTodaySeconds = 1800,
            baselineSeconds = 1800,
            limitMinutes = 15,
            bypassUntilMs = bypassUntil,
            nowMs = now
        )
        assertEquals(0, immediatelyAfterUnlock.effectiveUsedSeconds)
        assertTrue(immediatelyAfterUnlock.isBypassActive)
        assertFalse(immediatelyAfterUnlock.isLimitReached)
        assertEquals(900L, immediatelyAfterUnlock.bypassRemainingSeconds)

        // Step 3: During bypass, even if OS usage exceeds another 15m, bypass prevents lock
        val duringBypass = ScreenTimeMonitor.evaluateScreenTimeProgress(
            rawTotalTodaySeconds = 2800,
            baselineSeconds = 1800,
            limitMinutes = 15,
            bypassUntilMs = bypassUntil,
            nowMs = now + 60_000L
        )
        assertEquals(1000, duringBypass.effectiveUsedSeconds)
        assertTrue(duringBypass.isBypassActive)
        assertFalse(duringBypass.isLimitReached)

        // Step 4: After bypass expires, counter compares against baseline (not total OS counter)
        val afterBypassUnderLimit = ScreenTimeMonitor.evaluateScreenTimeProgress(
            rawTotalTodaySeconds = 2100,
            baselineSeconds = 1800,
            limitMinutes = 15,
            bypassUntilMs = bypassUntil,
            nowMs = bypassUntil + 5_000L
        )
        assertEquals(300, afterBypassUnderLimit.effectiveUsedSeconds)
        assertFalse(afterBypassUnderLimit.isBypassActive)
        assertFalse(afterBypassUnderLimit.isLimitReached)

        // Step 5: Once another 15m (900s) accumulates post-baseline after bypass ends, lock triggers again
        val afterBypassOverLimit = ScreenTimeMonitor.evaluateScreenTimeProgress(
            rawTotalTodaySeconds = 2700,
            baselineSeconds = 1800,
            limitMinutes = 15,
            bypassUntilMs = bypassUntil,
            nowMs = bypassUntil + 5_000L
        )
        assertEquals(900, afterBypassOverLimit.effectiveUsedSeconds)
        assertFalse(afterBypassOverLimit.isBypassActive)
        assertTrue(afterBypassOverLimit.isLimitReached)
    }

    @Test
    fun `midnight rollover handles raw counter dropping below previous baseline`() {
        val rollover = ScreenTimeMonitor.evaluateScreenTimeProgress(
            rawTotalTodaySeconds = 120,
            baselineSeconds = 1800,
            limitMinutes = 15,
            bypassUntilMs = 0L,
            nowMs = 1_700_000_000_000L
        )
        assertEquals(120, rollover.effectiveUsedSeconds)
        assertFalse(rollover.isLimitReached)
    }

    @Test
    fun `planner todo and calendar journal models preserve fields and labels`() {
        val todo = TodoItem(
            id = "t1",
            title = "Review DNS filter rules",
            dateKey = "2026-12-08",
            timeLabel = "10:00 AM",
            priority = TodoPriority.HIGH,
            completed = false,
            note = "Check YouTube Shorts toggle"
        )
        assertEquals("High", todo.priority.label)
        assertFalse(todo.completed)
        assertEquals("2026-12-08", todo.dateKey)

        val event = CalendarJournalEntry(
            id = "e1",
            dateKey = "2026-12-08",
            timestamp = 1_700_000_000_000L,
            title = "Shield Activated",
            details = "VPN started",
            type = JournalEntryType.SYSTEM_EVENT
        )
        assertEquals("Shield Event", event.type.label)
        assertEquals("Shield Activated", event.title)
    }

    @Test
    fun `screen time extension preserves real cumulative device total without resetting to zero`() {
        val now = 1_700_000_000_000L
        // User has 2700s (45m) real phone usage on a 45m limit
        val atLimit = ScreenTimeMonitor.evaluateScreenTimeWithExtension(
            rawTotalTodaySeconds = 2700,
            baseLimitMinutes = 45,
            extraGrantedSecondsToday = 0,
            bypassUntilMs = 0L,
            nowMs = now
        )
        assertEquals(2700, atLimit.effectiveUsedSeconds)
        assertTrue(atLimit.isLimitReached)

        // After unlock grants +15m (900s), real used remains 2700s and limit increases to 3600s
        val extended = ScreenTimeMonitor.evaluateScreenTimeWithExtension(
            rawTotalTodaySeconds = 2700,
            baseLimitMinutes = 45,
            extraGrantedSecondsToday = 900,
            bypassUntilMs = now + 900_000L,
            nowMs = now + 60_000L
        )
        assertEquals(2700, extended.effectiveUsedSeconds)
        assertEquals(3600, extended.effectiveLimitSeconds)
        assertFalse(extended.isLimitReached)

        // When usage reaches 3600s after bypass ends, it locks again
        val overExtended = ScreenTimeMonitor.evaluateScreenTimeWithExtension(
            rawTotalTodaySeconds = 3600,
            baseLimitMinutes = 45,
            extraGrantedSecondsToday = 900,
            bypassUntilMs = now + 900_000L,
            nowMs = now + 1_000_000L
        )
        assertEquals(3600, overExtended.effectiveUsedSeconds)
        assertTrue(overExtended.isLimitReached)
    }

    @Test
    fun `per app time limit detects exceeded apps and unlocks after extension`() {
        val rule = AppTimeLimitRule(
            packageName = "com.google.android.youtube",
            appName = "YouTube",
            limitMinutes = 15,
            extraGrantedSecondsToday = 0,
            dayKey = "2026-12-08",
            unlockedForToday = false,
            enabled = true
        )
        assertFalse(ScreenTimeMonitor.isPerAppLimitExceeded(899L, rule))
        assertTrue(ScreenTimeMonitor.isPerAppLimitExceeded(900L, rule))

        val extendedRule = rule.copy(extraGrantedSecondsToday = 900) // +15m
        assertFalse(ScreenTimeMonitor.isPerAppLimitExceeded(1200L, extendedRule))
        assertTrue(ScreenTimeMonitor.isPerAppLimitExceeded(1800L, extendedRule))

        val unlockedRule = rule.copy(unlockedForToday = true)
        assertFalse(ScreenTimeMonitor.isPerAppLimitExceeded(9999L, unlockedRule))
    }
}
