package com.example.appblocker.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * Restarts blocking after a reboot or an app update, so protection stays "always on"
 * once set up. Only starts if both required permissions are still granted.
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        when (intent?.action) {
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
            ->
                if (hasUsageAccess(context) && canDrawOverlays(context)) {
                    BlockerService.start(context)
                }
        }
    }
}
