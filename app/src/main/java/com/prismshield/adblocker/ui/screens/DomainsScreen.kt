package com.prismshield.adblocker.ui.screens

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudDownload
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.prismshield.adblocker.data.DomainParser
import com.prismshield.adblocker.data.DomainRule
import com.prismshield.adblocker.data.RemoteFilterSource
import com.prismshield.adblocker.data.RuleAction
import com.prismshield.adblocker.data.RuleCategory
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors
import java.io.BufferedReader
import java.io.InputStreamReader

private enum class DomainFilterTab(val label: String) {
    ALL("All"),
    BLOCKED("Blocked"),
    ALLOWED("Whitelisted"),
    DISABLED("Paused")
}

@Composable
fun DomainsScreen(
    viewModel: MainViewModel,
    openBulkEditorInitially: Boolean = false,
    onBulkEditorHandled: () -> Unit = {}
) {
    val repo = viewModel.repository
    val rules by repo.customRules.collectAsState()
    val isDownloading by viewModel.isDownloadingList.collectAsState()
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(DomainFilterTab.ALL) }
    var editingRule by remember { mutableStateOf<DomainRule?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var showBulkEditor by remember(openBulkEditorInitially) {
        mutableStateOf(openBulkEditorInitially).also {
            if (openBulkEditorInitially) onBulkEditorHandled()
        }
    }
    var showUrlImportDialog by remember { mutableStateOf(false) }

    val filePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            try {
                context.contentResolver.openInputStream(uri)?.use { stream ->
                    val text = BufferedReader(InputStreamReader(stream)).readText()
                    val count = repo.applyBulkEdit(
                        rawText = text,
                        replaceExisting = false,
                        defaultAction = RuleAction.BLOCK,
                        category = RuleCategory.CUSTOM,
                        note = "Imported file"
                    )
                    viewModel.showBanner("Imported $count domains from file")
                }
            } catch (e: Exception) {
                viewModel.showBanner("File import error: ${e.localizedMessage}")
            }
        }
    }

    val filteredRules = remember(rules, searchQuery, selectedFilter) {
        rules.filter { rule ->
            val matchesFilter = when (selectedFilter) {
                DomainFilterTab.ALL -> true
                DomainFilterTab.BLOCKED -> rule.action == RuleAction.BLOCK
                DomainFilterTab.ALLOWED -> rule.action == RuleAction.ALLOW
                DomainFilterTab.DISABLED -> !rule.enabled
            }
            val matchesQuery = searchQuery.isBlank() ||
                rule.domain.contains(searchQuery.trim(), ignoreCase = true) ||
                rule.note.contains(searchQuery.trim(), ignoreCase = true)
            matchesFilter && matchesQuery
        }
    }

    val blockedTotal = rules.count { it.action == RuleAction.BLOCK && it.enabled }
    val allowedTotal = rules.count { it.action == RuleAction.ALLOW && it.enabled }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Header & Summary Card
        item {
            GlassyPrismCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Domain List Studio",
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PrismColors.TextPrimary
                        )
                        Text(
                            text = "$blockedTotal blocked • $allowedTotal whitelisted • ${rules.size} total",
                            fontSize = 12.sp,
                            color = PrismColors.PrismCyan
                        )
                    }
                    if (isDownloading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = PrismColors.PrismCyan,
                            strokeWidth = 2.5.dp
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Primary Action Row: Add + Bulk Edit Session
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = { showAddDialog = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrismColors.PrismCyan,
                            contentColor = PrismColors.VoidBlack
                        )
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Domain", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }

                    Button(
                        onClick = { showBulkEditor = true },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrismColors.PrismViolet,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Rounded.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Bulk Edit List", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Secondary Actions: Import File, Import URL, Copy/Share
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SmallGlassAction(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.FileOpen,
                        label = "File",
                        onClick = { filePicker.launch(arrayOf("text/*", "*/*")) }
                    )
                    SmallGlassAction(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.CloudDownload,
                        label = "From URL",
                        onClick = { showUrlImportDialog = true }
                    )
                    SmallGlassAction(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.ContentCopy,
                        label = "Copy All",
                        onClick = {
                            clipboard.setText(AnnotatedString(repo.exportCustomRulesAsText()))
                            viewModel.showBanner("Copied ${rules.size} domain rules to clipboard")
                        }
                    )
                    SmallGlassAction(
                        modifier = Modifier.weight(1f),
                        icon = Icons.Rounded.Share,
                        label = "Export",
                        onClick = {
                            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_SUBJECT, "PrismShield Domain List")
                                putExtra(Intent.EXTRA_TEXT, repo.exportCustomRulesAsText())
                            }
                            context.startActivity(Intent.createChooser(shareIntent, "Export Domain List"))
                        }
                    )
                }
            }
        }

        // Search & Filter Chips
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Search domains or notes...", color = PrismColors.TextMuted, fontSize = 13.sp) },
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
                DomainFilterTab.entries.forEach { tab ->
                    val selected = tab == selectedFilter
                    FilterChip(
                        selected = selected,
                        onClick = { selectedFilter = tab },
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

        if (filteredRules.isEmpty()) {
            item {
                GlassyPrismCard {
                    Text(
                        text = "No matching domains",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap 'Add Domain' for a single entry or 'Bulk Edit List' to paste or edit an entire domain list.",
                        fontSize = 12.sp,
                        color = PrismColors.TextSecondary
                    )
                }
            }
        } else {
            items(filteredRules, key = { it.id }) { rule ->
                DomainRuleRow(
                    rule = rule,
                    onEdit = { editingRule = rule },
                    onToggleEnabled = { repo.toggleRuleEnabled(rule.id) },
                    onToggleAction = { repo.toggleRuleAction(rule.id) },
                    onDelete = { repo.deleteRule(rule.id) }
                )
            }
        }
    }

    // Single Domain Add / Edit Session Dialog
    if (showAddDialog || editingRule != null) {
        SingleDomainEditDialog(
            initialRule = editingRule,
            onDismiss = {
                showAddDialog = false
                editingRule = null
            },
            onSave = { domainText, action, category, note ->
                val ok = repo.addOrUpdateRule(
                    domainInput = domainText,
                    action = action,
                    category = category,
                    note = note,
                    existingId = editingRule?.id
                )
                if (ok) {
                    viewModel.showBanner(
                        if (editingRule != null) "Updated rule" else "Added domain rule"
                    )
                    showAddDialog = false
                    editingRule = null
                } else {
                    viewModel.showBanner("Enter a valid domain (e.g. ads.example.com or *.tracker.net)")
                }
            }
        )
    }

    // Full-Screen Bulk Domain List Edit Session
    if (showBulkEditor) {
        BulkDomainEditorDialog(
            existingRules = rules,
            onDismiss = { showBulkEditor = false },
            onApply = { rawText, replaceExisting, defaultAction, category ->
                val count = repo.applyBulkEdit(
                    rawText = rawText,
                    replaceExisting = replaceExisting,
                    defaultAction = defaultAction,
                    category = category,
                    note = "Bulk Edit Session"
                )
                viewModel.showBanner(
                    if (replaceExisting) "Replaced list with $count domains" else "Merged $count domains into list"
                )
                showBulkEditor = false
            }
        )
    }

    // Import Filter List from URL Dialog
    if (showUrlImportDialog) {
        UrlImportDialog(
            onDismiss = { showUrlImportDialog = false },
            onImportPreset = { source ->
                showUrlImportDialog = false
                viewModel.importFromUrl(source)
            },
            onImportCustomUrl = { url, cat ->
                showUrlImportDialog = false
                viewModel.importFromCustomUrl(url, cat, "Custom URL")
            }
        )
    }
}

