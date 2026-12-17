package com.nishan.shubhampowerconnect

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CartStoreTest {

    @BeforeTest
    fun setUp() = CartStore.clear()

    @AfterTest
    fun tearDown() = CartStore.clear()

    private fun product(id: String, price: Double, stock: Int = 10) = Product(
        id = id,
        name = "Item $id",
        price = price,
        stockQuantity = stock,
    )

    @Test
    fun itemCountAndSubtotalFollowQuantities() {
        CartStore.add(product("a", 100.0))
        CartStore.add(product("a", 100.0))
        CartStore.add(product("b", 50.5))

        assertEquals(3, CartStore.itemCount)
        assertEquals(2, CartStore.distinctItemCount)
        assertEquals(250.5, CartStore.subtotal)
    }

    @Test
    fun quantitiesAreCappedByStock() {
        CartStore.add(product("a", 10.0, stock = 1))
        CartStore.add(product("a", 10.0))

        assertEquals(1, CartStore.itemCount)
        assertEquals(1, CartStore.items.single().quantity)
    }

    @Test
    fun loweringQuantityToZeroRemovesTheItem() {
        CartStore.add(product("a", 10.0))
        CartStore.changeQuantity("a", -1)

        assertTrue(CartStore.items.isEmpty())
        assertEquals(0, CartStore.itemCount)
        assertEquals(0.0, CartStore.subtotal)
    }

    @Test
    fun subtotalRoundsFloatingPointDrift() {
        CartStore.add(product("a", 0.1))
        CartStore.add(product("a", 0.1))
        CartStore.add(product("a", 0.1))

        assertEquals(0.3, CartStore.subtotal)
        assertEquals(0.3, CartStore.items.single().lineTotal)
    }

    @Test
    fun snapshotRestoresItemsAndTotals() {
        CartStore.add(product("a", 99.99))
        CartStore.add(product("a", 99.99))
        CartStore.add(product("b", 5.0))
        val saved = CartStore.snapshot()

        CartStore.clear()
        CartStore.restore(saved)

        assertEquals(3, CartStore.itemCount)
        assertEquals(2, CartStore.distinctItemCount)
        assertEquals(204.98, CartStore.subtotal)
    }

    @Test
    fun restoreIgnoresBrokenOrForeignSnapshots() {
        CartStore.restore("not json")
        assertEquals(0, CartStore.itemCount)

        CartStore.restore("""{"version":99,"items":[]}""")
        CartStore.add(product("a", 10.0))
        assertEquals(1, CartStore.itemCount)
    }

    @Test
    fun restoreDropsInvalidRowsAndClampsOverstock() {
        val saved = """
            {"version":1,"items":[
              {"productId":"","name":"bad","unitPrice":10.0,"stockQuantity":5,"quantity":1},
              {"productId":"a","name":"ok","unitPrice":10.0,"stockQuantity":2,"quantity":9},
              {"productId":"a","name":"duplicate","unitPrice":10.0,"stockQuantity":2,"quantity":1}
            ]}
        """.trimIndent()

        CartStore.restore(saved)

        assertEquals(1, CartStore.items.size)
        assertEquals(2, CartStore.items.single().quantity)
        assertEquals(20.0, CartStore.subtotal)
    }

    @Test
    fun restoreDoesNotOverwriteAnAlreadyFilledCart() {
        CartStore.add(product("a", 10.0))
        val saved = CartStore.snapshot()
        CartStore.add(product("b", 20.0))

        CartStore.restore(saved)

        assertEquals(2, CartStore.items.size)
        assertEquals(30.0, CartStore.subtotal)
    }
}
