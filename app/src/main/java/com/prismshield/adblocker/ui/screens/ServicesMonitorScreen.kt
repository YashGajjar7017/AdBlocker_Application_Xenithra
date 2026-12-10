package com.prismshield.adblocker.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import com.prismshield.adblocker.data.DiscoveredService
import com.prismshield.adblocker.data.ServiceWatchMode
import com.prismshield.adblocker.data.ServiceWatchRule
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors

@Composable
fun ServicesMonitorScreen(
    viewModel: MainViewModel,
    initialSubtab: Int = 0,
    openBulkEditorInitially: Boolean = false,
    onBulkEditorHandled: () -> Unit = {}
) {
    val repo = viewModel.repository
    val monitor = repo.serviceMonitor
    val serviceRules by monitor.serviceRules.collectAsState()
    val discoveredServices by monitor.discoveredServices.collectAsState()
    val telemetry by monitor.telemetry.collectAsState()

    var showAddDialog by remember { mutableStateOf(false) }
    var editingRule by remember { mutableStateOf<ServiceWatchRule?>(null) }
    var activeSubtab by remember(initialSubtab) { mutableIntStateOf(initialSubtab.coerceIn(0, 4)) }
    LaunchedEffect(initialSubtab) {
        activeSubtab = initialSubtab.coerceIn(0, 4)
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Unified Control Hub Switcher: Domains | Services | Logs | Planner | Profile
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0x16FFFFFF))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            listOf(
                0 to "Domains",
                1 to "Services",
                2 to "Logs",
                4 to "Planner",
                3 to "Profile"
            ).forEach { (idx, label) ->
                val active = activeSubtab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) PrismColors.AccentBlue.copy(alpha = 0.24f) else Color.Transparent)
                        .clickable { activeSubtab = idx }
                        .padding(vertical = 8.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = label,
                        fontSize = 10.5.sp,
                        fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (active) PrismColors.AccentBlue else PrismColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        if (activeSubtab == 0) {
            DomainsScreen(
                viewModel = viewModel,
                openBulkEditorInitially = openBulkEditorInitially,
                onBulkEditorHandled = onBulkEditorHandled
            )
        } else if (activeSubtab == 2) {
            LogsScreen(viewModel = viewModel)
        } else if (activeSubtab == 3) {
            ToolboxScreen(viewModel = viewModel)
        } else if (activeSubtab == 4) {
            PlannerScreen(viewModel = viewModel)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
        // Microservice Monitor Header Card
        item {
            GlassyPrismCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(PrismColors.PrismEmerald)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Traffic Microservice Monitor",
                                fontSize = 19.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = PrismColors.TextPrimary
                            )
                            Text(
                                text = "${telemetry.totalInspected} inspected • ${telemetry.totalRuleMatches} rule hits • ${telemetry.totalBlockedByServices} service blocks",
                                fontSize = 11.sp,
                                color = PrismColors.PrismCyan
                            )
                        }
                    }
                    PrismBadge(
                        text = "LIVE",
                        accent = PrismColors.PrismEmerald
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Master "Block All Watched Services" toggle
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0x18FFFFFF))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                        Text(
                            text = "Block All Watched Services",
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = PrismColors.TextPrimary
                        )
                        Text(
                            text = "Turns all observed & manual service rules into active blockers",
                            fontSize = 11.sp,
                            color = PrismColors.TextSecondary
                        )
                    }
                    Switch(
                        checked = telemetry.blockAllServices,
                        onCheckedChange = {
                            repo.setBlockAllServices(it)
                            viewModel.showBanner(
                                if (it) "All watched services set to BLOCK"
                                else "Block All Services disabled"
                            )
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = PrismColors.VoidBlack,
                            checkedTrackColor = PrismColors.PrismCoral
                        )
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Button(
                    onClick = { showAddDialog = true },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrismColors.PrismCyan,
                        contentColor = PrismColors.VoidBlack
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Add Manual Observe / Block Service", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { viewModel.stopAllMicroservices() },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrismColors.DangerRed.copy(alpha = 0.22f),
                        contentColor = PrismColors.DangerRed
                    )
                ) {
                    Icon(Icons.Rounded.PauseCircle, contentDescription = null, modifier = Modifier.size(17.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Stop All Microservices & Background Guard", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                }
            }
        }

        // Manual Service Watch Rules Section
        item {
            Text(
                text = "Manual Service Watch Rules (${serviceRules.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = PrismColors.TextPrimary
            )
        }

        items(serviceRules, key = { it.id }) { rule ->
            ServiceRuleCard(
                rule = rule,
                onEdit = { editingRule = rule },
                onSetMode = { mode ->
                    monitor.setRuleMode(rule.id, mode)
                    viewModel.showBanner("${rule.name}: ${mode.label}")
                },
                onDelete = { monitor.deleteServiceRule(rule.id) }
            )
        }

        // Auto-Discovered Live Services Section
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Hub, contentDescription = null, tint = PrismColors.PrismViolet, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Live Discovered Services (${discoveredServices.size})",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                }
                if (discoveredServices.isNotEmpty()) {
                    Text(
                        text = "Clear",
                        fontSize = 12.sp,
                        color = PrismColors.PrismCyan,
                        modifier = Modifier.clickable { monitor.clearDiscovered() }
                    )
                }
            }
        }

        if (discoveredServices.isEmpty()) {
            item {
                GlassyPrismCard {
                    Text(
                        text = "Waiting for live network traffic...",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrismColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Arm the Shield VPN or browse in Prism Browser. Every vendor/service your device contacts appears here with 1-tap Observe or Block.",
                        fontSize = 12.sp,
                        color = PrismColors.TextSecondary
                    )
                }
            }
        } else {
            items(discoveredServices, key = { it.rootDomain }) { svc ->
                DiscoveredServiceRow(
                    service = svc,
                    onObserve = {
                        monitor.promoteDiscoveredService(svc.rootDomain, ServiceWatchMode.OBSERVE_ONLY)
                        viewModel.showBanner("Observing ${svc.rootDomain}")
                    },
                    onBlock = {
                        monitor.promoteDiscoveredService(svc.rootDomain, ServiceWatchMode.OBSERVE_AND_BLOCK)
                        viewModel.showBanner("Blocking service ${svc.rootDomain}")
                    }
                )
            }
        }
        } // end LazyColumn
        } // end else (Services tab)
    } // end Column

    if (showAddDialog || editingRule != null) {
        ServiceRuleEditDialog(
            initial = editingRule,
            onDismiss = {
                showAddDialog = false
                editingRule = null
            },
            onSave = { name, patterns, mode, note ->
                val ok = monitor.addOrUpdateServiceRule(
                    name = name,
                    rawPatterns = patterns,
                    mode = mode,
                    note = note,
                    existingId = editingRule?.id
                )
                if (ok) {
                    viewModel.showBanner(
                        if (editingRule != null) "Updated service rule" else "Added service watcher"
                    )
                    showAddDialog = false
                    editingRule = null
                } else {
                    viewModel.showBanner("Provide a service name and at least one domain or keyword")
                }
            }
        )
    }
}

