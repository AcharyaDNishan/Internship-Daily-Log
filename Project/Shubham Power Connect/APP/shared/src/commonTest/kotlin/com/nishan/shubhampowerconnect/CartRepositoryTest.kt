package com.nishan.shubhampowerconnect

import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals

class CartRepositoryTest {

    @BeforeTest
    fun setUp() = CartRepository.clear()

    @AfterTest
    fun tearDown() = CartRepository.clear()

    private fun product(id: String, price: Double) = Product(id = id, name = "Item $id", price = price)

    @Test
    fun lineTotalAndSubtotalUseRoundedMoney() {
        CartRepository.add(product("a", 19.995))
        CartRepository.changeQuantity("a", 1)

        val item = CartRepository.state.value.items.single()
        assertEquals(20.0, item.unitPrice)
        assertEquals(40.0, item.lineTotal)
        assertEquals(40.0, CartRepository.state.value.subtotal)
    }

    @Test
    fun updateUnitPriceChangesTheLineAndRoundsIt() {
        CartRepository.add(product("a", 100.0))

        CartRepository.updateUnitPrice("a", 79.999)

        assertEquals(80.0, CartRepository.state.value.items.single().unitPrice)
        assertEquals(80.0, CartRepository.state.value.subtotal)
    }

    @Test
    fun updateUnitPriceIgnoresNegativeNonFiniteAndUnknownProducts() {
        CartRepository.add(product("a", 100.0))
        CartRepository.updateUnitPrice("a", -1.0)
        CartRepository.updateUnitPrice("a", Double.NaN)
        CartRepository.updateUnitPrice("missing", 50.0)

        assertEquals(100.0, CartRepository.state.value.items.single().unitPrice)
    }

    @Test
    fun changeQuantityNeverGoesBelowZeroOrAboveStock() {
        CartRepository.add(product("a", 10.0).copy(stockQuantity = 3), quantity = 3)
        CartRepository.changeQuantity("a", 100)
        assertEquals(3, CartRepository.quantityOf("a"))

        CartRepository.changeQuantity("a", -100)
        assertEquals(0, CartRepository.quantityOf("a"))
    }
}
