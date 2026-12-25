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
import kotlinx.serialization.Serializable

@Serializable
private data class DealFormDraft(
    val title: String = "",
    val scope: String = "PRODUCT",
    val discountType: String = "PERCENT",
    val discountValue: String = "",
    val startMillis: Long? = null,
    val endMillis: Long? = null,
    val selectedProductIds: Set<String> = emptySet(),
    val selectedCategoryIds: Set<String> = emptySet(),
    val productQuery: String = "",
    val isActive: Boolean = true,
)

private const val DEAL_DAY_MILLIS = 86_400_000L
private const val END_OF_DAY_OFFSET = DEAL_DAY_MILLIS - 1

/** Converts a DatePicker day (UTC midnight) to the device-local day start in epoch ms. */
internal fun pickerDayToStartMillis(pickerMillis: Long): Long =
    pickerMillis - localTimezoneOffsetMs(pickerMillis)

/** Epoch ms shown as a device-local "dd MMM yyyy" date. */
internal fun formatDealDay(epochMillis: Long): String =
    formatInvoiceDate(epochMillis + localTimezoneOffsetMs(epochMillis))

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

    val draftStorage = rememberDraftStorage()
    val draftKey = "new_deal"
    val draft = remember { DraftStore.load<DealFormDraft>(draftStorage, draftKey) }
    var title by remember { mutableStateOf(draft?.title.orEmpty()) }
    var scope by remember {
        mutableStateOf(draft?.scope?.takeIf { it == "PRODUCT" || it == "CATEGORY" } ?: "PRODUCT")
    }
    var discountType by remember { mutableStateOf(draft?.discountType?.takeIf { it == "PERCENT" || it == "FLAT" } ?: "PERCENT") }
    var discountValue by remember { mutableStateOf(draft?.discountValue.orEmpty()) }
    var startMillis by remember { mutableStateOf(draft?.startMillis) }
    var endMillis by remember { mutableStateOf(draft?.endMillis) }
    var selectedProductIds by remember { mutableStateOf(draft?.selectedProductIds ?: emptySet()) }
    var selectedCategoryIds by remember { mutableStateOf(draft?.selectedCategoryIds ?: emptySet()) }
    var productQuery by remember { mutableStateOf(draft?.productQuery.orEmpty()) }
    var isActive by remember { mutableStateOf(draft?.isActive ?: true) }
    var showStartPicker by remember { mutableStateOf(false) }
    var showEndPicker by remember { mutableStateOf(false) }

    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(
        title, scope, discountType, discountValue, startMillis, endMillis,
        selectedProductIds, selectedCategoryIds, productQuery, isActive,
    ) {
        val blank = title.isBlank() && discountValue.isBlank() && startMillis == null &&
            endMillis == null && selectedProductIds.isEmpty() && selectedCategoryIds.isEmpty() &&
            productQuery.isBlank() && scope == "PRODUCT" && discountType == "PERCENT" && isActive
        if (blank) {
            DraftStore.clear(draftStorage, draftKey)
        } else {
            DraftStore.save(
                draftStorage,
                draftKey,
                DealFormDraft(
                    title = title,
                    scope = scope,
                    discountType = discountType,
                    discountValue = discountValue,
                    startMillis = startMillis,
                    endMillis = endMillis,
                    selectedProductIds = selectedProductIds,
                    selectedCategoryIds = selectedCategoryIds,
                    productQuery = productQuery,
                    isActive = isActive,
                ),
            )
        }
    }

    LaunchedEffect(reloadKey) {
        when (val result = DealsRepository.listAllDeals(adminUid)) {
            is AppResult.Success -> deals = result.value
            is AppResult.Failure -> errorMessage = result.error.message
        }
        products = CatalogAdminRepository.listProducts().getOrDefault(emptyList())
        categories = CatalogAdminRepository.listCategories().getOrDefault(emptyList())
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
            .background(Color(0xFFF5F5F5))
            .verticalScroll(rememberScrollState())
            .padding(horizontal = responsiveSidePadding(AppLayout.MaxListWidth, 12.dp), vertical = 12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Deals",
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp, lineHeight = 36.sp,
                color = Color(0xFF212121),
                modifier = Modifier.weight(1f),
            )
            Text(
                text = "Back",
                fontSize = 15.sp, lineHeight = 22.5.sp,
                color = Color(0xFFD71935),
                modifier = Modifier
                    .padding(8.dp)
                    .clickable(onClick = back),
            )
        }
        Text(
            text = "Link a deal to a banner so customers see its items when they tap the banner.",
            fontSize = 13.sp, lineHeight = 19.5.sp,
            color = Color(0xFF6B7280),
            modifier = Modifier.padding(bottom = 12.dp),
        )

        errorMessage?.let {
            Text(
                text = it,
                color = Color(0xFFB91C1C),
                fontSize = 13.sp, lineHeight = 19.5.sp,
                modifier = Modifier.padding(bottom = 8.dp),
            )
        }
        successMessage?.let {
            Text(
                text = it,
                color = Color(0xFF2E7D32),
                fontSize = 13.sp, lineHeight = 19.5.sp,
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
                    fontSize = 16.sp, lineHeight = 24.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF212121),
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
                        var cleaned = text.filter { it in '0'..'9' || it == '.' }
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
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF212121),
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
                            fontSize = 13.sp, lineHeight = 19.5.sp,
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
                                        fontSize = 13.sp, lineHeight = 19.5.sp,
                                        color = Color(0xFF212121),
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
                                    fontSize = 13.sp, lineHeight = 19.5.sp,
                                    color = Color(0xFF212121),
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = if (isActive) "Shown to customers" else "Hidden",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isActive) Color(0xFF2E7D32) else Color(0xFF6B7280),
                    modifier = Modifier.clickable { isActive = !isActive },
                )
                Spacer(Modifier.height(12.dp))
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
                            when (val result = DealsRepository.createDeal(
                                adminUid = adminUid,
                                title = title,
                                scope = scope,
                                discountType = discountType,
                                discountValue = value,
                                startsAt = start,
                                endsAt = endOfDay,
                                productIds = selectedProductIds.toList(),
                                categoryIds = selectedCategoryIds.toList(),
                            )) {
                                is AppResult.Success -> {
                                    title = ""
                                    scope = "PRODUCT"
                                    discountType = "PERCENT"
                                    discountValue = ""
                                    startMillis = null
                                    endMillis = null
                                    selectedProductIds = emptySet()
                                    selectedCategoryIds = emptySet()
                                    productQuery = ""
                                    isActive = true
                                    DraftStore.clear(draftStorage, draftKey)
                                    successMessage = "Deal added."
                                    reloadKey++
                                }
                                is AppResult.Failure -> errorMessage = result.error.message
                            }
                            isSaving = false
                        }
                    },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD71935)),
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
            fontSize = 18.sp, lineHeight = 27.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF212121),
            modifier = Modifier.padding(bottom = 8.dp),
        )

        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(color = Color(0xFFD71935))
            }
        } else if (deals.isEmpty()) {
            Text(
                text = "There are no deals yet.",
                fontSize = 14.sp, lineHeight = 21.sp,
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
            initialMillis = startMillis?.let { it + localTimezoneOffsetMs(it) },
            onDismiss = { showStartPicker = false },
            onPicked = { startMillis = pickerDayToStartMillis(it) },
        )
    }
    if (showEndPicker) {
        DealDatePickerDialog(
            initialMillis = endMillis?.let { it + localTimezoneOffsetMs(it) },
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
                color = if (selected) Color(0xFFD71935) else Color(0xFFF5F5F5),
                shape = RoundedCornerShape(8.dp),
            )
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            fontSize = 13.sp, lineHeight = 19.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = if (selected) Color.White else Color(0xFF6B7280),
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
            label = { Text(label, fontSize = 12.sp, lineHeight = 18.sp) },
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
    var showDeleteConfirm by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color.White, RoundedCornerShape(12.dp))
            .padding(12.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = deal.title.ifBlank { "Untitled deal" },
                    fontSize = 14.sp, lineHeight = 21.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFF212121),
                )
                Text(
                    text = "${deal.discountLabel} · ${dealScopeLabel(deal.scope)}",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = Color(0xFF6B7280),
                )
                Text(
                    text = "${formatDealDay(deal.startsAt)} to ${formatDealDay(deal.endsAt)}",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = Color(0xFF6B7280),
                )
                Text(
                    text = if (deal.isActive) {
                        if (deal.isRunning) "Active" else "Active, outside dates"
                    } else {
                        "Hidden"
                    },
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = if (deal.isActive) Color(0xFF2E7D32) else Color(0xFF6B7280),
                )
                errorMessage?.let {
                    Text(text = it, fontSize = 11.sp, lineHeight = 16.5.sp, color = Color(0xFFB91C1C))
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = if (deal.isActive) "Hide" else "Show",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = Color(0xFFD71935),
                    modifier = Modifier
                        .clickable(enabled = !isBusy) {
                            scope.launch {
                                isBusy = true
                                errorMessage = null
                                when (val result = DealsRepository.setDealActive(adminUid, deal.id, !deal.isActive)) {
                                    is AppResult.Success -> onChanged()
                                    is AppResult.Failure -> errorMessage = result.error.message
                                }
                                isBusy = false
                            }
                        }
                        .padding(vertical = 8.dp),
                )
                Text(
                    text = "Delete",
                    fontSize = 13.sp, lineHeight = 19.5.sp,
                    color = Color(0xFF6B7280),
                    modifier = Modifier
                        .clickable(enabled = !isBusy) {
                            errorMessage = null
                            showDeleteConfirm = true
                        }
                        .padding(vertical = 8.dp),
                )
            }
        }
    }

    if (showDeleteConfirm) {
        ConfirmDeleteDialog(
            title = "Delete deal?",
            message = "This deal will be removed from customers. This cannot be undone.",
            isWorking = isBusy,
            errorMessage = errorMessage,
            onConfirm = {
                scope.launch {
                    isBusy = true
                    errorMessage = null
                    when (val result = DealsRepository.deleteDeal(adminUid, deal.id)) {
                        is AppResult.Success -> {
                            showDeleteConfirm = false
                            onChanged()
                        }
                        is AppResult.Failure -> errorMessage = result.error.message
                    }
                    isBusy = false
                }
            },
            onDismiss = { showDeleteConfirm = false },
        )
    }
}
