package com.nishan.shubhampowerconnect

/** Repository for delivery quotes and the admin delivery configuration. */
object DeliveryRepository {
    suspend fun quote(
        latitude: Double,
        longitude: Double,
        outsideValley: Boolean? = null,
    ): AppResult<DeliveryQuote> = appResultOf("Could not calculate the delivery fee.") {
        com.nishan.shubhampowerconnect.quoteDelivery(latitude, longitude, outsideValley)
    }

    suspend fun loadSettings(adminUid: String): AppResult<DeliverySettings> =
        appResultOf("Could not load the delivery settings.") {
            com.nishan.shubhampowerconnect.loadDeliverySettings(adminUid)
        }

    suspend fun updateSettings(
        adminUid: String,
        ratePerKm: Double,
        minimumFee: Double,
        businessLatitude: Double,
        businessLongitude: Double,
        valleyBoundary: List<List<Double>>,
        expectedVersion: Int,
    ): AppResult<Unit> = appResultOf("Could not save the delivery settings.") {
        com.nishan.shubhampowerconnect.updateDeliverySettings(
            adminUid = adminUid,
            ratePerKm = ratePerKm,
            minimumFee = minimumFee,
            businessLatitude = businessLatitude,
            businessLongitude = businessLongitude,
            valleyBoundary = valleyBoundary,
            expectedVersion = expectedVersion,
        )
    }
}
