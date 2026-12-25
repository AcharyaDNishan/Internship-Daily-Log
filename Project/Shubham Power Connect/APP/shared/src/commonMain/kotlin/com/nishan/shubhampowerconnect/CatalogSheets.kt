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
                when (val outcome = importCatalogSheet(kind, adminUid, bytes, rows, brands)) {
                    is AppResult.Success -> {
                        val result = outcome.value
                        message = buildString {
                            append("Imported ${result.updated + result.created} ${kind.itemLabel}(s)")
                            if (result.created > 0) append(", ${result.created} added")
                            if (result.skipped > 0) append(", ${result.skipped} skipped")
                            append(".")
                        }
                        onFinished()
                    }
                    is AppResult.Failure -> message = outcome.error.message
                }
                isWorking = false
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
): AppResult<CatalogImportResult> {
    val codec = catalogSheetCodec()
        ?: return AppResult.Failure(
            AppError(AppErrorKind.UNKNOWN, "Spreadsheet import is not available on this device.")
        )
    val decoded = appResultOf("Could not read that spreadsheet.") {
        validateSpreadsheetUpload(bytes)
        codec.decode(kind, bytes)
    }
    if (decoded is AppResult.Failure) return decoded
    val sheetRows = (decoded as AppResult.Success).value
    var updated = 0
    var created = 0
    var skipped = 0

    sheetRows.forEach { row ->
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

        val result: AppResult<Unit> = when (kind) {
            CatalogKind.BRAND -> {
                if (match != null) {
                    val update = CatalogAdminRepository.updateBrand(
                        adminUid, match.id, name, row.country, match.version,
                    )
                    if (update is AppResult.Failure) update
                    else if (match.isActive != row.active) CatalogAdminRepository.setBrandActive(adminUid, match.id, row.active)
                    else update
                } else {
                    CatalogAdminRepository.createBrand(adminUid, name, row.country)
                }
            }

            CatalogKind.CATEGORY -> {
                if (match != null) {
                    val update = CatalogAdminRepository.updateCategory(
                        adminUid, match.id, name, row.exclusive, brandId, match.version,
                    )
                    if (update is AppResult.Failure) update
                    else if (match.isActive != row.active) CatalogAdminRepository.setCategoryActive(adminUid, match.id, row.active)
                    else update
                } else {
                    CatalogAdminRepository.createCategory(adminUid, name, row.exclusive, brandId)
                }
            }

            CatalogKind.GRADE -> {
                if (match != null) {
                    val update = CatalogAdminRepository.updateGrade(
                        adminUid, match.id, name, row.exclusive, brandId, match.version,
                    )
                    if (update is AppResult.Failure) update
                    else if (match.isActive != row.active) CatalogAdminRepository.setGradeActive(adminUid, match.id, row.active)
                    else update
                } else {
                    CatalogAdminRepository.createGrade(adminUid, name, row.exclusive, brandId)
                }
            }
        }
        when (result) {
            is AppResult.Success -> if (match != null) updated++ else created++
            is AppResult.Failure -> skipped++
        }
    }

    return AppResult.Success(CatalogImportResult(updated = updated, created = created, skipped = skipped))
}
