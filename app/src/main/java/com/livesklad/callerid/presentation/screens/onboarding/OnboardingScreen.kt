package com.livesklad.callerid.presentation.screens.onboarding

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.viewmodel.compose.viewModel
import com.livesklad.callerid.R
import com.livesklad.callerid.calls.setup.CALL_PERMISSIONS
import com.livesklad.callerid.calls.setup.createCallScreeningRoleRequest
import com.livesklad.callerid.calls.setup.openBatterySettings
import com.livesklad.callerid.calls.setup.openNotificationSettings
import com.livesklad.callerid.calls.setup.openOverlaySettings
import com.livesklad.callerid.presentation.screens.api.ApiMessageType
import com.livesklad.callerid.presentation.screens.api.ApiSettingsViewModel
import com.livesklad.callerid.presentation.screens.callsetup.CallSetupViewModel

private const val TOTAL_STEPS = 3

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun OnboardingScreen(
    onFinish: () -> Unit,
    onSkip: () -> Unit,
    apiViewModel: ApiSettingsViewModel = viewModel(),
    callViewModel: CallSetupViewModel = viewModel()
) {
    val apiState by apiViewModel.uiState.collectAsState()
    val callState by callViewModel.uiState.collectAsState()
    val context = LocalContext.current

    var step by rememberSaveable { mutableIntStateOf(0) }
    var editingApi by rememberSaveable { mutableStateOf(false) }

    val roleLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        callViewModel.refresh()
    }
    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        callViewModel.refresh()
    }

    LaunchedEffect(step) {
        callViewModel.refresh()
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        callViewModel.refresh()
    }
    LaunchedEffect(
        apiState.hasSavedCredentials,
        apiState.isTesting,
        apiState.messageType,
        apiState.password
    ) {
        if (apiState.hasSavedCredentials &&
            !apiState.isTesting &&
            apiState.messageType == ApiMessageType.SUCCESS &&
            apiState.password.isEmpty()
        ) {
            editingApi = false
        }
    }

    BackHandler {
        if (step > 0) {
            step -= 1
        } else {
            onSkip()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.onboarding_title)) },
                actions = {
                    if (step < TOTAL_STEPS) {
                        TextButton(onClick = onSkip) {
                            Text(stringResource(R.string.onboarding_later))
                        }
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .imePadding()
        ) {
            if (step < TOTAL_STEPS) {
                ProgressHeader(step)
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (step) {
                    0 -> ApiStep(
                        state = apiState,
                        editing = editingApi,
                        onLoginChange = apiViewModel::onLoginChange,
                        onPasswordChange = apiViewModel::onPasswordChange,
                        onTogglePassword = apiViewModel::togglePasswordVisibility,
                        onConnect = apiViewModel::connect,
                        onEdit = { editingApi = true }
                    )

                    1 -> CallsStep(
                        state = callState,
                        onAssignRole = {
                            val request = createCallScreeningRoleRequest(context)
                            if (request != null) {
                                roleLauncher.launch(request)
                            } else {
                                callViewModel.onRoleUnavailable()
                            }
                        },
                        onGrantPermissions = {
                            permissionLauncher.launch(CALL_PERMISSIONS)
                        }
                    )

                    2 -> DisplayStep(
                        state = callState,
                        onOpenOverlay = { openOverlaySettings(context) },
                        onOpenNotifications = { openNotificationSettings(context) },
                        onOpenBattery = { openBatterySettings(context) }
                    )

                    else -> FinishStep(state = callState)
                }
            }

            StepNavigation(
                step = step,
                nextEnabled = when (step) {
                    0 -> apiState.hasSavedCredentials &&
                        !apiState.isTesting &&
                        !apiState.isSaving

                    1 -> callState.callReady
                    2 -> callState.cardReady
                    else -> true
                },
                onBack = { step -= 1 },
                onNext = {
                    if (step < TOTAL_STEPS) {
                        step += 1
                    } else {
                        onFinish()
                    }
                }
            )
        }
    }
}

@Composable
private fun ProgressHeader(step: Int) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.onboarding_step, step + 1, TOTAL_STEPS),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(TOTAL_STEPS) { index ->
                    Surface(
                        color = if (index <= step) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant
                        },
                        shape = CircleShape,
                        modifier = Modifier.size(8.dp)
                    ) {}
                }
            }
        }
    }
}

