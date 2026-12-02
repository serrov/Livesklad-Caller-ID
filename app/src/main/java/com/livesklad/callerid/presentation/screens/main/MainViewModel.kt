package com.livesklad.callerid.presentation.screens.main

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import com.livesklad.callerid.CallerIdApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainViewModel(application: Application) : AndroidViewModel(application) {

    private val credentialsStore = (application as CallerIdApplication).container.credentialsStore
    private val callSetupChecker = (application as CallerIdApplication).container.callSetupChecker

    private val _uiState = MutableStateFlow(MainUiState())
    val uiState: StateFlow<MainUiState> = _uiState.asStateFlow()

    fun refresh() {
        val callStatus = callSetupChecker.getStatus()
        val hasCredentials = credentialsStore.load() != null
        _uiState.value = MainUiState(
            liveSklad = if (hasCredentials) {
                SetupStatus.CONFIGURED
            } else {
                SetupStatus.NOT_CONFIGURED
            },
            callerDetection = if (callStatus.callReady) {
                SetupStatus.CONFIGURED
            } else {
                SetupStatus.NOT_CONFIGURED
            },
            overlay = if (callStatus.overlayGranted) {
                SetupStatus.CONFIGURED
            } else {
                SetupStatus.NOT_CONFIGURED
            },
            notifications = if (callStatus.notificationsEnabled) {
                SetupStatus.CONFIGURED
            } else {
                SetupStatus.NOT_CONFIGURED
            }
        )
    }
}
