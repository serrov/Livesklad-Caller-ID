package com.livesklad.callerid.calls.setup

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallSetupStatusTest {

    @Test
    fun roleWithoutPhoneEventsIsNotReady() {
        assertFalse(
            status(roleHeld = true, phoneStateGranted = false).callReady
        )
    }

    @Test
    fun roleWithPhoneEventsIsReady() {
        assertTrue(
            status(roleHeld = true, phoneStateGranted = true).callReady
        )
    }

    @Test
    fun fallbackWithPhoneAndCallLogIsReady() {
        assertTrue(
            status(
                roleHeld = false,
                phoneStateGranted = true,
                callLogGranted = true
            ).callReady
        )
    }

    @Test
    fun phoneEventsWithoutRoleOrCallLogAreNotEnough() {
        assertFalse(
            status(
                roleHeld = false,
                phoneStateGranted = true,
                callLogGranted = false
            ).callReady
        )
    }

    @Test
    fun accessReadyRequiresCallAndCardPaths() {
        assertFalse(
            status(
                roleHeld = true,
                phoneStateGranted = true,
                overlayGranted = false,
                notificationsEnabled = false
            ).accessReady
        )
        assertTrue(
            status(
                roleHeld = true,
                phoneStateGranted = true,
                notificationsEnabled = true
            ).accessReady
        )
    }

    private fun status(
        roleAvailable: Boolean = true,
        roleHeld: Boolean = false,
        phoneStateGranted: Boolean = false,
        callLogGranted: Boolean = false,
        overlayGranted: Boolean = false,
        notificationsEnabled: Boolean = false,
        batteryUnrestricted: Boolean = false
    ) = CallSetupStatus(
        roleAvailable = roleAvailable,
        roleHeld = roleHeld,
        phoneStateGranted = phoneStateGranted,
        callLogGranted = callLogGranted,
        overlayGranted = overlayGranted,
        notificationsEnabled = notificationsEnabled,
        batteryUnrestricted = batteryUnrestricted
    )
}
