package com.example.appblocker.usage

import android.app.AppOpsManager
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.Build
import android.os.Process
import java.util.Calendar

/** One app's foreground time today. */
data class AppUsage(
    val packageName: String,
    val label: String,
    val millis: Long,
)

/**
 * Reads per-app screen time from [UsageStatsManager]. Requires the special
 * "Usage access" permission, which the user grants in system settings.
 */
class UsageRepository(private val context: Context) {

    fun hasPermission(): Boolean {
        val appOps = context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
        val mode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            appOps.unsafeCheckOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        } else {
            @Suppress("DEPRECATION")
            appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, Process.myUid(), context.packageName)
        }
        return mode == AppOpsManager.MODE_ALLOWED
    }

    /** Foreground time per app since midnight today, most-used first. */
    fun todayUsage(): List<AppUsage> {
        val usageStatsManager =
            context.getSystemService(Context.USAGE_STATS_SERVICE) as UsageStatsManager
        val stats = usageStatsManager.queryUsageStats(
            UsageStatsManager.INTERVAL_DAILY,
            startOfToday(),
            System.currentTimeMillis(),
        ) ?: return emptyList()

        val packageManager = context.packageManager
        return stats
            .groupBy { it.packageName }
            .mapNotNull { (packageName, entries) ->
                val total = entries.sumOf { it.totalTimeInForeground }
                if (total <= 0L || packageName == context.packageName) return@mapNotNull null
                val label = runCatching {
                    packageManager.getApplicationLabel(
                        packageManager.getApplicationInfo(packageName, 0),
                    ).toString()
                }.getOrNull() ?: return@mapNotNull null
                AppUsage(packageName, label, total)
            }
            .sortedByDescending { it.millis }
    }

    private fun startOfToday(): Long = Calendar.getInstance().apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis
}
