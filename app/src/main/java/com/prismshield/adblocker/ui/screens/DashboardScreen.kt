package com.prismshield.adblocker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.data.BuiltInBlocklists
import com.prismshield.adblocker.data.RuleCategory
import com.prismshield.adblocker.data.ShieldLevel
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.AnimatedPrismShieldOrb
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.components.SparklineBars
import com.prismshield.adblocker.ui.theme.PrismColors

@Composable
fun DashboardScreen(
    viewModel: MainViewModel,
    onToggleVpn: () -> Unit,
    onOpenBrowser: () -> Unit,
    onOpenBulkDomains: () -> Unit,
    onOpenServices: () -> Unit = {}
) {
    val repo = viewModel.repository
    val isVpnRunning by repo.isVpnRunning.collectAsState()
    val isPaused by repo.isProtectionPaused.collectAsState()
    val shieldLevel by repo.shieldLevel.collectAsState()
    val enabledCategories by repo.enabledCategories.collectAsState()
    val customRules by repo.customRules.collectAsState()
    val stats by repo.stats.collectAsState()
    val selectedDns by repo.selectedDnsProvider.collectAsState()
    val useDoh by repo.useDoh.collectAsState()
    val blockYtVideos by repo.blockYtVideos.collectAsState()
    val bundled500kEnabled by repo.bundled500kEnabled.collectAsState()
    val bundled500kCount by repo.bundled500kCount.collectAsState()
    val serviceTelemetry by repo.serviceMonitor.telemetry.collectAsState()
    val serviceRules by repo.serviceMonitor.serviceRules.collectAsState()

    val totalRuleCount = repo.blockEngine.getTotalActiveBuiltinCount() +
        customRules.count { it.enabled } +
        serviceRules.size

    val blockRate = if (stats.totalQueries > 0) {
        ((stats.blockedCount * 100f) / stats.totalQueries).coerceIn(0f, 100f)
    } else 0f

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "PrismShield",
                        fontSize = 26.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = if (isVpnRunning) {
                            "Background DNS Shield • ${if (useDoh) "Encrypted DoH" else selectedDns.name}"
                        } else {
                            "System-Wide Ad & Tracker Blocker"
                        },
                        fontSize = 12.sp,
                        color = PrismColors.TextSecondary
                    )
                }
                PrismBadge(
                    text = "${formatCompact(totalRuleCount.toLong())} Rules",
                    accent = PrismColors.PrismCyan
                )
            }
        }

        // Hero Prism Orb Card
        item {
            GlassyPrismCard(
                highlighted = isVpnRunning && !isPaused,
                contentPadding = PaddingValues(vertical = 18.dp, horizontal = 16.dp)
            ) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    AnimatedPrismShieldOrb(
                        isActive = isVpnRunning,
                        isPaused = isPaused,
                        blockedToday = stats.blockedToday,
                        onToggle = onToggleVpn
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isVpnRunning) {
                            QuickPillButton(
                                icon = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                                label = if (isPaused) "Resume" else "Pause",
                                accent = if (isPaused) PrismColors.PrismEmerald else PrismColors.PrismAmber,
                                onClick = { viewModel.togglePause() }
                            )
                        }
                        QuickPillButton(
                            icon = Icons.Rounded.Public,
                            label = "Prism Browser",
                            accent = PrismColors.PrismCyan,
                            onClick = onOpenBrowser
                        )
                        QuickPillButton(
                            icon = Icons.Rounded.Bolt,
                            label = "Edit Domains",
                            accent = PrismColors.PrismMagenta,
                            onClick = onOpenBulkDomains
                        )
                    }
                }
            }
        }

        // 4 Glassy Stat Tiles
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatGlassTile(
                    modifier = Modifier.weight(1f),
                    label = "Total Blocked",
                    value = formatCompact(stats.blockedCount),
                    accent = PrismColors.PrismCyan,
                    icon = Icons.Rounded.Shield
                )
                StatGlassTile(
                    modifier = Modifier.weight(1f),
                    label = "Data Saved",
                    value = formatBytes(stats.estimatedBytesSaved),
                    accent = PrismColors.PrismViolet,
                    icon = Icons.Rounded.Speed
                )
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                StatGlassTile(
                    modifier = Modifier.weight(1f),
                    label = "Block Rate",
                    value = String.format("%.1f%%", blockRate),
                    accent = PrismColors.PrismMagenta,
                    icon = Icons.Rounded.Security
                )
                StatGlassTile(
                    modifier = Modifier.weight(1f),
                    label = "Cache Hits",
                    value = formatCompact(stats.cachedCount),
                    accent = PrismColors.PrismEmerald,
                    icon = Icons.Rounded.CheckCircle
                )
            }
        }

        // Brave-style Shield Intensity Selector
        item {
            GlassyPrismCard {
                Text(
                    text = "Shield Intensity (Brave Engine)",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrismColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = shieldLevel.subtitle,
                    fontSize = 12.sp,
                    color = PrismColors.TextSecondary
                )
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ShieldLevel.entries.forEach { level ->
                        val selected = level == shieldLevel
                        val chipShape = RoundedCornerShape(14.dp)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(chipShape)
                                .background(
                                    if (selected) {
                                        Brush.linearGradient(
                                            listOf(
                                                PrismColors.PrismCyan.copy(alpha = 0.25f),
                                                PrismColors.PrismViolet.copy(alpha = 0.30f)
                                            )
                                        )
                                    } else {
                                        Brush.linearGradient(
                                            listOf(Color(0x14FFFFFF), Color(0x14FFFFFF))
                                        )
                                    },
                                    chipShape
                                )
                                .clickable { viewModel.setShieldLevel(level) }
                                .padding(vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = level.label,
                                fontSize = 12.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) PrismColors.PrismCyan else PrismColors.TextSecondary
                            )
                        }
                    }
                }
            }
        }

        // YouTube Focus Guard: Permanent Shorts Block + Toggleable Video Blocker
        item {
            GlassyPrismCard(highlighted = true) {
                Text(
                    text = "YouTube Focus Guard",
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrismColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))

                // Permanent Shorts Shield (locked ON)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x18FFFFFF))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "YouTube Shorts Blocker",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrismColors.TextPrimary
                        )
                        Text(
                            text = "Permanently blocks /shorts/, Shorts shelves & reel feeds",
                            fontSize = 11.sp,
                            color = PrismColors.TextSecondary
                        )
                    }
                    PrismBadge(
                        text = "PERMANENT ON",
                        accent = PrismColors.PrismEmerald
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Toggleable Full YouTube Video Blocker
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x14FFFFFF))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Block YouTube Videos",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrismColors.TextPrimary
                        )
                        Text(
                            text = if (blockYtVideos) {
                                "ON • Requires 10-digit Focus PIN to turn off"
                            } else {
                                "Toggle ON to block YouTube videos (10-digit PIN lock)"
                            },
                            fontSize = 11.sp,
                            color = if (blockYtVideos) PrismColors.PrismMagenta else PrismColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = blockYtVideos,
                        onCheckedChange = { viewModel.onYtVideoToggleRequested() },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PrismColors.VoidBlack,
                            checkedTrackColor = PrismColors.PrismMagenta,
                            uncheckedThumbColor = PrismColors.TextSecondary,
                            uncheckedTrackColor = Color(0x33FFFFFF)
                        )
                    )
                }
            }
        }

        // 500k (5 Lakh) Mega Blocklist Bundle + Traffic Microservice Card
        item {
            GlassyPrismCard(highlighted = bundled500kEnabled) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "5 Lakh Mega Blocklist Bundle",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrismColors.TextPrimary
                        )
                        Text(
                            text = if (bundled500kCount > 0) {
                                "${String.format("%,d", bundled500kCount)} offline ad, tracker & malware domains"
                            } else {
                                "Loading 500,000 bundled domains..."
                            },
                            fontSize = 11.sp,
                            color = PrismColors.PrismCyan
                        )
                    }
                    Switch(
                        checked = bundled500kEnabled,
                        onCheckedChange = { repo.setBundled500kEnabled(it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PrismColors.VoidBlack,
                            checkedTrackColor = PrismColors.PrismCyan
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x16FFFFFF))
                        .clickable { onOpenServices() }
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Traffic Microservice Monitor",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = PrismColors.TextPrimary
                        )
                        Text(
                            text = "${serviceRules.size} service watchers • ${serviceTelemetry.totalInspected} inspected",
                            fontSize = 11.sp,
                            color = PrismColors.TextSecondary
                        )
                    }
                    PrismBadge(
                        text = if (serviceTelemetry.blockAllServices) "BLOCKING ALL" else "OPEN",
                        accent = if (serviceTelemetry.blockAllServices) PrismColors.PrismCoral else PrismColors.PrismViolet
                    )
                }
            }
        }

        // 24h Sparkline Card
        item {
            GlassyPrismCard {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "24-Hour Shield Activity",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Text(
                        text = "${stats.totalQueries} queries",
                        fontSize = 12.sp,
                        color = PrismColors.PrismCyan
                    )
                }
                Spacer(modifier = Modifier.height(12.dp))
                SparklineBars(buckets = stats.hourlyBuckets)
            }
        }

        // Category Shield Packs
        item {
            Text(
                text = "Shield Protection Packs",
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = PrismColors.TextPrimary,
                modifier = Modifier.padding(top = 4.dp, bottom = 2.dp)
            )
        }

        val builtinCategories = RuleCategory.entries.filter { it != RuleCategory.CUSTOM }
        items(builtinCategories.size) { index ->
            val category = builtinCategories[index]
            val enabled = enabledCategories.contains(category)
            val count = BuiltInBlocklists.getBuiltInDomainsFor(category).size
            GlassyPrismCard(
                highlighted = enabled,
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = category.label,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = PrismColors.TextPrimary
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "$count domains",
                                fontSize = 11.sp,
                                color = PrismColors.PrismCyan
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = category.description,
                            fontSize = 12.sp,
                            color = PrismColors.TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Switch(
                        checked = enabled,
                        onCheckedChange = { viewModel.toggleCategory(category, it) },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PrismColors.VoidBlack,
                            checkedTrackColor = PrismColors.PrismCyan,
                            uncheckedThumbColor = PrismColors.TextSecondary,
                            uncheckedTrackColor = Color(0x33FFFFFF)
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun StatGlassTile(
    label: String,
    value: String,
    accent: Color,
    icon: ImageVector,
    modifier: Modifier = Modifier
) {
    GlassyPrismCard(
        modifier = modifier,
        cornerRadius = 20.dp,
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column {
                Text(
                    text = value,
                    fontSize = 20.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = PrismColors.TextPrimary
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = label,
                    fontSize = 11.sp,
                    color = PrismColors.TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(accent.copy(alpha = 0.18f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun QuickPillButton(
    icon: ImageVector,
    label: String,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(50),
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.5f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(15.dp)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrismColors.TextPrimary
            )
        }
    }
}

private fun formatCompact(n: Long): String = when {
    n >= 1_000_000 -> String.format("%.1fM", n / 1_000_000.0)
    n >= 1_000 -> String.format("%.1fK", n / 1_000.0)
    else -> n.toString()
}

private fun formatBytes(bytes: Long): String = when {
    bytes < 1024 -> "$bytes B"
    bytes < 1024 * 1024 -> "${bytes / 1024} KB"
    bytes < 1024L * 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    else -> String.format("%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
}
