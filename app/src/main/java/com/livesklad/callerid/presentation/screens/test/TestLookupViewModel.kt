package com.livesklad.callerid.presentation.screens.test

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.livesklad.callerid.CallerIdApplication
import com.livesklad.callerid.data.livesklad.api.LiveSkladException
import com.livesklad.callerid.presentation.common.toUserMessage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class TestLookupViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as CallerIdApplication).container
    private val repository = container.repository
    private val normalizer = container.phoneNumberNormalizer

    private val _uiState = MutableStateFlow(TestLookupUiState())
    val uiState: StateFlow<TestLookupUiState> = _uiState.asStateFlow()

    fun onNumberChange(value: String) {
        _uiState.update { it.copy(number = value, error = null) }
    }

    fun search() {
        val raw = _uiState.value.number.trim()
        if (raw.isBlank()) {
            _uiState.update { it.copy(error = "Введите номер телефона") }
            return
        }

        val normalized = normalizer.normalize(raw)

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isSearching = true,
                    error = null,
                    result = null,
                    normalizedNumber = normalized.e164
                )
            }

            try {
                val result = withContext(Dispatchers.IO) {
                    repository.lookup(raw)
                }
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        result = result,
                        normalizedNumber = normalized.e164
                    )
                }
            } catch (e: LiveSkladException) {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        error = e.toUserMessage(),
                        result = null
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSearching = false,
                        error = "Не удалось выполнить поиск",
                        result = null
                    )
                }
            }
        }
    }
}
