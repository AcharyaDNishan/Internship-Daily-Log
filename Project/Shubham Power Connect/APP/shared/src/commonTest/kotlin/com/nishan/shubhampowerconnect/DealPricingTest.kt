package com.nishan.shubhampowerconnect

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DealPricingTest {

    private fun percent(value: Double) = Deal(
        id = "deal",
        discountType = "PERCENT",
        discountValue = value,
    )

    private fun flat(value: Double) = Deal(
        id = "deal",
        discountType = "FLAT",
        discountValue = value,
    )

    @Test
    fun percentDiscountReducesThePrice() {
        assertEquals(80.0, percent(20.0).priceFor(100.0))
        assertEquals(150.0, percent(25.0).priceFor(200.0))
        assertEquals(100.0, percent(0.0).priceFor(100.0))
    }

    @Test
    fun percentDiscountNeverGoesBelowZero() {
        assertEquals(0.0, percent(100.0).priceFor(100.0))
        assertEquals(0.0, percent(150.0).priceFor(100.0))
    }

    @Test
    fun flatDiscountReducesThePrice() {
        assertEquals(75.0, flat(25.0).priceFor(100.0))
        assertEquals(100.0, flat(0.0).priceFor(100.0))
    }

    @Test
    fun flatDiscountNeverGoesBelowZero() {
        assertEquals(0.0, flat(100.0).priceFor(100.0))
        assertEquals(0.0, flat(500.0).priceFor(100.0))
    }

    @Test
    fun discountLabelsUseTheDealType() {
        assertEquals("20% off", percent(20.0).discountLabel)
        assertEquals("12.5% off", percent(12.5).discountLabel)
        assertEquals("Rs 500 off", flat(500.0).discountLabel)
        assertEquals("Rs 99.5 off", flat(99.5).discountLabel)
    }

    @Test
    fun dealRunsOnlyWhenActiveAndInsideItsDates() {
        val now = getCurrentTimeMillis()
        val running = Deal(id = "d", startsAt = now - 1_000L, endsAt = now + 1_000L)
        assertTrue(running.isRunning)

        val hidden = running.copy(isActive = false)
        assertFalse(hidden.isRunning)

        val notStarted = running.copy(startsAt = now + 60_000L)
        assertFalse(notStarted.isRunning)

        val expired = running.copy(endsAt = now - 60_000L)
        assertFalse(expired.isRunning)
    }
}
