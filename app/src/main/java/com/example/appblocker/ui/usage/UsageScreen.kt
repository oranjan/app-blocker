package com.example.appblocker.ui.usage

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.appblocker.AppBlockerApp
import com.example.appblocker.R
import com.example.appblocker.apps.InstalledApps
import com.example.appblocker.block.BlockPolicy
import com.example.appblocker.block.BlockState
import com.example.appblocker.usage.AppUsage
import com.example.appblocker.usage.UsageRepository
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UsageScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { UsageRepository(context) }
    var hasPermission by remember { mutableStateOf(repo.hasPermission()) }
    var usage by remember { mutableStateOf<List<AppUsage>>(emptyList()) }

    // Current blocking state — used to hide "Manage" for apps that are blocked right now.
    val container = remember { (context.applicationContext as AppBlockerApp).container }
    val blockedApps by container.settings.blockedApps.collectAsStateWithLifecycle(emptySet())
    val focusMode by container.settings.focusMode.collectAsStateWithLifecycle(false)
    val focusAllowed by container.settings.focusAllowed.collectAsStateWithLifecycle(emptySet())
    val schedules by container.schedules.schedules.collectAsStateWithLifecycle(emptyList())
    val launcherPackage = remember { InstalledApps.launcherPackage(context) }
    val blockState = BlockState(
        blockedApps = blockedApps,
        focusMode = focusMode,
        focusAllowed = focusAllowed,
        schedules = schedules,
        selfPackage = context.packageName,
        launcherPackage = launcherPackage,
    )

    // Recompute on resume — after granting permission and to refresh the numbers.
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasPermission = repo.hasPermission()
                usage = if (hasPermission) repo.todayUsage() else emptyList()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Screen time") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        when {
            !hasPermission -> PermissionPrompt(Modifier.padding(padding)) {
                context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))
            }

            usage.isEmpty() -> Box(
                Modifier.padding(padding).fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Text("No usage recorded yet today.", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }

            else -> LazyColumn(
                modifier = Modifier.padding(padding).fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            ) {
                item {
                    Text(
                        "Time spent today. Tap Manage to uninstall or disable an app.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
                items(usage, key = { it.packageName }) { app ->
                    val blocked = BlockPolicy.isBlocked(app.packageName, LocalDateTime.now(), blockState)
                    UsageRow(
                        app = app,
                        showManage = !blocked,
                        onManage = { openAppInfo(context, app.packageName) },
                    )
                }
            }
        }
    }
}

@Composable
private fun UsageRow(app: AppUsage, showManage: Boolean, onManage: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(app.label, style = MaterialTheme.typography.bodyLarge)
            Text(
                formatDuration(app.millis),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (showManage) {
            TextButton(onClick = onManage) { Text("Manage") }
        }
    }
}

@Composable
private fun PermissionPrompt(modifier: Modifier, onGrant: () -> Unit) {
    Column(
        modifier = modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("See where your time goes", style = MaterialTheme.typography.titleMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "Allow usage access to show your screen time per app today.",
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Button(onClick = onGrant) { Text("Grant usage access") }
    }
}

/** Opens the system "App info" page, where the user can uninstall or disable the app. */
private fun openAppInfo(context: Context, packageName: String) {
    runCatching {
        val intent = Intent(
            Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
            Uri.fromParts("package", packageName, null),
        ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        context.startActivity(intent)
    }.onFailure {
        Toast.makeText(context, "Couldn't open app settings", Toast.LENGTH_SHORT).show()
    }
}

private fun formatDuration(millis: Long): String {
    val minutes = millis / 60_000
    val hours = minutes / 60
    val mins = minutes % 60
    return when {
        hours > 0 -> "${hours}h ${mins}m"
        mins > 0 -> "${mins}m"
        else -> "<1m"
    }
}
