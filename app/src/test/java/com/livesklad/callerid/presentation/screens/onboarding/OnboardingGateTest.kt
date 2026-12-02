package com.livesklad.callerid.presentation.screens.onboarding

import com.livesklad.callerid.calls.setup.CallSetupStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingGateTest {

    @Test
    fun freshInstallShowsOnboarding() {
        assertTrue(
            OnboardingGate.shouldShow(
                hasCredentials = false,
                setupStatus = status(),
                alreadyPrompted = false
            )
        )
    }

    @Test
    fun configuredInstallSkipsOnboarding() {
        assertFalse(
            OnboardingGate.shouldShow(
                hasCredentials = true,
                setupStatus = status(
                    roleHeld = true,
                    phoneStateGranted = true,
                    overlayGranted = true
                ),
                alreadyPrompted = false
            )
        )
    }

    @Test
    fun incompleteExistingInstallIsGuidedOnce() {
        assertTrue(
            OnboardingGate.shouldShow(
                hasCredentials = true,
                setupStatus = status(
                    roleHeld = true,
                    phoneStateGranted = true,
                    overlayGranted = false,
                    notificationsEnabled = false
                ),
                alreadyPrompted = false
            )
        )
    }

    @Test
    fun dismissedOnboardingDoesNotOpenAgain() {
        assertFalse(
            OnboardingGate.shouldShow(
                hasCredentials = false,
                setupStatus = status(),
                alreadyPrompted = true
            )
        )
    }

    private fun status(
        roleHeld: Boolean = false,
        phoneStateGranted: Boolean = false,
        callLogGranted: Boolean = false,
        overlayGranted: Boolean = false,
        notificationsEnabled: Boolean = false
    ) = CallSetupStatus(
        roleAvailable = true,
        roleHeld = roleHeld,
        phoneStateGranted = phoneStateGranted,
        callLogGranted = callLogGranted,
        overlayGranted = overlayGranted,
        notificationsEnabled = notificationsEnabled,
        batteryUnrestricted = false
    )
}
