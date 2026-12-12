package com.prismshield.adblocker.ui.screens

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Park
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShoppingBag
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.data.DailyTreeRecord
import com.prismshield.adblocker.data.FocusStoreItem
import com.prismshield.adblocker.data.FocusTreeGameEngine
import com.prismshield.adblocker.data.StoreItemCategory
import com.prismshield.adblocker.data.TreeGrowthStage
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@Composable
fun FocusTreeScreen(
    viewModel: MainViewModel,
    initialSubtab: Int = 0
) {
    val repo = viewModel.repository
    val focusPoints by repo.focusPoints.collectAsState()
    val ownedItems by repo.ownedStoreItems.collectAsState()
    val equippedSpeciesId by repo.equippedSpeciesId.collectAsState()
    val equippedAtmosphereId by repo.equippedAtmosphereId.collectAsState()
    val equippedCompanionId by repo.equippedCompanionId.collectAsState()
    val fertilizerActive by repo.fertilizerActiveToday.collectAsState()
    val dailyHistory by repo.dailyTreeHistory.collectAsState()
    val unusedMinutesToday by repo.unusedMinutesToday.collectAsState()
    val usedSecToday by repo.screenTimeUsedSeconds.collectAsState()
    val todayStage by repo.todayTreeStage.collectAsState()
    val growthFraction by repo.todayTreeGrowthFraction.collectAsState()

    val usedMinutesToday = usedSecToday / 60
    val equippedSpecies = FocusTreeGameEngine.storeCatalog.firstOrNull { it.id == equippedSpeciesId }
        ?: FocusTreeGameEngine.storeCatalog.first()
    val milestoneProgress = (unusedMinutesToday / FocusTreeGameEngine.UNUSED_REWARD_THRESHOLD_MINUTES.toFloat()).coerceIn(0f, 1f)
    val todayPointsEarned = FocusTreeGameEngine.calculateDailyPointsForUnused(unusedMinutesToday)

    var selectedSubtab by remember(initialSubtab) { mutableIntStateOf(initialSubtab) }
    var selectedStoreFilter by remember { mutableStateOf<StoreItemCategory?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Points Balance & Subtab Header
        item {
            GlassyPrismCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            Icons.Rounded.Park,
                            contentDescription = null,
                            tint = PrismColors.AccentTeal,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                "Focus Sanctuary",
                                color = PrismColors.TextPrimary,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                "Less phone use grows your tree & earns store points",
                                color = PrismColors.TextSecondary,
                                fontSize = 11.sp
                            )
                        }
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = PrismColors.WarningAmber.copy(alpha = 0.16f),
                            border = BorderStroke(0.8.dp, PrismColors.WarningAmber.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    Icons.Rounded.Stars,
                                    contentDescription = null,
                                    tint = PrismColors.WarningAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    "$focusPoints pts",
                                    color = PrismColors.WarningAmber,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        IconButton(onClick = { viewModel.refreshFocusTree() }) {
                            Icon(
                                Icons.Rounded.Refresh,
                                contentDescription = "Refresh Phone Activity",
                                tint = PrismColors.AccentBlue,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Segmented Mode Pills: My Tree | Day-by-Day | Store
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    TreeSegmentPill(
                        label = "My Tree",
                        icon = Icons.Rounded.Park,
                        selected = selectedSubtab == 0,
                        onClick = { selectedSubtab = 0 },
                        modifier = Modifier.weight(1f)
                    )
                    TreeSegmentPill(
                        label = "Day-by-Day",
                        icon = Icons.Rounded.CalendarToday,
                        selected = selectedSubtab == 1,
                        onClick = { selectedSubtab = 1 },
                        modifier = Modifier.weight(1f)
                    )
                    TreeSegmentPill(
                        label = "Store",
                        icon = Icons.Rounded.ShoppingBag,
                        selected = selectedSubtab == 2,
                        onClick = { selectedSubtab = 2 },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (selectedSubtab == 0) {
            // Live Animated Tree Canvas Card
            item {
                GlassyPrismCard(
                    highlighted = unusedMinutesToday >= FocusTreeGameEngine.UNUSED_REWARD_THRESHOLD_MINUTES,
                    contentPadding = PaddingValues(14.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PrismBadge(
                                text = "STAGE ${todayStage.level + 1}/6 • ${todayStage.title.uppercase()}",
                                accent = Color(equippedSpecies.accentHex)
                            )
                            Text(
                                "${(growthFraction * 100).toInt()}% grown",
                                color = PrismColors.AccentTeal,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        AnimatedFocusTreeCanvas(
                            stage = todayStage,
                            growthFraction = growthFraction,
                            speciesItem = equippedSpecies,
                            atmosphereId = equippedAtmosphereId,
                            companionId = equippedCompanionId,
                            fertilizerActive = fertilizerActive,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(250.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        Text(
                            equippedSpecies.name,
                            color = PrismColors.TextPrimary,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            todayStage.subtitle,
                            color = PrismColors.TextSecondary,
                            fontSize = 11.5.sp
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Today's Activity Ratio Bar
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TreeMetricBox(
                                label = "Unused Today",
                                value = formatHrsMins(unusedMinutesToday),
                                accent = PrismColors.SuccessGreen,
                                modifier = Modifier.weight(1f)
                            )
                            TreeMetricBox(
                                label = "Interactive Use",
                                value = formatHrsMins(usedMinutesToday),
                                accent = if (usedMinutesToday > 240) PrismColors.DangerRed else PrismColors.AccentBlue,
                                modifier = Modifier.weight(1f)
                            )
                            TreeMetricBox(
                                label = "Today Reward",
                                value = "+$todayPointsEarned pts",
                                accent = PrismColors.WarningAmber,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Daily > 5 Hours Unused Reward Progress Card
            item {
                GlassyPrismCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                "5+ Hours Unused Daily Bonus",
                                color = PrismColors.TextPrimary,
                                fontSize = 14.5.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                if (unusedMinutesToday >= FocusTreeGameEngine.UNUSED_REWARD_THRESHOLD_MINUTES) {
                                    "Goal reached! Earned +$todayPointsEarned pts today (+25 pts per extra unused hour)"
                                } else {
                                    val left = FocusTreeGameEngine.UNUSED_REWARD_THRESHOLD_MINUTES - unusedMinutesToday
                                    "${formatHrsMins(left)} more quiet/unused time today to unlock +100 Focus Points"
                                },
                                color = PrismColors.TextSecondary,
                                fontSize = 11.5.sp
                            )
                        }
                        if (unusedMinutesToday >= FocusTreeGameEngine.UNUSED_REWARD_THRESHOLD_MINUTES) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = PrismColors.SuccessGreen,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    LinearProgressIndicator(
                        progress = { milestoneProgress },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(4.dp)),
                        color = if (milestoneProgress >= 1f) PrismColors.SuccessGreen else PrismColors.AccentTeal,
                        trackColor = Color(0x28FFFFFF)
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "${formatHrsMins(unusedMinutesToday)} / 5h 00m",
                            color = PrismColors.TextMuted,
                            fontSize = 11.sp
                        )
                        OutlinedButton(
                            onClick = { selectedSubtab = 2 },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                        ) {
                            Icon(Icons.Rounded.ShoppingBag, contentDescription = null, modifier = Modifier.size(14.dp), tint = PrismColors.AccentBlue)
                            Spacer(modifier = Modifier.width(5.dp))
                            Text("Spend Points in Store", fontSize = 11.sp, color = PrismColors.AccentBlue)
                        }
                    }
                }
            }
        } else if (selectedSubtab == 1) {
            // Day-by-Day Activity Tree History
            item {
                GlassyPrismCard {
                    Text(
                        "Day-by-Day Tree Growth",
                        color = PrismColors.TextPrimary,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Each day's tree reflects how little time you spent glued to your screen.",
                        color = PrismColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }
            if (dailyHistory.isEmpty()) {
                item {
                    GlassyPrismCard {
                        Text(
                            "Your daily tree record is starting today! Keep your phone calm to see each day bloom here.",
                            color = PrismColors.TextSecondary,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                items(dailyHistory, key = { it.dateKey }) { rec ->
                    DailyTreeHistoryRow(record = rec)
                }
            }
        } else {
            // Focus Store: Buy Anything (Tree Species, Atmospheres, Companions, Perks)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StoreFilterChip(
                        label = "All Items",
                        selected = selectedStoreFilter == null,
                        onClick = { selectedStoreFilter = null }
                    )
                    StoreItemCategory.entries.forEach { cat ->
                        StoreFilterChip(
                            label = cat.label,
                            selected = selectedStoreFilter == cat,
                            onClick = { selectedStoreFilter = cat }
                        )
                    }
                }
            }

            val visibleCatalog = if (selectedStoreFilter == null) {
                FocusTreeGameEngine.storeCatalog
            } else {
                FocusTreeGameEngine.storeCatalog.filter { it.category == selectedStoreFilter }
            }

            items(visibleCatalog, key = { it.id }) { item ->
                val isOwned = !item.isConsumable && (item.cost == 0 || item.id in ownedItems)
                val isEquipped = when (item.category) {
                    StoreItemCategory.TREE_SPECIES -> equippedSpeciesId == item.id
                    StoreItemCategory.ATMOSPHERE -> equippedAtmosphereId == item.id
                    StoreItemCategory.COMPANION -> equippedCompanionId == item.id
                    StoreItemCategory.POWERUP -> (item.id == "perk_sun_fertilizer" && fertilizerActive) ||
                        (item.id != "perk_sun_fertilizer" && item.id in ownedItems)
                }
                StoreCatalogCard(
                    item = item,
                    focusPoints = focusPoints,
                    isOwned = isOwned,
                    isEquipped = isEquipped,
                    onAction = { viewModel.purchaseOrEquipStoreItem(item) }
                )
            }
        }
    }
}

@Composable
fun AnimatedFocusTreeCanvas(
    stage: TreeGrowthStage,
    growthFraction: Float,
    speciesItem: FocusStoreItem,
    atmosphereId: String,
    companionId: String,
    fertilizerActive: Boolean,
    modifier: Modifier = Modifier
) {
    val animatedGrowth by animateFloatAsState(
        targetValue = growthFraction.coerceIn(0.08f, 1.0f),
        animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing),
        label = "treeGrowthScale"
    )
    val infinite = rememberInfiniteTransition(label = "treeSanctuary")
    val swayPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2f * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(4200, easing = LinearEasing), RepeatMode.Restart),
        label = "sway"
    )
    val shimmerPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(3400, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmer"
    )

    val primaryLeaf = Color(speciesItem.accentHex)
    val secondaryLeaf = Color(speciesItem.secondaryHex)

    Box(
        modifier = modifier.background(
            Brush.verticalGradient(
                colors = when (atmosphereId) {
                    "fx_aurora_ribbons" -> listOf(Color(0xFF0A2E38), Color(0xFF1A1642), Color(0xFF0A1424))
                    "fx_starlight_mist" -> listOf(Color(0xFF1E1B4B), Color(0xFF172554), Color(0xFF090D1C))
                    else -> listOf(Color(0xFF0D1730), Color(0xFF151C3B), Color(0xFF0A101E))
                }
            )
        )
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val groundY = h * 0.86f
            val sway = sin(swayPhase) * (6.dp.toPx() * (0.4f + animatedGrowth))

            // Atmosphere Sky Effects
            if (atmosphereId == "fx_aurora_ribbons") {
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color(0x382DD4BF),
                            Color(0x32C084FC),
                            Color.Transparent
                        )
                    ),
                    topLeft = Offset(0f, h * 0.06f),
                    size = Size(w, h * 0.24f)
                )
            }
            if (atmosphereId == "fx_starlight_mist" || stage.level >= 4) {
                for (i in 0 until 14) {
                    val sx = w * (((i * 73 + 17) % 100) / 100f)
                    val sy = h * (((i * 37 + 11) % 58) / 100f)
                    val pulse = 0.35f + 0.65f * ((sin(swayPhase + i) + 1f) / 2f)
                    drawCircle(
                        color = Color.White.copy(alpha = pulse * 0.7f),
                        radius = (1.3f + (i % 3) * 0.6f).dp.toPx(),
                        center = Offset(sx, sy)
                    )
                }
            }

            // Rolling Sanctuary Hill & Soft Halo Ground
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(
                        primaryLeaf.copy(alpha = 0.24f),
                        Color(0xFF0D1B2A)
                    )
                ),
                topLeft = Offset(w * 0.08f, groundY - 14.dp.toPx()),
                size = Size(w * 0.84f, h * 0.24f)
            )

            // Trunk & Roots scaled proportionally by growthFraction (bigger when less interactive!)
            val treeHeight = h * (0.18f + animatedGrowth * 0.50f)
            val trunkBaseW = (10.dp.toPx() + animatedGrowth * 18.dp.toPx())
            val topX = cx + sway * 0.55f
            val topY = groundY - treeHeight

            val trunkColor = Color(0xFF6B4C3B)
            val trunkHighlight = Color(0xFF8C654E)
            val trunkPath = Path().apply {
                moveTo(cx - trunkBaseW * 0.65f, groundY + 4.dp.toPx())
                quadraticBezierTo(cx - trunkBaseW * 0.32f, groundY - treeHeight * 0.45f, topX - trunkBaseW * 0.14f, topY)
                lineTo(topX + trunkBaseW * 0.14f, topY)
                quadraticBezierTo(cx + trunkBaseW * 0.32f, groundY - treeHeight * 0.45f, cx + trunkBaseW * 0.65f, groundY + 4.dp.toPx())
                close()
            }
            drawPath(
                path = trunkPath,
                brush = Brush.horizontalGradient(listOf(trunkColor, trunkHighlight, trunkColor))
            )

            // Main Branches for Sapling and above
            if (stage.level >= 2 || animatedGrowth > 0.28f) {
                val bY1 = groundY - treeHeight * 0.56f
                val bSpan = treeHeight * 0.34f
                drawLine(
                    color = trunkHighlight,
                    start = Offset(cx + sway * 0.25f, bY1),
                    end = Offset(cx - bSpan + sway * 0.6f, bY1 - bSpan * 0.65f),
                    strokeWidth = trunkBaseW * 0.34f,
                    cap = StrokeCap.Round
                )
                drawLine(
                    color = trunkHighlight,
                    start = Offset(cx + sway * 0.25f, bY1 - treeHeight * 0.08f),
                    end = Offset(cx + bSpan + sway * 0.7f, bY1 - bSpan * 0.72f),
                    strokeWidth = trunkBaseW * 0.32f,
                    cap = StrokeCap.Round
                )
            }

            // Foliage Canopy Clusters scaled by growthFraction
            val clusterR = (22.dp.toPx() + animatedGrowth * 48.dp.toPx())
            if (fertilizerActive || stage.level >= 3) {
                drawCircle(
                    color = primaryLeaf.copy(alpha = 0.18f),
                    radius = clusterR * 1.48f,
                    center = Offset(topX, topY)
                )
            }

            val clusters = mutableListOf(
                Triple(Offset(topX, topY - clusterR * 0.18f), clusterR, primaryLeaf),
                Triple(Offset(topX - clusterR * 0.75f, topY + clusterR * 0.24f), clusterR * 0.78f, secondaryLeaf),
                Triple(Offset(topX + clusterR * 0.78f, topY + clusterR * 0.22f), clusterR * 0.80f, secondaryLeaf)
            )
            if (stage.level >= 2 || animatedGrowth >= 0.40f) {
                clusters.add(Triple(Offset(topX - clusterR * 0.42f, topY - clusterR * 0.56f), clusterR * 0.70f, primaryLeaf))
                clusters.add(Triple(Offset(topX + clusterR * 0.44f, topY - clusterR * 0.54f), clusterR * 0.72f, secondaryLeaf))
            }
            if (stage.level >= 4 || animatedGrowth >= 0.72f) {
                clusters.add(Triple(Offset(topX, topY - clusterR * 0.82f), clusterR * 0.68f, secondaryLeaf))
            }

            clusters.forEach { (centerPt, rad, tint) ->
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(tint.copy(alpha = 0.94f), tint.copy(alpha = 0.48f)),
                        center = Offset(centerPt.x - rad * 0.2f, centerPt.y - rad * 0.25f),
                        radius = rad * 1.1f
                    ),
                    radius = rad,
                    center = centerPt
                )
            }

            // Species-Specific Falling Petals / Dewdrops
            if (speciesItem.id == "species_sakura" || stage.level >= 3) {
                for (i in 0 until 7) {
                    val dropProgress = (shimmerPhase + i * 0.14f) % 1f
                    val px = topX + ((i - 3) * 26.dp.toPx()) + sin(swayPhase + i) * 8.dp.toPx()
                    val py = topY + dropProgress * (treeHeight * 0.88f)
                    drawCircle(
                        color = secondaryLeaf.copy(alpha = (1f - dropProgress) * 0.85f),
                        radius = 3.dp.toPx(),
                        center = Offset(px, py)
                    )
                }
            }

            // Lantern Fireflies
            if (atmosphereId == "fx_fireflies") {
                for (i in 0 until 9) {
                    val angle = swayPhase + i * 0.9f
                    val fx = cx + cos(angle) * (40.dp.toPx() + (i % 3) * 28.dp.toPx())
                    val fy = groundY - treeHeight * (0.32f + (i % 5) * 0.14f) + sin(angle * 1.4f) * 10.dp.toPx()
                    drawCircle(
                        color = Color(0xFFFDE047).copy(alpha = 0.35f),
                        radius = 7.dp.toPx(),
                        center = Offset(fx, fy)
                    )
                    drawCircle(
                        color = Color(0xFFFEF08A),
                        radius = 2.6.dp.toPx(),
                        center = Offset(fx, fy)
                    )
                }
            }

            // Sanctuary Companion
            when (companionId) {
                "comp_prism_owl" -> {
                    val ox = cx - treeHeight * 0.22f + sway * 0.4f
                    val oy = groundY - treeHeight * 0.60f
                    drawCircle(Color(0xFF94A3B8), radius = 9.dp.toPx(), center = Offset(ox, oy))
                    drawCircle(Color(0xFFFCD34D), radius = 2.1.dp.toPx(), center = Offset(ox - 3.dp.toPx(), oy - 2.dp.toPx()))
                    drawCircle(Color(0xFFFCD34D), radius = 2.1.dp.toPx(), center = Offset(ox + 3.dp.toPx(), oy - 2.dp.toPx()))
                }
                "comp_bluebird" -> {
                    val bx = topX + clusterR * 0.55f
                    val by = topY - clusterR * 0.15f
                    drawCircle(Color(0xFF38BDF8), radius = 7.dp.toPx(), center = Offset(bx, by))
                    drawCircle(Color(0xFFBAE6FD), radius = 4.dp.toPx(), center = Offset(bx + 3.dp.toPx(), by - 3.dp.toPx()))
                }
                "comp_crystal_fox" -> {
                    val fx = cx + trunkBaseW * 1.45f
                    val fy = groundY - 5.dp.toPx()
                    drawOval(Color(0xFFFB923C), topLeft = Offset(fx - 13.dp.toPx(), fy - 8.dp.toPx()), size = Size(24.dp.toPx(), 13.dp.toPx()))
                    drawCircle(Color(0xFFFED7AA), radius = 6.dp.toPx(), center = Offset(fx - 9.dp.toPx(), fy - 4.dp.toPx()))
                }
            }
        }
    }
}

