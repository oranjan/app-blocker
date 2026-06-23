package com.example.appblocker.ui.schedule

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimeInput
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.appblocker.AppBlockerApp
import com.example.appblocker.R
import com.example.appblocker.apps.InstalledApp
import com.example.appblocker.apps.InstalledApps
import com.example.appblocker.block.Schedule
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.DayOfWeek
import java.util.UUID

private enum class TimeField { START, END }

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditScreen(scheduleId: String?, onDone: () -> Unit) {
    val context = LocalContext.current
    val repo = remember { (context.applicationContext as AppBlockerApp).container.schedules }
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf("") }
    var start by remember { mutableStateOf(9 * 60) }
    var end by remember { mutableStateOf(17 * 60) }
    var days by remember { mutableStateOf(emptySet<DayOfWeek>()) }
    var packages by remember { mutableStateOf(emptySet<String>()) }
    var enabled by remember { mutableStateOf(true) }
    var blockAllExcept by remember { mutableStateOf(false) }
    var editingTime by remember { mutableStateOf<TimeField?>(null) }

    // Load an existing schedule's values once.
    LaunchedEffect(scheduleId) {
        if (scheduleId != null) {
            repo.schedules.first().firstOrNull { it.id == scheduleId }?.let { s ->
                name = s.name
                start = s.startMinutes
                end = s.endMinutes
                days = s.days
                packages = s.packages
                enabled = s.enabled
                blockAllExcept = s.blockAllExcept
            }
        }
    }

    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    LaunchedEffect(Unit) { apps = InstalledApps.load(context) }
    var appQuery by remember { mutableStateOf("") }
    val filteredApps = remember(apps, appQuery) {
        if (appQuery.isBlank()) apps
        else apps.filter { it.label.contains(appQuery.trim(), ignoreCase = true) }
    }

    val canSave = name.isNotBlank() && days.isNotEmpty() && (blockAllExcept || packages.isNotEmpty())

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (scheduleId == null) "New schedule" else "Edit schedule") },
                navigationIcon = {
                    IconButton(onClick = onDone) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
                actions = {
                    TextButton(
                        enabled = canSave,
                        onClick = {
                            val schedule = Schedule(
                                id = scheduleId ?: UUID.randomUUID().toString(),
                                name = name.trim(),
                                packages = packages,
                                startMinutes = start,
                                endMinutes = end,
                                days = days,
                                enabled = enabled,
                                blockAllExcept = blockAllExcept,
                            )
                            scope.launch {
                                repo.upsert(schedule)
                                onDone()
                            }
                        },
                    ) { Text("Save") }
                },
            )
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.padding(padding).fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    TimeButton("Start", start, Modifier.weight(1f)) { editingTime = TimeField.START }
                    TimeButton("End", end, Modifier.weight(1f)) { editingTime = TimeField.END }
                }
            }
            item {
                Text("Repeat", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DayOfWeek.values().forEach { day ->
                        FilterChip(
                            selected = day in days,
                            onClick = { days = if (day in days) days - day else days + day },
                            label = { Text(dayShort(day)) },
                        )
                    }
                }
            }
            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Enabled", modifier = Modifier.weight(1f))
                    Switch(checked = enabled, onCheckedChange = { enabled = it })
                }
            }
            item {
                Text("Mode", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !blockAllExcept,
                        onClick = { blockAllExcept = false },
                        label = { Text("Block selected") },
                    )
                    FilterChip(
                        selected = blockAllExcept,
                        onClick = { blockAllExcept = true },
                        label = { Text("Block all except") },
                    )
                }
            }
            item {
                Text(
                    if (blockAllExcept) "Apps to keep open (${packages.size})"
                    else "Apps to block (${packages.size})",
                    style = MaterialTheme.typography.labelLarge,
                )
            }
            item {
                OutlinedTextField(
                    value = appQuery,
                    onValueChange = { appQuery = it },
                    singleLine = true,
                    leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                    trailingIcon = {
                        if (appQuery.isNotEmpty()) {
                            IconButton(onClick = { appQuery = "" }) {
                                Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear")
                            }
                        }
                    },
                    placeholder = { Text("Search apps") },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            items(filteredApps, key = { it.packageName }) { app ->
                val checked = app.packageName in packages
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable {
                            packages = if (checked) packages - app.packageName else packages + app.packageName
                        },
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.width(12.dp))
                    Text(app.label, modifier = Modifier.weight(1f))
                    Checkbox(
                        checked = checked,
                        onCheckedChange = { c ->
                            packages = if (c) packages + app.packageName else packages - app.packageName
                        },
                    )
                }
            }
        }
    }

    when (editingTime) {
        TimeField.START -> TimeInputDialog(
            initialMinutes = start,
            onConfirm = { start = it; editingTime = null },
            onDismiss = { editingTime = null },
        )
        TimeField.END -> TimeInputDialog(
            initialMinutes = end,
            onConfirm = { end = it; editingTime = null },
            onDismiss = { editingTime = null },
        )
        null -> Unit
    }
}

@Composable
private fun TimeButton(label: String, minutes: Int, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(onClick = onClick, modifier = modifier) {
        Column(horizontalAlignment = Alignment.Start) {
            Text(label, style = MaterialTheme.typography.labelSmall)
            Text(timeText(minutes), style = MaterialTheme.typography.titleMedium)
        }
    }
}

/** Material 3 keyboard time entry — the "[09]:[10] AM/PM" input fields. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeInputDialog(initialMinutes: Int, onConfirm: (Int) -> Unit, onDismiss: () -> Unit) {
    val state = rememberTimePickerState(
        initialHour = initialMinutes / 60,
        initialMinute = initialMinutes % 60,
        is24Hour = false,
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(onClick = { onConfirm(state.hour * 60 + state.minute) }) { Text("OK") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
        text = { TimeInput(state = state) },
    )
}
