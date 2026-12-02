package com.livesklad.callerid.presentation.screens.api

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

class ApiSettingsViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as CallerIdApplication).container
    private val credentialsStore = container.credentialsStore
    private val repository = container.repository
    private val tokenManager = container.tokenManager

    private val _uiState = MutableStateFlow(ApiSettingsUiState())
    val uiState: StateFlow<ApiSettingsUiState> = _uiState.asStateFlow()

    init {
        val saved = credentialsStore.load()
        _uiState.update {
            it.copy(
                login = saved?.login.orEmpty(),
                hasSavedCredentials = saved != null
            )
        }
    }

    fun onLoginChange(value: String) {
        _uiState.update { it.copy(login = value, message = null) }
    }

    fun onPasswordChange(value: String) {
        _uiState.update { it.copy(password = value, message = null) }
    }

    fun togglePasswordVisibility() {
        _uiState.update { it.copy(passwordVisible = !it.passwordVisible) }
    }

    fun save() {
        val state = _uiState.value
        val login = state.login.trim()
        val saved = credentialsStore.load()
        val password = state.password.ifBlank { saved?.password.orEmpty() }

        if (login.isBlank()) {
            showMessage("Введите логин API", ApiMessageType.ERROR)
            return
        }
        if (password.isBlank()) {
            showMessage("Введите пароль API", ApiMessageType.ERROR)
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, message = null) }
            try {
                withContext(Dispatchers.IO) {
                    credentialsStore.save(login, password)
                    tokenManager.invalidate()
                }
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        password = "",
                        hasSavedCredentials = true,
                        message = "Данные сохранены в Android Keystore",
                        messageType = ApiMessageType.SUCCESS
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        message = "Не удалось сохранить данные",
                        messageType = ApiMessageType.ERROR
                    )
                }
            }
        }
    }

    fun testConnection() {
        val state = _uiState.value
        val saved = credentialsStore.load()
        val login = state.login.trim().ifBlank { saved?.login.orEmpty() }
        val password = state.password.ifBlank { saved?.password.orEmpty() }

        if (login.isBlank() || password.isBlank()) {
            showMessage("Введите логин и пароль API", ApiMessageType.ERROR)
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTesting = true,
                    message = "Проверка подключения…",
                    messageType = ApiMessageType.INFO
                )
            }

            try {
                val result = withContext(Dispatchers.IO) {
                    repository.testConnection(login, password)
                }

                _uiState.update {
                    it.copy(
                        isTesting = false,
                        message = buildSuccessMessage(result.remainRequest, result.shopCount),
                        messageType = ApiMessageType.SUCCESS,
                        remainRequest = result.remainRequest
                    )
                }
            } catch (e: LiveSkladException) {
                _uiState.update {
                    it.copy(
                        isTesting = false,
                        message = e.toUserMessage(),
                        messageType = ApiMessageType.ERROR
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isTesting = false,
                        message = "Не удалось проверить подключение",
                        messageType = ApiMessageType.ERROR
                    )
                }
            }
        }
    }

    fun connect() {
        val state = _uiState.value
        val saved = credentialsStore.load()
        val login = state.login.trim().ifBlank { saved?.login.orEmpty() }
        val password = state.password.ifBlank { saved?.password.orEmpty() }

        if (login.isBlank() || password.isBlank()) {
            showMessage("Введите логин и пароль API", ApiMessageType.ERROR)
            return
        }

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isTesting = true,
                    message = "Проверка подключения…",
                    messageType = ApiMessageType.INFO
                )
            }

            try {
                val result = withContext(Dispatchers.IO) {
                    repository.testConnection(login, password)
                }
                withContext(Dispatchers.IO) {
                    credentialsStore.save(login, password)
                    tokenManager.invalidate()
                }

                _uiState.update {
                    it.copy(
                        isTesting = false,
                        password = "",
                        hasSavedCredentials = true,
                        message = buildSuccessMessage(
                            result.remainRequest,
                            result.shopCount
                        ) + " Данные сохранены.",
                        messageType = ApiMessageType.SUCCESS,
                        remainRequest = result.remainRequest
                    )
                }
            } catch (e: LiveSkladException) {
                _uiState.update {
                    it.copy(
                        isTesting = false,
                        message = e.toUserMessage(),
                        messageType = ApiMessageType.ERROR
                    )
                }
            } catch (_: Exception) {
                _uiState.update {
                    it.copy(
                        isTesting = false,
                        message = "Не удалось подключиться к LiveSklad",
                        messageType = ApiMessageType.ERROR
                    )
                }
            }
        }
    }

    fun deleteCredentials() {
        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                credentialsStore.clear()
                tokenManager.invalidate()
            }
            _uiState.value = ApiSettingsUiState(
                message = "Сохранённые данные удалены",
                messageType = ApiMessageType.INFO
            )
        }
    }

    private fun showMessage(message: String, type: ApiMessageType) {
        _uiState.update { it.copy(message = message, messageType = type) }
    }

    private fun buildSuccessMessage(remainRequest: Int?, shopCount: Int): String {
        val quota = remainRequest?.let { "Осталось запросов: $it." } ?: ""
        val shops = if (shopCount == 0) {
            "Подключено, но мастерские недоступны."
        } else {
            "Мастерских: $shopCount."
        }
        return "Подключено. $shops $quota".trim()
    }
}
