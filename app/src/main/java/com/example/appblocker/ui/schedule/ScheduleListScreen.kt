package com.example.appblocker.ui.schedule

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.appblocker.AppBlockerApp
import com.example.appblocker.R
import com.example.appblocker.block.Schedule
import com.example.appblocker.ui.components.EnterPinDialog
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ScheduleListScreen(
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onEdit: (String) -> Unit,
) {
    val context = LocalContextOwner()
    val repo = remember { context.container.schedules }
    val scope = rememberCoroutineScope()
    val schedules by repo.schedules.collectAsStateWithLifecycle(emptyList())
    val pinHash by context.container.settings.pinHash.collectAsStateWithLifecycle(null)
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Schedules") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
        floatingActionButton = {
            FloatingActionButton(onClick = onAdd) {
                Icon(painterResource(R.drawable.ic_add), contentDescription = "Add schedule")
            }
        },
    ) { padding ->
        if (schedules.isEmpty()) {
            Box(
                Modifier.padding(padding).fillMaxSize().padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    "No schedules yet.\nTap + to block apps during set hours.",
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            LazyColumn(Modifier.padding(padding).fillMaxSize()) {
                items(schedules, key = { it.id }) { schedule ->
                    ScheduleRow(
                        schedule = schedule,
                        onClick = { onEdit(schedule.id) },
                        onToggle = { enabled ->
                            // Disabling a schedule reduces protection → gate behind PIN.
                            if (!enabled && pinHash != null) {
                                pendingPinAction = { scope.launch { repo.upsert(schedule.copy(enabled = false)) } }
                            } else {
                                scope.launch { repo.upsert(schedule.copy(enabled = enabled)) }
                            }
                        },
                        onDelete = {
                            if (pinHash != null) {
                                pendingPinAction = { scope.launch { repo.delete(schedule.id) } }
                            } else {
                                scope.launch { repo.delete(schedule.id) }
                            }
                        },
                    )
                    HorizontalDivider()
                }
            }
        }
    }

    if (pendingPinAction != null) {
        EnterPinDialog(
            title = "Enter PIN",
            storedHash = pinHash,
            onDismiss = { pendingPinAction = null },
            onSuccess = {
                val action = pendingPinAction
                pendingPinAction = null
                action?.invoke()
            },
        )
    }
}

@Composable
private fun ScheduleRow(
    schedule: Schedule,
    onClick: () -> Unit,
    onToggle: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            Text(
                schedule.name.ifBlank { "Schedule" },
                style = MaterialTheme.typography.titleMedium,
            )
            Text(
                schedule.summary(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                if (schedule.blockAllExcept) "All apps except ${schedule.packages.size}"
                else "${schedule.packages.size} apps",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = schedule.enabled, onCheckedChange = onToggle)
        IconButton(onClick = onDelete) {
            Icon(painterResource(R.drawable.ic_close), contentDescription = "Delete")
        }
    }
}

@Composable
private fun LocalContextOwner(): AppBlockerApp {
    val ctx = androidx.compose.ui.platform.LocalContext.current
    return ctx.applicationContext as AppBlockerApp
}
