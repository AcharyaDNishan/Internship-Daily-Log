package com.nishan.shubhampowerconnect

/**
 * Minimal, dependency-free .xlsx writer.
 *
 * Kexcel's encoder produced packages that LibreOffice and openpyxl accept but Excel
 * refuses to open ("file format or file extension is not valid"), so the export is
 * built here as plain OOXML. Entries are stored uncompressed, which keeps the writer
 * to a few dozen lines of ZIP plumbing while remaining a valid workbook.
 */
internal fun encodeProductWorkbook(rows: List<ProductSheetRow>): ByteArray {
    val sheet = buildString {
        append(XML_DECLARATION)
        append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        append("<dimension ref=\"A1:H${rows.size + 1}\"/>")
        append("<sheetViews><sheetView workbookViewId=\"0\"/></sheetViews>")
        append("<sheetFormatPr defaultRowHeight=\"15\"/>")
        append("<cols>")
        append("<col min=\"1\" max=\"1\" width=\"24\" customWidth=\"1\"/>")
        append("<col min=\"2\" max=\"2\" width=\"32\" customWidth=\"1\"/>")
        append("<col min=\"3\" max=\"5\" width=\"18\" customWidth=\"1\"/>")
        append("<col min=\"6\" max=\"6\" width=\"12\" customWidth=\"1\"/>")
        append("<col min=\"7\" max=\"7\" width=\"10\" customWidth=\"1\"/>")
        append("<col min=\"8\" max=\"8\" width=\"10\" customWidth=\"1\"/>")
        append("</cols>")
        append("<sheetData>")
        appendRow(1, HEADERS, headerStyle = true)
        rows.forEachIndexed { index, row ->
            val line = index + 2
            append("<row r=\"$line\">")
            append(textCell("A$line", row.id))
            append(textCell("B$line", row.name))
            append(textCell("C$line", row.brand))
            append(textCell("D$line", row.category))
            append(textCell("E$line", row.grade))
            // Price and stock are written as numbers so Excel can sum/sort them.
            append("<c r=\"F$line\"><v>${number(row.price)}</v></c>")
            append("<c r=\"G$line\"><v>${row.stock}</v></c>")
            append(textCell("H$line", if (row.active) "Yes" else "No"))
            append("</row>")
        }
        append("</sheetData>")
        append("</worksheet>")
    }

    val parts = listOf(
        "[Content_Types].xml" to CONTENT_TYPES,
        "_rels/.rels" to ROOT_RELS,
        "xl/workbook.xml" to WORKBOOK,
        "xl/_rels/workbook.xml.rels" to WORKBOOK_RELS,
        "xl/styles.xml" to STYLES,
        "xl/worksheets/sheet1.xml" to sheet,
    )
    return ZipWriter().write(parts)
}

