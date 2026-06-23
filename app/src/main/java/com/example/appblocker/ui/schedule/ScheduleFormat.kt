package com.example.appblocker.ui.schedule

import com.example.appblocker.block.Schedule
import java.time.DayOfWeek
import java.time.format.TextStyle
import java.util.Locale

internal fun timeText(minutes: Int): String {
    val hour24 = minutes / 60
    val minute = minutes % 60
    val period = if (hour24 < 12) "AM" else "PM"
    val hour12 = (hour24 % 12).let { if (it == 0) 12 else it }
    return "%d:%02d %s".format(hour12, minute, period)
}

internal fun dayShort(day: DayOfWeek): String =
    day.getDisplayName(TextStyle.SHORT, Locale.getDefault())

internal fun daysSummary(days: Set<DayOfWeek>): String = when {
    days.isEmpty() -> "No days"
    days.size == 7 -> "Every day"
    else -> DayOfWeek.values().filter { it in days }.joinToString(" ", transform = ::dayShort)
}

internal fun Schedule.summary(): String =
    "${timeText(startMinutes)}–${timeText(endMinutes)} · ${daysSummary(days)}"
