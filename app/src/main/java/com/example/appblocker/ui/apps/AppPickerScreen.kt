package com.example.appblocker.ui.apps

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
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
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.appblocker.AppBlockerApp
import com.example.appblocker.R
import com.example.appblocker.apps.InstalledApp
import com.example.appblocker.apps.InstalledApps
import com.example.appblocker.ui.components.EnterPinDialog
import kotlinx.coroutines.launch

/** Whether the picker edits the always-blocked list or the focus-mode allow list. */
enum class PickerMode { BLOCK, FOCUS }

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppPickerScreen(mode: PickerMode, onBack: () -> Unit) {
    val context = LocalContext.current
    val settings = remember { (context.applicationContext as AppBlockerApp).container.settings }
    val scope = rememberCoroutineScope()

    val selectedFlow = remember(mode) {
        if (mode == PickerMode.FOCUS) settings.focusAllowed else settings.blockedApps
    }
    val selected by selectedFlow.collectAsStateWithLifecycle(emptySet())
    val pinHash by settings.pinHash.collectAsStateWithLifecycle(null)
    var pendingPinAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var apps by remember { mutableStateOf<List<InstalledApp>>(emptyList()) }
    var loading by remember { mutableStateOf(true) }
    var query by remember { mutableStateOf("") }

    LaunchedEffect(Unit) {
        apps = InstalledApps.load(context)
        loading = false
    }

    // Sort blocked/allowed apps to the top, but only recompute the order when the app list
    // or query changes — NOT on every toggle — so rows don't jump under the user's finger.
    val ordered = remember(apps, query) {
        val base = if (query.isBlank()) apps
        else apps.filter { it.label.contains(query.trim(), ignoreCase = true) }
        base.sortedWith(
            compareByDescending<InstalledApp> { it.packageName in selected }.thenBy { it.label.lowercase() },
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (mode == PickerMode.FOCUS) "Allowed apps" else "Apps to block") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(painterResource(R.drawable.ic_arrow_back), contentDescription = "Back")
                    }
                },
            )
        },
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                singleLine = true,
                leadingIcon = { Icon(painterResource(R.drawable.ic_search), contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = { query = "" }) {
                            Icon(painterResource(R.drawable.ic_close), contentDescription = "Clear")
                        }
                    }
                },
                placeholder = { Text("Search apps") },
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
            )

            Text(
                "${selected.size} ${if (mode == PickerMode.FOCUS) "allowed" else "blocked"}",
                style = MaterialTheme.typography.labelLarge,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
            )

            when {
                loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }

                ordered.isEmpty() -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("No apps found", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }

                else -> LazyColumn(Modifier.fillMaxSize()) {
                    items(ordered, key = { it.packageName }) { app ->
                        AppRow(
                            app = app,
                            checked = app.packageName in selected,
                            onToggle = { checked ->
                                when {
                                    // Focus mode: adding to the allow-list un-blocks an app → gate behind PIN.
                                    mode == PickerMode.FOCUS && checked && pinHash != null ->
                                        pendingPinAction = { scope.launch { settings.toggleFocusAllowed(app.packageName, true) } }
                                    mode == PickerMode.FOCUS ->
                                        scope.launch { settings.toggleFocusAllowed(app.packageName, checked) }
                                    // Block list: blocking is free; un-blocking is gated behind PIN.
                                    checked ->
                                        scope.launch { settings.setBlocked(app.packageName, true) }
                                    pinHash != null ->
                                        pendingPinAction = { scope.launch { settings.setBlocked(app.packageName, false) } }
                                    else ->
                                        scope.launch { settings.setBlocked(app.packageName, false) }
                                }
                            },
                        )
                    }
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
private fun AppRow(app: InstalledApp, checked: Boolean, onToggle: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!checked) }
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(bitmap = app.icon, contentDescription = null, modifier = Modifier.size(40.dp))
        Spacer(Modifier.width(16.dp))
        Text(app.label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
        Checkbox(checked = checked, onCheckedChange = onToggle)
    }
}
