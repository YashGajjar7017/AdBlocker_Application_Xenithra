package com.prismshield.adblocker.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CheckBoxOutlineBlank
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.EventNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.prismshield.adblocker.data.CalendarJournalEntry
import com.prismshield.adblocker.data.JournalEntryType
import com.prismshield.adblocker.data.TodoItem
import com.prismshield.adblocker.data.TodoPriority
import com.prismshield.adblocker.ui.MainViewModel
import com.prismshield.adblocker.ui.components.GlassyPrismCard
import com.prismshield.adblocker.ui.components.PrismBadge
import com.prismshield.adblocker.ui.theme.PrismColors
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@Composable
fun PlannerScreen(viewModel: MainViewModel) {
    val repo = viewModel.repository
    val todos by repo.todos.collectAsState()
    val journalEvents by repo.calendarEvents.collectAsState()

    val todayKey = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()) }
    var selectedDateKey by remember { mutableStateOf(todayKey) }

    val initCal = remember { Calendar.getInstance() }
    var displayYear by remember { mutableIntStateOf(initCal.get(Calendar.YEAR)) }
    var displayMonth by remember { mutableIntStateOf(initCal.get(Calendar.MONTH)) } // 0..11

    var showTodoDialog by remember { mutableStateOf(false) }
    var editingTodo by remember { mutableStateOf<TodoItem?>(null) }
    var showJournalDialog by remember { mutableStateOf(false) }

    val monthTitle = remember(displayYear, displayMonth) {
        val c = Calendar.getInstance().apply { set(displayYear, displayMonth, 1) }
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(c.time)
    }

    val daysGrid = remember(displayYear, displayMonth) {
        buildMonthGrid(displayYear, displayMonth)
    }

    val todosByDate = remember(todos) { todos.groupBy { it.dateKey } }
    val eventsByDate = remember(journalEvents) { journalEvents.groupBy { it.dateKey } }

    val selectedTodos = todosByDate[selectedDateKey].orEmpty()
    val selectedEvents = eventsByDate[selectedDateKey].orEmpty()
    val timeFormatter = remember { SimpleDateFormat("h:mm a", Locale.getDefault()) }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Todos & Calendar", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = PrismColors.TextPrimary)
                    Text("Plan tasks & track everything that happened", fontSize = 12.sp, color = PrismColors.TextSecondary)
                }
                PrismBadge(
                    text = "${todos.count { !it.completed }} Open",
                    accent = PrismColors.AccentBlue
                )
            }
        }

        // Full Monthly Calendar Card
        item {
            GlassyPrismCard(highlighted = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = {
                        if (displayMonth == 0) {
                            displayMonth = 11
                            displayYear--
                        } else {
                            displayMonth--
                        }
                    }) {
                        Icon(Icons.Rounded.ChevronLeft, contentDescription = "Prev Month", tint = PrismColors.TextPrimary)
                    }

                    Text(
                        text = monthTitle,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = PrismColors.TextPrimary,
                        modifier = Modifier.clickable {
                            val now = Calendar.getInstance()
                            displayYear = now.get(Calendar.YEAR)
                            displayMonth = now.get(Calendar.MONTH)
                            selectedDateKey = todayKey
                        }
                    )

                    IconButton(onClick = {
                        if (displayMonth == 11) {
                            displayMonth = 0
                            displayYear++
                        } else {
                            displayMonth++
                        }
                    }) {
                        Icon(Icons.Rounded.ChevronRight, contentDescription = "Next Month", tint = PrismColors.TextPrimary)
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun").forEach { dayName ->
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            Text(dayName, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextMuted)
                        }
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))

                // Calendar Weeks
                daysGrid.chunked(7).forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        week.forEach { cell ->
                            if (cell == null) {
                                Box(modifier = Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val isSelected = cell.dateKey == selectedDateKey
                                val isToday = cell.dateKey == todayKey
                                val hasTodos = !todosByDate[cell.dateKey].isNullOrEmpty()
                                val hasLogs = !eventsByDate[cell.dateKey].isNullOrEmpty()

                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(
                                            when {
                                                isSelected -> PrismColors.AccentBlue.copy(alpha = 0.28f)
                                                isToday -> Color(0x16FFFFFF)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .then(
                                            if (isSelected) {
                                                Modifier.border(1.dp, PrismColors.AccentBlue, RoundedCornerShape(10.dp))
                                            } else Modifier
                                        )
                                        .clickable { selectedDateKey = cell.dateKey },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                        Text(
                                            text = "${cell.dayOfMonth}",
                                            fontSize = 12.5.sp,
                                            fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
                                            color = if (isSelected) PrismColors.AccentBlue else PrismColors.TextPrimary
                                        )
                                        if (hasTodos || hasLogs) {
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
                                                if (hasTodos) {
                                                    Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(PrismColors.SuccessGreen))
                                                }
                                                if (hasLogs) {
                                                    Box(modifier = Modifier.size(4.dp).clip(CircleShape).background(PrismColors.WarningAmber))
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        }

        // Action Buttons for Selected Day
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = { showTodoDialog = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = PrismColors.AccentBlue,
                        contentColor = Color.White
                    )
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Add Todo ($selectedDateKey)", fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                OutlinedButton(
                    onClick = { showJournalDialog = true },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(Icons.Rounded.EventNote, contentDescription = null, tint = PrismColors.WarningAmber, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Log What Happened", fontSize = 11.5.sp, color = PrismColors.TextPrimary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }

        // Todos for Selected Date
        item {
            Text(
                text = "Todos for $selectedDateKey (${selectedTodos.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrismColors.TextPrimary
            )
        }

        if (selectedTodos.isEmpty()) {
            item {
                GlassyPrismCard {
                    Text("No todos planned for $selectedDateKey", fontSize = 13.sp, color = PrismColors.TextSecondary)
                }
            }
        } else {
            items(selectedTodos, key = { it.id }) { item ->
                TodoRowCard(
                    item = item,
                    onToggle = { repo.toggleTodoCompleted(item.id) },
                    onEdit = { editingTodo = item },
                    onDelete = { repo.deleteTodo(item.id) }
                )
            }
        }

        // What Happened / Journal Timeline for Selected Date
        item {
            Text(
                text = "What Happened on $selectedDateKey (${selectedEvents.size})",
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = PrismColors.TextPrimary,
                modifier = Modifier.padding(top = 4.dp)
            )
        }

        if (selectedEvents.isEmpty()) {
            item {
                GlassyPrismCard {
                    Text(
                        "Shield activations, completed tasks, Screen Time lockouts, and personal notes for $selectedDateKey appear here.",
                        fontSize = 12.sp,
                        color = PrismColors.TextSecondary
                    )
                }
            }
        } else {
            items(selectedEvents, key = { it.id }) { ev ->
                JournalRowCard(
                    entry = ev,
                    formattedTime = timeFormatter.format(Date(ev.timestamp)),
                    onDelete = { repo.deleteJournalEntry(ev.id) }
                )
            }
        }
    }

    if (showTodoDialog || editingTodo != null) {
        TodoEditDialog(
            initial = editingTodo,
            defaultDateKey = selectedDateKey,
            onDismiss = {
                showTodoDialog = false
                editingTodo = null
            },
            onSave = { title, dateKey, timeLabel, priority, note ->
                repo.addOrUpdateTodo(
                    title = title,
                    dateKey = dateKey,
                    timeLabel = timeLabel,
                    priority = priority,
                    note = note,
                    existingId = editingTodo?.id
                )
                showTodoDialog = false
                editingTodo = null
            }
        )
    }

    if (showJournalDialog) {
        JournalEntryDialog(
            dateKey = selectedDateKey,
            onDismiss = { showJournalDialog = false },
            onSave = { title, details ->
                repo.addJournalEntry(title = title, details = details, dateKey = selectedDateKey, type = JournalEntryType.USER_NOTE)
                showJournalDialog = false
            }
        )
    }
}

private data class MonthDayCell(val dayOfMonth: Int, val dateKey: String)

private fun buildMonthGrid(year: Int, month: Int): List<MonthDayCell?> {
    val cal = Calendar.getInstance().apply {
        set(year, month, 1)
    }
    val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
    // Convert Sunday=1..Saturday=7 -> Monday=0..Sunday=6
    val firstDow = cal.get(Calendar.DAY_OF_WEEK)
    val leadingBlanks = (firstDow - Calendar.MONDAY + 7) % 7

    val result = mutableListOf<MonthDayCell?>()
    repeat(leadingBlanks) { result.add(null) }
    for (d in 1..daysInMonth) {
        val key = String.format(Locale.US, "%04d-%02d-%02d", year, month + 1, d)
        result.add(MonthDayCell(d, key))
    }
    while (result.size % 7 != 0) result.add(null)
    return result
}

@Composable
private fun TodoRowCard(
    item: TodoItem,
    onToggle: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val accent = when (item.priority) {
        TodoPriority.HIGH -> PrismColors.DangerRed
        TodoPriority.NORMAL -> PrismColors.AccentBlue
        TodoPriority.LOW -> PrismColors.SuccessGreen
    }
    GlassyPrismCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp), onClick = onEdit) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onToggle, modifier = Modifier.size(32.dp)) {
                Icon(
                    if (item.completed) Icons.Rounded.CheckBox else Icons.Rounded.CheckBoxOutlineBlank,
                    contentDescription = "Toggle done",
                    tint = if (item.completed) PrismColors.SuccessGreen else PrismColors.TextSecondary
                )
            }
            Column(modifier = Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(
                    text = item.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textDecoration = if (item.completed) TextDecoration.LineThrough else TextDecoration.None,
                    color = if (item.completed) PrismColors.TextMuted else PrismColors.TextPrimary
                )
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PrismBadge(text = item.priority.label, accent = accent)
                    if (item.timeLabel.isNotBlank()) {
                        Text(item.timeLabel, fontSize = 11.sp, color = PrismColors.TextSecondary)
                    }
                    if (item.note.isNotBlank()) {
                        Text(item.note, fontSize = 11.sp, color = PrismColors.TextMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
            IconButton(onClick = onEdit, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Edit, contentDescription = "Edit", tint = PrismColors.AccentBlue, modifier = Modifier.size(16.dp))
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = PrismColors.TextMuted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun JournalRowCard(
    entry: CalendarJournalEntry,
    formattedTime: String,
    onDelete: () -> Unit
) {
    val accent = when (entry.type) {
        JournalEntryType.USER_NOTE -> PrismColors.WarningAmber
        JournalEntryType.TASK_DONE -> PrismColors.SuccessGreen
        JournalEntryType.SYSTEM_EVENT -> PrismColors.AccentBlue
    }
    GlassyPrismCard(cornerRadius = 16.dp, contentPadding = PaddingValues(12.dp)) {
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    PrismBadge(text = entry.type.label, accent = accent)
                    Text(formattedTime, fontSize = 10.5.sp, color = PrismColors.TextMuted)
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(entry.title, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, color = PrismColors.TextPrimary)
                if (entry.details.isNotBlank()) {
                    Text(entry.details, fontSize = 11.5.sp, color = PrismColors.TextSecondary)
                }
            }
            IconButton(onClick = onDelete, modifier = Modifier.size(28.dp)) {
                Icon(Icons.Rounded.Delete, contentDescription = "Delete", tint = PrismColors.TextMuted, modifier = Modifier.size(16.dp))
            }
        }
    }
}

@Composable
private fun TodoEditDialog(
    initial: TodoItem?,
    defaultDateKey: String,
    onDismiss: () -> Unit,
    onSave: (title: String, dateKey: String, timeLabel: String, priority: TodoPriority, note: String) -> Unit
) {
    var title by remember { mutableStateOf(initial?.title ?: "") }
    var dateKey by remember { mutableStateOf(initial?.dateKey ?: defaultDateKey) }
    var timeLabel by remember { mutableStateOf(initial?.timeLabel ?: "") }
    var priority by remember { mutableStateOf(initial?.priority ?: TodoPriority.NORMAL) }
    var note by remember { mutableStateOf(initial?.note ?: "") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PrismColors.ElevatedSurface,
        titleContentColor = PrismColors.TextPrimary,
        title = { Text(if (initial == null) "Add Todo / Task" else "Edit Todo", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Task title") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = dateKey, onValueChange = { dateKey = it }, label = { Text("Date (YYYY-MM-DD)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = timeLabel, onValueChange = { timeLabel = it }, label = { Text("Time (optional, e.g. 10:30 AM)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    TodoPriority.entries.forEach { p ->
                        FilterChip(selected = priority == p, onClick = { priority = p }, label = { Text(p.label, fontSize = 11.sp) })
                    }
                }
                OutlinedTextField(value = note, onValueChange = { note = it }, label = { Text("Note (optional)") }, singleLine = true, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, dateKey, timeLabel, priority, note) }) { Text("Save") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun JournalEntryDialog(
    dateKey: String,
    onDismiss: () -> Unit,
    onSave: (title: String, details: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = PrismColors.ElevatedSurface,
        titleContentColor = PrismColors.TextPrimary,
        title = { Text("Log What Happened ($dateKey)", fontWeight = FontWeight.SemiBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Headline / Event") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(value = details, onValueChange = { details = it }, label = { Text("Details (optional)") }, modifier = Modifier.fillMaxWidth())
            }
        },
        confirmButton = {
            Button(onClick = { onSave(title, details) }) { Text("Add Entry") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
