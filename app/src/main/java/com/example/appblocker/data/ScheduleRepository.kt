package com.example.appblocker.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import com.example.appblocker.block.Schedule
import com.example.appblocker.block.ScheduleCodec
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Stores schedules as a single JSON blob in DataStore. */
class ScheduleRepository(private val context: Context) {

    val schedules: Flow<List<Schedule>> =
        context.appDataStore.data.map { ScheduleCodec.decode(it[SCHEDULES]) }

    // The read-modify-write runs inside edit{} so DataStore serializes concurrent
    // edits — two quick changes can't read the same list and clobber each other.
    suspend fun upsert(schedule: Schedule) {
        context.appDataStore.edit { prefs ->
            val current = ScheduleCodec.decode(prefs[SCHEDULES]).toMutableList()
            val index = current.indexOfFirst { it.id == schedule.id }
            if (index >= 0) current[index] = schedule else current.add(schedule)
            prefs[SCHEDULES] = ScheduleCodec.encode(current)
        }
    }

    suspend fun delete(id: String) {
        context.appDataStore.edit { prefs ->
            val remaining = ScheduleCodec.decode(prefs[SCHEDULES]).filterNot { it.id == id }
            prefs[SCHEDULES] = ScheduleCodec.encode(remaining)
        }
    }

    private companion object {
        val SCHEDULES = stringPreferencesKey("schedules_json")
    }
}
