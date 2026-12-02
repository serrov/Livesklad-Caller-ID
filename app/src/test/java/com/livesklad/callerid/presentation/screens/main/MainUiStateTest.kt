package com.livesklad.callerid.presentation.screens.main

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MainUiStateTest {

    @Test
    fun defaultStateHasAllSectionsNotConfigured() {
        val state = MainUiState()

        assertEquals(SetupStatus.NOT_CONFIGURED, state.liveSklad)
        assertEquals(SetupStatus.NOT_CONFIGURED, state.callerDetection)
        assertEquals(SetupStatus.NOT_CONFIGURED, state.overlay)
        assertEquals(SetupStatus.NOT_CONFIGURED, state.notifications)
        assertFalse(state.isReady)
    }

    @Test
    fun readyRequiresCredentialsCallsAndCardDisplay() {
        val state = MainUiState(
            liveSklad = SetupStatus.CONFIGURED,
            callerDetection = SetupStatus.CONFIGURED,
            overlay = SetupStatus.CONFIGURED
        )

        assertTrue(state.isReady)
    }

    @Test
    fun notificationFallbackIsEnoughForCardDisplay() {
        val state = MainUiState(
            liveSklad = SetupStatus.CONFIGURED,
            callerDetection = SetupStatus.CONFIGURED,
            notifications = SetupStatus.CONFIGURED
        )

        assertTrue(state.cardDisplayReady)
        assertTrue(state.isReady)
    }

    @Test
    fun missingCardDisplayIsNotReady() {
        val state = MainUiState(
            liveSklad = SetupStatus.CONFIGURED,
            callerDetection = SetupStatus.CONFIGURED
        )

        assertFalse(state.cardDisplayReady)
        assertFalse(state.isReady)
    }

    @Test
    fun missingCredentialsIsNotReady() {
        val state = MainUiState(
            callerDetection = SetupStatus.CONFIGURED,
            overlay = SetupStatus.CONFIGURED
        )

        assertFalse(state.isReady)
    }
}
