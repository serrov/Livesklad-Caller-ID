package com.livesklad.callerid.presentation.screens.callsetup

data class CallSetupUiState(
    val roleAvailable: Boolean = false,
    val roleHeld: Boolean = false,
    val phoneStateGranted: Boolean = false,
    val callLogGranted: Boolean = false,
    val overlayGranted: Boolean = false,
    val notificationsEnabled: Boolean = false,
    val batteryUnrestricted: Boolean = false,
    val message: String? = null
) {
    val callReady: Boolean get() = phoneStateGranted && (roleHeld || callLogGranted)
    val cardReady: Boolean get() = overlayGranted || notificationsEnabled
    val ready: Boolean get() = callReady && cardReady
}
