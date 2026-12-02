package com.livesklad.callerid.settings

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class AppSettingsStore(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    private val _hideOnLockScreen = MutableStateFlow(
        prefs.getBoolean(KEY_HIDE_ON_LOCK_SCREEN, false)
    )
    val hideOnLockScreen: StateFlow<Boolean> = _hideOnLockScreen.asStateFlow()

    private val _historyEnabled = MutableStateFlow(
        prefs.getBoolean(KEY_HISTORY_ENABLED, false)
    )
    val historyEnabled: StateFlow<Boolean> = _historyEnabled.asStateFlow()

    private val _positiveTtlMinutes = MutableStateFlow(
        prefs.getInt(KEY_POSITIVE_TTL_MINUTES, DEFAULT_POSITIVE_TTL_MINUTES)
    )
    val positiveTtlMinutes: StateFlow<Int> = _positiveTtlMinutes.asStateFlow()

    private val _negativeTtlMinutes = MutableStateFlow(
        prefs.getInt(KEY_NEGATIVE_TTL_MINUTES, DEFAULT_NEGATIVE_TTL_MINUTES)
    )
    val negativeTtlMinutes: StateFlow<Int> = _negativeTtlMinutes.asStateFlow()

    private val _cardDisplaySeconds = MutableStateFlow(
        prefs.getInt(KEY_CARD_DISPLAY_SECONDS, DEFAULT_CARD_DISPLAY_SECONDS)
    )
    val cardDisplaySeconds: StateFlow<Int> = _cardDisplaySeconds.asStateFlow()

    private val _cardVerticalFraction = MutableStateFlow(readCardVerticalFraction())
    val cardVerticalFraction: StateFlow<Float> = _cardVerticalFraction.asStateFlow()

    private val _cardDisplayOptions = MutableStateFlow(loadCardDisplayOptions())
    val cardDisplayOptions: StateFlow<CardDisplayOptions> = _cardDisplayOptions.asStateFlow()

    fun setHideOnLockScreen(value: Boolean) {
        prefs.edit().putBoolean(KEY_HIDE_ON_LOCK_SCREEN, value).apply()
        _hideOnLockScreen.value = value
    }

    fun setHistoryEnabled(value: Boolean) {
        prefs.edit().putBoolean(KEY_HISTORY_ENABLED, value).apply()
        _historyEnabled.value = value
    }

    fun setPositiveTtlMinutes(value: Int) {
        prefs.edit().putInt(KEY_POSITIVE_TTL_MINUTES, value).apply()
        _positiveTtlMinutes.value = value
    }

    fun setNegativeTtlMinutes(value: Int) {
        prefs.edit().putInt(KEY_NEGATIVE_TTL_MINUTES, value).apply()
        _negativeTtlMinutes.value = value
    }

    fun setCardDisplaySeconds(value: Int) {
        prefs.edit().putInt(KEY_CARD_DISPLAY_SECONDS, value).apply()
        _cardDisplaySeconds.value = value
    }

    fun setCardVerticalFraction(value: Float) {
        val clamped = value.coerceIn(0f, 1f)
        prefs.edit().putFloat(KEY_CARD_VERTICAL_FRACTION, clamped).apply()
        _cardVerticalFraction.value = clamped
    }

    fun wasOnboardingPrompted(): Boolean =
        prefs.getBoolean(KEY_ONBOARDING_PROMPTED, false)

    fun markOnboardingPrompted() {
        prefs.edit().putBoolean(KEY_ONBOARDING_PROMPTED, true).apply()
    }

    fun setCardDisplayOptions(options: CardDisplayOptions) {        val normalized = options.copy(maxOrders = options.maxOrders.coerceIn(1, 3))
        prefs.edit()
            .putBoolean(KEY_CARD_SHOW_HEADER, normalized.showHeader)
            .putBoolean(KEY_CARD_SHOW_COPY, normalized.showCopyButton)
            .putBoolean(KEY_CARD_SHOW_STATUS, normalized.showStatus)
            .putBoolean(KEY_CARD_SHOW_MASTER, normalized.showMaster)
            .putBoolean(KEY_CARD_SHOW_PROBLEM, normalized.showProblem)
            .putBoolean(KEY_CARD_SHOW_DEVICE, normalized.showDevice)
            .putBoolean(KEY_CARD_SHOW_PAYMENT, normalized.showPayment)
            .putBoolean(KEY_CARD_SHOW_ORDER_NUMBER, normalized.showOrderNumber)
            .putBoolean(KEY_CARD_SHOW_CACHE, normalized.showCacheMarker)
            .putBoolean(KEY_CARD_SHOW_SHOP, normalized.showShop)
            .putBoolean(KEY_CARD_SHOW_SERIAL, normalized.showSerial)
            .putBoolean(KEY_CARD_SHOW_URGENT, normalized.showUrgent)
            .putBoolean(KEY_CARD_SHOW_ORDER_COUNT, normalized.showOrderCount)
            .putBoolean(KEY_CARD_SHOW_AGE, normalized.showAge)
            .putBoolean(KEY_CARD_ONLY_WITH_DEBT, normalized.onlyWithDebt)
            .putBoolean(KEY_CARD_COMPACT, normalized.compact)
            .putBoolean(KEY_CARD_SHOW_CLOSED_ORDERS, normalized.showClosedOrders)
            .putInt(KEY_CARD_MAX_ORDERS, normalized.maxOrders)
            .apply()
        _cardDisplayOptions.value = normalized
    }

    private fun loadCardDisplayOptions(): CardDisplayOptions =
        CardDisplayOptions(
            showHeader = prefs.getBoolean(KEY_CARD_SHOW_HEADER, true),
            showCopyButton = prefs.getBoolean(KEY_CARD_SHOW_COPY, true),
            showStatus = prefs.getBoolean(KEY_CARD_SHOW_STATUS, true),
            showMaster = prefs.getBoolean(KEY_CARD_SHOW_MASTER, true),
            showProblem = prefs.getBoolean(KEY_CARD_SHOW_PROBLEM, true),
            showDevice = prefs.getBoolean(KEY_CARD_SHOW_DEVICE, true),
            showPayment = prefs.getBoolean(KEY_CARD_SHOW_PAYMENT, true),
            showOrderNumber = prefs.getBoolean(KEY_CARD_SHOW_ORDER_NUMBER, true),
            showCacheMarker = prefs.getBoolean(KEY_CARD_SHOW_CACHE, true),
            showShop = prefs.getBoolean(KEY_CARD_SHOW_SHOP, false),
            showSerial = prefs.getBoolean(KEY_CARD_SHOW_SERIAL, false),
            showUrgent = prefs.getBoolean(KEY_CARD_SHOW_URGENT, false),
            showOrderCount = prefs.getBoolean(KEY_CARD_SHOW_ORDER_COUNT, false),
            showAge = prefs.getBoolean(KEY_CARD_SHOW_AGE, false),
            onlyWithDebt = prefs.getBoolean(KEY_CARD_ONLY_WITH_DEBT, false),
            compact = prefs.getBoolean(KEY_CARD_COMPACT, false),
            maxOrders = prefs.getInt(KEY_CARD_MAX_ORDERS, 3).coerceIn(1, 3),
            showClosedOrders = prefs.getBoolean(KEY_CARD_SHOW_CLOSED_ORDERS, true)
        )

    private fun readCardVerticalFraction(): Float {
        val stored = prefs.getFloat(KEY_CARD_VERTICAL_FRACTION, -1f)
        if (stored >= 0f) return stored.coerceIn(0f, 1f)

        // Совместимость с прежней настройкой «Сверху/По центру».
        val legacy = prefs.getString(KEY_CARD_POSITION_LEGACY, "TOP")
        return if (legacy == "CENTER") 0.5f else 0f
    }

    companion object {
        val POSITIVE_TTL_OPTIONS = listOf(5, 10, 30, 60)
        val NEGATIVE_TTL_OPTIONS = listOf(1, 2, 5, 10)
        val CARD_DISPLAY_OPTIONS = listOf(0, 3, 5, 10)

        const val DEFAULT_POSITIVE_TTL_MINUTES = 10
        const val DEFAULT_NEGATIVE_TTL_MINUTES = 2
        const val DEFAULT_CARD_DISPLAY_SECONDS = 0

        private const val PREFS_NAME = "livesklad_settings"
        private const val KEY_HIDE_ON_LOCK_SCREEN = "hide_on_lock_screen"
        private const val KEY_HISTORY_ENABLED = "history_enabled"
        private const val KEY_ONBOARDING_PROMPTED = "onboarding_prompted"
        private const val KEY_POSITIVE_TTL_MINUTES = "positive_ttl_minutes"
        private const val KEY_NEGATIVE_TTL_MINUTES = "negative_ttl_minutes"
        private const val KEY_CARD_DISPLAY_SECONDS = "card_display_seconds"
        private const val KEY_CARD_VERTICAL_FRACTION = "card_vertical_fraction"
        private const val KEY_CARD_POSITION_LEGACY = "card_position"
        private const val KEY_CARD_SHOW_HEADER = "card_show_header"
        private const val KEY_CARD_SHOW_COPY = "card_show_copy"
        private const val KEY_CARD_SHOW_STATUS = "card_show_status"
        private const val KEY_CARD_SHOW_MASTER = "card_show_master"
        private const val KEY_CARD_SHOW_PROBLEM = "card_show_problem"
        private const val KEY_CARD_SHOW_DEVICE = "card_show_device"
        private const val KEY_CARD_SHOW_PAYMENT = "card_show_payment"
        private const val KEY_CARD_SHOW_ORDER_NUMBER = "card_show_order_number"
        private const val KEY_CARD_SHOW_CACHE = "card_show_cache"
        private const val KEY_CARD_SHOW_SHOP = "card_show_shop"
        private const val KEY_CARD_SHOW_SERIAL = "card_show_serial"
        private const val KEY_CARD_SHOW_URGENT = "card_show_urgent"
        private const val KEY_CARD_SHOW_ORDER_COUNT = "card_show_order_count"
        private const val KEY_CARD_SHOW_AGE = "card_show_age"
        private const val KEY_CARD_ONLY_WITH_DEBT = "card_only_with_debt"
        private const val KEY_CARD_COMPACT = "card_compact"
        private const val KEY_CARD_SHOW_CLOSED_ORDERS = "card_show_closed_orders"
        private const val KEY_CARD_MAX_ORDERS = "card_max_orders"
    }
}
