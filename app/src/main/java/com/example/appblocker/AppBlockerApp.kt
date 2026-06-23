package com.example.appblocker

import android.app.Application
import com.example.appblocker.data.ScheduleRepository
import com.example.appblocker.data.SettingsRepository

/** Application entry point. Owns the (manually wired) dependency container. */
class AppBlockerApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }
}

/**
 * Tiny manual DI container. For an app this size, hand-wiring the few singletons is
 * clearer and lighter than pulling in Hilt — and trivial to swap later if it grows.
 */
class AppContainer(application: Application) {
    private val context = application.applicationContext
    val settings = SettingsRepository(context)
    val schedules = ScheduleRepository(context)
}
