package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** Row of the admin panel's user and admin list. */
@Serializable
data class AdminUserRow(
    val id: String = "",
    @SerialName("phone_number") val phoneNumber: String = "",
    val role: String = Roles.CUSTOMER,
    @SerialName("representative_name") val representativeName: String = "",
    @SerialName("company_name") val companyName: String = "",
    @SerialName("account_status") val accountStatus: String = "ACTIVE",
    @SerialName("created_at") val createdAt: Long = 0,
)

@Serializable
private data class AdminUserListParams(
    @SerialName("p_admin_id") val adminId: String,
)

/** Every customer and admin account. Admins only. */
suspend fun listUsersForAdmin(adminUid: String): List<AdminUserRow> =
    try {
        supabase.postgrest
            .rpc("list_users_for_admin", AdminUserListParams(adminUid))
            .decodeList<AdminUserRow>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the users."))
    }
