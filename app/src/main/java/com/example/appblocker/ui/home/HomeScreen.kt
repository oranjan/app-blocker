package com.example.appblocker.ui.home

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.appblocker.AppBlockerApp
import com.example.appblocker.R
import com.example.appblocker.security.Pin
import com.example.appblocker.service.BlockerService
import com.example.appblocker.service.hasUsageAccess
import com.example.appblocker.ui.components.EnterPinDialog
import com.example.appblocker.ui.components.ManagePinDialog
import com.example.appblocker.ui.components.SetPinDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HomeScreen(
    onEditBlocked: () -> Unit,
    onEditAllowed: () -> Unit,
    onOpenSchedules: () -> Unit,
    onOpenUsage: () -> Unit,
) {
    val context = LocalContext.current
    val settings = remember { (context.applicationContext as AppBlockerApp).container.settings }
    val scope = rememberCoroutineScope()

    val blocked by settings.blockedApps.collectAsStateWithLifecycle(emptySet())
    val focusMode by settings.focusMode.collectAsStateWithLifecycle(false)
    val focusAllowed by settings.focusAllowed.collectAsStateWithLifecycle(emptySet())
    val pinHash by settings.pinHash.collectAsStateWithLifecycle(null)
    var pinDialog by remember { mutableStateOf<PinDialog>(PinDialog.None) }

    // Protection needs Usage access + "display over other apps" + the running service.
    // None are flows, so re-check them on every resume.
    var usageAccess by remember { mutableStateOf(hasUsageAccess(context)) }
    var overlayAllowed by remember { mutableStateOf(Settings.canDrawOverlays(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                usageAccess = hasUsageAccess(context)
                overlayAllowed = Settings.canDrawOverlays(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    val notificationPermission = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { }

    // No toggle: once both permissions are granted, protection runs and stays on (and
    // restarts on boot via BootReceiver). Revoking a permission turns it off.
    LaunchedEffect(usageAccess, overlayAllowed) {
        if (usageAccess && overlayAllowed) {
            if (!BlockerService.isRunning) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                }
                BlockerService.start(context)
            }
        } else if (BlockerService.isRunning) {
            BlockerService.stop(context)
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("ranjan's blocker") },
                actions = {
                    IconButton(onClick = {
                        pinDialog = if (pinHash == null) PinDialog.Set
                        else PinDialog.Verify { pinDialog = PinDialog.Manage }
                    }) {
                        Icon(painterResource(R.drawable.ic_lock), contentDescription = "PIN lock")
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            ProtectionCard(
                usageAccess = usageAccess,
                overlayAllowed = overlayAllowed,
                onGrantUsage = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) },
                onGrantOverlay = {
                    context.startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${context.packageName}"),
                        ),
                    )
                },
            )

            FocusCard(
                focusMode = focusMode,
                allowedCount = focusAllowed.size,
                onToggle = { on ->
                    if (!on && pinHash != null) {
                        pinDialog = PinDialog.Verify { scope.launch { settings.setFocusMode(false) } }
                    } else {
                        scope.launch { settings.setFocusMode(on) }
                    }
                },
                onEditAllowed = onEditAllowed,
            )

            BlockedAppsCard(count = blocked.size, onEdit = onEditBlocked)

            SchedulesCard(onOpen = onOpenSchedules)

            UsageCard(onOpen = onOpenUsage)
        }
    }

    when (val dialog = pinDialog) {
        PinDialog.None -> Unit
        PinDialog.Set -> SetPinDialog(
            onDismiss = { pinDialog = PinDialog.None },
            onConfirm = { pin ->
                scope.launch { settings.setPinHash(Pin.create(pin)) }
                pinDialog = PinDialog.None
            },
        )
        PinDialog.Manage -> ManagePinDialog(
            onChange = { pinDialog = PinDialog.Set },
            onRemove = {
                scope.launch { settings.setPinHash(null) }
                pinDialog = PinDialog.None
            },
            onDismiss = { pinDialog = PinDialog.None },
        )
        is PinDialog.Verify -> EnterPinDialog(
            title = "Enter PIN",
            storedHash = pinHash,
            onDismiss = { pinDialog = PinDialog.None },
            onSuccess = {
                val action = dialog.onSuccess
                pinDialog = PinDialog.None
                action()
            },
        )
    }
}

private sealed interface PinDialog {
    object None : PinDialog
    object Set : PinDialog
    object Manage : PinDialog
    data class Verify(val onSuccess: () -> Unit) : PinDialog
}

@Composable
private fun ProtectionCard(
    usageAccess: Boolean,
    overlayAllowed: Boolean,
    onGrantUsage: () -> Unit,
    onGrantOverlay: () -> Unit,
) {
    val ready = usageAccess && overlayAllowed
    if (ready) {
        Card(
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
            ),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(Modifier.padding(20.dp)) {
                Text("Protection on", style = MaterialTheme.typography.titleMedium)
                Text("Always on.", style = MaterialTheme.typography.bodyMedium)
            }
        }
    } else {
        OutlinedCard(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(20.dp)) {
                Text("Set up protection", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Grant two permissions once. After that it stays on automatically.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.height(14.dp))
                if (!usageAccess) {
                    Button(onClick = onGrantUsage, modifier = Modifier.fillMaxWidth()) {
                        Text("1. Grant usage access")
                    }
                } else {
                    Button(onClick = onGrantOverlay, modifier = Modifier.fillMaxWidth()) {
                        Text("2. Allow display over other apps")
                    }
                }
            }
        }
    }
}

@Composable
private fun FocusCard(
    focusMode: Boolean,
    allowedCount: Int,
    onToggle: (Boolean) -> Unit,
    onEditAllowed: () -> Unit,
) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Focus mode", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = when {
                            !focusMode -> "Block everything except apps you allow."
                            allowedCount == 0 -> "Blocking ALL apps."
                            else -> "Allowing $allowedCount ${appWord(allowedCount)}."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Switch(checked = focusMode, onCheckedChange = onToggle)
            }
            Spacer(Modifier.height(14.dp))
            TextButton(onClick = onEditAllowed, modifier = Modifier.fillMaxWidth()) {
                Text("Choose allowed apps")
            }
        }
    }
}

@Composable
private fun BlockedAppsCard(count: Int, onEdit: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("Blocked apps", style = MaterialTheme.typography.titleMedium)
            Text(
                if (count == 0) "No apps blocked yet." else "$count ${appWord(count)} blocked.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            Button(onClick = onEdit, modifier = Modifier.fillMaxWidth()) {
                Text(if (count == 0) "Choose apps to block" else "Edit blocked apps")
            }
        }
    }
}

@Composable
private fun SchedulesCard(onOpen: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("Schedules", style = MaterialTheme.typography.titleMedium)
            Text(
                "Block apps automatically during set hours.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                Text("Manage schedules")
            }
        }
    }
}

@Composable
private fun UsageCard(onOpen: () -> Unit) {
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(20.dp)) {
            Text("Screen time", style = MaterialTheme.typography.titleMedium)
            Text(
                "See which apps eat your day — and uninstall the worst one.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(14.dp))
            OutlinedButton(onClick = onOpen, modifier = Modifier.fillMaxWidth()) {
                Text("View screen time")
            }
        }
    }
}

private fun appWord(count: Int) = if (count == 1) "app" else "apps"
