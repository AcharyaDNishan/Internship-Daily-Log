package com.nishan.shubhampowerconnect

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class DeliveryQuoteTest {

    private fun quote(fee: Double, distanceKm: Double = 3.5) = DeliveryQuote(
        insideValley = true,
        distanceKm = distanceKm,
        ratePerKm = 50.0,
        deliveryFee = fee,
        payToTransportCompany = false,
    )

    @Test
    fun newStateIsIncompleteAndCostsNothing() {
        val state = DeliveryLocationState()

        assertFalse(state.isComplete)
        assertEquals(0.0, state.deliveryFee)
        assertEquals("Not selected", state.summary)
        assertEquals("", state.address)
    }

    @Test
    fun insideValleyNeedsAPinAndAQuote() {
        val state = DeliveryLocationState()
        state.zone = DeliveryZone.InsideValley
        state.pin = GeoPoint(27.7172, 85.3240)

        assertFalse(state.isComplete)
        assertEquals(0.0, state.deliveryFee)

        state.quote = quote(fee = 175.0)
        assertTrue(state.isComplete)
        assertEquals(175.0, state.deliveryFee)
        assertTrue(state.summary.contains("3.5"))
    }

    @Test
    fun insideValleyWithAnErrorIsIncomplete() {
        val state = DeliveryLocationState()
        state.zone = DeliveryZone.InsideValley
        state.pin = GeoPoint(27.7172, 85.3240)
        state.quote = quote(fee = 175.0)
        state.quoteError = "Could not calculate the delivery fee."

        assertFalse(state.isComplete)
    }

    @Test
    fun outsideValleyNeedsAnAddressAndTheShopChargesNoFee() {
        val state = DeliveryLocationState()
        state.zone = DeliveryZone.OutsideValley
        state.quote = quote(fee = 175.0)

        assertFalse(state.isComplete)
        assertEquals(0.0, state.deliveryFee)

        state.address = "  Lakeside, Pokhara  "
        assertTrue(state.isComplete)
        assertEquals(0.0, state.deliveryFee)
        assertEquals("Lakeside, Pokhara", state.summary)
    }

    @Test
    fun switchingZoneDropsTheInsideValleyFee() {
        val state = DeliveryLocationState()
        state.zone = DeliveryZone.InsideValley
        state.pin = GeoPoint(27.7172, 85.3240)
        state.quote = quote(fee = 175.0)
        assertEquals(175.0, state.deliveryFee)

        state.zone = DeliveryZone.OutsideValley
        state.address = "Pokhara"
        assertEquals(0.0, state.deliveryFee)
    }

    @Test
    fun resetClearsEverything() {
        val state = DeliveryLocationState()
        state.zone = DeliveryZone.InsideValley
        state.pin = GeoPoint(27.7172, 85.3240)
        state.quote = quote(fee = 175.0)
        state.address = "Kathmandu"
        state.quoteError = "old error"

        state.reset()

        assertFalse(state.isComplete)
        assertEquals(0.0, state.deliveryFee)
        assertEquals("Not selected", state.summary)
        assertEquals("", state.quoteError)
    }
}