@Composable
private fun ServiceRuleCard(
    rule: ServiceWatchRule,
    onEdit: () -> Unit,
    onSetMode: (ServiceWatchMode) -> Unit,
    onDelete: () -> Unit
) {
    val accent = when (rule.mode) {
        ServiceWatchMode.OBSERVE_ONLY -> PrismColors.PrismCyan
        ServiceWatchMode.OBSERVE_AND_BLOCK -> PrismColors.PrismCoral
        ServiceWatchMode.PAUSED -> PrismColors.TextMuted
    }

    GlassyPrismCard(
        cornerRadius = 18.dp,
        highlighted = rule.mode != ServiceWatchMode.PAUSED,
        contentPadding = PaddingValues(14.dp),
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.name,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrismColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = rule.patterns.joinToString(", "),
                    fontSize = 11.sp,
                    color = PrismColors.PrismBlue,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = PrismColors.PrismCyan, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(30.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = PrismColors.TextMuted, modifier = Modifier.size(16.dp))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Hits: ${rule.observedHits} • Blocked: ${rule.blockedHits}" +
                    if (rule.lastMatchedDomain.isNotEmpty()) " • Last: ${rule.lastMatchedDomain}" else "",
                fontSize = 10.sp,
                color = PrismColors.TextSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f).padding(end = 8.dp)
            )
            PrismBadge(text = rule.mode.label.uppercase(), accent = accent)
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            ModeActionChip(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Visibility,
                label = "Observe",
                selected = rule.mode == ServiceWatchMode.OBSERVE_ONLY,
                accent = PrismColors.PrismCyan,
                onClick = { onSetMode(ServiceWatchMode.OBSERVE_ONLY) }
            )
            ModeActionChip(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.Block,
                label = "Block",
                selected = rule.mode == ServiceWatchMode.OBSERVE_AND_BLOCK,
                accent = PrismColors.PrismCoral,
                onClick = { onSetMode(ServiceWatchMode.OBSERVE_AND_BLOCK) }
            )
            ModeActionChip(
                modifier = Modifier.weight(1f),
                icon = Icons.Rounded.PauseCircle,
                label = "Pause",
                selected = rule.mode == ServiceWatchMode.PAUSED,
                accent = PrismColors.TextSecondary,
                onClick = { onSetMode(ServiceWatchMode.PAUSED) }
            )
        }
    }
}

