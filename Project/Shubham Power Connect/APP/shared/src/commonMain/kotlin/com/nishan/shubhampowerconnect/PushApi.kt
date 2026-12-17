package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Device platforms the push sender knows. */
object PushPlatform {
    const val ANDROID = "ANDROID"
    const val IOS = "IOS"
}

@Serializable
private data class DeviceTokenParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_platform") val platform: String,
    @SerialName("p_token") val token: String,
)

@Serializable
private data class RemoveDeviceTokenParams(
    @SerialName("p_user_id") val userId: String,
    @SerialName("p_token") val token: String,
)

/** Saves a device push token for [uid]. A known token moves to the new user. */
suspend fun registerDeviceToken(uid: String, platform: String, token: String) {
    if (uid.isBlank() || token.isBlank()) return
    try {
        supabase.postgrest.rpc(
            "register_device_token",
            DeviceTokenParams(userId = uid, platform = platform, token = token),
        )
    } catch (_: Exception) {
        // Push setup must not break normal app work; the next sign-in retries.
    }
}

/** Removes a device push token of [uid]. */
suspend fun unregisterDeviceToken(uid: String, token: String) {
    if (uid.isBlank() || token.isBlank()) return
    try {
        supabase.postgrest.rpc(
            "unregister_device_token",
            RemoveDeviceTokenParams(userId = uid, token = token),
        )
    } catch (_: Exception) {
        // Nothing to do on failure; the token stays until a later cleanup.
    }
}

/**
 * Sends the device push token of this platform to the database for [uid].
 * Call it after sign-in. Platforms without push do nothing.
 */
expect fun syncPushToken(uid: String)
