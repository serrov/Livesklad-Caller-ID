package com.livesklad.callerid.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OrderPaymentTest {

    @Test
    fun unpaidOrderShowsRemainingAmount() {
        val payment = OrderPayment.calculate(
            soldPrice = 9000.0,
            paidAmount = 0.0,
            statusName = "В работе"
        )

        assertEquals(PaymentKind.REMAINING, payment.kind)
        assertTrue(payment.text.orEmpty().startsWith("К оплате: 9"))
        assertTrue(payment.text.orEmpty().endsWith("₽"))
    }

    @Test
    fun fullyPaidOrderShowsPaid() {
        val payment = OrderPayment.calculate(
            soldPrice = 3500.0,
            paidAmount = 3500.0,
            statusName = "Готов"
        )

        assertEquals(PaymentKind.PAID, payment.kind)
        assertEquals("Оплачен", payment.text)
    }

    @Test
    fun overpaidOrderStillShowsPaid() {
        val payment = OrderPayment.calculate(
            soldPrice = 1000.0,
            paidAmount = 1500.0,
            statusName = "Готов"
        )

        assertEquals(PaymentKind.PAID, payment.kind)
        assertEquals("Оплачен", payment.text)
    }

    @Test
    fun zeroPriceAndZeroPaidInReadyStatusShowsNoRepair() {
        val payment = OrderPayment.calculate(
            soldPrice = 0.0,
            paidAmount = 0.0,
            statusName = "Готов"
        )

        assertEquals(PaymentKind.NO_REPAIR, payment.kind)
        assertEquals("Без ремонта", payment.text)
    }

    @Test
    fun zeroPriceAndZeroPaidInWorkStatusHidesPayment() {
        val payment = OrderPayment.calculate(
            soldPrice = 0.0,
            paidAmount = 0.0,
            statusName = "В работе"
        )

        assertEquals(PaymentKind.NONE, payment.kind)
        assertNull(payment.text)
    }

    @Test
    fun zeroPriceWithPaymentShowsRefund() {
        val payment = OrderPayment.calculate(
            soldPrice = 0.0,
            paidAmount = 500.0,
            statusName = "В работе"
        )

        assertEquals(PaymentKind.REFUND, payment.kind)
        assertTrue(payment.text.orEmpty().startsWith("Возврат: 500"))
        assertTrue(payment.text.orEmpty().endsWith("₽"))
    }

    @Test
    fun nullPaidAmountBehavesAsZero() {
        val payment = OrderPayment.calculate(
            soldPrice = 1000.0,
            paidAmount = null,
            statusName = "В работе"
        )

        assertEquals(PaymentKind.REMAINING, payment.kind)
    }

    @Test
    fun nullPriceWithNoPaymentInNonReadyStatusHidesPayment() {
        val payment = OrderPayment.calculate(
            soldPrice = null,
            paidAmount = null,
            statusName = "Ожидает запчасть"
        )

        assertEquals(PaymentKind.NONE, payment.kind)
        assertNull(payment.text)
    }
}