@Composable
private fun SmallGlassAction(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = Color(0x16FFFFFF),
        border = BorderStroke(1.dp, Color(0x28FFFFFF))
    ) {
        Column(
            modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = label, tint = PrismColors.PrismCyan, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.height(2.dp))
            Text(label, fontSize = 10.sp, color = PrismColors.TextPrimary, maxLines = 1)
        }
    }
}

@Composable
private fun DomainRuleRow(
    rule: DomainRule,
    onEdit: () -> Unit,
    onToggleEnabled: () -> Unit,
    onToggleAction: () -> Unit,
    onDelete: () -> Unit
) {
    val isBlock = rule.action == RuleAction.BLOCK
    val accent = if (isBlock) PrismColors.PrismCoral else PrismColors.PrismEmerald

    GlassyPrismCard(
        cornerRadius = 18.dp,
        highlighted = rule.enabled,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
        onClick = onEdit
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = rule.domain,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (rule.enabled) PrismColors.TextPrimary else PrismColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PrismBadge(
                        text = if (isBlock) "BLOCK" else "ALLOW",
                        accent = accent,
                        modifier = Modifier.clickable { onToggleAction() }
                    )
                    Text(
                        text = rule.note.ifBlank { rule.category.label },
                        fontSize = 11.sp,
                        color = PrismColors.TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = PrismColors.PrismCyan, modifier = Modifier.size(17.dp))
            }
            Switch(
                checked = rule.enabled,
                onCheckedChange = { onToggleEnabled() },
                colors = SwitchDefaults.colors(
                    checkedThumbColor = PrismColors.VoidBlack,
                    checkedTrackColor = PrismColors.PrismCyan
                )
            )
            IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = PrismColors.TextMuted, modifier = Modifier.size(17.dp))
            }
        }
    }
}

