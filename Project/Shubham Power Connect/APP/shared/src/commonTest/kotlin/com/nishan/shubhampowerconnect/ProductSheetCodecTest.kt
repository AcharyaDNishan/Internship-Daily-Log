package com.nishan.shubhampowerconnect

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class ProductSheetCodecTest {

    @Test
    fun productsSurviveAnExcelRoundTrip() {
        val codec = assertNotNull(productSheetCodec())
        val rows = listOf(
            ProductSheetRow(
                id = "p-1",
                name = "Copper Wire",
                brand = "Havells",
                category = "Wires",
                grade = "A",
                price = 1250.5,
                stock = 12,
                active = true,
            ),
            ProductSheetRow(
                id = "p-2",
                name = "Switch",
                brand = "Anchor",
                category = "Switches",
                grade = "B",
                price = 90.0,
                stock = 0,
                active = false,
            ),
        )

        val decoded = codec.decode(codec.encode(rows))

        assertEquals(rows, decoded)
    }
}
