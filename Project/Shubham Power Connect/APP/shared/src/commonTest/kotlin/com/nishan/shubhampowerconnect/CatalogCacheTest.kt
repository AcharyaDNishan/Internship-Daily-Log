package com.nishan.shubhampowerconnect

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CatalogCacheTest {
    private val minute = 60L * 1000L
    private val hour = 60L * minute
    private val start = 1_700_000_000_000L

    private fun snapshot(savedAt: Long = start, productName: String = "Bulb") = CatalogSnapshot(
        savedAtMillis = savedAt,
        products = listOf(
            Product(id = "p1", name = productName, brandId = "b1", price = 120.0),
        ),
        brands = listOf(Brand(id = "b1", name = "Brand")),
        dealProductIds = setOf("p1"),
    )

    @Test
    fun snapshotRoundTrips() {
        val encoded = CatalogCache.encode(snapshot())
        assertNotNull(encoded)

        val decoded = CatalogCache.decode(encoded, start + minute)
        assertNotNull(decoded)
        assertEquals("p1", decoded.products.single().id)
        assertEquals("Bulb", decoded.products.single().name)
        assertEquals("Brand", decoded.brands.single().name)
        assertEquals(setOf("p1"), decoded.dealProductIds)
    }

    @Test
    fun freshForFiveMinutes() {
        assertTrue(CatalogCache.isFresh(start, start))
        assertTrue(CatalogCache.isFresh(start, start + 5 * minute - 1))
        assertFalse(CatalogCache.isFresh(start, start + 5 * minute))
        assertFalse(CatalogCache.isFresh(start, start - minute))
    }

    @Test
    fun usableForTwentyFourHoursAndThenDeleted() {
        val encoded = CatalogCache.encode(snapshot())
        assertNotNull(CatalogCache.decode(encoded, start + 24 * hour - 1))
        assertNull(CatalogCache.decode(encoded, start + 24 * hour))
        // Clock rolled back before the save time.
        assertNull(CatalogCache.decode(encoded, start - minute))
    }

    @Test
    fun corruptOrEmptySnapshotIsIgnored() {
        assertNull(CatalogCache.decode(null, start))
        assertNull(CatalogCache.decode("", start))
        assertNull(CatalogCache.decode("not json", start))
    }
}
