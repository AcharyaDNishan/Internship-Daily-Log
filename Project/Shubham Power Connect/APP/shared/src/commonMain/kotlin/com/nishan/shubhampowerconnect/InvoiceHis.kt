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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import coil3.compose.AsyncImage

@Composable
fun InvoiceHis(
    modifier: Modifier = Modifier,
    uid: String = "",
    back: () -> Unit = {}
) {
    var invoices by remember(uid) { mutableStateOf<List<Invoice>>(emptyList()) }
    var isLoading by remember(uid) { mutableStateOf(uid.isNotBlank()) }
    var errorMessage by remember(uid) { mutableStateOf<String?>(null) }
    var reloadKey by remember(uid) { mutableStateOf(0) }
    var selectedInvoice by remember { mutableStateOf<Invoice?>(null) }

    LaunchedEffect(uid, reloadKey) {
        if (uid.isBlank()) {
            isLoading = false
            return@LaunchedEffect
        }
        isLoading = true
        errorMessage = null
        try {
            invoices = loadInvoices(uid)
        } catch (e: Exception) {
            errorMessage = e.message ?: "Could not load your invoices."
        } finally {
            isLoading = false
        }
    }

    Column(
        Modifier.padding(top = 20.dp, start = 10.dp, end = 10.dp)
            .fillMaxSize()
    ) {
        Row() {
            Text(
                text = "Invoice History",
                fontWeight = FontWeight.SemiBold,
                fontSize = 30.sp,
                modifier = Modifier.padding(5.dp)
            )
            Box(
                contentAlignment = Alignment.CenterEnd,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = "Back",
                    fontSize = 15.sp,
                    color = Color.Red,
                    modifier = Modifier.padding(top = 10.dp, end = 5.dp)
                        .clickable(onClick = back)
                )
            }
        }

        when {
            isLoading -> Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                CircularProgressIndicator(color = Color(0xFF93051B))
            }

            errorMessage != null -> Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.fillMaxSize()
            ) {
                Text(
                    text = errorMessage.orEmpty(),
                    color = Color(0xFF93051B),
                    fontSize = 15.sp,
                    modifier = Modifier.padding(horizontal = 20.dp)
                )
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = { reloadKey++ },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF93051B))
                ) {
                    Text("Retry", color = Color.White)
                }
            }

            invoices.isEmpty() -> Box(
                Modifier.padding(10.dp).fillMaxWidth()
            ) {
                Text("No Invoices Yet")
            }

            else -> LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.padding(top = 10.dp)
            ) {
                items(invoices, key = { it.id }) { invoice ->
                    InvoiceRow(invoice = invoice, onClick = { selectedInvoice = invoice })
                }
            }
        }
    }

    selectedInvoice?.let { invoice ->
        InvoiceDialog(invoice = invoice, onDismiss = { selectedInvoice = null })
    }
}

@Composable
private fun InvoiceRow(invoice: Invoice, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(Color(0xFFF5F5F5), RoundedCornerShape(8.dp))
            .clickable(onClick = onClick)
            .padding(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = invoice.invoiceNumber.ifBlank { "Invoice" },
                fontWeight = FontWeight.SemiBold,
                fontSize = 17.sp,
                color = Color.Black
            )
            Text(
                text = "Rs ${formatPrice(invoice.amount)}",
                fontWeight = FontWeight.SemiBold,
                fontSize = 16.sp,
                color = Color(0xFF93051B)
            )
        }
        if (invoice.title.isNotBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(text = invoice.title, fontSize = 14.sp, color = Color.DarkGray)
        }
        Spacer(Modifier.height(4.dp))
        Text(
            text = formatInvoiceDate(invoice.issuedAt),
            fontSize = 13.sp,
            color = Color.Gray
        )
    }
}

@Composable
private fun InvoiceDialog(invoice: Invoice, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(10.dp))
                .padding(16.dp)
        ) {
            Text(
                text = invoice.invoiceNumber.ifBlank { "Invoice" },
                fontWeight = FontWeight.SemiBold,
                fontSize = 20.sp,
                color = Color.Black
            )
            if (invoice.title.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(text = invoice.title, fontSize = 14.sp, color = Color.DarkGray)
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${formatInvoiceDate(invoice.issuedAt)}  •  Rs ${formatPrice(invoice.amount)}",
                fontSize = 13.sp,
                color = Color.Gray
            )
            Spacer(Modifier.height(12.dp))

            if (invoice.imageUrl.isBlank()) {
                Text("No invoice image attached.", fontSize = 14.sp, color = Color.Gray)
            } else {
                AsyncImage(
                    model = invoice.imageUrl,
                    contentDescription = "Invoice ${invoice.invoiceNumber}",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 480.dp)
                )
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onDismiss,
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF93051B)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text("Close", color = Color.White)
            }
        }
    }
}

private val MONTHS = listOf(
    "Jan", "Feb", "Mar", "Apr", "May", "Jun",
    "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
)

/** Formats epoch milliseconds as "dd MMM yyyy" without a date library. */
internal fun formatInvoiceDate(epochMillis: Long): String {
    if (epochMillis <= 0L) return "Date unavailable"
    val days = epochMillis / 86_400_000L
    var z = days + 719468
    val era = (if (z >= 0) z else z - 146096) / 146097
    val dayOfEra = z - era * 146097
    val yearOfEra = (dayOfEra - dayOfEra / 1460 + dayOfEra / 36524 - dayOfEra / 146096) / 365
    val year = yearOfEra + era * 400
    val dayOfYear = dayOfEra - (365 * yearOfEra + yearOfEra / 4 - yearOfEra / 100)
    val monthPrime = (5 * dayOfYear + 2) / 153
    val day = dayOfYear - (153 * monthPrime + 2) / 5 + 1
    val month = if (monthPrime < 10) monthPrime + 3 else monthPrime - 9
    val calendarYear = if (month <= 2) year + 1 else year
    return "$day ${MONTHS[month.toInt() - 1]} $calendarYear"
}
