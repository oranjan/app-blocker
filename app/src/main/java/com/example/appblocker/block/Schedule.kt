package com.example.appblocker.block

import org.json.JSONArray
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.LocalDateTime

/**
 * A recurring window during which the chosen [packages] are blocked.
 * Times are minutes-from-midnight (0..1439); [days] are the weekdays it repeats on.
 */
data class Schedule(
    val id: String,
    val name: String,
    val packages: Set<String>,
    val startMinutes: Int,
    val endMinutes: Int,
    val days: Set<DayOfWeek>,
    val enabled: Boolean = true,
    // false = block the apps in [packages]; true = block ALL apps except those in [packages].
    val blockAllExcept: Boolean = false,
) {
    /** Whether this schedule blocks [packageName] right now. */
    fun blocks(packageName: String, now: LocalDateTime): Boolean {
        if (!isActiveAt(now)) return false
        return if (blockAllExcept) packageName !in packages else packageName in packages
    }

    fun isActiveAt(now: LocalDateTime): Boolean {
        if (!enabled || days.isEmpty()) return false
        val minute = now.hour * 60 + now.minute
        return when {
            // Equal start/end is treated as "all day" on the selected days.
            startMinutes == endMinutes -> now.dayOfWeek in days
            // Same-day window.
            startMinutes < endMinutes ->
                now.dayOfWeek in days && minute in startMinutes until endMinutes
            // Overnight window (e.g. 22:00 → 06:00): the evening part counts on the start
            // day; the after-midnight part belongs to the PREVIOUS day's window.
            else -> (now.dayOfWeek in days && minute >= startMinutes) ||
                (now.minusDays(1).dayOfWeek in days && minute < endMinutes)
        }
    }
}

/** Serializes a list of schedules to/from a JSON string for storage in DataStore. */
object ScheduleCodec {
    fun encode(schedules: List<Schedule>): String {
        val array = JSONArray()
        for (s in schedules) {
            array.put(
                JSONObject()
                    .put("id", s.id)
                    .put("name", s.name)
                    .put("packages", JSONArray(s.packages.toList()))
                    .put("start", s.startMinutes)
                    .put("end", s.endMinutes)
                    .put("days", JSONArray(s.days.map { it.value }))
                    .put("enabled", s.enabled)
                    .put("blockAllExcept", s.blockAllExcept),
            )
        }
        return array.toString()
    }

    fun decode(json: String?): List<Schedule> {
        if (json.isNullOrBlank()) return emptyList()
        val array = runCatching { JSONArray(json) }.getOrNull() ?: return emptyList()
        val schedules = mutableListOf<Schedule>()
        for (i in 0 until array.length()) {
            // Parse element-by-element so one malformed entry can't discard the whole list.
            runCatching {
                val o = array.getJSONObject(i)
                Schedule(
                    id = o.getString("id"),
                    name = o.getString("name"),
                    packages = o.getJSONArray("packages").toStringSet(),
                    startMinutes = o.getInt("start"),
                    endMinutes = o.getInt("end"),
                    days = o.getJSONArray("days").toIntList().map(DayOfWeek::of).toSet(),
                    enabled = o.optBoolean("enabled", true),
                    blockAllExcept = o.optBoolean("blockAllExcept", false),
                )
            }.getOrNull()?.let(schedules::add)
        }
        return schedules
    }

    private fun JSONArray.toStringSet(): Set<String> =
        (0 until length()).map { getString(it) }.toSet()

    private fun JSONArray.toIntList(): List<Int> =
        (0 until length()).map { getInt(it) }
}
