package com.livesklad.callerid.calls

class CallEventDeduplicator(
    private val windowMillis: Long = DEFAULT_WINDOW_MS
) {

    private var lastKey: String? = null
    private var lastEventAtMillis: Long = 0L

    fun isDuplicate(key: String, timestampMillis: Long): Boolean {
        val previousKey = lastKey
        val isDuplicate = previousKey == key &&
            timestampMillis - lastEventAtMillis in 0..windowMillis

        if (!isDuplicate) {
            lastKey = key
            lastEventAtMillis = timestampMillis
        }

        return isDuplicate
    }

    fun reset() {
        lastKey = null
        lastEventAtMillis = 0L
    }

    companion object {
        const val DEFAULT_WINDOW_MS = 3_000L
    }
}
