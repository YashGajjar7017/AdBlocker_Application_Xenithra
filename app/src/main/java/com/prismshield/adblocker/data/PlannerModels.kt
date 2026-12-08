package com.prismshield.adblocker.data

enum class TodoPriority(val label: String) {
    HIGH("High"),
    NORMAL("Normal"),
    LOW("Low")
}

data class TodoItem(
    val id: String,
    val title: String,
    val dateKey: String,       // YYYY-MM-DD
    val timeLabel: String = "", // e.g. "09:30 AM"
    val priority: TodoPriority = TodoPriority.NORMAL,
    val completed: Boolean = false,
    val note: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

enum class JournalEntryType(val label: String) {
    USER_NOTE("Personal Log"),
    TASK_DONE("Task Done"),
    SYSTEM_EVENT("Shield Event")
}

data class CalendarJournalEntry(
    val id: String,
    val dateKey: String,       // YYYY-MM-DD
    val timestamp: Long,
    val title: String,
    val details: String = "",
    val type: JournalEntryType = JournalEntryType.USER_NOTE
)
