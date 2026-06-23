package com.example.appblocker.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.preferencesDataStore

/**
 * The single DataStore instance for the whole app. The delegate must be declared
 * exactly once per process, so every repository reads/writes through this one.
 */
internal val Context.appDataStore: DataStore<Preferences> by preferencesDataStore(name = "appblocker")
