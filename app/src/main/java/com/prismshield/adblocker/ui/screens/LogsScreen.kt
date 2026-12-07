package com.prismshield.adblocker.ui.screens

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
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.data.RuleAction
import com.prismshield.adblocker.data.RuleCategory
import com.prismshield.adblocker.data.TrafficDecision
import com.prismshield.adblocker.data.TrafficLogEntry
import com.prismshield.adblocker.data.TrafficSource
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class LogFilter(val label: String) {
    ALL("All"),
    BLOCKED("Blocked"),
    ALLOWED("Allowed"),
    CACHED("Cached"),
    BROWSER("Browser")
}

@Composable
fun LogsScreen(viewModel: MainViewModel) {
    val repo = viewModel.repository
    val logs by repo.logs.collectAsState()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(LogFilter.ALL) }
    val timeFormat = remember { SimpleDateFormat("HH:mm:ss", Locale.getDefault()) }

    val filteredLogs = remember(logs, query, filter) {
        logs.filter { entry ->
            val matchFilter = when (filter) {
                LogFilter.ALL -> true
                LogFilter.BLOCKED -> entry.decision == TrafficDecision.BLOCKED
                LogFilter.ALLOWED -> entry.decision == TrafficDecision.ALLOWED || entry.decision == TrafficDecision.WHITELISTED
                LogFilter.CACHED -> entry.decision == TrafficDecision.CACHED
                LogFilter.BROWSER -> entry.source == TrafficSource.PRISM_BROWSER
            }
            val matchQuery = query.isBlank() ||
                entry.domain.contains(query.trim(), ignoreCase = true) ||
                entry.reason.contains(query.trim(), ignoreCase = true)
            matchFilter && matchQuery
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            GlassyPrismCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Live Traffic & Shield Log",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PrismColors.TextPrimary
                        )
                        Text(
                            text = "${logs.size} recent DNS & browser events • Tap to Block or Whitelist",
                            fontSize = 11.sp,
                            color = PrismColors.TextSecondary
                        )
                    }
                    IconButton(onClick = { repo.clearLogs() }) {
                        Icon(
                            Icons.Rounded.DeleteSweep,
                            contentDescription = "Clear Logs",
                            tint = PrismColors.PrismCoral
                        )
                    }
                }
            }
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                placeholder = { Text("Filter by domain or rule...", color = PrismColors.TextMuted, fontSize = 13.sp) },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = PrismColors.PrismCyan) },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = PrismColors.PrismCyan,
                    unfocusedBorderColor = Color(0x33FFFFFF),
                    focusedTextColor = PrismColors.TextPrimary,
                    unfocusedTextColor = PrismColors.TextPrimary,
                    focusedContainerColor = Color(0x18FFFFFF),
                    unfocusedContainerColor = Color(0x12FFFFFF)
                ),
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LogFilter.entries.forEach { tab ->
                    FilterChip(
                        selected = filter == tab,
                        onClick = { filter = tab },
                        label = { Text(tab.label, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = PrismColors.PrismCyan.copy(alpha = 0.22f),
                            selectedLabelColor = PrismColors.PrismCyan,
                            containerColor = Color(0x14FFFFFF),
                            labelColor = PrismColors.TextSecondary
                        )
                    )
                }
            }
        }

        if (filteredLogs.isEmpty()) {
            item {
                GlassyPrismCard {
                    Text(
                        text = "No traffic events yet",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Arm PrismShield on the Shield tab or browse in the Prism Browser to watch live DNS and adblocking events stream here.",
                        fontSize = 12.sp,
                        color = PrismColors.TextSecondary
                    )
                }
            }
        } else {
            items(filteredLogs, key = { it.id }) { entry ->
                LogEntryCard(
                    entry = entry,
                    formattedTime = timeFormat.format(Date(entry.timestamp)),
                    onQuickBlock = {
                        repo.addOrUpdateRule(entry.domain, RuleAction.BLOCK, RuleCategory.CUSTOM, "From Log")
                        viewModel.showBanner("Blocked ${entry.domain}")
                    },
                    onQuickAllow = {
                        repo.addOrUpdateRule(entry.domain, RuleAction.ALLOW, RuleCategory.CUSTOM, "Whitelisted from Log")
                        viewModel.showBanner("Whitelisted ${entry.domain}")
                    }
                )
            }
        }
    }
}

@Composable
private fun LogEntryCard(
    entry: TrafficLogEntry,
    formattedTime: String,
    onQuickBlock: () -> Unit,
    onQuickAllow: () -> Unit
) {
    val accent = when (entry.decision) {
        TrafficDecision.BLOCKED -> PrismColors.PrismCoral
        TrafficDecision.ALLOWED -> PrismColors.PrismEmerald
        TrafficDecision.CACHED -> PrismColors.PrismBlue
        TrafficDecision.WHITELISTED -> PrismColors.PrismAmber
    }

    GlassyPrismCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.domain,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrismColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrismBadge(text = entry.decision.name, accent = accent)
                    Text(
                        text = "${entry.queryType} • ${entry.latencyMs}ms • $formattedTime",
                        fontSize = 10.sp,
                        color = PrismColors.TextMuted
                    )
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = entry.reason,
                    fontSize = 11.sp,
                    color = PrismColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            if (entry.decision == TrafficDecision.BLOCKED) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(PrismColors.PrismEmerald.copy(alpha = 0.16f))
                        .clickable { onQuickAllow() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Rounded.CheckCircle,
                        contentDescription = "Allow",
                        tint = PrismColors.PrismEmerald,
                        modifier = Modifier.size(16.dp)
                    )
                }
            } else {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(PrismColors.PrismCoral.copy(alpha = 0.16f))
                        .clickable { onQuickBlock() }
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(
                        Icons.Rounded.Block,
                        contentDescription = "Block",
                        tint = PrismColors.PrismCoral,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}
