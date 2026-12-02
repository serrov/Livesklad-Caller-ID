package com.livesklad.callerid.presentation.screens.settings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.livesklad.callerid.CallerIdApplication
import com.livesklad.callerid.settings.CardDisplayOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SettingsUiState(
    val isClearingCache: Boolean = false,
    val message: String? = null,
    val hideOnLockScreen: Boolean = false,
    val historyEnabled: Boolean = false,
    val positiveTtlMinutes: Int = 10,
    val negativeTtlMinutes: Int = 2,
    val cardDisplaySeconds: Int = 0,
    val cardDisplayOptions: CardDisplayOptions = CardDisplayOptions(),
    val liveSkladConfigured: Boolean = false,
    val accessReady: Boolean = false,
    val overlayGranted: Boolean = false,
    val notificationsEnabled: Boolean = false
)

class SettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as CallerIdApplication).container
    private val repository = container.repository
    private val settingsStore = container.settingsStore
    private val credentialsStore = container.credentialsStore
    private val callSetupChecker = container.callSetupChecker
    private val historyStore = container.historyStore

    private val _uiState = MutableStateFlow(
        SettingsUiState(
            hideOnLockScreen = settingsStore.hideOnLockScreen.value,
            historyEnabled = settingsStore.historyEnabled.value,
            positiveTtlMinutes = settingsStore.positiveTtlMinutes.value,
            negativeTtlMinutes = settingsStore.negativeTtlMinutes.value,
            cardDisplaySeconds = settingsStore.cardDisplaySeconds.value,
            cardDisplayOptions = settingsStore.cardDisplayOptions.value,
            liveSkladConfigured = credentialsStore.load() != null
        )
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            val base = combine(
                settingsStore.hideOnLockScreen,
                settingsStore.historyEnabled,
                settingsStore.positiveTtlMinutes,
                settingsStore.negativeTtlMinutes,
                settingsStore.cardDisplaySeconds
            ) { hideOnLockScreen, historyEnabled, positiveTtl, negativeTtl, displaySeconds ->
                SettingsUiState(
                    hideOnLockScreen = hideOnLockScreen,
                    historyEnabled = historyEnabled,
                    positiveTtlMinutes = positiveTtl,
                    negativeTtlMinutes = negativeTtl,
                    cardDisplaySeconds = displaySeconds,
                    liveSkladConfigured = credentialsStore.load() != null
                )
            }

            val withOptions = base.combine(settingsStore.cardDisplayOptions) {
                    state, options ->
                state.copy(cardDisplayOptions = options)
            }

            withOptions.collect { state ->
                _uiState.value = state
            }
        }
        refreshStatuses()
    }

    fun refreshStatuses() {
        val callStatus = callSetupChecker.getStatus()
        _uiState.update {
            it.copy(
                liveSkladConfigured = credentialsStore.load() != null,
                accessReady = callStatus.accessReady,
                overlayGranted = callStatus.overlayGranted,
                notificationsEnabled = callStatus.notificationsEnabled
            )
        }
    }

    fun setHideOnLockScreen(value: Boolean) {
        settingsStore.setHideOnLockScreen(value)
        _uiState.update { it.copy(hideOnLockScreen = value) }
    }

    fun setHistoryEnabled(value: Boolean) {
        settingsStore.setHistoryEnabled(value)
        _uiState.update { it.copy(historyEnabled = value) }
    }

    fun setPositiveTtlMinutes(value: Int) {
        settingsStore.setPositiveTtlMinutes(value)
    }

    fun setNegativeTtlMinutes(value: Int) {
        settingsStore.setNegativeTtlMinutes(value)
    }

    fun setCardDisplaySeconds(value: Int) {
        settingsStore.setCardDisplaySeconds(value)
    }

    fun updateCardDisplayOptions(transform: (CardDisplayOptions) -> CardDisplayOptions) {
        settingsStore.setCardDisplayOptions(
            transform(settingsStore.cardDisplayOptions.value)
        )
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyStore.clear()
        }
    }

    fun clearCache() {
        viewModelScope.launch {
            _uiState.update { it.copy(isClearingCache = true, message = null) }
            try {
                withContext(Dispatchers.IO) {
                    repository.clearCache()
                }
                _uiState.update {
                    it.copy(
                        isClearingCache = false,
                        message = "Кэш очищен"
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isClearingCache = false,
                        message = "Не удалось очистить кэш"
                    )
                }
            }
        }
    }
}