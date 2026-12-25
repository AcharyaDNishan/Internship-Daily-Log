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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SettingsAccent = Color(0xFFD71935)
private val SettingsDark = Color(0xFF212121)
private val SettingsMuted = Color(0xFF6B7280)

/**
 * Admin screen for the delivery configuration: the per-km rate, the minimum
 * fee, the headquarters location and the Kathmandu Valley boundary. Saving
 * calls `update_delivery_settings`, which checks the admin role on the server.
 */
@Composable
fun ManageDeliverySettings(
    modifier: Modifier = Modifier,
    adminUid: String = "",
    back: () -> Unit = {},
) {
    val draftStorage = rememberDraftStorage()
    val viewModel: DeliverySettingsViewModel =
        viewModel(key = "deliverysettings-$adminUid") {
            DeliverySettingsViewModel(adminUid, draftStorage)
        }
    val state by viewModel.uiState.collectAsState()
    val rateText = state.rateText
    val minFeeText = state.minFeeText
    val latitudeText = state.latitudeText
    val longitudeText = state.longitudeText
    val boundaryText = state.boundaryText
    val isLoading = state.isLoading
    val isSaving = state.isSaving
    val errorMessage = state.errorMessage
    val successMessage = state.successMessage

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
                text = "Delivery Settings",
                fontWeight = FontWeight.Bold,
                fontSize = 24.sp, lineHeight = 36.sp,
                color = SettingsDark,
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
            text = "These values set the inside-valley delivery fee and the service area.",
            fontSize = 13.sp, lineHeight = 19.5.sp,
            color = SettingsMuted,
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = SettingsAccent)
                }
            } else {
                OutlinedTextField(
                    value = rateText,
                    onValueChange = viewModel::onRateChange,
                    label = { Text("Rate per km (Rs)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = minFeeText,
                    onValueChange = viewModel::onMinFeeChange,
                    label = { Text("Minimum delivery fee (Rs)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = latitudeText,
                    onValueChange = viewModel::onLatitudeChange,
                    label = { Text("Headquarters latitude") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = longitudeText,
                    onValueChange = viewModel::onLongitudeChange,
                    label = { Text("Headquarters longitude") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = boundaryText,
                    onValueChange = viewModel::onBoundaryChange,
                    label = { Text("Valley boundary points") },
                    minLines = 6,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "One point per line: latitude, longitude. Use at least 3 points. " +
                        "A delivery pin inside this outline is inside the valley.",
                    fontSize = 12.sp, lineHeight = 18.sp,
                    color = SettingsMuted
                )

                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = { viewModel.save() },
                        enabled = !isSaving,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = SettingsAccent),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = if (isSaving) "Saving…" else "Save",
                            color = Color.White
                        )
                    }
                    OutlinedButton(
                        onClick = { viewModel.reload() },
                        enabled = !isSaving,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Reload", color = SettingsAccent)
                    }
                }
            }
        }
    }
}

