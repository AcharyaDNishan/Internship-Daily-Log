package com.nishan.shubhampowerconnect

/** Repository for the shop's bank payment QR picture. */
object PaymentRepository {
    suspend fun loadQrUrl(): AppResult<String> =
        appResultOf("Could not load the payment QR code.") {
            com.nishan.shubhampowerconnect.loadPaymentQr()
        }

    suspend fun setQrUrl(adminUid: String, qrUrl: String): AppResult<Unit> =
        appResultOf("Could not save the payment QR code.") {
            com.nishan.shubhampowerconnect.setPaymentQr(adminUid, qrUrl)
        }

    /** Uploads a new QR picture and stores its URL. Returns the public URL. */
    suspend fun uploadAndSetQr(
        adminUid: String,
        imageBytes: ByteArray,
    ): AppResult<String> = appResultOf("Could not save the payment QR code.") {
        val url = SupabasePaymentQrUploader().uploadPaymentQr(imageBytes)
        com.nishan.shubhampowerconnect.setPaymentQr(adminUid, url)
        url
    }
}
