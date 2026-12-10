package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Public storage bucket that holds the invoice images posted by admins. */
const val INVOICE_IMAGE_BUCKET = "invoices"

/** One invoice issued to the signed-in customer, read through `list_invoices`. */
@Serializable
data class Invoice(
    val id: String,
    @SerialName("invoice_number") val invoiceNumber: String = "",
    val title: String = "",
    val amount: Double = 0.0,
    @SerialName("image_url") val imageUrl: String = "",
    @SerialName("issued_at") val issuedAt: Long = 0L,
)

@Serializable
private data class ListInvoicesParams(
    @SerialName("p_user_id") val userId: String,
)

/** Returns [uid]'s invoices, newest first. */
suspend fun loadInvoices(uid: String): List<Invoice> =
    try {
        supabase.postgrest
            .rpc("list_invoices", ListInvoicesParams(userId = uid))
            .decodeList<Invoice>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load your invoices."))
    }
