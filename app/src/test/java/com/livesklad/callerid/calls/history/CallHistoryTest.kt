package com.livesklad.callerid.calls.history

import com.livesklad.callerid.calls.LookupStatus
import com.livesklad.callerid.data.local.room.CallHistoryEntity
import com.livesklad.callerid.data.local.room.toDomain
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CallHistoryTest {

    @Test
    fun lookupInProgressIsNotRecorded() {
        assertNull(LookupStatus.NONE.toHistoryResult())
        assertNull(LookupStatus.LOOKING_UP.toHistoryResult())
    }

    @Test
    fun lookupResultsAreMapped() {
        assertEquals(HistoryResult.FOUND, LookupStatus.FOUND.toHistoryResult())
        assertEquals(HistoryResult.NOT_FOUND, LookupStatus.NOT_FOUND.toHistoryResult())
        assertEquals(HistoryResult.AMBIGUOUS, LookupStatus.AMBIGUOUS.toHistoryResult())
        assertEquals(HistoryResult.NOT_CONFIGURED, LookupStatus.NOT_CONFIGURED.toHistoryResult())
        assertEquals(HistoryResult.INVALID, LookupStatus.INVALID.toHistoryResult())
        assertEquals(HistoryResult.ERROR, LookupStatus.ERROR.toHistoryResult())
    }

    @Test
    fun entityMapsToDomain() {
        val entity = CallHistoryEntity(
            id = 7,
            callId = 1_000,
            timestamp = 2_000,
            normalizedNumber = "+79991234567",
            hidden = false,
            resultType = HistoryResult.FOUND.name,
            customerName = "Иван",
            ordersCount = 2
        )

        val entry = entity.toDomain()

        assertEquals(7, entry.id)
        assertEquals(1_000, entry.callId)
        assertEquals(2_000, entry.timestamp)
        assertEquals("+79991234567", entry.normalizedNumber)
        assertEquals(HistoryResult.FOUND, entry.result)
        assertEquals("Иван", entry.customerName)
        assertEquals(2, entry.ordersCount)
    }

    @Test
    fun unknownResultTypeFallsBackSafely() {
        val entity = CallHistoryEntity(
            id = 1,
            callId = 1,
            timestamp = 1,
            normalizedNumber = null,
            hidden = true,
            resultType = "BROKEN",
            customerName = null,
            ordersCount = 0
        )

        assertEquals(HistoryResult.UNKNOWN, entity.toDomain().result)
    }
}
