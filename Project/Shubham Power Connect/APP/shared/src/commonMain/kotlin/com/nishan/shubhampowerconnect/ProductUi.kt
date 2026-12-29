package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
private data class ProductEditDraft(
    val name: String = "",
    val description: String = "",
    val price: String = "",
    val stock: String = "",
    val brandId: String? = null,
    val categoryId: String? = null,
    val gradeId: String? = null,
)

/**
 * Product form helpers: a searchable dropdown bound to the catalog lists and the
 * edit/deactivate dialog used by ViewAllProducts.
 */

data class DropdownOption(val id: String, val name: String)

@Composable
fun SearchableDropdown(
    label: String,
    options: List<DropdownOption>,
    selectedId: String?,
    onSelect: (DropdownOption) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val focusRequester = remember { FocusRequester() }

    val selectedName = options.firstOrNull { it.id == selectedId }?.name ?: ""
    val filtered = if (query.isBlank()) {
        options
    } else {
        options.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    fun close() {
        expanded = false
        query = ""
    }

    Box(modifier) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            placeholder = { Text(label, fontSize = 12.sp, lineHeight = 18.sp) },
            trailingIcon = {
                Text(if (expanded) "▲" else "▼", fontSize = 10.sp, lineHeight = 15.sp, color = Color(0xFF6B7280))
            },
            modifier = Modifier.fillMaxWidth(),
        )
        if (enabled) {
            Box(
                Modifier
                    .matchParentSize()
                    .clickable { expanded = true }
            )
        }
    }

    if (expanded) {
        Dialog(onDismissRequest = { close() }) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(12.dp))
                    .padding(16.dp)
            ) {
                Text(label, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 24.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search ${label.lowercase()}") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester),
                )
                Spacer(Modifier.height(8.dp))
                LazyColumn(
                    Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    if (filtered.isEmpty()) {
                        item {
                            Text(
                                "No matches",
                                color = Color(0xFF6B7280),
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                    items(filtered) { option ->
                        Text(
                            option.name,
                            fontSize = 12.sp, lineHeight = 18.sp,
                            maxLines = 1,
                            autoSize = TextAutoSize.StepBased(
                                minFontSize = 9.sp,
                                maxFontSize = 12.sp,
                                stepSize = 1.sp,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelect(option)
                                    close()
                                }
                                .padding(horizontal = 4.dp, vertical = 12.dp),
                        )
                    }
                }
                Spacer(Modifier.height(4.dp))
                TextButton(
                    onClick = { close() },
                    modifier = Modifier.align(Alignment.End),
                ) {
                    Text("Cancel")
                }
            }
        }
        LaunchedEffect(Unit) {
            focusRequester.requestFocus()
        }
    }
}

fun formatPrice(price: Double): String =
    if (price % 1.0 == 0.0) price.toLong().toString() else price.toString()

fun Product.toCatalogRow(): CatalogListRow = CatalogListRow(
    id = id,
    name = name,
    subtitle = listOf(
        brandName.ifBlank { "No brand" },
        categoryName.ifBlank { "No category" },
        gradeName.ifBlank { "No grade" },
        "Rs ${formatPrice(price)}",
        "Stock $stockQuantity",
    ).joinToString(" • "),
    isActive = isActive,
)

suspend fun loadProductRows(): AppResult<List<CatalogListRow>> =
    CatalogAdminRepository.listProducts().map { products -> products.map { it.toCatalogRow() } }

fun categoriesForBrand(categories: List<Category>, brandId: String?): List<Category> =
    categories.filter {
        it.isActive && (!it.isBrandExclusive || brandId == null || it.associatedBrandId == brandId)
    }

fun gradesForBrand(grades: List<Grade>, brandId: String?): List<Grade> =
    grades.filter {
        it.isActive && (!it.isBrandExclusive || brandId == null || it.associatedBrandId == brandId)
    }

