package com.prismshield.adblocker.data

/**
 * Mindful Focus Tree & Sanctuary Store Engine.
 *
 * Core Rules:
 * - Less phone interaction (higher unused minutes, lower screen-on minutes) makes your Tree grow larger.
 * - Tracks Day-by-Day tree stage & activity metrics per calendar date.
 * - Accumulating > 5 hours (>= 300 minutes) of unused phone time in a single day earns Focus Points
 *   to spend on anything in the Sanctuary Store (new tree species, sky atmospheres, companions & boosts).
 */
enum class TreeGrowthStage(
    val level: Int,
    val title: String,
    val subtitle: String,
    val minUnusedMinutes: Int
) {
    SEEDLING(0, "Quiet Seed", "Just starting today's calm cycle", 0),
    SPROUT(1, "Tender Sprout", "1+ hr away from the screen", 60),
    SAPLING(2, "Leafy Sapling", "3+ hrs of low phone interaction", 180),
    BLOSSOM(3, "Sanctuary Tree", "5+ hrs unused • Earning daily Focus Points!", 300),
    ANCIENT(4, "Ancient Aurora Oak", "8+ hrs unused • Deep digital freedom", 480),
    CELESTIAL(5, "Celestial World Tree", "12+ hrs unused • Legendary stillness", 720)
}

enum class StoreItemCategory(val label: String) {
    TREE_SPECIES("Tree Species"),
    ATMOSPHERE("Sky & Aura"),
    COMPANION("Forest Life"),
    POWERUP("Perks")
}

data class FocusStoreItem(
    val id: String,
    val name: String,
    val description: String,
    val cost: Int,
    val category: StoreItemCategory,
    val accentHex: Long,
    val secondaryHex: Long,
    val isConsumable: Boolean = false
)

data class DailyTreeRecord(
    val dateKey: String,
    val usedMinutes: Int,
    val unusedMinutes: Int,
    val stageLevel: Int,
    val speciesId: String,
    val pointsAwarded: Int,
    val growthPercent: Int
)

object FocusTreeGameEngine {

    const val UNUSED_REWARD_THRESHOLD_MINUTES = 300 // 5 hours in a single day
    const val BASE_FIVE_HOUR_POINTS = 100
    const val BONUS_POINTS_PER_EXTRA_HOUR = 25

    val storeCatalog: List<FocusStoreItem> = listOf(
        // Tree Species Skins (equip to transform your live animated tree)
        FocusStoreItem(
            id = "species_aurora_oak",
            name = "Aurora Oak",
            description = "Lush teal-emerald canopy with glowing prism dewdrops.",
            cost = 0,
            category = StoreItemCategory.TREE_SPECIES,
            accentHex = 0xFF2DD4BF,
            secondaryHex = 0xFF38BDF8
        ),
        FocusStoreItem(
            id = "species_sakura",
            name = "Sakura Blossom",
            description = "Soft cherry-blossom branches drifting gentle pink petals.",
            cost = 100,
            category = StoreItemCategory.TREE_SPECIES,
            accentHex = 0xFFF472B6,
            secondaryHex = 0xFFFBCFE8
        ),
        FocusStoreItem(
            id = "species_golden_redwood",
            name = "Golden Redwood",
            description = "Sunlit amber & honey-gold crown radiating warmth.",
            cost = 140,
            category = StoreItemCategory.TREE_SPECIES,
            accentHex = 0xFFFBBF24,
            secondaryHex = 0xFFFB923C
        ),
        FocusStoreItem(
            id = "species_emerald_willow",
            name = "Emerald Willow",
            description = "Cascading glowing mint vines swaying gently in peace.",
            cost = 180,
            category = StoreItemCategory.TREE_SPECIES,
            accentHex = 0xFF34D399,
            secondaryHex = 0xFF6EE7B7
        ),
        FocusStoreItem(
            id = "species_celestial_bonsai",
            name = "Celestial Bonsai",
            description = "Twilight orchid-violet foliage crowned with starlight blooms.",
            cost = 240,
            category = StoreItemCategory.TREE_SPECIES,
            accentHex = 0xFFC084FC,
            secondaryHex = 0xFF818CF8
        ),
        FocusStoreItem(
            id = "species_prism_pine",
            name = "Prism Crystal Pine",
            description = "Iridescent crystal needles shimmering like northern lights.",
            cost = 320,
            category = StoreItemCategory.TREE_SPECIES,
            accentHex = 0xFF38BDF8,
            secondaryHex = 0xFFA78BFA
        ),

        // Atmospheres / Aura
        FocusStoreItem(
            id = "fx_fireflies",
            name = "Lantern Fireflies",
            description = "Warm floating fireflies dancing calmly around your branches.",
            cost = 80,
            category = StoreItemCategory.ATMOSPHERE,
            accentHex = 0xFFFDE047,
            secondaryHex = 0xFF2DD4BF
        ),
        FocusStoreItem(
            id = "fx_aurora_ribbons",
            name = "Northern Aurora Sky",
            description = "Flowing celestial ribbons shimmering above the canopy.",
            cost = 120,
            category = StoreItemCategory.ATMOSPHERE,
            accentHex = 0xFF2DD4BF,
            secondaryHex = 0xFFC084FC
        ),
        FocusStoreItem(
            id = "fx_starlight_mist",
            name = "Starlight Mist",
            description = "Soft pastel constellation glow behind your tree.",
            cost = 110,
            category = StoreItemCategory.ATMOSPHERE,
            accentHex = 0xFF93C5FD,
            secondaryHex = 0xFFE879F9
        ),

        // Forest Companions
        FocusStoreItem(
            id = "comp_prism_owl",
            name = "Twilight Owl",
            description = "A calm golden-eyed owl perching safely on your bough.",
            cost = 130,
            category = StoreItemCategory.COMPANION,
            accentHex = 0xFFFCD34D,
            secondaryHex = 0xFF94A3B8
        ),
        FocusStoreItem(
            id = "comp_bluebird",
            name = "Peace Bluebird",
            description = "Sky-blue songbird resting when your screen stays quiet.",
            cost = 95,
            category = StoreItemCategory.COMPANION,
            accentHex = 0xFF38BDF8,
            secondaryHex = 0xFFBAE6FD
        ),
        FocusStoreItem(
            id = "comp_crystal_fox",
            name = "Forest Fox Kit",
            description = "Curled sleeping fox resting at the moss-covered roots.",
            cost = 190,
            category = StoreItemCategory.COMPANION,
            accentHex = 0xFFFB923C,
            secondaryHex = 0xFFFED7AA
        ),

        // Consumable Perks / Boosts
        FocusStoreItem(
            id = "perk_sun_fertilizer",
            name = "Sunburst Fertilizer",
            description = "Instant +25% growth radiance boost for today's tree.",
            cost = 60,
            category = StoreItemCategory.POWERUP,
            accentHex = 0xFF4ADE80,
            secondaryHex = 0xFFFACC15,
            isConsumable = true
        ),
        FocusStoreItem(
            id = "perk_zen_shield",
            name = "Focus Streak Gem",
            description = "Golden Sanctuary badge added to your Focus collection.",
            cost = 150,
            category = StoreItemCategory.POWERUP,
            accentHex = 0xFF38BDF8,
            secondaryHex = 0xFFF472B6,
            isConsumable = true
        )
    )

