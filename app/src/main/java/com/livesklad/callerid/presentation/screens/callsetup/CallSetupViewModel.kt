package com.livesklad.callerid.presentation.screens.callsetup

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.livesklad.callerid.CallerIdApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

class CallSetupViewModel(application: Application) : AndroidViewModel(application) {

    private val checker = (application as CallerIdApplication).container.callSetupChecker

    private val _uiState = MutableStateFlow(CallSetupUiState())
    val uiState: StateFlow<CallSetupUiState> = _uiState.asStateFlow()

    fun refresh() {
        val status = checker.getStatus()
        _uiState.update {
            it.copy(
                roleAvailable = status.roleAvailable,
                roleHeld = status.roleHeld,
                phoneStateGranted = status.phoneStateGranted,
                callLogGranted = status.callLogGranted,
                overlayGranted = status.overlayGranted,
                notificationsEnabled = status.notificationsEnabled,
                batteryUnrestricted = status.batteryUnrestricted
            )
        }
    }

    fun onRoleUnavailable() {
        _uiState.update {
            it.copy(message = "Роль определения номера недоступна на этом устройстве.")
        }
    }
}
