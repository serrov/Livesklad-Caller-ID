package com.livesklad.callerid.presentation.screens.onboarding

import com.livesklad.callerid.calls.setup.CallSetupStatus

object OnboardingGate {

    fun shouldShow(
        hasCredentials: Boolean,
        setupStatus: CallSetupStatus,
        alreadyPrompted: Boolean
    ): Boolean {
        if (alreadyPrompted) return false
        return !(hasCredentials && setupStatus.accessReady)
    }
}
