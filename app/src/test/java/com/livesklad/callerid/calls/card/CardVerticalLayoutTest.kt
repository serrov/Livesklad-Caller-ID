package com.livesklad.callerid.calls.card

import org.junit.Assert.assertEquals
import org.junit.Test

class CardVerticalLayoutTest {

    @Test
    fun fractionRoundTrip() {
        val top = 100
        val travel = 1000

        listOf(0f, 0.25f, 0.5f, 0.85f).forEach { fraction ->
            val y = CardVerticalLayout.yForFraction(fraction, top, travel)
            assertEquals(
                fraction,
                CardVerticalLayout.fractionForY(y, top, travel),
                0.001f
            )
        }
    }

    @Test
    fun fractionAboveLimitIsClamped() {
        assertEquals(0.85f, CardVerticalLayout.clampFraction(1f), 0f)
        assertEquals(850, CardVerticalLayout.yForFraction(1f, 0, 1000))
    }

    @Test
    fun fractionBelowZeroIsClamped() {
        assertEquals(0f, CardVerticalLayout.clampFraction(-0.3f), 0f)
        assertEquals(0f, CardVerticalLayout.fractionForY(-50, 100, 1000), 0f)
    }

    @Test
    fun yIsClampedToBounds() {
        assertEquals(100, CardVerticalLayout.clampY(0, 100, 1000))
        assertEquals(950, CardVerticalLayout.clampY(5000, 100, 1000))
    }

    @Test
    fun zeroTravelKeepsTopPosition() {
        assertEquals(120, CardVerticalLayout.yForFraction(0.5f, 120, 0))
        assertEquals(0f, CardVerticalLayout.fractionForY(500, 120, 0), 0f)
        assertEquals(120, CardVerticalLayout.clampY(500, 120, 0))
    }
}
