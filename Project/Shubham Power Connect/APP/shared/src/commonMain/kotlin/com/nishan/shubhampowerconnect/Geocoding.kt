package com.nishan.shubhampowerconnect

import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/** Shared HTTP client for the map place search. */
private val geocodingClient = HttpClient()

/**
 * Finds one place by name inside the map box. The search stays inside the
 * `west, south, east, north` box, so every answer is a spot the bundled map
 * can show. Returns null when the place is not found or the network fails.
 *
 * Uses the free OpenStreetMap Nominatim service. Send one search at a time.
 */
suspend fun geocodePlaceName(
    query: String,
    west: Double,
    south: Double,
    east: Double,
    north: Double,
): GeoPoint? {
    val text = query.trim()
    if (text.isBlank()) return null
    return try {
        val body = geocodingClient.get("https://nominatim.openstreetmap.org/search") {
            parameter("q", text)
            parameter("format", "jsonv2")
            parameter("limit", "1")
            parameter("bounded", "1")
            parameter("viewbox", "$west,$north,$east,$south")
        }.bodyAsText()

        val results = Json.parseToJsonElement(body).jsonArray
        val first = results.firstOrNull()?.jsonObject ?: return null
        val latitude = first["lat"]?.jsonPrimitive?.doubleOrNull ?: return null
        val longitude = first["lon"]?.jsonPrimitive?.doubleOrNull ?: return null
        GeoPoint(latitude = latitude, longitude = longitude)
    } catch (_: Exception) {
        null
    }
}
