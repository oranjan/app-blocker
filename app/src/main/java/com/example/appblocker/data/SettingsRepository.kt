package com.example.appblocker.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** User settings: which apps are always blocked, focus mode, and the PIN. */
class SettingsRepository(private val context: Context) {

    val blockedApps: Flow<Set<String>> = context.appDataStore.data.map { it[BLOCKED].orEmpty() }
    val focusMode: Flow<Boolean> = context.appDataStore.data.map { it[FOCUS_MODE] ?: false }
    val focusAllowed: Flow<Set<String>> = context.appDataStore.data.map { it[FOCUS_ALLOWED].orEmpty() }
    val pinHash: Flow<String?> = context.appDataStore.data.map { it[PIN_HASH] }

    suspend fun setBlocked(packageName: String, blocked: Boolean) {
        context.appDataStore.edit { prefs ->
            val current = prefs[BLOCKED].orEmpty()
            prefs[BLOCKED] = if (blocked) current + packageName else current - packageName
        }
    }

    suspend fun setFocusMode(enabled: Boolean) {
        context.appDataStore.edit { it[FOCUS_MODE] = enabled }
    }

    suspend fun setFocusAllowed(packages: Set<String>) {
        context.appDataStore.edit { it[FOCUS_ALLOWED] = packages }
    }

    suspend fun toggleFocusAllowed(packageName: String, allowed: Boolean) {
        context.appDataStore.edit { prefs ->
            val current = prefs[FOCUS_ALLOWED].orEmpty()
            prefs[FOCUS_ALLOWED] = if (allowed) current + packageName else current - packageName
        }
    }

    suspend fun setPinHash(hash: String?) {
        context.appDataStore.edit { prefs ->
            if (hash == null) prefs.remove(PIN_HASH) else prefs[PIN_HASH] = hash
        }
    }

    private companion object {
        val BLOCKED = stringSetPreferencesKey("blocked_apps")
        val FOCUS_MODE = booleanPreferencesKey("focus_mode")
        val FOCUS_ALLOWED = stringSetPreferencesKey("focus_allowed")
        val PIN_HASH = stringPreferencesKey("pin_hash")
    }
}
