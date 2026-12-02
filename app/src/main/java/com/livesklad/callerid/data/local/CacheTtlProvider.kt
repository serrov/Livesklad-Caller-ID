package com.livesklad.callerid.data.local

interface CacheTtlProvider {
    fun positiveTtlMillis(): Long
    fun negativeTtlMillis(): Long
}

object DefaultCacheTtlProvider : CacheTtlProvider {
    override fun positiveTtlMillis(): Long = CacheTtl.POSITIVE_MS
    override fun negativeTtlMillis(): Long = CacheTtl.NEGATIVE_MS
}
