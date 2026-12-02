package com.livesklad.callerid.presentation.screens.history

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.livesklad.callerid.CallerIdApplication
import com.livesklad.callerid.data.local.room.RoomCallHistoryStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class HistoryViewModel(application: Application) : AndroidViewModel(application) {

    private val historyStore = (application as CallerIdApplication).container.historyStore
    private val settingsStore = (application as CallerIdApplication).container.settingsStore

    private val _uiState = MutableStateFlow(
        HistoryUiState(historyEnabled = settingsStore.historyEnabled.value)
    )
    val uiState: StateFlow<HistoryUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                historyStore.observe(RoomCallHistoryStore.MAX_ENTRIES),
                settingsStore.historyEnabled
            ) { entries, enabled ->
                HistoryUiState(
                    entries = entries,
                    historyEnabled = enabled
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun setHistoryEnabled(value: Boolean) {
        settingsStore.setHistoryEnabled(value)
    }

    fun clearHistory() {
        viewModelScope.launch {
            historyStore.clear()
        }
    }
}