@Composable
private fun DailyTreeHistoryRow(record: DailyTreeRecord) {
    val stage = TreeGrowthStage.entries.firstOrNull { it.level == record.stageLevel } ?: TreeGrowthStage.SEEDLING
    val species = FocusTreeGameEngine.storeCatalog.firstOrNull { it.id == record.speciesId }
        ?: FocusTreeGameEngine.storeCatalog.first()
    val accent = Color(species.accentHex)

    GlassyPrismCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accent.copy(alpha = 0.18f),
                    border = BorderStroke(0.75.dp, accent.copy(alpha = 0.45f)),
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.Park, contentDescription = null, tint = accent, modifier = Modifier.size(22.dp))
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Text(
                        "${record.dateKey} • ${stage.title}",
                        color = PrismColors.TextPrimary,
                        fontSize = 13.5.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Unused ${formatHrsMins(record.unusedMinutes)} • Used ${formatHrsMins(record.usedMinutes)} • ${record.growthPercent}% tree",
                        color = PrismColors.TextSecondary,
                        fontSize = 11.sp
                    )
                }
            }
            if (record.pointsAwarded > 0) {
                PrismBadge(text = "+${record.pointsAwarded} pts", accent = PrismColors.WarningAmber)
            } else {
                PrismBadge(text = "Stage ${stage.level + 1}", accent = accent)
            }
        }
    }
}

