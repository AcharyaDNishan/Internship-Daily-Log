package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
private data class CatalogEditDraft(
    val name: String = "",
    val country: String = "",
    val exclusive: Boolean = false,
    val brandId: String? = null,
)

/**
 * Helpers behind the existing admin screens: the list body fills the placeholders
 * in ViewAllBrands/ViewAllGrade/ViewAllCategory, and the dialog implements the
 * "ask for delete or edit" note (edit fields, deactivate/reactivate).
 */

enum class CatalogKind(
    val itemLabel: String,
    val hasCountry: Boolean,
    val hasBrandAssociation: Boolean,
) {
    BRAND("brand", hasCountry = true, hasBrandAssociation = false),
    CATEGORY("category", hasCountry = false, hasBrandAssociation = true),
    GRADE("grade", hasCountry = false, hasBrandAssociation = true),
}

data class CatalogListRow(
    val id: String,
    val name: String,
    val subtitle: String,
    val isActive: Boolean,
    val country: String = "",
    val isBrandExclusive: Boolean = false,
    val brandId: String? = null,
    val version: Int = 1,
)

suspend fun loadCatalogRows(kind: CatalogKind): AppResult<List<CatalogListRow>> = when (kind) {
    CatalogKind.BRAND -> CatalogAdminRepository.listBrands().map { brands ->
        brands.map {
            CatalogListRow(
                id = it.id,
                name = it.name,
                subtitle = it.countryOfOrigin.ifBlank { "No country set" },
                isActive = it.isActive,
                country = it.countryOfOrigin,
                version = it.version,
            )
        }
    }

    CatalogKind.CATEGORY -> CatalogAdminRepository.listCategories().map { categories ->
        categories.map {
            CatalogListRow(
                id = it.id,
                name = it.name,
                subtitle = if (it.isBrandExclusive) {
                    "Exclusive to ${it.associatedBrandName ?: "an unknown brand"}"
                } else {
                    "Available for all brands"
                },
                isActive = it.isActive,
                isBrandExclusive = it.isBrandExclusive,
                brandId = it.associatedBrandId,
                version = it.version,
            )
        }
    }

    CatalogKind.GRADE -> CatalogAdminRepository.listGrades().map { grades ->
        grades.map {
            CatalogListRow(
                id = it.id,
                name = it.name,
                subtitle = if (it.isBrandExclusive) {
                    "Exclusive to ${it.associatedBrandName ?: "an unknown brand"}"
                } else {
                    "Available for all brands"
                },
                isActive = it.isActive,
                isBrandExclusive = it.isBrandExclusive,
                brandId = it.associatedBrandId,
                version = it.version,
            )
        }
    }
}

private suspend fun CatalogKind.updateRow(
    adminUid: String,
    id: String,
    name: String,
    country: String,
    exclusive: Boolean,
    brandId: String?,
    expectedVersion: Int,
): AppResult<Unit> = when (this) {
    CatalogKind.BRAND -> CatalogAdminRepository.updateBrand(
        adminUid, id, name, country, expectedVersion,
    )
    CatalogKind.CATEGORY -> CatalogAdminRepository.updateCategory(
        adminUid, id, name, exclusive, brandId, expectedVersion,
    )
    CatalogKind.GRADE -> CatalogAdminRepository.updateGrade(
        adminUid, id, name, exclusive, brandId, expectedVersion,
    )
}

private suspend fun CatalogKind.setRowActive(
    adminUid: String,
    id: String,
    active: Boolean,
): AppResult<Unit> = when (this) {
    CatalogKind.BRAND -> CatalogAdminRepository.setBrandActive(adminUid, id, active)
    CatalogKind.CATEGORY -> CatalogAdminRepository.setCategoryActive(adminUid, id, active)
    CatalogKind.GRADE -> CatalogAdminRepository.setGradeActive(adminUid, id, active)
}

@Composable
fun CatalogListBody(
    rows: List<CatalogListRow>,
    isLoading: Boolean,
    errorMessage: String?,
    emptyText: String,
    onSelect: (CatalogListRow) -> Unit,
) {
    if (errorMessage != null) {
        Text(
            text = errorMessage,
            color = Color(0xFFB91C1C),
            fontSize = 12.sp, lineHeight = 18.sp,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        )
    }

    if (isLoading) {
        ListSkeleton(rows = 4, contentPadding = 0.dp)
        return
    }

    LazyColumn {
        if (rows.isEmpty()) {
            item {
                Box(
                    Modifier
                        .background(Color(0xFFFFFFFF))
                        .padding(12.dp)
                        .fillMaxWidth()
                        .height(50.dp),
                    Alignment.Center,
                ) {
                    Text(emptyText)
                }
            }
        }
        items(rows, key = { it.id }) { row ->
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 4.dp)
                    .background(Color(0xFFFFFFFF), RoundedCornerShape(6.dp))
                    .clickable { onSelect(row) }
                    .padding(12.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = row.name,
                        fontSize = 16.sp, lineHeight = 24.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (row.isActive) Color(0xFF212121) else Color(0xFF6B7280),
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        text = if (row.isActive) "Active" else "Inactive",
                        fontSize = 12.sp, lineHeight = 18.sp,
                        color = if (row.isActive) Color(0xFF2E7D32) else Color(0xFF6B7280),
                    )
                }
                Spacer(Modifier.height(4.dp))
                Text(row.subtitle, fontSize = 12.sp, lineHeight = 18.sp, color = Color(0xFF6B7280))
            }
        }
    }
}

