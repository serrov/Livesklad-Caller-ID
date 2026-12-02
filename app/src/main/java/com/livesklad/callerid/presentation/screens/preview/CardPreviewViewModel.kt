package com.livesklad.callerid.presentation.screens.preview

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.livesklad.callerid.CallerIdApplication
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class CardPreviewViewModel(application: Application) : AndroidViewModel(application) {

    private val settingsStore = (application as CallerIdApplication).container.settingsStore

    private val _uiState = MutableStateFlow(
        CardPreviewUiState(
            cardVerticalFraction = settingsStore.cardVerticalFraction.value,
            options = settingsStore.cardDisplayOptions.value
        )
    )
    val uiState: StateFlow<CardPreviewUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            combine(
                settingsStore.cardVerticalFraction,
                settingsStore.cardDisplayOptions
            ) { fraction, options ->
                CardPreviewUiState(
                    cardVerticalFraction = fraction,
                    options = options
                )
            }.collect { state ->
                _uiState.value = state
            }
        }
    }

    fun setCardVerticalFraction(value: Float) {
        settingsStore.setCardVerticalFraction(value)
    }
}
