package com.nishan.shubhampowerconnect

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CatalogRepositoryTest {

    private class MemoryCatalogStorage : CatalogStorage {
        var value: String? = null
        var cleared = false

        override fun read(): String? = value
        override fun write(value: String) {
            this.value = value
        }
        override fun clear() {
            value = null
            cleared = true
        }
    }

    private val start = 1_700_000_000_000L
    private val minute = 60L * 1000L
    private lateinit var storage: MemoryCatalogStorage

    @BeforeTest
    fun setUp() {
        CatalogRepository.clear()
        storage = MemoryCatalogStorage()
        CatalogRepository.attach(storage)
    }

    @AfterTest
    fun tearDown() {
        CatalogRepository.clear()
    }

    private fun snapshot(savedAt: Long = start, stock: Int = 5) = CatalogSnapshot(
        savedAtMillis = savedAt,
        products = listOf(
            Product(id = "p1", name = "Bulb", brandId = "b1", price = 120.0, stockQuantity = stock),
        ),
        brands = listOf(Brand(id = "b1", name = "Brand")),
        deals = listOf(Deal(id = "d1", title = "Sale")),
        dealProductIds = setOf("p1"),
    )

    @Test
    fun restoreLoadsAValidSnapshotFromStorage() {
        storage.value = CatalogCache.encode(snapshot())
        assertNotNull(storage.value)

        assertTrue(CatalogRepository.restore(start + minute))

        val state = CatalogRepository.state.value
        assertEquals("p1", state.products.single().id)
        assertEquals("Brand", state.brands.single().name)
        assertEquals("Sale", state.deals.single().title)
        assertEquals(setOf("p1"), state.dealProductIds)
        assertFalse(state.isLoading)
        assertNull(state.errorMessage)
        assertTrue(CatalogRepository.isFresh(start + minute))
    }

    @Test
    fun restoreRejectsAnExpiredSnapshotAndClearsStorage() {
        storage.value = CatalogCache.encode(snapshot(savedAt = start))

        assertFalse(CatalogRepository.restore(start + CatalogCache.MAX_AGE_MILLIS))

        assertTrue(CatalogRepository.state.value.products.isEmpty())
        assertTrue(storage.cleared)
        assertFalse(CatalogRepository.isFresh(start + minute))
    }

    @Test
    fun applyStockChangeUpdatesTheProductAndSavesTheSnapshot() {
        storage.value = CatalogCache.encode(snapshot(stock = 5))
        assertTrue(CatalogRepository.restore(start + minute))

        CatalogRepository.applyStockChange(StockChange(productId = "p1", quantity = 2))

        assertEquals(2, CatalogRepository.state.value.products.single().stockQuantity)
        val saved = CatalogCache.decode(storage.value, start + 2 * minute)
        assertNotNull(saved)
        assertEquals(2, saved.products.single().stockQuantity)
    }

    @Test
    fun invalidateMakesTheCacheStaleAndDeletesTheSnapshot() {
        storage.value = CatalogCache.encode(snapshot())
        assertTrue(CatalogRepository.restore(start + minute))

        CatalogRepository.invalidate()

        assertFalse(CatalogRepository.isFresh(start + minute))
        assertTrue(storage.cleared)
        // The current screen keeps its data until the next refresh.
        assertEquals("p1", CatalogRepository.state.value.products.single().id)
    }

    @Test
    fun clearDropsTheStateAndStorage() {
        storage.value = CatalogCache.encode(snapshot())
        assertTrue(CatalogRepository.restore(start + minute))

        CatalogRepository.clear()

        assertTrue(CatalogRepository.state.value.products.isEmpty())
        assertFalse(CatalogRepository.isFresh(start + minute))
    }
}