    fun computeUnusedMinutes(elapsedMinutesToday: Int, usedMinutesToday: Int): Int {
        val elapsed = elapsedMinutesToday.coerceIn(0, 1440)
        val used = usedMinutesToday.coerceIn(0, 1440)
        return (elapsed - used).coerceIn(0, 1440)
    }

    /**
     * Growth progresses positively with unused/away-from-phone time and is dampened when
     * heavy phone interaction occurs — so being less interactive makes your tree grow bigger.
     */
    fun computeGrowthFraction(
        unusedMinutesToday: Int,
        usedMinutesToday: Int,
        fertilizerBoostActive: Boolean = false
    ): Float {
        val effectiveIdleScore = unusedMinutesToday.toFloat() - (usedMinutesToday.toFloat() * 0.35f)
        // 600 effective idle minutes (~10h calm balance) reaches lush 100% scale cleanly
        val base = (effectiveIdleScore / 600f).coerceIn(0.08f, 1.0f)
        return if (fertilizerBoostActive) (base + 0.22f).coerceAtMost(1.0f) else base
    }

    fun stageForActivity(
        unusedMinutesToday: Int,
        usedMinutesToday: Int,
        fertilizerBoostActive: Boolean = false
    ): TreeGrowthStage {
        val boostMinutes = if (fertilizerBoostActive) 120 else 0
        val penaltyMinutes = (usedMinutesToday / 3).coerceAtMost(180)
        val scoreMinutes = (unusedMinutesToday + boostMinutes - penaltyMinutes).coerceAtLeast(0)
        return when {
            scoreMinutes >= TreeGrowthStage.CELESTIAL.minUnusedMinutes -> TreeGrowthStage.CELESTIAL
            scoreMinutes >= TreeGrowthStage.ANCIENT.minUnusedMinutes -> TreeGrowthStage.ANCIENT
            scoreMinutes >= TreeGrowthStage.BLOSSOM.minUnusedMinutes ||
                unusedMinutesToday >= UNUSED_REWARD_THRESHOLD_MINUTES -> TreeGrowthStage.BLOSSOM
            scoreMinutes >= TreeGrowthStage.SAPLING.minUnusedMinutes -> TreeGrowthStage.SAPLING
            scoreMinutes >= TreeGrowthStage.SPROUT.minUnusedMinutes -> TreeGrowthStage.SPROUT
            else -> TreeGrowthStage.SEEDLING
        }
    }

    /**
     * Awards Focus Points once the user has more than 5 hours (>= 300 min) unused in a single day.
     * Each extra unused hour beyond 5h adds bonus points so spending less time on the phone pays off.
     */
    fun calculateDailyPointsForUnused(unusedMinutesToday: Int): Int {
        if (unusedMinutesToday < UNUSED_REWARD_THRESHOLD_MINUTES) return 0
        val extraHours = (unusedMinutesToday - UNUSED_REWARD_THRESHOLD_MINUTES) / 60
        return BASE_FIVE_HOUR_POINTS + (extraHours * BONUS_POINTS_PER_EXTRA_HOUR)
    }
}