@Composable
private fun ApiStep(
    state: com.livesklad.callerid.presentation.screens.api.ApiSettingsUiState,
    editing: Boolean,
    onLoginChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onTogglePassword: () -> Unit,
    onConnect: () -> Unit,
    onEdit: () -> Unit
) {
    StepTitle(
        title = stringResource(R.string.onboarding_api_title),
        description = stringResource(R.string.onboarding_api_description)
    )

    if (state.hasSavedCredentials && !editing) {
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Surface(
                        color = MaterialTheme.colorScheme.secondary,
                        shape = CircleShape,
                        modifier = Modifier.size(10.dp)
                    ) {}
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = stringResource(R.string.onboarding_api_connected),
                        style = MaterialTheme.typography.titleMedium
                    )
                }
                Text(
                    text = stringResource(R.string.onboarding_api_connected_description),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(onClick = onEdit) {
                    Text(stringResource(R.string.onboarding_api_edit))
                }
            }
        }
        return
    }

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OutlinedTextField(
                value = state.login,
                onValueChange = onLoginChange,
                label = { Text(stringResource(R.string.api_login_label)) },
                singleLine = true,
                enabled = !state.isTesting && !state.isSaving,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = state.password,
                onValueChange = onPasswordChange,
                label = { Text(stringResource(R.string.api_password_label)) },
                singleLine = true,
                enabled = !state.isTesting && !state.isSaving,
                visualTransformation = if (state.passwordVisible) {
                    VisualTransformation.None
                } else {
                    PasswordVisualTransformation()
                },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password),
                trailingIcon = {
                    TextButton(
                        onClick = onTogglePassword,
                        enabled = !state.isTesting && !state.isSaving
                    ) {
                        Text(
                            if (state.passwordVisible) {
                                stringResource(R.string.api_hide_password)
                            } else {
                                stringResource(R.string.api_show_password)
                            }
                        )
                    }
                },
                supportingText = {
                    Text(
                        if (state.hasSavedCredentials) {
                            stringResource(R.string.onboarding_api_password_saved)
                        } else {
                            stringResource(R.string.onboarding_api_password_note)
                        }
                    )
                },
                modifier = Modifier.fillMaxWidth()
            )

            Button(
                onClick = onConnect,
                enabled = !state.isTesting && !state.isSaving,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (state.isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                }
                Text(
                    if (state.isTesting) {
                        stringResource(R.string.onboarding_api_checking)
                    } else {
                        stringResource(R.string.onboarding_api_connect)
                    }
                )
            }
        }
    }

    ApiMessage(state.message, state.messageType)
}

