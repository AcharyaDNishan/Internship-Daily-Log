package com.nishan.shubhampowerconnect

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch

/** Import/export controls and feedback for one catalog list screen. */
class CatalogSheetActions(
    val supported: Boolean,
    val isWorking: Boolean,
    val message: String?,
    val import: () -> Unit,
    val export: () -> Unit,
)

/**
 * Wires the shared spreadsheet picker/saver to a catalog table. Imported rows are
 * matched by id first and name second; unmatched rows are created so an exported
 * sheet can also seed a new table.
 */
@Composable
fun rememberCatalogSheetActions(
    kind: CatalogKind,
    adminUid: String,
    rows: List<CatalogListRow>,
    brands: List<Brand>,
    onFinished: () -> Unit,
): CatalogSheetActions {
    val scope = rememberCoroutineScope()
    val codec = remember { catalogSheetCodec() }
    val saver = rememberSpreadsheetSaver()
    var isWorking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val picker = rememberSpreadsheetPicker { bytes ->
        if (bytes != null) {
            scope.launch {
                isWorking = true
                message = null
                try {
                    val result = importCatalogSheet(kind, adminUid, bytes, rows, brands)
                    message = buildString {
                        append("Imported ${result.updated + result.created} ${kind.itemLabel}(s)")
                        if (result.created > 0) append(", ${result.created} added")
                        if (result.skipped > 0) append(", ${result.skipped} skipped")
                        append(".")
                    }
                    onFinished()
                } catch (e: Exception) {
                    message = e.message ?: "Could not read that spreadsheet."
                } finally {
                    isWorking = false
                }
            }
        }
    }

    return CatalogSheetActions(
        supported = spreadsheetFilesSupported && codec != null,
        isWorking = isWorking,
        message = message,
        import = { picker.launch() },
        export = {
            if (codec != null && rows.isNotEmpty()) {
                val sheet = rows.map { row ->
                    CatalogSheetRow(
                        id = row.id,
                        name = row.name,
                        country = row.country,
                        exclusive = row.isBrandExclusive,
                        brand = brands.firstOrNull { it.id == row.brandId }?.name.orEmpty(),
                        active = row.isActive,
                    )
                }
                saver.save(
                    codec.encode(kind, sheet),
                    "${kind.itemLabel}s_${getCurrentTimeMillis()}.xlsx",
                )
                message = "Exported ${rows.size} ${kind.itemLabel}(s)."
            }
        },
    )
}

data class CatalogImportResult(
    val updated: Int = 0,
    val created: Int = 0,
    val skipped: Int = 0,
)

/** Applies a parsed sheet to the database through the admin RPCs. */
suspend fun importCatalogSheet(
    kind: CatalogKind,
    adminUid: String,
    bytes: ByteArray,
    existing: List<CatalogListRow>,
    brands: List<Brand>,
): CatalogImportResult {
    val codec = catalogSheetCodec()
        ?: throw IllegalStateException("Spreadsheet import is not available on this device.")
    var updated = 0
    var created = 0
    var skipped = 0

    codec.decode(kind, bytes).forEach { row ->
        val name = row.name.trim()
        if (name.isEmpty()) {
            skipped++
            return@forEach
        }
        val match = existing.firstOrNull { it.id == row.id }
            ?: existing.firstOrNull { it.name.equals(name, ignoreCase = true) }

        val brandId = if (kind.hasBrandAssociation && row.exclusive) {
            brands.firstOrNull { it.name.equals(row.brand.trim(), ignoreCase = true) }?.id
        } else {
            null
        }
        // An exclusive category/grade needs a known brand; skip rows that name none.
        if (kind.hasBrandAssociation && row.exclusive && brandId == null) {
            skipped++
            return@forEach
        }

        try {
            when (kind) {
                CatalogKind.BRAND -> {
                    if (match != null) {
                        updateBrand(adminUid, match.id, name, row.country)
                        if (match.isActive != row.active) setBrandActive(adminUid, match.id, row.active)
                        updated++
                    } else {
                        createBrand(adminUid, name, row.country)
                        created++
                    }
                }

                CatalogKind.CATEGORY -> {
                    if (match != null) {
                        updateCategory(adminUid, match.id, name, row.exclusive, brandId)
                        if (match.isActive != row.active) setCategoryActive(adminUid, match.id, row.active)
                        updated++
                    } else {
                        createCategory(adminUid, name, row.exclusive, brandId)
                        created++
                    }
                }

                CatalogKind.GRADE -> {
                    if (match != null) {
                        updateGrade(adminUid, match.id, name, row.exclusive, brandId)
                        if (match.isActive != row.active) setGradeActive(adminUid, match.id, row.active)
                        updated++
                    } else {
                        createGrade(adminUid, name, row.exclusive, brandId)
                        created++
                    }
                }
            }
        } catch (_: Exception) {
            skipped++
        }
    }

    return CatalogImportResult(updated = updated, created = created, skipped = skipped)
}