@Composable
fun ProductEditDialog(
    adminUid: String,
    product: Product,
    brands: List<Brand>,
    categories: List<Category>,
    grades: List<Grade>,
    onFinished: () -> Unit,
    onDismiss: () -> Unit,
) {
    val draftStorage = rememberDraftStorage()
    val draftKey = "product_edit_${product.id}_v${product.version}"
    val draft = remember(product.id, product.version) {
        DraftStore.load<ProductEditDraft>(draftStorage, draftKey)
    }
    var name by remember(product.id) { mutableStateOf(draft?.name ?: product.name) }
    var description by remember(product.id) { mutableStateOf(draft?.description ?: product.description) }
    var price by remember(product.id) { mutableStateOf(draft?.price ?: formatPrice(product.price)) }
    var stock by remember(product.id) { mutableStateOf(draft?.stock ?: product.stockQuantity.toString()) }
    var brandId by remember(product.id) {
        mutableStateOf(if (draft != null) draft.brandId else product.brandId.ifBlank { null })
    }
    var categoryId by remember(product.id) {
        mutableStateOf(if (draft != null) draft.categoryId else product.categoryId.ifBlank { null })
    }
    var gradeId by remember(product.id) {
        mutableStateOf(if (draft != null) draft.gradeId else product.gradeId.ifBlank { null })
    }
    var isLoading by remember(product.id) { mutableStateOf(false) }
    var errorMessage by remember(product.id) { mutableStateOf<String?>(null) }
    // A newly picked picture is uploaded when the form is saved.
    var photoBytes by remember(product.id) { mutableStateOf<ByteArray?>(null) }
    val scope = rememberCoroutineScope()
    val photoPicker = rememberImagePickerLauncher { bytes ->
        if (bytes != null && bytes.isNotEmpty()) {
            photoBytes = bytes
            errorMessage = null
        }
    }

    LaunchedEffect(name, description, price, stock, brandId, categoryId, gradeId) {
        DraftStore.save(
            draftStorage,
            draftKey,
            ProductEditDraft(name, description, price, stock, brandId, categoryId, gradeId),
        )
    }

    val brandOptions = brands
        .filter { it.isActive || it.id == product.brandId }
        .map { DropdownOption(it.id, it.name) }
    val categoryOptions = categoriesForBrand(categories, brandId)
        .let { list -> if (list.any { it.id == product.categoryId }) list else list + categories.filter { it.id == product.categoryId } }
        .map { DropdownOption(it.id, it.name) }
    val gradeOptions = gradesForBrand(grades, brandId)
        .let { list -> if (list.any { it.id == product.gradeId }) list else list + grades.filter { it.id == product.gradeId } }
        .map { DropdownOption(it.id, it.name) }

    fun run(block: suspend () -> AppResult<*>) {
        scope.launch {
            isLoading = true
            errorMessage = null
            when (val result = block()) {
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
        title = { Text("Edit product") },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    singleLine = true,
                    label = { Text("Product name") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = price,
                    onValueChange = { price = it },
                    singleLine = true,
                    label = { Text("Price (Rs)") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = stock,
                    onValueChange = { stock = it },
                    singleLine = true,
                    label = { Text("Stock quantity") },
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                SearchableDropdown(
                    label = "Brand",
                    options = brandOptions,
                    selectedId = brandId,
                    enabled = !isLoading,
                    onSelect = { option ->
                        brandId = option.id
                        val category = categories.firstOrNull { it.id == categoryId }
                        if (category != null && category.isBrandExclusive && category.associatedBrandId != option.id) {
                            categoryId = null
                        }
                        val grade = grades.firstOrNull { it.id == gradeId }
                        if (grade != null && grade.isBrandExclusive && grade.associatedBrandId != option.id) {
                            gradeId = null
                        }
                    },
                )
                Spacer(Modifier.height(8.dp))
                SearchableDropdown(
                    label = "Category",
                    options = categoryOptions,
                    selectedId = categoryId,
                    enabled = !isLoading,
                    onSelect = { categoryId = it.id },
                )
                Spacer(Modifier.height(8.dp))
                SearchableDropdown(
                    label = "Grade",
                    options = gradeOptions,
                    selectedId = gradeId,
                    enabled = !isLoading,
                    onSelect = { gradeId = it.id },
                )
                Spacer(Modifier.height(4.dp))
                TextButton(
                    enabled = !isLoading,
                    onClick = { photoPicker.launch() },
                ) {
                    Text(
                        when {
                            photoBytes != null -> "New photo ready — choose another"
                            product.imageUrl.isNotBlank() -> "Change product photo"
                            else -> "Add product photo"
                        }
                    )
                }

                if (errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(errorMessage!!, color = Color(0xFFB91C1C), fontSize = 12.sp, lineHeight = 18.sp)
                }

                Spacer(Modifier.height(4.dp))
                TextButton(
                    enabled = !isLoading,
                    onClick = {
                        run(
                            block = {
                                CatalogAdminRepository.setProductActive(adminUid, product.id, !product.isActive)
                            },
                        )
                    },
                ) {
                    Text(if (product.isActive) "Deactivate" else "Reactivate")
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = !isLoading,
                onClick = {
                    val parsedPrice = price.trim().toDoubleOrNull()
                    val parsedStock = stock.trim().toIntOrNull()
                    when {
                        name.isBlank() -> errorMessage = "Enter a product name."
                        parsedPrice == null || parsedPrice < 0 -> errorMessage = "Enter a valid price."
                        parsedStock == null || parsedStock < 0 -> errorMessage = "Enter a valid stock quantity."
                        else -> run(
                            block = {
                                suspend fun saveWith(imageUrl: String): AppResult<*> {
                                    val update = CatalogAdminRepository.updateProduct(
                                        adminUid = adminUid,
                                        id = product.id,
                                        name = name.trim(),
                                        description = description.trim(),
                                        brandId = brandId,
                                        categoryId = categoryId,
                                        gradeId = gradeId,
                                        price = parsedPrice,
                                        imageUrl = imageUrl,
                                        expectedVersion = product.version,
                                    )
                                    return if (update is AppResult.Failure) update
                                    else CatalogAdminRepository.setStock(
                                        adminUid, product.id, parsedStock,
                                    )
                                }
                                val chosen = photoBytes
                                if (chosen == null) {
                                    saveWith(product.imageUrl)
                                } else {
                                    when (val upload = CatalogAdminRepository
                                        .uploadProductImage(name.trim(), chosen)) {
                                        is AppResult.Failure -> upload
                                        is AppResult.Success -> saveWith(upload.value)
                                    }
                                }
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
