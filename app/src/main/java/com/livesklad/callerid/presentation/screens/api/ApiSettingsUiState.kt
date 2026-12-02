package com.livesklad.callerid.presentation.screens.api

enum class ApiMessageType {
    INFO,
    SUCCESS,
    ERROR
}

data class ApiSettingsUiState(
    val login: String = "",
    val password: String = "",
    val passwordVisible: Boolean = false,
    val hasSavedCredentials: Boolean = false,
    val isSaving: Boolean = false,
    val isTesting: Boolean = false,
    val message: String? = null,
    val messageType: ApiMessageType = ApiMessageType.INFO,
    val remainRequest: Int? = null
)
