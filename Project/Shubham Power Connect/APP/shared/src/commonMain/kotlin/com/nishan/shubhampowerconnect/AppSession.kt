package com.nishan.shubhampowerconnect

/**
 * Access token of the signed-in session, kept in memory only. The Supabase
 * request plugin reads it and adds the `x-app-access-token` header. Database
 * RPCs check that header, so every protected request is tied to a live session.
 */
object AppSession {
    private var token: String? = null

    fun setToken(value: String?) {
        token = value
            ?.trim()
            ?.takeIf { it.isNotEmpty() && it.length <= 128 && it.none(Char::isISOControl) }
    }

    fun accessToken(): String? = token

    fun clear() {
        token = null
    }
}
