package com.example.appblocker.block

import java.time.LocalDateTime

/**
 * The single decision point for "should this app be blocked right now?".
 *
 * Pure and free of Android dependencies on purpose, so the blocking rules can be
 * unit-tested in isolation and reasoned about without the service running.
 */
object BlockPolicy {
    fun isBlocked(packageName: String, now: LocalDateTime, state: BlockState): Boolean {
        if (packageName.isBlank()) return false
        if (packageName == state.selfPackage) return false       // never block ourselves
        if (packageName == state.launcherPackage) return false   // never block the home screen

        // Focus mode wins over everything: block all apps except the allowed ones.
        if (state.focusMode) {
            return packageName !in state.focusAllowed
        }

        if (packageName in state.blockedApps) return true
        return state.schedules.any { it.blocks(packageName, now) }
    }
}
