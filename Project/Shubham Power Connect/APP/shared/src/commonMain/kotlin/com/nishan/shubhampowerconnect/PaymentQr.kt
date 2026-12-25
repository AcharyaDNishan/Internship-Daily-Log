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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch

private val PayAccent = Color(0xFFD71935)
private val PayDark = Color(0xFF212121)
private val PayMuted = Color(0xFF6B7280)

/** The bank QR picture, or a short note while the admin has not uploaded one. */
@Composable
fun PaymentQrImage(qrUrl: String, modifier: Modifier = Modifier) {
    if (qrUrl.isBlank()) {
        Text(
            text = "The shop has not uploaded a payment QR code yet. Please contact Shubham Power.",
            fontSize = 13.sp, lineHeight = 19.5.sp,
            color = PayMuted,
            modifier = modifier
        )
    } else {
        val signedQrUrl = rememberSignedStorageUrl(qrUrl)
        AsyncImage(
            model = signedQrUrl,
            contentDescription = "Bank QR code for payment",
            contentScale = ContentScale.Fit,
            modifier = modifier
                .fillMaxWidth()
                .heightIn(max = 280.dp)
                .background(Color.White, RoundedCornerShape(8.dp))
                .padding(8.dp)
        )
    }
}

/**
 * Shown to a customer while their order waits for payment. It loads the shop's
 * QR by itself, so every screen that shows a PAYMENT PENDING order can use it.
 */
@Composable
fun PaymentQrSection(modifier: Modifier = Modifier) {
    var qrUrl by remember { mutableStateOf<String?>(null) }
    var isLoading by remember { mutableStateOf(true) }
    var error by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    val uriHandler = LocalUriHandler.current

    LaunchedEffect(reloadKey) {
        isLoading = true
        error = null
        when (val result = PaymentRepository.loadQrUrl()) {
            is AppResult.Success -> qrUrl = result.value
            is AppResult.Failure -> error = result.error.message
        }
        isLoading = false
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(Color(0xFFF5F5F5), RoundedCornerShape(10.dp))
            .padding(12.dp)
    ) {
        Text(
            text = "Payment Pending",
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp, lineHeight = 24.sp,
            color = PayAccent
        )
        Spacer(Modifier.height(4.dp))
        Text(
            text = "Scan this bank QR code to pay. Your order moves on once the admin confirms the payment.",
            fontSize = 13.sp, lineHeight = 19.5.sp,
            color = PayDark
        )
        Spacer(Modifier.height(12.dp))

        when {
            isLoading -> Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(
                    color = PayAccent,
                    strokeWidth = 2.dp,
                    modifier = Modifier.size(22.dp)
                )
            }

            error != null -> Column {
                Text(error.orEmpty(), color = Color(0xFFB91C1C), fontSize = 13.sp, lineHeight = 19.5.sp)
                Spacer(Modifier.height(8.dp))
                OutlinedButton(onClick = { reloadKey++ }) {
                    Text("Retry", color = PayAccent)
                }
            }

            else -> {
                val url = qrUrl.orEmpty()
                val signedUrl = rememberSignedStorageUrl(url)
                PaymentQrImage(qrUrl = url)
                if (url.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { uriHandler.openUri(signedUrl) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open QR Full Size", color = PayAccent)
                    }
                }
            }
        }
    }
}

/**
 * Admin screen: upload or replace the bank QR code that pending orders show.
 * The picture goes to the private `invoices` bucket and the object URL is
 * stored by `set_payment_qr`, which checks the admin role on the server.
 */
@Composable
fun ManagePaymentQr(
    modifier: Modifier = Modifier,
    adminUid: String = "",
    back: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var qrUrl by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(true) }
    var isSaving by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var successMessage by remember { mutableStateOf<String?>(null) }
    var reloadKey by remember { mutableStateOf(0) }
    val uriHandler = LocalUriHandler.current
    val signedQrUrl = rememberSignedStorageUrl(qrUrl)

    val picker = rememberImagePickerLauncher { bytes ->
        if (bytes == null || bytes.isEmpty()) return@rememberImagePickerLauncher
        scope.launch {
            isSaving = true
            errorMessage = null
            successMessage = null
            when (val result = PaymentRepository.uploadAndSetQr(adminUid, bytes)) {
                is AppResult.Success -> {
                    qrUrl = result.value
                    successMessage = "Payment QR code saved."
                }
                is AppResult.Failure -> errorMessage = result.error.message
            }
            isSaving = false
        }
    }

    LaunchedEffect(reloadKey) {
        isLoading = true
        errorMessage = null
        when (val result = PaymentRepository.loadQrUrl()) {
            is AppResult.Success -> qrUrl = result.value
            is AppResult.Failure -> errorMessage = result.error.message
        }
        isLoading = false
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
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Payment QR Code",
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp, lineHeight = 36.sp,
                color = PayDark,
                modifier = Modifier.weight(1f)
            )
            Text(
                text = "Back",
                fontSize = 15.sp, lineHeight = 22.5.sp,
                color = Color(0xFFD71935),
                modifier = Modifier
                    .padding(8.dp)
                    .clickable(onClick = back)
            )
        }
        Text(
            text = "Customers see this QR code while an order is Payment Pending.",
            fontSize = 13.sp, lineHeight = 19.5.sp,
            color = PayMuted,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        errorMessage?.let {
            Text(
                text = it,
                color = Color(0xFFB91C1C),
                fontSize = 13.sp, lineHeight = 19.5.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }
        successMessage?.let {
            Text(
                text = it,
                color = Color(0xFF2E7D32),
                fontSize = 13.sp, lineHeight = 19.5.sp,
                modifier = Modifier.padding(bottom = 8.dp)
            )
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color.White, RoundedCornerShape(12.dp))
                .padding(12.dp)
        ) {
            if (isLoading) {
                Box(
                    modifier = Modifier.fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = PayAccent)
                }
            } else {
                PaymentQrImage(qrUrl = qrUrl)
                if (qrUrl.isNotBlank()) {
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { uriHandler.openUri(signedQrUrl) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Open QR Full Size", color = PayAccent)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(
                    onClick = { picker.launch() },
                    enabled = !isSaving,
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = PayAccent),
                    modifier = Modifier.weight(1f)
                ) {
                    Text(
                        text = when {
                            isSaving -> "Saving…"
                            qrUrl.isBlank() -> "Upload QR Image"
                            else -> "Replace QR Image"
                        },
                        color = Color.White
                    )
                }
                if (!isSaving) {
                    OutlinedButton(
                        onClick = { reloadKey++ },
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Refresh", color = PayAccent)
                    }
                }
            }
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Use the bank's own QR image. A clear square picture works best.",
                fontSize = 12.sp, lineHeight = 18.sp,
                color = PayMuted
            )
        }
    }
}