@Composable
private fun SingleDomainEditDialog(
    initialRule: DomainRule?,
    onDismiss: () -> Unit,
    onSave: (domain: String, action: RuleAction, category: RuleCategory, note: String) -> Unit
) {
    var domain by remember { mutableStateOf(initialRule?.domain ?: "") }
    var action by remember { mutableStateOf(initialRule?.action ?: RuleAction.BLOCK) }
    var category by remember { mutableStateOf(initialRule?.category ?: RuleCategory.CUSTOM) }
    var note by remember { mutableStateOf(initialRule?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1328),
        titleContentColor = PrismColors.TextPrimary,
        textContentColor = PrismColors.TextSecondary,
        title = {
            Text(
                text = if (initialRule == null) "Add Domain Rule" else "Edit Domain Session",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = domain,
                    onValueChange = { domain = it },
                    label = { Text("Domain, URL or *.wildcard") },
                    placeholder = { Text("e.g. ads.example.com or *.doubleclick.net") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(RuleAction.BLOCK to "Block", RuleAction.ALLOW to "Whitelist").forEach { (act, lbl) ->
                        FilterChip(
                            selected = action == act,
                            onClick = { action = act },
                            label = { Text(lbl) }
                        )
                    }
                }
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RuleCategory.entries.forEach { cat ->
                        FilterChip(
                            selected = category == cat,
                            onClick = { category = cat },
                            label = { Text(cat.label, fontSize = 11.sp) }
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
                onClick = { onSave(domain, action, category, note) },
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

@Composable
private fun BulkDomainEditorDialog(
    existingRules: List<DomainRule>,
    onDismiss: () -> Unit,
    onApply: (rawText: String, replaceExisting: Boolean, defaultAction: RuleAction, category: RuleCategory) -> Unit
) {
    var editorText by remember {
        mutableStateOf(
            existingRules.joinToString("\n") { rule ->
                if (rule.action == RuleAction.ALLOW) "@@||${rule.domain}^" else rule.domain
            }
        )
    }
    var replaceExisting by remember { mutableStateOf(true) }
    var defaultAction by remember { mutableStateOf(RuleAction.BLOCK) }
    var category by remember { mutableStateOf(RuleCategory.CUSTOM) }

    val parsePreview = remember(editorText) { DomainParser.parseBulk(editorText) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(PrismColors.VoidBlack)
                .padding(16.dp)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Bulk Domain Edit Session",
                            fontSize = 20.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = PrismColors.TextPrimary
                        )
                        Text(
                            text = "Paste or edit domains, hosts (0.0.0.0 ...), ||adblock^, or URLs",
                            fontSize = 11.sp,
                            color = PrismColors.TextSecondary
                        )
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Close", color = PrismColors.TextSecondary)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Quick Load / Clear helpers
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            editorText = existingRules.joinToString("\n") { rule ->
                                if (rule.action == RuleAction.ALLOW) "@@||${rule.domain}^" else rule.domain
                            }
                            replaceExisting = true
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Load Current (${existingRules.size})", fontSize = 11.sp)
                    }
                    OutlinedButton(
                        onClick = {
                            editorText = ""
                            replaceExisting = false
                        },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Blank (Append Mode)", fontSize = 11.sp)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Live Parser Telemetry Banner
                GlassyPrismCard(
                    cornerRadius = 14.dp,
                    highlighted = parsePreview.entries.isNotEmpty(),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = "${parsePreview.entries.size} valid domains • ${parsePreview.duplicateCount} duplicates • ${parsePreview.invalidLines.size} invalid lines",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = PrismColors.PrismCyan
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Multi-line Glassy Code Editor
                OutlinedTextField(
                    value = editorText,
                    onValueChange = { editorText = it },
                    placeholder = {
                        Text(
                            text = "ads.example.com\n*.tracker.net\n0.0.0.0 popup.badsite.org\n||doubleclick.net^\n@@||trusted.site.com^",
                            color = PrismColors.TextMuted,
                            fontSize = 12.sp
                        )
                    },
                    textStyle = androidx.compose.ui.text.TextStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp,
                        color = PrismColors.TextPrimary
                    ),
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = PrismColors.PrismCyan,
                        unfocusedBorderColor = Color(0x33FFFFFF),
                        focusedContainerColor = Color(0x16FFFFFF),
                        unfocusedContainerColor = Color(0x12FFFFFF)
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(10.dp))

                // Mode & Action Chips
                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = replaceExisting,
                        onClick = { replaceExisting = true },
                        label = { Text("Replace List", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = !replaceExisting,
                        onClick = { replaceExisting = false },
                        label = { Text("Merge / Add", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = defaultAction == RuleAction.BLOCK,
                        onClick = { defaultAction = RuleAction.BLOCK },
                        label = { Text("Default: Block", fontSize = 11.sp) }
                    )
                    FilterChip(
                        selected = defaultAction == RuleAction.ALLOW,
                        onClick = { defaultAction = RuleAction.ALLOW },
                        label = { Text("Default: Allow", fontSize = 11.sp) }
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { onApply(editorText, replaceExisting, defaultAction, category) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(
                            Brush.linearGradient(
                                listOf(PrismColors.PrismCyan, PrismColors.PrismViolet)
                            )
                        ),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.Transparent,
                        contentColor = PrismColors.VoidBlack
                    )
                ) {
                    Text(
                        text = "Apply ${parsePreview.entries.size} Domains",
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 14.sp
                    )
                }
            }
        }
    }
}

@Composable
private fun UrlImportDialog(
    onDismiss: () -> Unit,
    onImportPreset: (RemoteFilterSource) -> Unit,
    onImportCustomUrl: (String, RuleCategory) -> Unit
) {
    var customUrl by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF0E1328),
        titleContentColor = PrismColors.TextPrimary,
        textContentColor = PrismColors.TextSecondary,
        title = { Text("Import Filter List from URL", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Popular Open-Source Blocklists:", fontSize = 12.sp, color = PrismColors.PrismCyan)
                RemoteFilterSource.PRESETS.forEach { preset ->
                    Surface(
                        onClick = { onImportPreset(preset) },
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0x18FFFFFF),
                        border = BorderStroke(1.dp, Color(0x28FFFFFF))
                    ) {
                        Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                            Text(preset.name, fontWeight = FontWeight.Bold, fontSize = 13.sp, color = PrismColors.TextPrimary)
                            Text(preset.description, fontSize = 11.sp, color = PrismColors.TextSecondary)
                        }
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                OutlinedTextField(
                    value = customUrl,
                    onValueChange = { customUrl = it },
                    label = { Text("Or paste custom hosts/filter URL") },
                    placeholder = { Text("https://example.com/hosts.txt") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                enabled = customUrl.isNotBlank(),
                onClick = { onImportCustomUrl(customUrl, RuleCategory.CUSTOM) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = PrismColors.PrismCyan,
                    contentColor = PrismColors.VoidBlack
                )
            ) {
                Text("Import URL", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = PrismColors.TextSecondary)
            }
        }
    )
}