/** Writes a plain text workbook, used for the brand/category/grade tables. */
internal fun encodeCatalogWorkbook(headers: List<String>, rows: List<List<String>>): ByteArray {
    val sheet = buildString {
        append(XML_DECLARATION)
        append("<worksheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">")
        append("<dimension ref=\"A1:${columnLetter(headers.size)}${rows.size + 1}\"/>")
        append("<sheetViews><sheetView workbookViewId=\"0\"/></sheetViews>")
        append("<sheetFormatPr defaultRowHeight=\"15\"/>")
        append("<cols>")
        headers.indices.forEach { index ->
            append("<col min=\"${index + 1}\" max=\"${index + 1}\" width=\"24\" customWidth=\"1\"/>")
        }
        append("</cols>")
        append("<sheetData>")
        appendRow(1, headers, headerStyle = true)
        rows.forEachIndexed { index, cells ->
            val line = index + 2
            append("<row r=\"$line\">")
            cells.forEachIndexed { column, value ->
                append(textCell("${columnLetter(column + 1)}$line", value))
            }
            append("</row>")
        }
        append("</sheetData>")
        append("</worksheet>")
    }

    val parts = listOf(
        "[Content_Types].xml" to CONTENT_TYPES,
        "_rels/.rels" to ROOT_RELS,
        "xl/workbook.xml" to WORKBOOK,
        "xl/_rels/workbook.xml.rels" to WORKBOOK_RELS,
        "xl/styles.xml" to STYLES,
        "xl/worksheets/sheet1.xml" to sheet,
    )
    return ZipWriter().write(parts)
}

private fun StringBuilder.appendRow(rowNumber: Int, texts: List<String>, headerStyle: Boolean) {
    append("<row r=\"$rowNumber\">")
    texts.forEachIndexed { index, value ->
        append(textCell("${columnLetter(index + 1)}$rowNumber", value, headerStyle))
    }
    append("</row>")
}

private fun textCell(ref: String, value: String, headerStyle: Boolean = false): String {
    val style = if (headerStyle) " s=\"1\"" else ""
    return "<c r=\"$ref\"$style t=\"inlineStr\"><is><t xml:space=\"preserve\">${escapeXml(value)}</t></is></c>"
}

private fun number(value: Double): String =
    if (value == value.toLong().toDouble()) value.toLong().toString() else value.toString()

private fun columnLetter(index: Int): String {
    var current = index
    val letters = StringBuilder()
    while (current > 0) {
        val remainder = (current - 1) % 26
        letters.insert(0, ('A' + remainder))
        current = (current - 1) / 26
    }
    return letters.toString()
}

private fun escapeXml(value: String): String = buildString {
    value.forEach { char ->
        when {
            char == '&' -> append("&amp;")
            char == '<' -> append("&lt;")
            char == '>' -> append("&gt;")
            char == '"' -> append("&quot;")
            char == '\'' -> append("&apos;")
            char.code < 0x20 && char != '\t' && char != '\n' && char != '\r' -> Unit
            else -> append(char)
        }
    }
}

/** Writes a ZIP archive with stored (uncompressed) entries, valid for OOXML packages. */
private class ZipWriter {
    private class Entry(
        val name: String,
        val crc: Long,
        val size: Int,
        val offset: Int,
    )

    private val body = ArrayList<Byte>()
    private val entries = ArrayList<Entry>()

    fun write(parts: List<Pair<String, String>>): ByteArray {
        parts.forEach { (name, content) ->
            val nameBytes = name.encodeToByteArray()
            val data = content.encodeToByteArray()
            val offset = body.size
            val crc = crc32(data)
            body.writeInt(0x04034b50)
            body.writeShort(20)
            body.writeShort(0x0800)
            body.writeShort(0) // stored
            body.writeShort(0) // time
            body.writeShort(0x21) // 1980-01-01
            body.writeInt(crc)
            body.writeInt(data.size)
            body.writeInt(data.size)
            body.writeShort(nameBytes.size)
            body.writeShort(0)
            body.addAll(nameBytes.toList())
            body.addAll(data.toList())
            entries.add(Entry(name, crc, data.size, offset))
        }

        val centralStart = body.size
        entries.forEach { entry ->
            val nameBytes = entry.name.encodeToByteArray()
            body.writeInt(0x02014b50)
            body.writeShort(20)
            body.writeShort(20)
            body.writeShort(0x0800)
            body.writeShort(0)
            body.writeShort(0)
            body.writeShort(0x21)
            body.writeInt(entry.crc)
            body.writeInt(entry.size)
            body.writeInt(entry.size)
            body.writeShort(nameBytes.size)
            body.writeShort(0)
            body.writeShort(0)
            body.writeShort(0)
            body.writeShort(0)
            body.writeInt(0)
            body.writeInt(entry.offset)
            body.addAll(nameBytes.toList())
        }
        val centralSize = body.size - centralStart

        body.writeInt(0x06054b50)
        body.writeShort(0)
        body.writeShort(0)
        body.writeShort(entries.size)
        body.writeShort(entries.size)
        body.writeInt(centralSize)
        body.writeInt(centralStart)
        body.writeShort(0)
        return body.toByteArray()
    }

    private fun ArrayList<Byte>.writeShort(value: Int) {
        add((value and 0xFF).toByte())
        add((value shr 8 and 0xFF).toByte())
    }

    private fun ArrayList<Byte>.writeInt(value: Int) = writeInt(value.toLong())

    private fun ArrayList<Byte>.writeInt(value: Long) {
        add((value and 0xFF).toByte())
        add((value shr 8 and 0xFF).toByte())
        add((value shr 16 and 0xFF).toByte())
        add((value shr 24 and 0xFF).toByte())
    }

    private fun crc32(data: ByteArray): Long {
        var crc = 0xFFFFFFFFL
        data.forEach { byte ->
            crc = crc.xor((byte.toInt() and 0xFF).toLong())
            repeat(8) {
                crc = if (crc and 1L != 0L) (crc shr 1) xor 0xEDB88320L else crc shr 1
            }
        }
        return crc.xor(0xFFFFFFFFL)
    }
}

private const val XML_DECLARATION = "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>"
private val HEADERS = listOf("ID", "Name", "Brand", "Category", "Grade", "Price", "Stock", "Active")

private val CONTENT_TYPES = XML_DECLARATION +
    "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
    "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
    "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
    "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
    "<Override PartName=\"/xl/worksheets/sheet1.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>" +
    "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
    "</Types>"

private val ROOT_RELS = XML_DECLARATION +
    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
    "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
    "</Relationships>"

private val WORKBOOK = XML_DECLARATION +
    "<workbook xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\" xmlns:r=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships\">" +
    "<sheets><sheet name=\"Sheet1\" sheetId=\"1\" r:id=\"rId1\"/></sheets>" +
    "</workbook>"

private val WORKBOOK_RELS = XML_DECLARATION +
    "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
    "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet1.xml\"/>" +
    "<Relationship Id=\"rId2\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>" +
    "</Relationships>"

private val STYLES = XML_DECLARATION +
    "<styleSheet xmlns=\"http://schemas.openxmlformats.org/spreadsheetml/2006/main\">" +
    "<fonts count=\"2\">" +
    "<font><sz val=\"11\"/><color theme=\"1\"/><name val=\"Calibri\"/><family val=\"2\"/></font>" +
    "<font><b/><sz val=\"11\"/><color theme=\"1\"/><name val=\"Calibri\"/><family val=\"2\"/></font>" +
    "</fonts>" +
    "<fills count=\"2\"><fill><patternFill patternType=\"none\"/></fill><fill><patternFill patternType=\"gray125\"/></fill></fills>" +
    "<borders count=\"1\"><border><left/><right/><top/><bottom/><diagonal/></border></borders>" +
    "<cellStyleXfs count=\"1\"><xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\"/></cellStyleXfs>" +
    "<cellXfs count=\"2\">" +
    "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
    "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
    "</cellXfs>" +
    "<cellStyles count=\"1\"><cellStyle name=\"Normal\" xfId=\"0\" builtinId=\"0\"/></cellStyles>" +
    "</styleSheet>"
