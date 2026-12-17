package com.nishan.shubhampowerconnect

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch

private const val DEAL_DAY_MILLIS = 86_400_000L
private const val END_OF_DAY_OFFSET = DEAL_DAY_MILLIS - 1

/** Converts a DatePicker day (UTC midnight) to the Nepal day start in epoch ms. */
internal fun pickerDayToStartMillis(pickerMillis: Long): Long =
    pickerMillis - ORDER_TIMEZONE_OFFSET_MS

/** Nepal epoch ms shown as "dd MMM yyyy". */
internal fun formatDealDay(epochMillis: Long): String =
    formatInvoiceDate(epochMillis + ORDER_TIMEZONE_OFFSET_MS)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DealDatePickerDialog(
    initialMillis: Long?,
    onDismiss: () -> Unit,
    onPicked: (Long) -> Unit,
) {
    val state = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
    DatePickerDialog(
        onDismissRequest = onDismiss,
        confirmButton = {
            TextButton(
                onClick = {
                    state.selectedDateMillis?.let { onPicked(it) }
                    onDismiss()
                },
                enabled = state.selectedDateMillis != null,
            ) {
                Text("OK")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    ) {
        DatePicker(state = state)
    }
}

/**
 * Admin form and list for deals. A deal discounts selected products or every
 * product in selected categories, and runs between two dates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ManageDeals(
    modifier: Modifier = Modifier,
    adminUid: String = "",
    back: () -> Unit = {},
) {
    var deals by remember { mutableStateOf<List<Deal>>(emptyList()) }
    var products by remember { mutableStateOf<List<Product>>(emptyList()) }
    var categories by remember { mutableStateOf<List<Category>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }

    var title by remember { mutableStateOf("") }
    var scope by remember { mutableStateOf("PRODUCT") }
    var discountType by remember { mutableStateOf("PERCENT") }
    var discountValue by remember { mutableStateOf("") }
    var startMillis by remember { mutableStateOf<Long?>(null) }
    var endMillis by remember { mutableStateOf<Long?>(null) }
    var selectedProductIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var selectedCategoryIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var productQuery by remember { mutableStateOf("") }
    var isActive by remember { mutableStateOf(true) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(reloadKey) {
        try {
            deals = listAllDeals(adminUid)
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load the deals."
        }
        products = try {
            listProducts()
        } catch (e: Exception) {
            emptyList()
        }
        categories = try {
            listCategories()
        } catch (e: Exception) {
            emptyList()
        }
        isLoading = false
    }

    val filteredProducts = if (productQuery.isBlank()) {
        products
    } else {
        products.filter {
            it.name.contains(productQuery.trim(), ignoreCase = true) ||
                it.brandName.contains(productQuery.trim(), ignoreCase = true)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFFF7F7F8))
            .verticalScroll(rememberScrollState())
            .padding(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Deals",
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp,
                color = Color(0xFF111827),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Back",
                fontSize = 15.sp,
                color = Color(0xFFC41036),
                modifier = Modifier
                    .padding(8.dp)
                    .clickable(onClick = back),
            )
        }
        Text(
            text = "Link a deal to a banner so customers see its items when they tap the banner.",
            fontSize = 13.sp,
            color = Color(0xFF6B7280),
            modifier = Modifier.padding(bottom = 12.dp),
        )

        errorMessage?.let {
            Text(
                text = it,
                color = Color(0xFFB91C1C),
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        successMessage?.let {
            Text(
                text = it,
                color = Color(0xFF15803D),
                fontSize = 13.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            Column {
                Text(
                    text = "New deal",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF111827),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Deal title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        text = "Product",
                        selected = scope == "PRODUCT",
                        onClick = { scope = "PRODUCT" },
                        modifier = Modifier.weight(1f),
                    )
                    ChoiceChip(
                        text = "Category",
                        selected = scope == "CATEGORY",
                        onClick = { scope = "CATEGORY" },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ChoiceChip(
                        text = "Percent",
                        selected = discountType == "PERCENT",
                        onClick = { discountType = "PERCENT" },
                        modifier = Modifier.weight(1f),
                    )
                    ChoiceChip(
                        text = "Flat Rs",
                        selected = discountType == "FLAT",
                        onClick = { discountType = "FLAT" },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = discountValue,
                    onValueChange = { text ->
                        var cleaned = text.filter { it.isDigit() || it == '.' }
                        val dot = cleaned.indexOf('.')
                        if (dot >= 0) {
                            cleaned = cleaned.substring(0, dot + 1) +
                                cleaned.substring(dot + 1).replace(".", "")
                        }
                        discountValue = cleaned.take(8)
                    },
                    label = {
                        Text(if (discountType == "PERCENT") "Discount percent" else "Discount in Rs")
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    DateField(
                        label = "Start date",
                        dayStartMillis = startMillis,
                        onClick = { showStartPicker = true },
                        modifier = Modifier.weight(1f),
                    )
                    DateField(
                        label = "End date",
                        dayStartMillis = endMillis,
                        onClick = { showEndPicker = true },
                        modifier = Modifier.weight(1f),
                    )
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (scope == "PRODUCT") "Choose products" else "Choose categories",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF111827),
                )
                Spacer(Modifier.height(4.dp))
                if (scope == "PRODUCT") {
                    OutlinedTextField(
                        value = productQuery,
                        onValueChange = { productQuery = it },
                        placeholder = { Text("Search products") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(4.dp))
                    if (filteredProducts.isEmpty()) {
                        Text(
                            text = "No products found.",
                            fontSize = 13.sp,
                            color = Color(0xFF6B7280),
                            modifier = Modifier.padding(vertical = 8.dp),
                        )
                    } else {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(200.dp)
                        ) {
                            items(filteredProducts, key = { it.id }) { product ->
                                val checked = product.id in selectedProductIds
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            selectedProductIds = if (checked) {
                                                selectedProductIds - product.id
                                            } else {
                                                selectedProductIds + product.id
                                            }
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Checkbox(
                                        checked = checked,
                                        onCheckedChange = { now ->
                                            selectedProductIds = if (now) {
                                                selectedProductIds + product.id
                                            } else {
                                                selectedProductIds - product.id
                                            }
                                        },
                                    )
                                    Text(
                                        text = product.name,
                                        fontSize = 13.sp,
                                        color = Color(0xFF111827),
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(200.dp)
                    ) {
                        items(categories, key = { it.id }) { category ->
                            val checked = category.id in selectedCategoryIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        selectedCategoryIds = if (checked) {
                                            selectedCategoryIds - category.id
                                        } else {
                                            selectedCategoryIds + category.id
                                        }
                                    },
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = { now ->
                                        selectedCategoryIds = if (now) {
                                            selectedCategoryIds + category.id
                                        } else {
                                            selectedCategoryIds - category.id
                                        }
                                    },
                                )
                                Text(
                                    text = category.name,
                                    fontSize = 13.sp,
                                    color = Color(0xFF111827),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = if (isActive) "Shown to customers" else "Hidden",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) Color(0xFF15803D) else Color(0xFF6B7280),
                    modifier = Modifier.clickable { isActive = !isActive },
                )
                Spacer(Modifier.height(10.dp))
                Button(
                    onClick = {
                        val value = discountValue.toDoubleOrNull()
                        val start = startMillis
                        val end = endMillis
                        if (title.isBlank()) {
                            errorMessage = "Enter a deal title."
                            return@Button
                        }
                        if (value == null || value <= 0) {
                            errorMessage = "Enter a discount value greater than zero."
                            return@Button
                        }
                        if (discountType == "PERCENT" && value > 100) {
                            errorMessage = "Percent discount cannot be more than 100."
                            return@Button
                        }
                        if (start == null || end == null) {
                            errorMessage = "Choose a start date and an end date."
                            return@Button
                        }
                        val endOfDay = startOfDayEnd(end!!)
                        if (endOfDay <= start) {
                            errorMessage = "The end date must be after the start date."
                            return@Button
                        }
                        if (scope == "PRODUCT" && selectedProductIds.isEmpty()) {
                            errorMessage = "Choose at least one product."
                            return@Button
                        }
                        if (scope == "CATEGORY" && selectedCategoryIds.isEmpty()) {
                            errorMessage = "Choose at least one category."
                            return@Button
                        }
                        coroutineScope.launch {
                            isSaving = true
                            errorMessage = null
                            successMessage = null
                            try {
                                createDeal(
                                    adminUid = adminUid,
                                    title = title,
                                    scope = scope,
                                    discountType = discountType,
                                    discountValue = value,
                                    startsAt = start,
                                    endsAt = endOfDay,
                                    productIds = selectedProductIds.toList(),
                                    categoryIds = selectedCategoryIds.toList(),
                                )
                                title = ""
                                discountValue = ""
                                startMillis = null
                                endMillis = null
                                selectedProductIds = emptySet()
                                selectedCategoryIds = emptySet()
                                productQuery = ""
                                isActive = true
                                successMessage = "Deal added."
                                reloadKey++
                            } catch (e: Exception) {
                                errorMessage = e.message ?: "Could not save the deal."
                            } finally {
                                isSaving = false
                            }
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFC41036)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp),
                        )
                    } else {
                        Text("Add Deal")
                    }
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            text = "All deals",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF111827),
            modifier = Modifier.padding(bottom = 8.dp),
        )

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Color(0xFFC41036))
            }
        } else if (deals.isEmpty()) {
            Text(
                text = "There are no deals yet.",
                fontSize = 14.sp,
                color = Color(0xFF6B7280),
                modifier = Modifier.padding(vertical = 12.dp),
            )
        } else {
            deals.forEach { deal ->
                DealAdminRow(
                    deal = deal,
                    adminUid = adminUid,
                    onChanged = { reloadKey++ },
                )
                Spacer(Modifier.height(8.dp))
            }
        }
    }

    if (showStartPicker) {
        DealDatePickerDialog(
            initialMillis = startMillis?.let { it + ORDER_TIMEZONE_OFFSET_MS },
            onDismiss = { showStartPicker = false },
            onPicked = { startMillis = pickerDayToStartMillis(it) },
        )
    }
    if (showEndPicker) {
        DealDatePickerDialog(
            initialMillis = endMillis?.let { it + ORDER_TIMEZONE_OFFSET_MS },
            onDismiss = { showEndPicker = false },
            onPicked = { endMillis = pickerDayToStartMillis(it) },
        )
    }
}

/** Last millisecond of the Nepal calendar day that starts at [dayStartMillis]. */
private fun startOfDayEnd(dayStartMillis: Long): Long =
    dayStartMillis + END_OF_DAY_OFFSET

@Composable
private fun ChoiceChip(
    text: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .background(
                color = if (selected) Color(0xFFC41036) else Color(0xFFF3F4F6),
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else Color(0xFF374151),
        )
    }
}

@Composable
private fun DateField(
    label: String,
    dayStartMillis: Long?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        OutlinedTextField(
            value = dayStartMillis?.let { formatDealDay(it) } ?: "",
            onValueChange = {},
            readOnly = true,
            enabled = false,
            label = { Text(label, fontSize = 12.sp) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(
            Modifier
                .matchParentSize()
                .clickable(onClick = onClick)
        )
    }
}

@Composable
private fun DealAdminRow(
    deal: Deal,
    adminUid: String,
    onChanged: () -> Unit,
) {
    var isBusy by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(12.dp))
            .padding(10.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deal.title.ifBlank { "Untitled deal" },
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF111827),
                )
                Text(
                    text = "${deal.discountLabel} · ${dealScopeLabel(deal.scope)}",
                    fontSize = 12.sp,
                    color = Color(0xFF6B7280),
                )
                Text(
                    text = "${formatDealDay(deal.startsAt)} to ${formatDealDay(deal.endsAt)}",
                    fontSize = 12.sp,
                    color = Color(0xFF6B7280),
                )
                Text(
                    text = if (deal.isActive) {
                        if (deal.isRunning) "Active" else "Active, outside dates"
                    } else {
                        "Hidden"
                    },
                    fontSize = 12.sp,
                    color = if (deal.isActive) Color(0xFF15803D) else Color(0xFF6B7280),
                )
                errorMessage?.let {
                    Text(text = it, fontSize = 11.sp, color = Color(0xFFB91C1C))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (deal.isActive) "Hide" else "Show",
                    fontSize = 13.sp,
                    color = Color(0xFFC41036),
                    modifier = Modifier
                        .clickable(enabled = !isBusy) {
                            scope.launch {
                                isBusy = true
                                errorMessage = null
                                try {
                                    setDealActive(adminUid, deal.id, !deal.isActive)
                                    onChanged()
                                } catch (e: Exception) {
                                    errorMessage = e.message ?: "Could not change the deal."
                                } finally {
                                    isBusy = false
                                }
                            }
                        }
                        .padding(vertical = 6.dp),
                )
                Text(
                    text = "Delete",
                    fontSize = 13.sp,
                    color = Color(0xFF6B7280),
                    modifier = Modifier
                        .clickable(enabled = !isBusy) {
                            scope.launch {
                                isBusy = true
                                errorMessage = null
                                try {
                                    deleteDeal(adminUid, deal.id)
                                    onChanged()
                                } catch (e: Exception) {
                                    errorMessage = e.message ?: "Could not delete the deal."
                                } finally {
                                    isBusy = false
                                }
                            }
                        }
                        .padding(vertical = 6.dp),
                )
            }
        }
    }
}
