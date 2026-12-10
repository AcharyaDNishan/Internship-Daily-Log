package com.nishan.shubhampowerconnect

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull

class CatalogSheetCodecTest {

    @Test
    fun brandsSurviveAnExcelRoundTrip() {
        val codec = assertNotNull(catalogSheetCodec())
        val rows = listOf(
            CatalogSheetRow(id = "b-1", name = "Havells", country = "India", active = true),
            CatalogSheetRow(id = "b-2", name = "Anchor", country = "", active = false),
        )

        assertEquals(rows, codec.decode(CatalogKind.BRAND, codec.encode(CatalogKind.BRAND, rows)))
    }

    @Test
    fun categoriesSurviveAnExcelRoundTrip() {
        val codec = assertNotNull(catalogSheetCodec())
        val rows = listOf(
            CatalogSheetRow(id = "c-1", name = "Wires", exclusive = true, brand = "Havells", active = true),
            CatalogSheetRow(id = "c-2", name = "Switches", exclusive = false, brand = "", active = true),
        )

        assertEquals(rows, codec.decode(CatalogKind.CATEGORY, codec.encode(CatalogKind.CATEGORY, rows)))
    }

    @Test
    fun gradesSurviveAnExcelRoundTrip() {
        val codec = assertNotNull(catalogSheetCodec())
        val rows = listOf(
            CatalogSheetRow(id = "g-1", name = "A", exclusive = true, brand = "Anchor", active = false),
        )

        assertEquals(rows, codec.decode(CatalogKind.GRADE, codec.encode(CatalogKind.GRADE, rows)))
    }
}
