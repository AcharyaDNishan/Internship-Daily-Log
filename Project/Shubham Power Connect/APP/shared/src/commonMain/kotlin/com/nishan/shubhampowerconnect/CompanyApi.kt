package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** One person representing a company, listed when the profile's company is tapped. */
@Serializable
data class CompanyMember(
    @SerialName("representative_name") val representativeName: String = "",
    @SerialName("phone_number") val phoneNumber: String = "",
)

/** Row of the admin panel's company list. */
@Serializable
data class CompanyRow(
    @SerialName("company_name") val companyName: String = "",
    @SerialName("member_count") val memberCount: Long = 0,
    @SerialName("is_blacklisted") val isBlacklisted: Boolean = false,
    val reason: String = "",
    @SerialName("blacklisted_at") val blacklistedAt: Long? = null,
)

/** Answer to "may this user use the app?", read before the home screen. */
@Serializable
data class CompanyBlacklistStatus(
    @SerialName("company_name") val companyName: String = "",
    @SerialName("is_blacklisted") val isBlacklisted: Boolean = false,
    val reason: String = "",
)

@Serializable
private data class CompanyParams(
    @SerialName("p_company") val company: String,
)

@Serializable
private data class CompanyUserParams(
    @SerialName("p_id") val id: String,
)

@Serializable
private data class AdminIdParams(
    @SerialName("p_admin_id") val adminId: String,
)

@Serializable
private data class BlacklistParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_company") val company: String,
    @SerialName("p_reason") val reason: String,
)

@Serializable
private data class AdminCompanyParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_company") val company: String,
)

/** Everyone registered under [company], by representative name and phone number. */
suspend fun listCompanyMembers(company: String): List<CompanyMember> =
    companyCall("Could not load the people for this company.") {
        supabase.postgrest
            .rpc("list_company_members", CompanyParams(company))
            .decodeList<CompanyMember>()
    }

/** Whether the company on [uid]'s profile is blacklisted, and the reason why. */
suspend fun loadCompanyBlacklist(uid: String): CompanyBlacklistStatus? =
    companyCall("Could not check the company status.") {
        supabase.postgrest
            .rpc("company_blacklist_for_user", CompanyUserParams(uid))
            .decodeList<CompanyBlacklistStatus>()
            .firstOrNull()
    }

/** Every company with its head count and blacklist state. Admins only. */
suspend fun listCompanies(adminUid: String): List<CompanyRow> =
    companyCall("Could not load the companies.") {
        supabase.postgrest
            .rpc("list_companies", AdminIdParams(adminUid))
            .decodeList<CompanyRow>()
    }

/** Blocks every account of [company]; [reason] is shown to them in the app. */
suspend fun blacklistCompany(adminUid: String, company: String, reason: String) {
    if (reason.isBlank()) {
        throw IllegalArgumentException("Enter a reason for blacklisting this company.")
    }
    companyCall("Could not blacklist the company.") {
        supabase.postgrest.rpc(
            "blacklist_company",
            BlacklistParams(adminId = adminUid, company = company, reason = reason.trim()),
        )
    }
}

/** Removes the blacklist from [company], e.g. after it pays its dues. */
suspend fun liftCompanyBlacklist(adminUid: String, company: String) {
    companyCall("Could not remove the blacklist.") {
        supabase.postgrest.rpc(
            "lift_company_blacklist",
            AdminCompanyParams(adminId = adminUid, company = company),
        )
    }
}

private suspend fun <T> companyCall(fallback: String, block: suspend () -> T): T =
    try {
        block()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, fallback))
    }
