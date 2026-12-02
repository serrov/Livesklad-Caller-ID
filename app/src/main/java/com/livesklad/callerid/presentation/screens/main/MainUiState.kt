package com.livesklad.callerid.presentation.screens.main

enum class SetupStatus {
    NOT_CONFIGURED,
    CONFIGURED,
    ERROR,
    UNKNOWN
}

data class MainUiState(
    val liveSklad: SetupStatus = SetupStatus.NOT_CONFIGURED,
    val callerDetection: SetupStatus = SetupStatus.NOT_CONFIGURED,
    val overlay: SetupStatus = SetupStatus.NOT_CONFIGURED,
    val notifications: SetupStatus = SetupStatus.NOT_CONFIGURED
) {
    val cardDisplayReady: Boolean
        get() = overlay == SetupStatus.CONFIGURED ||
            notifications == SetupStatus.CONFIGURED

    val isReady: Boolean
        get() = liveSklad == SetupStatus.CONFIGURED &&
            callerDetection == SetupStatus.CONFIGURED &&
            cardDisplayReady
}
