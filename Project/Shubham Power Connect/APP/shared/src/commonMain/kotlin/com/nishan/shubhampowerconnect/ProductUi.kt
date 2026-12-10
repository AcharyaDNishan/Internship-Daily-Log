package com.nishan.shubhampowerconnect

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

/**
 * Product form helpers: a searchable dropdown bound to the catalog lists and the
 * edit/deactivate dialog used by ViewAllProducts.
 */

data class DropdownOption(val id: String, val name: String)

@OptIn(ExperimentalMaterial3Api::class)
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

    val selectedName = options.firstOrNull { it.id == selectedId }?.name ?: ""
    val filtered = if (query.isBlank()) {
        options
    } else {
        options.filter { it.name.contains(query.trim(), ignoreCase = true) }
    }

    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selectedName,
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            singleLine = true,
            placeholder = { Text(label, fontSize = 12.sp) },
            trailingIcon = {
                ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded)
            },
            colors = ExposedDropdownMenuDefaults.outlinedTextFieldColors(),
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable)
                .fillMaxWidth(),
        )

        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = {
                expanded = false
                query = ""
            },
        ) {
            Column(Modifier.heightIn(max = 340.dp)) {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    placeholder = { Text("Search ${label.lowercase()}") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                )
                Column(
                    Modifier
                        .heightIn(max = 260.dp)
                        .verticalScroll(rememberScrollState()),
                ) {
                    if (filtered.isEmpty()) {
                        DropdownMenuItem(
                            text = { Text("No matches") },
                            onClick = {},
                            enabled = false,
                        )
                    }
                    filtered.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.name) },
                            onClick = {
                                onSelect(option)
                                expanded = false
                                query = ""
                            },
                        )
                    }
                }
            }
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

suspend fun loadProductRows(): List<CatalogListRow> = listProducts().map { it.toCatalogRow() }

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
    var name by remember(product.id) { mutableStateOf(product.name) }
    var description by remember(product.id) { mutableStateOf(product.description) }
    var price by remember(product.id) { mutableStateOf(formatPrice(product.price)) }
    var stock by remember(product.id) { mutableStateOf(product.stockQuantity.toString()) }
    var brandId by remember(product.id) { mutableStateOf(product.brandId.ifBlank { null }) }
    var categoryId by remember(product.id) { mutableStateOf(product.categoryId.ifBlank { null }) }
    var gradeId by remember(product.id) { mutableStateOf(product.gradeId.ifBlank { null }) }
    var isLoading by remember(product.id) { mutableStateOf(false) }
    var errorMessage by remember(product.id) { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val brandOptions = brands
        .filter { it.isActive || it.id == product.brandId }
        .map { DropdownOption(it.id, it.name) }
    val categoryOptions = categoriesForBrand(categories, brandId)
        .let { list -> if (list.any { it.id == product.categoryId }) list else list + categories.filter { it.id == product.categoryId } }
        .map { DropdownOption(it.id, it.name) }
    val gradeOptions = gradesForBrand(grades, brandId)
        .let { list -> if (list.any { it.id == product.gradeId }) list else list + grades.filter { it.id == product.gradeId } }
        .map { DropdownOption(it.id, it.name) }

    fun run(block: suspend () -> Unit, failure: String) {
        scope.launch {
            isLoading = true
            errorMessage = null
            try {
                block()
                onFinished()
            } catch (e: Exception) {
                errorMessage = e.message ?: failure
            } finally {
                isLoading = false
            }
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

                if (errorMessage != null) {
                    Spacer(Modifier.height(8.dp))
                    Text(errorMessage!!, color = Color.Red, fontSize = 12.sp)
                }

                Spacer(Modifier.height(4.dp))
                TextButton(
                    enabled = !isLoading,
                    onClick = {
                        run(
                            block = { setProductActive(adminUid, product.id, !product.isActive) },
                            failure = "Could not change the product status.",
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
                        brandId == null -> errorMessage = "Select a brand."
                        categoryId == null -> errorMessage = "Select a category."
                        gradeId == null -> errorMessage = "Select a grade."
                        else -> run(
                            block = {
                                updateProduct(
                                    adminUid = adminUid,
                                    id = product.id,
                                    name = name.trim(),
                                    description = description.trim(),
                                    brandId = brandId!!,
                                    categoryId = categoryId!!,
                                    gradeId = gradeId!!,
                                    price = parsedPrice,
                                    imageUrl = product.imageUrl,
                                )
                                setStock(adminUid, product.id, parsedStock!!)
                            },
                            failure = "Could not update the product.",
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
