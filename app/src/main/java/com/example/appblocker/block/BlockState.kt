package com.example.appblocker.block

/**
 * An immutable snapshot of everything the blocker needs to decide whether an app
 * should be blocked. The accessibility service keeps the latest copy in memory and
 * the UI derives from the same fields, so there is a single shared shape of truth.
 */
data class BlockState(
    val blockedApps: Set<String> = emptySet(),
    val focusMode: Boolean = false,
    val focusAllowed: Set<String> = emptySet(),
    val schedules: List<Schedule> = emptyList(),
    val selfPackage: String = "",
    val launcherPackage: String? = null,
)
