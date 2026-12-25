@file:OptIn(io.github.jan.supabase.annotations.SupabaseInternal::class)

package com.nishan.shubhampowerconnect

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.logging.LogLevel
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import io.ktor.client.plugins.HttpRequestRetry
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.api.createClientPlugin
import io.ktor.http.HttpMethod

/** Private storage bucket that holds profile pictures. */
const val PROFILE_PICTURE_BUCKET = "profile_pictures"

/** Private storage bucket that holds product images. */
const val PRODUCT_IMAGE_BUCKET = "product_images"

/** Private storage bucket that holds the order invoice and bilty images posted by admins. */
const val INVOICE_IMAGE_BUCKET = "invoices"

/** Private storage bucket that holds the promotional banner images. */
const val BANNER_IMAGE_BUCKET = "banners"

// URL and publishable key come from the ignored local build config, not source.
// Never put the service_role/secret key in the app. HTTPS is required and
// cleartext URLs are rejected before any request is made.
private val secureSupabaseUrl = SupabaseConfig.URL.also { url ->
    require(url.startsWith("https://")) { "Supabase URL must use HTTPS" }
}

private val securePublishableKey = SupabaseConfig.PUBLISHABLE_KEY.also { key ->
    require(key.startsWith("sb_publishable_")) {
        "Use only the Supabase publishable key in the app"
    }
}

private val appSessionHeader = createClientPlugin("AppSessionHeader") {
    onRequest { request, _ ->
        AppSession.accessToken()?.let { token ->
            request.headers.remove("x-app-access-token")
            request.headers.append("x-app-access-token", token)
        }
    }
}

/**
 * Supabase project client. The key must be the publishable/anon key,
 * never the service_role/secret key. Every request carries the current session
 * access token in `x-app-access-token`; the database rejects protected RPCs
 * when the token is missing, expired, revoked or belongs to another user.
 */
val supabase = createSupabaseClient(
    supabaseUrl = secureSupabaseUrl,
    supabaseKey = securePublishableKey
) {
    useHTTPS = true
    // Do not log request headers; the session header must never reach logs.
    defaultLogLevel = LogLevel.NONE
    httpConfig {
        install(appSessionHeader)
        // Never leave a screen spinning forever when the network is slow.
        install(HttpTimeout) {
            requestTimeoutMillis = 20_000
            connectTimeoutMillis = 10_000
            socketTimeoutMillis = 20_000
        }
        // Retry only safe reads. Writes have their own idempotency keys and are
        // retried by the user or the payment flow, never blindly by the client.
        install(HttpRequestRetry) {
            maxRetries = 2
            retryIf { request, response ->
                (request.method == HttpMethod.Get || request.method == HttpMethod.Head) &&
                    (response.status.value == 408 || response.status.value == 429 || response.status.value >= 500)
            }
            retryOnExceptionIf { request, _ ->
                request.method == HttpMethod.Get || request.method == HttpMethod.Head
            }
            exponentialDelay()
        }
    }
    install(Postgrest)
    install(Storage)
    install(Realtime)
}

