package com.livesklad.callerid.domain.model

import java.text.NumberFormat
import java.util.Locale

enum class PaymentKind {
    REMAINING,
    PAID,
    NO_REPAIR,
    REFUND,
    NONE
}

data class PaymentInfo(
    val text: String?,
    val kind: PaymentKind
)

object OrderPayment {

    fun calculate(
        soldPrice: Double?,
        paidAmount: Double?,
        statusName: String
    ): PaymentInfo {
        val price = soldPrice ?: 0.0
        val paid = paidAmount ?: 0.0

        return when {
            price > 0.0 -> {
                val remaining = price - paid
                if (remaining > 0.0) {
                    PaymentInfo(
                        text = "К оплате: ${formatMoney(remaining)}",
                        kind = PaymentKind.REMAINING
                    )
                } else {
                    PaymentInfo(
                        text = "Оплачен",
                        kind = PaymentKind.PAID
                    )
                }
            }

            paid > 0.0 -> PaymentInfo(
                text = "Возврат: ${formatMoney(paid)}",
                kind = PaymentKind.REFUND
            )

            statusName == STATUS_READY -> PaymentInfo(
                text = "Без ремонта",
                kind = PaymentKind.NO_REPAIR
            )

            else -> PaymentInfo(
                text = null,
                kind = PaymentKind.NONE
            )
        }
    }

    fun formatMoney(amount: Double): String {
        val format = NumberFormat.getNumberInstance(Locale.forLanguageTag("ru-RU"))
        format.maximumFractionDigits = if (amount % 1.0 == 0.0) 0 else 2
        return "${format.format(amount)} ₽"
    }

    const val STATUS_READY = "Готов"
}
