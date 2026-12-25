package com.nishan.shubhampowerconnect

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OrderRulesTest {

    @Test
    fun adminMovesAnOrderForwardByOneStep() {
        assertEquals("PACKING", nextAdminOrderStatus("ORDER_RECEIVED"))
        assertEquals("PACKING", nextAdminOrderStatus("PAYMENT_PENDING"))
        assertEquals("ON_DELIVERY_ROUTE", nextAdminOrderStatus("PACKING"))
        assertEquals("DELIVERED", nextAdminOrderStatus("ON_DELIVERY_ROUTE"))
    }

    @Test
    fun adminCannotAdvancePastDelivered() {
        assertNull(nextAdminOrderStatus("DELIVERED"))
        assertNull(nextAdminOrderStatus("COMPLETED"))
        assertNull(nextAdminOrderStatus("UNKNOWN"))
    }

    @Test
    fun paymentCanOnlyBeRequestedBeforeDelivery() {
        assertTrue(canRequestPayment("ORDER_RECEIVED"))
        assertTrue(canRequestPayment("PACKING"))
        assertTrue(canRequestPayment("ON_DELIVERY_ROUTE"))
        assertFalse(canRequestPayment("DELIVERED"))
        assertFalse(canRequestPayment("COMPLETED"))
        assertFalse(canRequestPayment("PAYMENT_PENDING"))
    }

    @Test
    fun statusLabelsAreReadable() {
        assertEquals("Order Received", orderStatusLabel("ORDER_RECEIVED"))
        assertEquals("Payment Pending", orderStatusLabel("PAYMENT_PENDING"))
        assertEquals("Packing", orderStatusLabel("PACKING"))
        assertEquals("On Delivery Route", orderStatusLabel("ON_DELIVERY_ROUTE"))
        assertEquals("Delivered", orderStatusLabel("DELIVERED"))
        assertEquals("Completed", orderStatusLabel("COMPLETED"))
        assertEquals("Refunded", orderStatusLabel("REFUNDED"))
        assertEquals("SOMETHING_ELSE", orderStatusLabel("SOMETHING_ELSE"))
    }

    @Test
    fun paymentStatusLabelsAreReadable() {
        assertEquals("Pending", paymentStatusLabel("PENDING"))
        assertEquals("Received", paymentStatusLabel("PAID"))
        assertEquals("Failed", paymentStatusLabel("FAILED"))
        assertEquals("Refund in progress", paymentStatusLabel("REFUND_PENDING"))
        assertEquals("Refunded", paymentStatusLabel("REFUNDED"))
        assertEquals("Not started", paymentStatusLabel(""))
    }

    @Test
    fun paymentKeysAreValidIdempotencyKeys() {
        val key = "pay_${newOrderIdempotencyKey().removePrefix("ord_")}"
        assertTrue(key.length in 8..128)
        assertTrue(key.matches(Regex("^[A-Za-z0-9_-]+$")))
    }

    @Test
    fun orderDayStartsAtLocalMidnight() {
        // 2024-01-01T00:00:00Z. The local day start depends on the device zone.
        val utcMidnight = 1_704_067_200_000L
        val localMidnight = utcMidnight - localTimezoneOffsetMs(utcMidnight)

        assertEquals(localMidnight, orderDayStart(utcMidnight))
        assertEquals(localMidnight, orderDayStart(localMidnight))
        assertEquals(localMidnight, orderDayStart(localMidnight + DAY_MILLIS - 1))
        assertEquals(localMidnight - DAY_MILLIS, orderDayStart(localMidnight - 1))
    }
}
