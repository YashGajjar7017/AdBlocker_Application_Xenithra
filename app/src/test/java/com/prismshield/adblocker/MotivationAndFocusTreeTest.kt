package com.prismshield.adblocker

import com.prismshield.adblocker.data.DailyMotivationEngine
import com.prismshield.adblocker.data.FocusTreeGameEngine
import com.prismshield.adblocker.data.StoreItemCategory
import com.prismshield.adblocker.data.TreeGrowthStage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MotivationAndFocusTreeTest {

    @Test
    fun dailyMotivationQuestionChangesAcrossConsecutiveDaysAndIsStableWithinDay() {
        val day1a = DailyMotivationEngine.promptForDate(2026, 120)
        val day1b = DailyMotivationEngine.promptForDate(2026, 120)
        val day2 = DailyMotivationEngine.promptForDate(2026, 121)
        val day3 = DailyMotivationEngine.promptForDate(2026, 122)

        assertEquals(day1a, day1b)
        assertNotEquals(day1a.question, day2.question)
        assertNotEquals(day2.question, day3.question)
        assertTrue(DailyMotivationEngine.allCount() >= 30)
    }

    @Test
    fun lessPhoneInteractionMakesTreeGrowLargerThroughStages() {
        val lowUsageFraction = FocusTreeGameEngine.computeGrowthFraction(
            unusedMinutesToday = 420,
            usedMinutesToday = 45
        )
        val heavyUsageFraction = FocusTreeGameEngine.computeGrowthFraction(
            unusedMinutesToday = 120,
            usedMinutesToday = 360
        )

        assertTrue(lowUsageFraction > heavyUsageFraction)

        val heavyStage = FocusTreeGameEngine.stageForActivity(unusedMinutesToday = 60, usedMinutesToday = 360)
        val calmStage = FocusTreeGameEngine.stageForActivity(unusedMinutesToday = 520, usedMinutesToday = 90)
        assertTrue(calmStage.level > heavyStage.level)
        assertEquals(TreeGrowthStage.ANCIENT, calmStage)
    }

    @Test
    fun moreThanFiveHoursUnusedEarnsDailyPointsAndAffordsStoreItems() {
        assertEquals(0, FocusTreeGameEngine.calculateDailyPointsForUnused(299))
        assertEquals(100, FocusTreeGameEngine.calculateDailyPointsForUnused(300))
        assertEquals(125, FocusTreeGameEngine.calculateDailyPointsForUnused(360))
        assertEquals(175, FocusTreeGameEngine.calculateDailyPointsForUnused(480))

        val dayPoints = FocusTreeGameEngine.calculateDailyPointsForUnused(310)
        val affordableFromSingleDay = FocusTreeGameEngine.storeCatalog.filter { it.cost in 1..dayPoints }
        assertTrue(affordableFromSingleDay.isNotEmpty())
        assertTrue(FocusTreeGameEngine.storeCatalog.any { it.category == StoreItemCategory.TREE_SPECIES && it.cost > 0 })
        assertTrue(FocusTreeGameEngine.storeCatalog.any { it.category == StoreItemCategory.COMPANION })
        assertTrue(FocusTreeGameEngine.storeCatalog.any { it.category == StoreItemCategory.ATMOSPHERE })
        assertTrue(FocusTreeGameEngine.storeCatalog.any { it.category == StoreItemCategory.POWERUP })
    }
}
