package com.example.appblocker.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.appblocker.AppBlockerApp
import com.example.appblocker.AppContainer
import com.example.appblocker.R
import com.example.appblocker.apps.InstalledApps
import com.example.appblocker.block.BlockPolicy
import com.example.appblocker.block.BlockState
import com.example.appblocker.block.Schedule
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import java.time.LocalDateTime

/**
 * Foreground service that enforces [BlockPolicy] WITHOUT an accessibility service — so
 * banking / UPI apps (which refuse to run alongside accessibility services) keep working.
 *
 * It polls the current foreground app via UsageStats and, when a blocked app is in front,
 * covers it with a full-screen overlay ("display over other apps" permission). It never
 * overlays apps that aren't blocked, so payment apps are untouched.
 */
class BlockerService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var container: AppContainer
    private val windowManager by lazy { getSystemService(WINDOW_SERVICE) as WindowManager }
    private val usageStatsManager by lazy { getSystemService(USAGE_STATS_SERVICE) as UsageStatsManager }

    @Volatile
    private var state: BlockState = BlockState()
    private var overlayView: View? = null
    private var currentForegroundApp: String? = null
    private var lastEventTime = 0L

    override fun onCreate() {
        super.onCreate()
        isRunning = true
        container = (application as AppBlockerApp).container
        startInForeground()

        val self = packageName
        val launcher = InstalledApps.launcherPackage(this)

        fun snapshot(blocked: Set<String>, focusMode: Boolean, focusAllowed: Set<String>, schedules: List<Schedule>) =
            BlockState(blocked, focusMode, focusAllowed, schedules, self, launcher)

        runCatching {
            state = runBlocking {
                snapshot(
                    container.settings.blockedApps.first(),
                    container.settings.focusMode.first(),
                    container.settings.focusAllowed.first(),
                    container.schedules.schedules.first(),
                )
            }
        }

        scope.launch {
            combine(
                container.settings.blockedApps,
                container.settings.focusMode,
                container.settings.focusAllowed,
                container.schedules.schedules,
            ) { blocked, focusMode, focusAllowed, schedules -> snapshot(blocked, focusMode, focusAllowed, schedules) }
                .retryWhen { _, attempt -> delay(1000); attempt < 5 }
                .catch { }
                .collect { state = it }
        }

        scope.launch {
            while (isActive) {
                enforce()
                delay(POLL_MS)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        isRunning = false
        hideOverlay()
        scope.cancel()
        super.onDestroy()
    }

    private fun enforce() {
        latestForegroundApp()?.let { currentForegroundApp = it }
        val target = currentForegroundApp ?: return
        if (BlockPolicy.isBlocked(target, LocalDateTime.now(), state)) showOverlay() else hideOverlay()
    }

    /** The package of the most recent MOVE_TO_FOREGROUND event, or null if none since last poll. */
    private fun latestForegroundApp(): String? {
        val now = System.currentTimeMillis()
        val begin = if (lastEventTime == 0L) now - 10_000 else lastEventTime
        val events = usageStatsManager.queryEvents(begin, now)
        val event = UsageEvents.Event()
        var pkg: String? = null
        while (events.hasNextEvent()) {
            events.getNextEvent(event)
            if (event.eventType == UsageEvents.Event.MOVE_TO_FOREGROUND && event.timeStamp >= lastEventTime) {
                pkg = event.packageName
                lastEventTime = event.timeStamp
            }
        }
        return pkg
    }

    private fun showOverlay() {
        if (overlayView != null || !Settings.canDrawOverlays(this)) return
        val type = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION") WindowManager.LayoutParams.TYPE_PHONE
        }
        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.MATCH_PARENT,
            WindowManager.LayoutParams.MATCH_PARENT,
            type,
            WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON,
            PixelFormat.OPAQUE,
        )
        val view = buildOverlayView()
        runCatching {
            windowManager.addView(view, params)
            overlayView = view
        }
    }

    private fun hideOverlay() {
        overlayView?.let {
            runCatching { windowManager.removeView(it) }
            overlayView = null
        }
    }

    private fun buildOverlayView(): View {
        val root = FrameLayout(this).apply {
            setBackgroundColor(Color.parseColor("#0A0A0A"))
            isClickable = true
            isFocusable = true
        }
        val column = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setPadding(dp(40), dp(40), dp(40), dp(40))
        }
        column.addView(TextView(this).apply {
            text = "Blocked"
            setTextColor(Color.parseColor("#FAFAFA"))
            textSize = 30f
            gravity = Gravity.CENTER
        })
        column.addView(TextView(this).apply {
            text = "This app is blocked by ranjan's blocker.\nGet back to what matters."
            setTextColor(Color.parseColor("#A1A1AA"))
            textSize = 15f
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, dp(28))
        })
        column.addView(Button(this).apply {
            text = "Go to home"
            setOnClickListener { goHome() }
        })
        root.addView(
            column,
            FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT,
                FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.CENTER,
            ),
        )
        return root
    }

    private fun goHome() {
        hideOverlay()
        startActivity(
            Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            },
        )
    }

    private fun startInForeground() {
        val manager = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            manager.createNotificationChannel(
                NotificationChannel(CHANNEL_ID, "Blocking", NotificationManager.IMPORTANCE_LOW),
            )
        }
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("ranjan's blocker")
            .setContentText("Blocking is active.")
            .setSmallIcon(R.drawable.ic_lock)
            .setOngoing(true)
            .build()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIF_ID, notification)
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    companion object {
        @Volatile
        var isRunning = false
            private set

        private const val CHANNEL_ID = "blocking"
        private const val NOTIF_ID = 1
        private const val POLL_MS = 800L

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, BlockerService::class.java))
        }

        fun stop(context: Context) {
            context.stopService(Intent(context, BlockerService::class.java))
        }
    }
}
