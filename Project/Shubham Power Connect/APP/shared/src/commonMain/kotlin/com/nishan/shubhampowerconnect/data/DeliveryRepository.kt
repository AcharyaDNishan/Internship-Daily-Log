package com.nishan.shubhampowerconnect.data

import com.nishan.shubhampowerconnect.model.DeliverySettings
import kotlinx.coroutines.flow.Flow

interface DeliveryRepository {
    fun observeDeliverySettings(): Flow<DeliverySettings?>
    suspend fun getDeliverySettings(): DeliverySettings?
    suspend fun updateDeliveryRate(ratePerKm: Double, adminUid: String): Boolean
    fun calculateDeliveryCharge(distanceKm: Double, ratePerKm: Double): Double
}
