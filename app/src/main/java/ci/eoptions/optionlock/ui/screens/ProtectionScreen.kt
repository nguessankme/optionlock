package ci.eoptions.optionlock.ui.screens

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import ci.eoptions.optionlock.AppContainer
import ci.eoptions.optionlock.R
import ci.eoptions.optionlock.core.system.Permissions
import ci.eoptions.optionlock.lock.LockService
import ci.eoptions.optionlock.lock.RelockMode
import ci.eoptions.optionlock.ui.theme.OlGreen
import kotlinx.coroutines.launch

/** Activation de la protection, autorisations et mode de re-verrouillage (RF-07, RF-09, RF-21). */
@Composable
fun ProtectionScreen(container: AppContainer) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf(Permissions.status(context)) }
    var a11yEnabled by remember { mutableStateOf(Permissions.isRecentsServiceEnabled(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        status = Permissions.status(context)
        a11yEnabled = Permissions.isRecentsServiceEnabled(context)
    }
    val recentsGuard by container.settings.recentsGuard.collectAsStateWithLifecycle(initialValue = false)
    var showDisclosure by remember { mutableStateOf(false) }

    val enabled by container.settings.protectionEnabled.collectAsStateWithLifecycle(initialValue = false)
    val mode by container.settings.relockMode.collectAsStateWithLifecycle(initialValue = RelockMode.IMMEDIATE)
    val notificationLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        status = Permissions.status(context)
    }

    // Garde le service aligné sur le réglage dès que les autorisations sont réunies.
    LaunchedEffect(enabled, status.canProtect) {
        if (enabled && status.canProtect) LockService.start(context)
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
    ) {
        Card(Modifier.fillMaxWidth()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(16.dp)) {
                Text(
                    stringResource(R.string.protection_switch),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.weight(1f),
                )
                Switch(
                    checked = enabled && status.canProtect,
                    enabled = status.canProtect,
                    onCheckedChange = { on ->
                        scope.launch { container.settings.setProtectionEnabled(on) }
                        if (on) LockService.start(context) else LockService.stop(context)
                    },
                )
            }
            if (!status.canProtect) {
                Text(
                    stringResource(R.string.protection_requires),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                )
            }
        }

        SectionTitle(R.string.perm_section)
        PermissionRow(R.string.perm_usage_title, R.string.perm_usage_desc, status.usageAccess) {
            context.openSettings(Permissions.usageAccessIntent())
        }
        PermissionRow(R.string.perm_overlay_title, R.string.perm_overlay_desc, status.overlay) {
            context.openSettings(Permissions.overlayIntent(context))
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            PermissionRow(R.string.perm_notif_title, R.string.perm_notif_desc, status.notifications) {
                notificationLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        PermissionRow(
            R.string.perm_battery_title,
            R.string.perm_battery_desc,
            status.batteryUnrestricted,
            actionLabel = R.string.perm_battery_open,
        ) {
            context.openSettings(Permissions.batteryOptimizationIntent())
        }

        SectionTitle(R.string.recents_section)
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.recents_guard_title), style = MaterialTheme.typography.bodyLarge)
                Text(
                    stringResource(R.string.recents_guard_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Spacer(Modifier.width(12.dp))
            Switch(
                checked = recentsGuard,
                onCheckedChange = { on ->
                    if (on && !a11yEnabled) {
                        // Google Play : information explicite avant toute activation de l'accessibilité.
                        showDisclosure = true
                    } else {
                        scope.launch { container.settings.setRecentsGuard(on) }
                    }
                },
            )
        }
        if (recentsGuard && !a11yEnabled) {
            PermissionRow(R.string.perm_a11y_title, R.string.perm_a11y_desc, granted = false) {
                context.openSettings(Permissions.accessibilitySettingsIntent())
            }
            Text(
                stringResource(R.string.perm_a11y_restricted),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        SectionTitle(R.string.relock_section)
        RelockMode.entries.forEach { option ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(
                        selected = option == mode,
                        role = Role.RadioButton,
                        onClick = { scope.launch { container.settings.setRelockMode(option) } },
                    )
                    .padding(vertical = 6.dp),
            ) {
                RadioButton(selected = option == mode, onClick = null)
                Spacer(Modifier.width(8.dp))
                Text(stringResource(option.labelRes()))
            }
        }
        Text(
            stringResource(R.string.relock_note),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }

    if (showDisclosure) {
        AlertDialog(
            onDismissRequest = { showDisclosure = false },
            title = { Text(stringResource(R.string.a11y_disclosure_title)) },
            text = { Text(stringResource(R.string.a11y_disclosure_text)) },
            confirmButton = {
                TextButton(onClick = {
                    showDisclosure = false
                    scope.launch { container.settings.setRecentsGuard(true) }
                    context.openSettings(Permissions.accessibilitySettingsIntent())
                }) { Text(stringResource(R.string.a11y_disclosure_accept)) }
            },
            dismissButton = {
                TextButton(onClick = { showDisclosure = false }) {
                    Text(stringResource(R.string.a11y_disclosure_cancel))
                }
            },
        )
    }
}

@StringRes
private fun RelockMode.labelRes(): Int = when (this) {
    RelockMode.IMMEDIATE -> R.string.relock_immediate
    RelockMode.SCREEN_OFF -> R.string.relock_screen_off
    RelockMode.AFTER_1_MIN -> R.string.relock_1
    RelockMode.AFTER_5_MIN -> R.string.relock_5
    RelockMode.AFTER_15_MIN -> R.string.relock_15
}

@Composable
private fun SectionTitle(@StringRes title: Int) {
    Spacer(Modifier.height(24.dp))
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
    )
    Spacer(Modifier.height(8.dp))
}

@Composable
private fun PermissionRow(
    @StringRes title: Int,
    @StringRes description: Int,
    granted: Boolean,
    @StringRes actionLabel: Int = R.string.perm_grant,
    onRequest: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(description),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Spacer(Modifier.width(12.dp))
        if (granted) {
            Text(stringResource(R.string.perm_granted), color = OlGreen, fontWeight = FontWeight.Bold)
        } else {
            OutlinedButton(onClick = onRequest) { Text(stringResource(actionLabel)) }
        }
    }
}

private fun Context.openSettings(intent: Intent) {
    runCatching { startActivity(intent) }
}
