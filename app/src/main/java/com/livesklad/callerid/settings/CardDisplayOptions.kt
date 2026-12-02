package com.livesklad.callerid.settings

data class CardDisplayOptions(
    val showHeader: Boolean = true,
    val showCopyButton: Boolean = true,
    val showStatus: Boolean = true,
    val showMaster: Boolean = true,
    val showProblem: Boolean = true,
    val showDevice: Boolean = true,
    val showPayment: Boolean = true,
    val showOrderNumber: Boolean = true,
    val showCacheMarker: Boolean = true,
    val showShop: Boolean = false,
    val showSerial: Boolean = false,
    val showUrgent: Boolean = false,
    val showOrderCount: Boolean = false,
    val showAge: Boolean = false,
    val onlyWithDebt: Boolean = false,
    val compact: Boolean = false,
    val maxOrders: Int = 3,
    val showClosedOrders: Boolean = true
)
