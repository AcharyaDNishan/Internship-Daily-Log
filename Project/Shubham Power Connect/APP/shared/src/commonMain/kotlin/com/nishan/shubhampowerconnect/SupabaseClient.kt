package com.nishan.shubhampowerconnect

import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage

/** Public storage bucket that holds profile pictures. */
const val PROFILE_PICTURE_BUCKET = "profile_pictures"

/** Public storage bucket that holds product images. */
const val PRODUCT_IMAGE_BUCKET = "product_images"

/** Public storage bucket that holds the order invoice and bilty images posted by admins. */
const val INVOICE_IMAGE_BUCKET = "invoices"

/** Public storage bucket that holds the promotional banner images. */
const val BANNER_IMAGE_BUCKET = "banners"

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
    install(Realtime)
}