@Composable
fun CatalogEditDialog(
    kind: CatalogKind,
    adminUid: String,
    row: CatalogListRow,
    brands: List<Brand>,
    onFinished: () -> Unit,
    onDismiss: () -> Unit,
) {
    val draftStorage = rememberDraftStorage()
    val draftKey = "catalog_edit_${kind.name}_${row.id}_v${row.version}"
    val draft = remember(row.id, row.version) {
        DraftStore.load<CatalogEditDraft>(draftStorage, draftKey)
    }
    var name by remember(row.id) { mutableStateOf(draft?.name ?: row.name) }
    var country by remember(row.id) { mutableStateOf(draft?.country ?: row.country) }
    var exclusive by remember(row.id) { mutableStateOf(draft?.exclusive ?: row.isBrandExclusive) }
    var brandId by remember(row.id) {
        mutableStateOf(if (draft != null) draft.brandId else row.brandId)
    }
    var isLoading by remember(row.id) { mutableStateOf(false) }
    var errorMessage by remember(row.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(name, country, exclusive, brandId) {
        DraftStore.save(
            draftStorage,
            draftKey,
            CatalogEditDraft(name, country, exclusive, brandId),
        )
    }

    fun run(action: suspend () -> AppResult<Unit>) {
        scope.launch {
            isLoading = true
            errorMessage = null
            when (val result = action()) {
                is AppResult.Success -> {
                    DraftStore.clear(draftStorage, draftKey)
                    onFinished()
                }
                is AppResult.Failure -> errorMessage = result.error.message
            }
            isLoading = false
        }
    }

    AlertDialog(
        onDismissRequest = { if (!isLoading) onDismiss() },
        title = { Text("Edit ${kind.itemLabel}") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("${kind.itemLabel.replaceFirstChar { it.uppercase() }} name") },
                    modifier = Modifier.fillMaxWidth(),
                )

                if (kind.hasCountry) {
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = country,
                        onValueChange = { country = it },
                        singleLine = true,
                        label = { Text("Country of origin") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }

                if (kind.hasBrandAssociation) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = exclusive,
                            onCheckedChange = {
                                exclusive = it
                                if (!it) brandId = null
                            },
                        )
                        Text("Exclusive to one brand", fontSize = 14.sp, lineHeight = 21.sp)
                    }

                    if (exclusive) {
                        var expanded by remember { mutableStateOf(false) }
                        val selectedName = brands.firstOrNull { it.id == brandId }?.name
                        Box {
                            TextButton(onClick = { expanded = true }) {
                                Text(selectedName ?: "Select brand")
                            }
                            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                                brands.filter { it.isActive || it.id == brandId }.forEach { brand ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                brand.name,
                                                fontSize = 12.sp, lineHeight = 18.sp,
                                                maxLines = 1,
                                                autoSize = TextAutoSize.StepBased(
                                                    minFontSize = 9.sp,
                                                    maxFontSize = 12.sp,
                                                    stepSize = 1.sp,
                                                ),
                                            )
                                        },
                                        onClick = {
                                            brandId = brand.id
                                            expanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }
                }

                if (errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(errorMessage!!, color = Color(0xFFB91C1C), fontSize = 12.sp, lineHeight = 18.sp)
                }

                Spacer(Modifier.height(8.dp))
                TextButton(
                    enabled = !isLoading,
                    onClick = {
                        run(action = { kind.setRowActive(adminUid, row.id, !row.isActive) })
                    },
                ) {
                    Text(if (row.isActive) "Deactivate" else "Reactivate")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isLoading,
                onClick = {
                    val trimmed = name.trim()
                    when {
                        trimmed.isEmpty() -> errorMessage = "Enter a ${kind.itemLabel} name."
                        kind.hasBrandAssociation && exclusive && brandId == null ->
                            errorMessage = "Select the brand this ${kind.itemLabel} belongs to."
                        else -> run(
                            action = {
                                kind.updateRow(
                                    adminUid = adminUid,
                                    id = row.id,
                                    name = trimmed,
                                    country = country.trim(),
                                    exclusive = exclusive,
                                    brandId = brandId,
                                    expectedVersion = row.version,
                                )
                            },
                        )
                    }
                },
            ) {
                Text(if (isLoading) "Saving…" else "Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss, enabled = !isLoading) { Text("Cancel") }
        },
    )
}