@Composable
private fun ModeActionChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(10.dp),
        color = if (selected) accent.copy(alpha = 0.22f) else Color(0x12FFFFFF),
        border = BorderStroke(1.dp, if (selected) accent else Color(0x22FFFFFF))
    ) {
        Row(
            modifier = Modifier.padding(vertical = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(icon, contentDescription = label, tint = if (selected) accent else PrismColors.TextSecondary, modifier = Modifier.size(13.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text(label, fontSize = 11.sp, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, color = if (selected) accent else PrismColors.TextSecondary)
        }
    }
}

@Composable
private fun DiscoveredServiceRow(
    service: DiscoveredService,
    onObserve: () -> Unit,
    onBlock: () -> Unit
) {
    GlassyPrismCard(
        cornerRadius = 16.dp,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                Text(
                    text = service.rootDomain,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = PrismColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${service.totalHits} hits (${service.blockedHits} blocked) • ${service.sampleSubdomains.firstOrNull() ?: ""}",
                    fontSize = 10.sp,
                    color = PrismColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Surface(
                    onClick = onObserve,
                    shape = RoundedCornerShape(10.dp),
                    color = PrismColors.PrismCyan.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, PrismColors.PrismCyan.copy(alpha = 0.5f))
                ) {
                    Text("Observe", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrismColors.PrismCyan, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                }
                Surface(
                    onClick = onBlock,
                    shape = RoundedCornerShape(10.dp),
                    color = PrismColors.PrismCoral.copy(alpha = 0.16f),
                    border = BorderStroke(1.dp, PrismColors.PrismCoral.copy(alpha = 0.5f))
                ) {
                    Text("Block", fontSize = 10.sp, fontWeight = FontWeight.Bold, color = PrismColors.PrismCoral, modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp))
                }
            }
        }
    }
}

@Composable
private fun ServiceRuleEditDialog(
    initial: ServiceWatchRule?,
    onDismiss: () -> Unit,
    onSave: (name: String, patterns: String, mode: ServiceWatchMode, note: String) -> Unit
) {
    var name by remember { mutableStateOf(initial?.name ?: "") }
    var patterns by remember { mutableStateOf(initial?.patterns?.joinToString(", ") ?: "") }
    var mode by remember { mutableStateOf(initial?.mode ?: ServiceWatchMode.OBSERVE_ONLY) }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1328),
        titleContentColor = PrismColors.TextPrimary,
        textContentColor = PrismColors.TextSecondary,
        title = {
            Text(
                text = if (initial == null) "Add Service Microservice Rule" else "Edit Service Rule",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Service Name") },
                    placeholder = { Text("e.g. Instagram Tracking or Game Ads") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = patterns,
                    onValueChange = { patterns = it },
                    label = { Text("Domains, *.wildcards, or keywords (comma-separated)") },
                    placeholder = { Text("*.instagram.com, telemetry, pixel.facebook.com") },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ServiceWatchMode.entries.forEach { m ->
                        FilterChip(
                            selected = mode == m,
                            onClick = { mode = m },
                            label = { Text(m.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = PrismColors.PrismCyan.copy(alpha = 0.25f),
                                selectedLabelColor = PrismColors.PrismCyan
                            )
                        )
                    }
                }
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Note (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name, patterns, mode, note) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrismColors.PrismCyan,
                    contentColor = PrismColors.VoidBlack
                )
            ) {
                Text("Save", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PrismColors.TextSecondary)
            }
        }
    )
}
