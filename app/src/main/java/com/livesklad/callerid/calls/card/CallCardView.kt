package com.livesklad.callerid.calls.card

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.LinearLayout
import android.widget.Space
import android.widget.TextView
import android.widget.Toast
import com.livesklad.callerid.domain.model.PaymentKind
import com.livesklad.callerid.settings.CardDisplayOptions

class CallCardView(
    context: Context,
    content: CallCardContent,
    options: CardDisplayOptions = CardDisplayOptions(),
    showCloseButton: Boolean = true,
    onClose: () -> Unit = {}
) : LinearLayout(context) {

    init {
        orientation = VERTICAL
        if (options.compact) {
            setPadding(dp(12), dp(8), dp(12), dp(10))
        } else {
            setPadding(dp(16), dp(12), dp(16), dp(14))
        }
        background = GradientDrawable().apply {
            setColor(CARD_BACKGROUND)
            cornerRadius = dp(20).toFloat()
        }
        elevation = dp(10).toFloat()

        build(content, options, showCloseButton, onClose)
    }

    private fun build(
        content: CallCardContent,
        options: CardDisplayOptions,
        showCloseButton: Boolean,
        onClose: () -> Unit
    ) {
        val brandSize = if (options.compact) 11f else 12f
        val nameSize = if (options.compact) 18f else 20f
        val bodySize = if (options.compact) 12f else 13f
        val smallSize = if (options.compact) 10f else 11f
        val cardGap = if (options.compact) 6 else 8

        val header = LinearLayout(context).apply {
            orientation = HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        if (options.showHeader) {
            header.addView(
                textView("LiveSklad", brandSize, ACCENT, bold = true),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
        } else {
            header.addView(
                Space(context),
                LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
            )
        }
        if (options.showOrderCount && content.totalOrdersCount > 0 && !content.privacyHidden) {
            header.addView(
                textView(
                    "Заказов: ${content.totalOrdersCount}",
                    smallSize,
                    TEXT_MUTED
                ).apply { setPadding(dp(8), 0, 0, 0) },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
        if (showCloseButton) {
            header.addView(
                textView("×", 24f, TEXT_MUTED).apply {
                    setPadding(dp(12), 0, 0, 0)
                    contentDescription = "Закрыть карточку"
                    setOnClickListener { onClose() }
                },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.WRAP_CONTENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }
        addView(
            header,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        addSpace(dp(if (options.compact) 2 else 4))

        if (content.privacyHidden) {
            addView(textView("Входящий звонок", nameSize, TEXT_PRIMARY, bold = true))
            addView(
                textView(
                    "Данные скрыты на экране блокировки",
                    bodySize,
                    TEXT_SECONDARY
                )
            )
        } else {
            addView(
                textView(
                    content.customerName.orEmpty(),
                    nameSize,
                    TEXT_PRIMARY,
                    bold = true
                )
            )
        }

        if (options.showCacheMarker) {
            if (content.isStale) {
                addSpace(dp(2))
                addView(
                    textView(
                        "Данные из кэша, могут быть устаревшими",
                        smallSize,
                        WARNING
                    )
                )
            } else if (content.fromCache) {
                addSpace(dp(2))
                addView(textView("Из кэша", smallSize, TEXT_MUTED))
            }
        }

        if (content.orders.isNotEmpty()) {
            addSpace(dp(cardGap))
            addView(
                View(context).apply { setBackgroundColor(DIVIDER) },
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    dp(1)
                )
            )
        }

        if (!content.privacyHidden) {
            content.orders.forEachIndexed { index, order ->
                if (index > 0) addSpace(dp(if (options.compact) 6 else 10))
                addOrder(order, options)
            }

            if (content.orders.isEmpty()) {
                addSpace(dp(6))
                val emptyText = if (
                    content.activeOrdersTotal == 0 || !options.onlyWithDebt
                ) {
                    "Активных заказов нет"
                } else {
                    "Нет заказов с долгом"
                }
                addView(
                    textView(
                        emptyText,
                        bodySize,
                        TEXT_SECONDARY
                    )
                )
            }

            if (content.hiddenOrdersCount > 0) {
                addSpace(dp(6))
                addView(
                    textView(
                        "+ ещё ${content.hiddenOrdersCount}",
                        smallSize,
                        TEXT_MUTED
                    )
                )
            }

            content.lastClosedOrder?.let { closed ->
                addSpace(dp(cardGap))
                addView(
                    View(context).apply { setBackgroundColor(DIVIDER) },
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.MATCH_PARENT,
                        dp(1)
                    )
                )
                addSpace(dp(if (options.compact) 4 else 6))
                addView(
                    textView(
                        "Закрытых заказов: ${content.closedOrdersCount}",
                        bodySize,
                        TEXT_SECONDARY,
                        bold = true
                    )
                )
                addSpace(dp(if (options.compact) 4 else 6))
                addOrder(closed, options)
                content.lastClosedText?.let { text ->
                    addSpace(dp(2))
                    addView(textView(text, smallSize, TEXT_MUTED))
                }
            }
        }
    }

    private fun LinearLayout.addOrder(
        order: CallCardOrder,
        options: CardDisplayOptions
    ) {
        val statusSize = if (options.compact) 11f else 12f
        val copySize = if (options.compact) 10f else 11f
        val numberSize = if (options.compact) 14f else 15f
        val bodySize = if (options.compact) 12f else 13f
        val smallSize = if (options.compact) 11f else 12f

        if (options.showUrgent && order.isUrgent) {
            addView(textView("Срочный", statusSize, URGENT, bold = true))
        }

        val showCopy = options.showCopyButton &&
            options.showOrderNumber &&
            order.number.isNotBlank()

        if (options.showStatus || showCopy) {
            val statusRow = LinearLayout(context).apply {
                orientation = HORIZONTAL
                gravity = Gravity.CENTER_VERTICAL
            }

            if (options.showStatus) {
                statusRow.addView(
                    textView(
                        order.statusName,
                        statusSize,
                        statusColor(order.statusColor),
                        bold = true
                    ),
                    LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                )
            } else {
                statusRow.addView(
                    View(context),
                    LinearLayout.LayoutParams(
                        0,
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        1f
                    )
                )
            }

            if (showCopy) {
                statusRow.addView(
                    textView("Копировать", copySize, ACCENT).apply {
                        setPadding(dp(12), dp(2), 0, dp(2))
                        setOnClickListener { copyOrderNumber(order.number) }
                    },
                    LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    )
                )
            }

            addView(
                statusRow,
                LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT,
                    LinearLayout.LayoutParams.WRAP_CONTENT
                )
            )
        }

        if (options.showOrderNumber) {
            addView(
                textView(
                    "Заказ № ${order.number.ifBlank { "без номера" }}",
                    numberSize,
                    TEXT_PRIMARY,
                    bold = true
                ).apply {
                    if (options.showCopyButton && order.number.isNotBlank()) {
                        setOnLongClickListener {
                            copyOrderNumber(order.number)
                            true
                        }
                    }
                }
            )
        }

        if (options.showDevice) {
            addView(textView(order.device, bodySize, TEXT_SECONDARY))
        }

        if (options.showAge) {
            order.ageText?.let { age ->
                addView(textView(age, smallSize, TEXT_MUTED))
            }
        }

        if (options.showMaster) {
            order.masterName?.let { master ->
                addView(textView("Мастер: $master", bodySize, TEXT_SECONDARY))
            }
        }

        if (options.showProblem) {
            order.problem?.let { problem ->
                addView(
                    textView("Проблема: $problem", bodySize, TEXT_SECONDARY).apply {
                        maxLines = 2
                        ellipsize = android.text.TextUtils.TruncateAt.END
                    }
                )
            }
        }

        if (options.showShop) {
            order.shopName?.let { shop ->
                addView(textView("Мастерская: $shop", smallSize, TEXT_MUTED))
            }
        }

        if (options.showSerial) {
            order.serialNumber?.let { serial ->
                addView(textView("S/N: $serial", smallSize, TEXT_MUTED))
            }
        }

        if (options.showPayment) {
            order.paymentText?.let { payment ->
                addView(
                    textView(payment, bodySize, paymentColor(order.paymentKind), bold = true)
                )
            }
        }
    }

    private fun copyOrderNumber(number: String) {
        if (number.isBlank()) return
        val clipboard = context.getSystemService(ClipboardManager::class.java)
        clipboard.setPrimaryClip(
            ClipData.newPlainText("Номер заказа", number)
        )
        Toast.makeText(context, "Номер заказа скопирован", Toast.LENGTH_SHORT).show()
    }

    private fun textView(
        text: String,
        sizeSp: Float,
        color: Int,
        bold: Boolean = false
    ): TextView = TextView(context).apply {
        this.text = text
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sizeSp)
        setTextColor(color)
        includeFontPadding = false
        setLineSpacing(0f, 1.05f)
        if (bold) {
            setTypeface(typeface, Typeface.BOLD)
        }
    }

    private fun LinearLayout.addSpace(heightPx: Int) {
        addView(
            View(context),
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                heightPx
            )
        )
    }

    private fun statusColor(hex: String?): Int {
        if (hex.isNullOrBlank()) return ACCENT
        return try {
            val color = Color.parseColor(hex)
            if (Color.luminance(color) < 0.25f) ACCENT else color
        } catch (_: Exception) {
            ACCENT
        }
    }

    private fun paymentColor(kind: PaymentKind): Int = when (kind) {
        PaymentKind.REMAINING -> PAYMENT_REMAINING
        PaymentKind.PAID -> PAYMENT_PAID
        PaymentKind.REFUND -> PAYMENT_REFUND
        PaymentKind.NO_REPAIR,
        PaymentKind.NONE -> TEXT_MUTED
    }

    private fun dp(value: Int): Int =
        (value * resources.displayMetrics.density).toInt()

    private companion object {
        private val CARD_BACKGROUND = 0xF21B1B1E.toInt()
        private val TEXT_PRIMARY = 0xFFF1F0F4.toInt()
        private val TEXT_SECONDARY = 0xFFC7C7CC.toInt()
        private val TEXT_MUTED = 0xFF9AA0A6.toInt()
        private val ACCENT = 0xFFA8C8FF.toInt()
        private val WARNING = 0xFFFFD180.toInt()
        private val URGENT = 0xFFFF8A80.toInt()
        private val DIVIDER = 0x33FFFFFF
        private val PAYMENT_REMAINING = 0xFFFFB4AB.toInt()
        private val PAYMENT_PAID = 0xFF7BDBA0.toInt()
        private val PAYMENT_REFUND = 0xFFFFD180.toInt()
    }
}
