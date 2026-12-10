package com.nishan.shubhampowerconnect

import com.gyanoba.kexcel.Excel
import com.gyanoba.kexcel.sheet.BoolCellValue
import com.gyanoba.kexcel.sheet.CellValue
import com.gyanoba.kexcel.sheet.Data
import com.gyanoba.kexcel.sheet.DoubleCellValue
import com.gyanoba.kexcel.sheet.IntCellValue
import com.gyanoba.kexcel.sheet.TextCellValue

/**
 * .xlsx codec backed by Kexcel, a pure-Kotlin multiplatform spreadsheet engine.
 * Compiled into Android, JVM and iOS only, because Kexcel has no JS artifact.
 */
actual fun productSheetCodec(): ProductSheetCodec? = KexcelProductSheetCodec()

actual fun catalogSheetCodec(): CatalogSheetCodec? = KexcelCatalogSheetCodec()

private class KexcelProductSheetCodec : ProductSheetCodec {

    // Kexcel's writer emits a package Excel rejects, so the export is produced by
    // the plain-OOXML writer in XlsxWriter.kt. Kexcel is still used to read files.
    override fun encode(rows: List<ProductSheetRow>): ByteArray = encodeProductWorkbook(rows)

    override fun decode(bytes: ByteArray): List<ProductSheetRow> {
        val sheet = Excel.decodeBytes(bytes).tables.values.firstOrNull() ?: return emptyList()
        val table = sheet.rows
        if (table.size < 2) return emptyList()

        val columns = table.first().mapIndexedNotNull { index, cell ->
            text(cell)?.takeIf { it.isNotBlank() }?.let { it.trim().lowercase() to index }
        }.toMap()

        fun value(row: List<Data?>, header: String): String? {
            val index = columns[header] ?: return null
            return text(row.getOrNull(index))
        }

        return table.drop(1).mapNotNull { row ->
            val id = value(row, "id").orEmpty().trim()
            val name = value(row, "name").orEmpty().trim()
            if (id.isEmpty() && name.isEmpty()) return@mapNotNull null
            ProductSheetRow(
                id = id,
                name = name,
                brand = value(row, "brand").orEmpty().trim(),
                category = value(row, "category").orEmpty().trim(),
                grade = value(row, "grade").orEmpty().trim(),
                price = value(row, "price")?.trim()?.toDoubleOrNull() ?: 0.0,
                stock = value(row, "stock")?.trim()?.toIntOrNull() ?: 0,
                active = !value(row, "active").orEmpty().trim().equals("no", ignoreCase = true),
            )
        }
    }

    private fun text(cell: Data?): String? = when (val value: CellValue? = cell?.value) {
        null -> null
        is TextCellValue -> value.toString()
        is IntCellValue -> value.value.toString()
        is DoubleCellValue -> value.value.toString()
        is BoolCellValue -> value.value.toString()
        else -> value.toString()
    }

    private companion object {
        val HEADERS = listOf("ID", "Name", "Brand", "Category", "Grade", "Price", "Stock", "Active")
    }
}

private class KexcelCatalogSheetCodec : CatalogSheetCodec {

    override fun encode(kind: CatalogKind, rows: List<CatalogSheetRow>): ByteArray {
        val headers = headersFor(kind)
        val cells = rows.map { row ->
            when (kind) {
                CatalogKind.BRAND -> listOf(row.id, row.name, row.country, yesNo(row.active))
                else -> listOf(
                    row.id,
                    row.name,
                    yesNo(row.exclusive),
                    row.brand,
                    yesNo(row.active),
                )
            }
        }
        return encodeCatalogWorkbook(headers, cells)
    }

    override fun decode(kind: CatalogKind, bytes: ByteArray): List<CatalogSheetRow> {
        val sheet = Excel.decodeBytes(bytes).tables.values.firstOrNull() ?: return emptyList()
        val table = sheet.rows
        if (table.size < 2) return emptyList()

        val columns = table.first().mapIndexedNotNull { index, cell ->
            text(cell)?.takeIf { it.isNotBlank() }?.let { it.trim().lowercase() to index }
        }.toMap()

        fun value(row: List<Data?>, header: String): String? {
            val index = columns[header] ?: return null
            return text(row.getOrNull(index))
        }

        return table.drop(1).mapNotNull { row ->
            val id = value(row, "id").orEmpty().trim()
            val name = value(row, "name").orEmpty().trim()
            if (id.isEmpty() && name.isEmpty()) return@mapNotNull null
            CatalogSheetRow(
                id = id,
                name = name,
                country = value(row, "country").orEmpty().trim(),
                exclusive = value(row, "exclusive").orEmpty().trim().equals("yes", ignoreCase = true),
                brand = value(row, "brand").orEmpty().trim(),
                active = !value(row, "active").orEmpty().trim().equals("no", ignoreCase = true),
            )
        }
    }

    private fun headersFor(kind: CatalogKind): List<String> = when (kind) {
        CatalogKind.BRAND -> listOf("ID", "Name", "Country", "Active")
        else -> listOf("ID", "Name", "Exclusive", "Brand", "Active")
    }

    private fun yesNo(value: Boolean): String = if (value) "Yes" else "No"

    private fun text(cell: Data?): String? = when (val value: CellValue? = cell?.value) {
        null -> null
        is TextCellValue -> value.toString()
        is IntCellValue -> value.value.toString()
        is DoubleCellValue -> value.value.toString()
        is BoolCellValue -> value.value.toString()
        else -> value.toString()
    }
}
