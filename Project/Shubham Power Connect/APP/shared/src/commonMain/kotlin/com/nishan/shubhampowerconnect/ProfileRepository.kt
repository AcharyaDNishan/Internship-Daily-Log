package com.nishan.shubhampowerconnect

/** Repository for customer profile reads and saves. */
object ProfileRepository {
    suspend fun uploadPhoto(uid: String, imageBytes: ByteArray): AppResult<String> =
        appResultOf("Could not upload your photo.") {
            SupabaseProfileUploader().uploadProfilePhoto(uid, imageBytes)
        }

    suspend fun loadProfile(uid: String): AppResult<UserProfile?> =
        appResultOf("Could not load your profile.") {
            com.nishan.shubhampowerconnect.loadProfile(uid)
        }

    suspend fun saveProfile(
        uid: String,
        name: String,
        companyName: String,
        vatNumber: String,
        location: String,
        photoUrl: String,
        latitude: Double,
        longitude: Double,
    ): AppResult<Unit> = appResultOf("Could not save your profile. Please try again.") {
        com.nishan.shubhampowerconnect.saveProfile(
            uid = uid,
            name = name,
            companyName = companyName,
            vatNumber = vatNumber,
            location = location,
            photoUrl = photoUrl,
            latitude = latitude,
            longitude = longitude,
        )
    }
}
