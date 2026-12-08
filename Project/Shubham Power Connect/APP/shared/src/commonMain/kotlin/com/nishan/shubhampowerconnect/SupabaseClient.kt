package com.nishan.shubhampowerconnect

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.storage.Storage

/** Public storage bucket that holds profile pictures. */
const val PROFILE_PICTURE_BUCKET = "profile_pictures"

/**
 * Supabase project client. The key must be the publishable/anon key,
 * never the service_role/secret key.
 */
val supabase = createSupabaseClient(
    supabaseUrl = "https://iikqpwbshgseoyrjeogb.supabase.co",
    supabaseKey = "sb_publishable_WcZv1dNIr06Wr_kLPa6ZBQ_KFzTHsET"
) {
    install(Postgrest)
    install(Storage)
}