@Composable
private fun StoreCatalogCard(
    item: FocusStoreItem,
    focusPoints: Int,
    isOwned: Boolean,
    isEquipped: Boolean,
    onAction: () -> Unit
) {
    val accent = Color(item.accentHex)
    val canAfford = focusPoints >= item.cost

    GlassyPrismCard(highlighted = isEquipped) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = accent.copy(alpha = 0.18f),
                    border = BorderStroke(0.8.dp, accent.copy(alpha = 0.55f)),
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = when (item.category) {
                                StoreItemCategory.TREE_SPECIES -> Icons.Rounded.Park
                                StoreItemCategory.POWERUP -> Icons.Rounded.AutoAwesome
                                else -> Icons.Rounded.Stars
                            },
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(23.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            item.name,
                            color = PrismColors.TextPrimary,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        PrismBadge(text = item.category.label.uppercase(), accent = accent)
                    }
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        item.description,
                        color = PrismColors.TextSecondary,
                        fontSize = 11.5.sp
                    )
                }
            }

            Spacer(modifier = Modifier.width(10.dp))

            Button(
                onClick = onAction,
                shape = RoundedCornerShape(12.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = when {
                        isEquipped -> PrismColors.SuccessGreen.copy(alpha = 0.24f)
                        isOwned -> PrismColors.AccentBlue.copy(alpha = 0.22f)
                        canAfford -> accent
                        else -> Color(0x22FFFFFF)
                    },
                    contentColor = when {
                        isEquipped -> PrismColors.SuccessGreen
                        isOwned -> PrismColors.AccentBlue
                        canAfford -> Color(0xFF07111E)
                        else -> PrismColors.TextMuted
                    }
                )
            ) {
                Text(
                    text = when {
                        isEquipped -> "Equipped"
                        isOwned -> "Equip"
                        else -> "Buy ${item.cost}"
                    },
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun TreeSegmentPill(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = if (selected) PrismColors.AccentTeal.copy(alpha = 0.22f) else Color(0x16FFFFFF),
        border = BorderStroke(
            0.8.dp,
            if (selected) PrismColors.AccentTeal.copy(alpha = 0.65f) else PrismColors.HairlineBorder
        )
    ) {
        Row(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) PrismColors.AccentTeal else PrismColors.TextSecondary,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                label,
                color = if (selected) PrismColors.TextPrimary else PrismColors.TextSecondary,
                fontSize = 11.5.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}

@Composable
private fun TreeMetricBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0x16FFFFFF),
        border = BorderStroke(0.75.dp, Color(0x20FFFFFF))
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(label, color = PrismColors.TextMuted, fontSize = 10.sp)
            Spacer(modifier = Modifier.height(2.dp))
            Text(value, color = accent, fontSize = 13.5.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun StoreFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (selected) PrismColors.AccentBlue.copy(alpha = 0.24f) else Color(0x16FFFFFF),
        border = BorderStroke(0.75.dp, if (selected) PrismColors.AccentBlue else PrismColors.HairlineBorder),
        modifier = Modifier.clickable(onClick = onClick)
    ) {
        Text(
            label,
            color = if (selected) PrismColors.TextPrimary else PrismColors.TextSecondary,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
        )
    }
}

private fun formatHrsMins(totalMinutes: Int): String {
    val safe = totalMinutes.coerceAtLeast(0)
    val h = safe / 60
    val m = safe % 60
    return if (h > 0) "${h}h ${m}m" else "${m}m"
}
