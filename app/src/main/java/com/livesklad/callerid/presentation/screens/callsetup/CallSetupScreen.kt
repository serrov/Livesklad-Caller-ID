package com.livesklad.callerid.presentation.screens.callsetup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.livesklad.callerid.R
import com.livesklad.callerid.calls.setup.CALL_PERMISSIONS
import com.livesklad.callerid.calls.setup.createCallScreeningRoleRequest
import com.livesklad.callerid.calls.setup.openAppSettings
import com.livesklad.callerid.calls.setup.openBatterySettings
import com.livesklad.callerid.calls.setup.openNotificationSettings
import com.livesklad.callerid.calls.setup.openOverlaySettings

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CallSetupScreen(
    onBack: () -> Unit,
    viewModel: CallSetupViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsState()
    val context = LocalContext.current

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        viewModel.refresh()
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        viewModel.refresh()
    }

    LaunchedEffect(Unit) {
        viewModel.refresh()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        viewModel.refresh()
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.permissions_title)) },
                navigationIcon = {
                    TextButton(onClick = onBack) {
                        Text(stringResource(R.string.action_back))
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            AccessSummaryCard(state)

            AccessGroup(title = stringResource(R.string.access_section_calls)) {
                AccessRow(
                    title = stringResource(R.string.access_role_title),
                    description = stringResource(R.string.access_role_description),
                    status = when {
                        state.roleHeld -> stringResource(R.string.access_status_granted)
                        state.roleAvailable -> stringResource(R.string.access_status_not_granted)
                        else -> stringResource(R.string.access_status_unavailable)
                    },
                    statusOk = state.roleHeld,
                    action = if (state.roleAvailable && !state.roleHeld) {
                        stringResource(R.string.access_action_assign)
                    } else {
                        null
                    },
                    onClick = {
                        val request = createCallScreeningRoleRequest(context)
                        if (request != null) {
                            roleLauncher.launch(request)
                        } else {
                            viewModel.onRoleUnavailable()
                        }
                    }
                )

                AccessDivider()

                AccessRow(
                    title = stringResource(R.string.access_phone_title),
                    description = stringResource(R.string.access_phone_description),
                    status = grantedText(state.phoneStateGranted),
                    statusOk = state.phoneStateGranted
                )

                AccessDivider()

                AccessRow(
                    title = stringResource(R.string.access_call_log_title),
                    description = stringResource(R.string.access_call_log_description),
                    status = grantedText(state.callLogGranted),
                    statusOk = state.callLogGranted
                )

                if (!state.phoneStateGranted || !state.callLogGranted) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                        Text(
                            text = stringResource(R.string.access_call_permissions_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        TextButton(
                            onClick = {
                                permissionLauncher.launch(CALL_PERMISSIONS)
                            }
                        ) {
                            Text(stringResource(R.string.access_grant_call_permissions))
                        }
                    }
                }
            }

            if (!state.roleHeld) {
                Text(
                    text = stringResource(R.string.call_setup_smart_call_warning),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AccessGroup(title = stringResource(R.string.access_section_card)) {
                AccessRow(
                    title = stringResource(R.string.access_overlay_title),
                    description = stringResource(R.string.access_overlay_description),
                    status = grantedText(state.overlayGranted),
                    statusOk = state.overlayGranted,
                    action = if (!state.overlayGranted) {
                        stringResource(R.string.action_open)
                    } else {
                        null
                    },
                    onClick = {
                        if (!state.overlayGranted) openOverlaySettings(context)
                    }
                )

                AccessDivider()

                AccessRow(
                    title = stringResource(R.string.access_notifications_title),
                    description = stringResource(R.string.access_notifications_description),
                    status = grantedText(state.notificationsEnabled),
                    statusOk = state.notificationsEnabled,
                    action = if (!state.notificationsEnabled) {
                        stringResource(R.string.action_open)
                    } else {
                        null
                    },
                    onClick = {
                        if (!state.notificationsEnabled) openNotificationSettings(context)
                    }
                )
            }

            AccessGroup(title = stringResource(R.string.access_section_reliability)) {
                AccessRow(
                    title = stringResource(R.string.access_battery_title),
                    description = stringResource(R.string.access_battery_description),
                    status = if (state.batteryUnrestricted) {
                        stringResource(R.string.access_status_no_limits)
                    } else {
                        stringResource(R.string.access_status_standard)
                    },
                    statusOk = state.batteryUnrestricted,
                    action = if (!state.batteryUnrestricted) {
                        stringResource(R.string.access_action_check)
                    } else {
                        null
                    },
                    onClick = {
                        if (!state.batteryUnrestricted) openBatterySettings(context)
                    }
                )
            }

            AccessGroup(title = stringResource(R.string.access_section_extra)) {
                AccessRow(
                    title = stringResource(R.string.system_app_settings),
                    description = stringResource(R.string.access_app_settings_description),
                    status = null,
                    statusOk = true,
                    action = stringResource(R.string.action_open),
                    onClick = { openAppSettings(context) }
                )
            }

            Text(
                text = stringResource(R.string.access_safety_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            state.message?.let { message ->
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.error
                )
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

@Composable
private fun AccessSummaryCard(state: CallSetupUiState) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = if (state.ready) {
                        MaterialTheme.colorScheme.secondary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    shape = CircleShape,
                    modifier = Modifier.size(10.dp)
                ) {}
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = if (state.ready) {
                        stringResource(R.string.access_ready_title)
                    } else {
                        stringResource(R.string.access_not_ready_title)
                    },
                    style = MaterialTheme.typography.titleMedium
                )
            }
            Text(
                text = when {
                    state.roleHeld && state.phoneStateGranted ->
                        stringResource(R.string.access_calls_primary)
                    state.callReady ->
                        stringResource(R.string.access_calls_fallback)
                    else ->
                        stringResource(R.string.access_calls_none)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = when {
                    state.overlayGranted -> stringResource(R.string.access_card_overlay)
                    state.notificationsEnabled ->
                        stringResource(R.string.access_card_notifications)
                    else -> stringResource(R.string.access_card_none)
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun AccessGroup(
    title: String,
    content: @Composable () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.primary
        )
        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                content()
            }
        }
    }
}

@Composable
private fun AccessRow(
    title: String,
    description: String,
    status: String?,
    statusOk: Boolean,
    action: String? = null,
    onClick: (() -> Unit)? = null
) {
    val clickable = action != null && onClick != null
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .then(
                if (clickable) Modifier.clickable(onClick = onClick) else Modifier
            )
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = action ?: status.orEmpty(),
            style = MaterialTheme.typography.labelLarge,
            color = when {
                action != null -> MaterialTheme.colorScheme.primary
                statusOk -> MaterialTheme.colorScheme.secondary
                else -> MaterialTheme.colorScheme.onSurfaceVariant
            }
        )
    }
}

@Composable
private fun AccessDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant
    )
}

@Composable
private fun grantedText(granted: Boolean): String =
    if (granted) {
        stringResource(R.string.access_status_granted)
    } else {
        stringResource(R.string.access_status_not_granted)
    }

