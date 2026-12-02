package com.livesklad.callerid.calls

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CallEventDeduplicatorTest {

    @Test
    fun sameNumberWithinWindowIsDuplicate() {
        val deduplicator = CallEventDeduplicator(windowMillis = 3_000)

        assertFalse(deduplicator.isDuplicate("+79991234567", 1_000))
        assertTrue(deduplicator.isDuplicate("+79991234567", 2_000))
    }

    @Test
    fun differentNumberIsNotDuplicate() {
        val deduplicator = CallEventDeduplicator(windowMillis = 3_000)

        assertFalse(deduplicator.isDuplicate("+79991234567", 1_000))
        assertFalse(deduplicator.isDuplicate("+79990000000", 2_000))
    }

    @Test
    fun sameNumberAfterWindowIsNotDuplicate() {
        val deduplicator = CallEventDeduplicator(windowMillis = 3_000)

        assertFalse(deduplicator.isDuplicate("+79991234567", 1_000))
        assertFalse(deduplicator.isDuplicate("+79991234567", 5_000))
    }

    @Test
    fun resetAllowsSameNumberAgain() {
        val deduplicator = CallEventDeduplicator(windowMillis = 3_000)

        assertFalse(deduplicator.isDuplicate("+79991234567", 1_000))
        deduplicator.reset()
        assertFalse(deduplicator.isDuplicate("+79991234567", 2_000))
    }
}