@Composable
private fun CallsStep(
    state: com.livesklad.callerid.presentation.screens.callsetup.CallSetupUiState,
    onAssignRole: () -> Unit,
    onGrantPermissions: () -> Unit
) {
    StepTitle(
        title = stringResource(R.string.onboarding_calls_title),
        description = stringResource(R.string.onboarding_calls_description)
    )

    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            OnboardingCheckRow(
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
                onClick = onAssignRole
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            )
            OnboardingCheckRow(
                title = stringResource(R.string.access_phone_title),
                description = stringResource(R.string.access_phone_description),
                status = grantedText(state.phoneStateGranted),
                statusOk = state.phoneStateGranted
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            )
            OnboardingCheckRow(
                title = stringResource(R.string.access_call_log_title),
                description = stringResource(R.string.access_call_log_description),
                status = grantedText(state.callLogGranted),
                statusOk = state.callLogGranted
            )

            if (!state.phoneStateGranted || !state.callLogGranted) {
                Button(
                    onClick = onGrantPermissions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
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

    state.message?.let { message ->
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }

    if (!state.callReady) {
        RequirementText(stringResource(R.string.onboarding_calls_required))
    }
}

@Composable
private fun DisplayStep(
    state: com.livesklad.callerid.presentation.screens.callsetup.CallSetupUiState,
    onOpenOverlay: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenBattery: () -> Unit
) {
    StepTitle(
        title = stringResource(R.string.onboarding_display_title),
        description = stringResource(R.string.onboarding_display_description)
    )

    Card(modifier = Modifier.fillMaxWidth()) {
        Column {
            OnboardingCheckRow(
                title = stringResource(R.string.access_overlay_title),
                description = stringResource(R.string.access_overlay_description),
                status = grantedText(state.overlayGranted),
                statusOk = state.overlayGranted,
                action = if (!state.overlayGranted) {
                    stringResource(R.string.access_action_allow)
                } else {
                    null
                },
                onClick = onOpenOverlay
            )
            HorizontalDivider(
                modifier = Modifier.padding(start = 16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant
            )
            OnboardingCheckRow(
                title = stringResource(R.string.access_notifications_title),
                description = stringResource(R.string.access_notifications_description),
                status = grantedText(state.notificationsEnabled),
                statusOk = state.notificationsEnabled,
                action = if (!state.notificationsEnabled) {
                    stringResource(R.string.access_action_allow)
                } else {
                    null
                },
                onClick = onOpenNotifications
            )
        }
    }

    Text(
        text = stringResource(R.string.onboarding_display_fallback_note),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )

    Card(modifier = Modifier.fillMaxWidth()) {
        OnboardingCheckRow(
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
            onClick = onOpenBattery
        )
    }

    if (!state.cardReady) {
        RequirementText(stringResource(R.string.onboarding_display_required))
    }
}

@Composable
private fun FinishStep(
    state: com.livesklad.callerid.presentation.screens.callsetup.CallSetupUiState
) {
    val limited = !state.roleHeld || !state.overlayGranted
    StepTitle(
        title = if (limited) {
            stringResource(R.string.onboarding_finish_limited_title)
        } else {
            stringResource(R.string.onboarding_finish_ready_title)
        },
        description = if (limited) {
            stringResource(R.string.onboarding_finish_limited_description)
        } else {
            stringResource(R.string.onboarding_finish_ready_description)
        }
    )

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            SummaryLine(
                text = stringResource(R.string.onboarding_summary_livesklad)
            )
            SummaryLine(
                text = if (state.roleHeld) {
                    stringResource(R.string.onboarding_summary_calls_primary)
                } else {
                    stringResource(R.string.onboarding_summary_calls_fallback)
                }
            )
            SummaryLine(
                text = if (state.overlayGranted) {
                    stringResource(R.string.onboarding_summary_card_overlay)
                } else {
                    stringResource(R.string.onboarding_summary_card_notifications)
                }
            )
        }
    }

    Text(
        text = stringResource(R.string.onboarding_finish_hint),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun StepTitle(title: String, description: String) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall
        )
        Text(
            text = description,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OnboardingCheckRow(
    title: String,
    description: String,
    status: String,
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
            text = action ?: status,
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
private fun RequirementText(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
    )
}

@Composable
private fun SummaryLine(text: String) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Surface(
            color = MaterialTheme.colorScheme.secondary,
            shape = CircleShape,
            modifier = Modifier.size(8.dp)
        ) {}
        Spacer(modifier = Modifier.width(10.dp))
        Text(
            text = text,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun ApiMessage(message: String?, type: ApiMessageType) {
    if (message == null) return
    Text(
        text = message,
        style = MaterialTheme.typography.bodyMedium,
        color = when (type) {
            ApiMessageType.SUCCESS -> MaterialTheme.colorScheme.secondary
            ApiMessageType.ERROR -> MaterialTheme.colorScheme.error
            ApiMessageType.INFO -> MaterialTheme.colorScheme.onSurfaceVariant
        }
    )
}

@Composable
private fun StepNavigation(
    step: Int,
    nextEnabled: Boolean,
    onBack: () -> Unit,
    onNext: () -> Unit
) {
    Surface(shadowElevation = 8.dp) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = onBack,
                    modifier = Modifier.weight(1f)
                ) {
                    Text(stringResource(R.string.onboarding_back))
                }
            }
            Button(
                onClick = onNext,
                enabled = nextEnabled,
                modifier = Modifier.weight(if (step > 0) 1.4f else 1f)
            ) {
                Text(
                    if (step < TOTAL_STEPS) {
                        stringResource(R.string.onboarding_next)
                    } else {
                        stringResource(R.string.onboarding_done)
                    }
                )
            }
        }
    }
}

@Composable
private fun grantedText(granted: Boolean): String =
    if (granted) {
        stringResource(R.string.access_status_granted)
    } else {
        stringResource(R.string.access_status_not_granted)
    }
