package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.realtime.PostgresAction
import io.github.jan.supabase.realtime.channel
import io.github.jan.supabase.realtime.postgresChangeFlow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.mapNotNull
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonPrimitive

/** A stock change pushed by the inventory table over Supabase Realtime. */
data class StockChange(val productId: String, val quantity: Int)

@Serializable
private data class StockParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_product_id") val productId: String,
    @SerialName("p_quantity") val quantity: Int,
)

/** Admin-only RPC; the database rejects non-admin callers and negative quantities. */
suspend fun setStock(adminUid: String, productId: String, quantity: Int) {
    try {
        supabase.postgrest.rpc("set_stock", StockParams(adminUid, productId, quantity))
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not update stock."))
    }
}

/**
 * Emits every inventory insert/update as it happens. The caller must cancel the
 * collecting coroutine to unsubscribe the Realtime channel.
 */
fun inventoryChanges(): Flow<StockChange> = flow {
    val channel = supabase.channel("inventory-sync-${getCurrentTimeMillis()}")
    val changes = channel.postgresChangeFlow<PostgresAction>(schema = "public") {
        table = "inventory"
    }
    channel.subscribe()
    try {
        emitAll(changes.mapNotNull { it.toStockChange() })
    } finally {
        channel.unsubscribe()
    }
}

private fun PostgresAction.toStockChange(): StockChange? {
    val record = when (this) {
        is PostgresAction.Insert -> record
        is PostgresAction.Update -> record
        else -> null
    } ?: return null

    val productId = record["product_id"]?.jsonPrimitive?.content ?: return null
    val quantity = record["stock_quantity"]?.jsonPrimitive?.intOrNull ?: return null
    return StockChange(productId, quantity)
}
