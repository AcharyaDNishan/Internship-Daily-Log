package com.nishan.shubhampowerconnect

/**
 * Small, dependency-free .xlsx reader for platforms without Kexcel (web).
 * Only the first worksheet is read; cells are returned as text.
 */
internal fun readXlsxGrid(bytes: ByteArray): List<List<String>> {
    val entries = readZipEntries(bytes)
    val sheetPath = firstSheetPath(entries)
    val sheetXml = entries[sheetPath]?.decodeToString()
        ?: entries.entries.firstOrNull { it.key.startsWith("xl/worksheets/") && it.key.endsWith(".xml") }
            ?.value?.decodeToString()
        ?: throw IllegalArgumentException("That spreadsheet has no worksheet.")
    val sharedStrings = entries["xl/sharedStrings.xml"]
        ?.decodeToString()
        ?.let(::parseSharedStrings)
        .orEmpty()
    return parseSheet(sheetXml, sharedStrings)
}

/** Codec used by the web target, backed by [readXlsxGrid] and the shared writer. */
internal class PureProductSheetCodec : ProductSheetCodec {

    override fun encode(rows: List<ProductSheetRow>): ByteArray = encodeProductWorkbook(rows)

    override fun decode(bytes: ByteArray): List<ProductSheetRow> {
        val table = readXlsxGrid(bytes)
        if (table.size < 2) return emptyList()
        val columns = headerColumns(table.first())

        fun value(row: List<String>, header: String): String? {
            val index = columns[header] ?: return null
            return row.getOrNull(index)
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
}

internal class PureCatalogSheetCodec : CatalogSheetCodec {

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
        val table = readXlsxGrid(bytes)
        if (table.size < 2) return emptyList()
        val columns = headerColumns(table.first())

        fun value(row: List<String>, header: String): String? {
            val index = columns[header] ?: return null
            return row.getOrNull(index)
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
}

private fun headerColumns(header: List<String>): Map<String, Int> =
    header.mapIndexedNotNull { index, cell ->
        cell.trim().takeIf { it.isNotEmpty() }?.lowercase()?.let { it to index }
    }.toMap()

/* ---------- XML parsing ---------- */

private val TAG_ATTR = Regex("""([A-Za-z_:][A-Za-z0-9_.:-]*)\s*=\s*(?:"([^"]*)"|'([^']*)')""")
private val CELL = Regex("""<c(?=[\s/>])([^>]*?)(?:/>|>([\s\S]*?)</c>)""")
private val VALUE = Regex("""<v(?:\s[^>]*)?>([\s\S]*?)</v>""")
private val CELL_REF = Regex("""^([A-Za-z]+)([0-9]+)$""")

private fun attributes(tag: String): Map<String, String> {
    val map = mutableMapOf<String, String>()
    TAG_ATTR.findAll(tag).forEach { match ->
        val value = match.groups[2]?.value ?: match.groups[3]?.value ?: ""
        map[match.groupValues[1]] = unescapeXml(value)
    }
    return map
}

private fun parseSharedStrings(xml: String): List<String> {
    val items = mutableListOf<String>()
    var pos = 0
    while (true) {
        val start = xml.indexOf("<si", pos)
        if (start < 0) break
        val after = xml.getOrNull(start + 3)
        if (after != '>' && after != ' ' && after != '/' && after != '\t' && after != '\n') {
            pos = start + 3
            continue
        }
        val tagEnd = xml.indexOf('>', start)
        if (tagEnd < 0) break
        if (xml[tagEnd - 1] == '/') {
            items.add("")
            pos = tagEnd + 1
            continue
        }
        val end = xml.indexOf("</si>", tagEnd)
        if (end < 0) break
        items.add(extractText(xml.substring(tagEnd + 1, end)))
        pos = end + 5
    }
    return items
}

private fun extractText(xml: String): String {
    val text = StringBuilder()
    var pos = 0
    while (true) {
        val start = xml.indexOf("<t", pos)
        if (start < 0) break
        val after = xml.getOrNull(start + 2)
        if (after != '>' && after != ' ' && after != '/' && after != '\t' && after != '\n') {
            pos = start + 2
            continue
        }
        val tagEnd = xml.indexOf('>', start)
        if (tagEnd < 0) break
        if (xml[tagEnd - 1] == '/') {
            pos = tagEnd + 1
            continue
        }
        val close = xml.indexOf("</t>", tagEnd)
        if (close < 0) break
        text.append(unescapeXml(xml.substring(tagEnd + 1, close)))
        pos = close + 4
    }
    return text.toString()
}

private fun parseSheet(xml: String, sharedStrings: List<String>): List<List<String>> {
    val cellsByRow = mutableMapOf<Int, MutableMap<Int, String>>()
    var maxRow = 0
    var maxCol = 0

    CELL.findAll(xml).forEach { match ->
        val attrs = attributes(match.value.substringBefore('>'))
        val content = match.groups[2]?.value ?: return@forEach
        val type = attrs["t"].orEmpty()
        val value: String = when (type) {
            "s" -> {
                val index = VALUE.find(content)?.groupValues?.get(1)?.trim()?.toIntOrNull()
                index?.let { sharedStrings.getOrNull(it) }.orEmpty()
            }
            "inlineStr" -> extractText(content)
            "b" -> {
                val raw = VALUE.find(content)?.groupValues?.get(1)?.trim()
                when (raw) {
                    "1" -> "true"
                    "0" -> "false"
                    else -> raw.orEmpty()
                }
            }
            "e" -> ""
            else -> VALUE.find(content)?.groupValues?.get(1)?.let(::unescapeXml).orEmpty()
        }
        val ref = attrs["r"].orEmpty()
        val refMatch = CELL_REF.matchEntire(ref)
        val col: Int
        val row: Int
        if (refMatch != null) {
            col = columnIndex(refMatch.groupValues[1])
            row = refMatch.groupValues[2].toInt()
        } else {
            col = 1
            row = 1
        }
        if (row <= 0 || col <= 0) return@forEach
        if (value.isEmpty()) return@forEach
        cellsByRow.getOrPut(row) { mutableMapOf() }[col] = value
        if (row > maxRow) maxRow = row
        if (col > maxCol) maxCol = col
    }

    if (maxRow == 0 || maxCol == 0) return emptyList()
    return (1..maxRow).map { row ->
        val cells = cellsByRow[row]
        (1..maxCol).map { col -> cells?.get(col).orEmpty() }
    }
}

private fun columnIndex(letters: String): Int {
    var value = 0
    for (ch in letters) {
        val upper = ch.uppercaseChar()
        if (upper < 'A' || upper > 'Z') return 0
        value = value * 26 + (upper - 'A' + 1)
    }
    return value
}

private fun unescapeXml(value: String): String {
    if ('&' !in value) return value
    return value
        .replace("&lt;", "<")
        .replace("&gt;", ">")
        .replace("&quot;", "\"")
        .replace("&apos;", "'")
        .replace("&amp;", "&")
}

private fun firstSheetPath(entries: Map<String, ByteArray>): String {
    val default = "xl/worksheets/sheet1.xml"
    val workbook = entries["xl/workbook.xml"]?.decodeToString() ?: return default
    val sheetTag = Regex("""<sheet\s[^>]*>""").find(workbook)?.value ?: return default
    val sheetAttrs = attributes(sheetTag)
    val relId = sheetAttrs["r:id"] ?: sheetAttrs["id"] ?: return default
    val rels = entries["xl/_rels/workbook.xml.rels"]?.decodeToString() ?: return default
    val relTag = Regex("""<Relationship\s[^>]*>""").findAll(rels)
        .map { it.value }
        .firstOrNull { attributes(it)["Id"] == relId }
    val target = relTag?.let { attributes(it)["Target"] } ?: return default
    val normalized = when {
        target.startsWith("/") -> target.removePrefix("/")
        target.startsWith("xl/") -> target
        else -> "xl/$target"
    }
    return if (normalized in entries) normalized else default
}

/* ---------- ZIP and DEFLATE ---------- */

private fun readZipEntries(bytes: ByteArray): Map<String, ByteArray> {
    val eocd = findEndOfCentralDirectory(bytes)
    require(eocd >= 0) { "That file is not an Excel workbook." }
    val count = readU16(bytes, eocd + 10)
    var pos = readU32(bytes, eocd + 16).toInt()
    val entries = linkedMapOf<String, ByteArray>()

    repeat(count) {
        require(pos >= 0 && pos + 46 <= bytes.size && readU32(bytes, pos) == 0x02014b50L) {
            "That file is not an Excel workbook."
        }
        val method = readU16(bytes, pos + 10)
        val compressedSize = readU32(bytes, pos + 20).toInt()
        val uncompressedSize = readU32(bytes, pos + 24).toInt()
        val nameLength = readU16(bytes, pos + 28)
        val extraLength = readU16(bytes, pos + 30)
        val commentLength = readU16(bytes, pos + 32)
        val localOffset = readU32(bytes, pos + 42).toInt()
        val name = bytes.decodeToString(pos + 46, pos + 46 + nameLength)

        if (localOffset >= 0 && localOffset + 30 <= bytes.size) {
            val localNameLength = readU16(bytes, localOffset + 26)
            val localExtraLength = readU16(bytes, localOffset + 28)
            val dataStart = localOffset + 30 + localNameLength + localExtraLength
            val dataEnd = dataStart + compressedSize
            if (dataEnd <= bytes.size) {
                val content = when (method) {
                    0 -> bytes.copyOfRange(dataStart, dataEnd)
                    8 -> runCatching {
                        inflateRaw(bytes, dataStart, dataEnd, uncompressedSize)
                    }.getOrNull()
                    else -> null
                }
                if (content != null) entries[name] = content
            }
        }
        pos += 46 + nameLength + extraLength + commentLength
    }
    return entries
}

private fun findEndOfCentralDirectory(bytes: ByteArray): Int {
    var pos = bytes.size - 22
    val min = maxOf(0, bytes.size - 22 - 65535)
    while (pos >= min) {
        if (readU32(bytes, pos) == 0x06054b50L) return pos
        pos--
    }
    return -1
}

private fun readU16(bytes: ByteArray, index: Int): Int =
    (bytes[index].toInt() and 0xFF) or ((bytes[index + 1].toInt() and 0xFF) shl 8)

private fun readU32(bytes: ByteArray, index: Int): Long =
    (bytes[index].toLong() and 0xFF) or
        ((bytes[index + 1].toLong() and 0xFF) shl 8) or
        ((bytes[index + 2].toLong() and 0xFF) shl 16) or
        ((bytes[index + 3].toLong() and 0xFF) shl 24)

private class BitReader(private val data: ByteArray, private var position: Int, private val end: Int) {
    private var buffer = 0
    private var count = 0

    fun bits(bitCount: Int): Int {
        while (count < bitCount) {
            val next = if (position < end) data[position++].toInt() and 0xFF else 0
            buffer = buffer or (next shl count)
            count += 8
        }
        val value = buffer and ((1 shl bitCount) - 1)
        buffer = buffer ushr bitCount
        count -= bitCount
        return value
    }

    fun alignToByte() {
        val discard = count % 8
        if (discard > 0) bits(discard)
    }
}

private class Huffman(lengths: IntArray) {
    private val counts = IntArray(16)
    private val symbols: IntArray

    init {
        for (length in lengths) {
            if (length in 1..15) counts[length]++
        }
        val offsets = IntArray(16)
        var total = 0
        for (length in 1..15) {
            offsets[length] = total
            total += counts[length]
        }
        symbols = IntArray(total)
        val next = offsets.copyOf()
        for (symbol in lengths.indices) {
            val length = lengths[symbol]
            if (length in 1..15) symbols[next[length]++] = symbol
        }
    }

    fun decode(reader: BitReader): Int {
        var code = 0
        var first = 0
        var index = 0
        for (length in 1..15) {
            code = code or reader.bits(1)
            val count = counts[length]
            val offset = code - first
            if (offset in 0 until count) return symbols[index + offset]
            index += count
            first = (first + count) shl 1
            code = code shl 1
        }
        throw IllegalArgumentException("That spreadsheet is damaged.")
    }
}

private class ByteBuffer(initialSize: Int) {
    private var data = ByteArray(maxOf(initialSize, 64))
    var size = 0
        private set

    fun add(value: Byte) {
        ensure(1)
        data[size++] = value
    }

    fun copyFrom(distance: Int, length: Int) {
        var from = size - distance
        ensure(length)
        repeat(length) {
            data[size++] = data[from++]
        }
    }

    private fun ensure(extra: Int) {
        if (size + extra > data.size) {
            data = data.copyOf(maxOf(data.size * 2, size + extra))
        }
    }

    fun toByteArray(): ByteArray = data.copyOf(size)
}

private val FIXED_LITERAL_LENGTHS = IntArray(288) { symbol ->
    when {
        symbol <= 143 -> 8
        symbol <= 255 -> 9
        symbol <= 279 -> 7
        else -> 8
    }
}

private val FIXED_DISTANCE_LENGTHS = IntArray(32) { symbol ->
    if (symbol <= 29) 5 else 0
}

private val LENGTH_BASE = intArrayOf(
    3, 4, 5, 6, 7, 8, 9, 10, 11, 13, 15, 17, 19, 23, 27, 31,
    35, 43, 51, 59, 67, 83, 99, 115, 131, 163, 195, 227, 258,
)
private val LENGTH_EXTRA = intArrayOf(
    0, 0, 0, 0, 0, 0, 0, 0, 1, 1, 1, 1, 2, 2, 2, 2,
    3, 3, 3, 3, 4, 4, 4, 4, 5, 5, 5, 5, 0,
)
private val DISTANCE_BASE = intArrayOf(
    1, 2, 3, 4, 5, 7, 9, 13, 17, 25, 33, 49, 65, 97, 129, 193,
    257, 385, 513, 769, 1025, 1537, 2049, 3073, 4097, 6145, 8193, 12289, 16385, 24577,
)
private val DISTANCE_EXTRA = intArrayOf(
    0, 0, 0, 0, 1, 1, 2, 2, 3, 3, 4, 4, 5, 5, 6, 6,
    7, 7, 8, 8, 9, 9, 10, 10, 11, 11, 12, 12, 13, 13,
)
private val CODE_LENGTH_ORDER = intArrayOf(
    16, 17, 18, 0, 8, 7, 9, 6, 10, 5, 11, 4, 12, 3, 13, 2, 14, 1, 15,
)

private fun inflateRaw(bytes: ByteArray, start: Int, end: Int, expectedSize: Int): ByteArray {
    val reader = BitReader(bytes, start, end)
    val out = ByteBuffer(expectedSize)
    var last = 0
    while (last == 0) {
        last = reader.bits(1)
        when (reader.bits(2)) {
            0 -> {
                reader.alignToByte()
                val length = reader.bits(16)
                reader.bits(16)
                repeat(length) { out.add(reader.bits(8).toByte()) }
            }
            1 -> inflateCodes(reader, out, Huffman(FIXED_LITERAL_LENGTHS), Huffman(FIXED_DISTANCE_LENGTHS))
            2 -> {
                val literalCount = reader.bits(5) + 257
                val distanceCount = reader.bits(5) + 1
                val codeLengthCount = reader.bits(4) + 4
                val codeLengths = IntArray(19)
                repeat(codeLengthCount) { index ->
                    codeLengths[CODE_LENGTH_ORDER[index]] = reader.bits(3)
                }
                val codeLengthTree = Huffman(codeLengths)
                val lengths = IntArray(literalCount + distanceCount)
                var index = 0
                while (index < lengths.size) {
                    when (val symbol = codeLengthTree.decode(reader)) {
                        in 0..15 -> lengths[index++] = symbol
                        16 -> {
                            require(index > 0) { "That spreadsheet is damaged." }
                            val previous = lengths[index - 1]
                            val repeat = reader.bits(2) + 3
                            repeat(repeat) {
                                if (index >= lengths.size) throw IllegalArgumentException("That spreadsheet is damaged.")
                                lengths[index++] = previous
                            }
                        }
                        17 -> {
                            val repeat = reader.bits(3) + 3
                            repeat(repeat) {
                                if (index >= lengths.size) throw IllegalArgumentException("That spreadsheet is damaged.")
                                lengths[index++] = 0
                            }
                        }
                        18 -> {
                            val repeat = reader.bits(7) + 11
                            repeat(repeat) {
                                if (index >= lengths.size) throw IllegalArgumentException("That spreadsheet is damaged.")
                                lengths[index++] = 0
                            }
                        }
                        else -> throw IllegalArgumentException("That spreadsheet is damaged.")
                    }
                }
                val literalTree = Huffman(lengths.copyOfRange(0, literalCount))
                val distanceTree = Huffman(lengths.copyOfRange(literalCount, lengths.size))
                inflateCodes(reader, out, literalTree, distanceTree)
            }
            else -> throw IllegalArgumentException("That spreadsheet is damaged.")
        }
    }
    return out.toByteArray()
}

private fun inflateCodes(
    reader: BitReader,
    out: ByteBuffer,
    literalTree: Huffman,
    distanceTree: Huffman,
) {
    while (true) {
        val symbol = literalTree.decode(reader)
        if (symbol < 256) {
            out.add(symbol.toByte())
        } else if (symbol == 256) {
            return
        } else {
            val lengthIndex = symbol - 257
            if (lengthIndex !in LENGTH_BASE.indices) throw IllegalArgumentException("That spreadsheet is damaged.")
            val length = LENGTH_BASE[lengthIndex] + reader.bits(LENGTH_EXTRA[lengthIndex])
            val distanceIndex = distanceTree.decode(reader)
            if (distanceIndex !in DISTANCE_BASE.indices) throw IllegalArgumentException("That spreadsheet is damaged.")
            val distance = DISTANCE_BASE[distanceIndex] + reader.bits(DISTANCE_EXTRA[distanceIndex])
            if (distance <= 0 || distance > out.size) throw IllegalArgumentException("That spreadsheet is damaged.")
            out.copyFrom(distance, length)
        }
    }
}
