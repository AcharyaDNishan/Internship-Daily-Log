package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import io.github.jan.supabase.storage.storage
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * A promotional slide shown at the top of the home screen. Customers only ever
 * see active banners; admins read and change every row through checked RPCs.
 */
@Serializable
data class Banner(
    val id: String,
    val title: String = "",
    val subtitle: String = "",
    @SerialName("image_url") val imageUrl: String = "",
    @SerialName("deal_id") val dealId: String = "",
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("sort_order") val sortOrder: Int = 0,
    @SerialName("created_at") val createdAt: Long = 0L,
) {
    /** Title and deal text joined into the line drawn over the image. */
    val headline: String
        get() = listOf(title, subtitle).filter { it.isNotBlank() }.joinToString(" · ")
}

@Serializable
private data class AllBannersParams(
    @SerialName("p_admin_id") val adminId: String,
)

@Serializable
private data class CreateBannerParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_title") val title: String,
    @SerialName("p_subtitle") val subtitle: String,
    @SerialName("p_image_url") val imageUrl: String,
    @SerialName("p_sort_order") val sortOrder: Int,
    @SerialName("p_is_active") val isActive: Boolean,
    @SerialName("p_deal_id") val dealId: String,
)

@Serializable
private data class SetBannerDealParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_id") val id: String,
    @SerialName("p_deal_id") val dealId: String,
)

@Serializable
private data class SetBannerActiveParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_id") val id: String,
    @SerialName("p_is_active") val isActive: Boolean,
)

@Serializable
private data class DeleteBannerParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_id") val id: String,
)

/** Active banners for the home slider, in display order. */
suspend fun listActiveBanners(): List<Banner> =
    try {
        supabase.postgrest.rpc("list_active_banners").decodeList<Banner>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the banners."))
    }

/** Every banner, active or hidden, for the admin screen. */
suspend fun listAllBanners(adminUid: String): List<Banner> =
    try {
        supabase.postgrest
            .rpc("list_all_banners", AllBannersParams(adminUid))
            .decodeList<Banner>()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not load the banners."))
    }

suspend fun createBanner(
    adminUid: String,
    title: String,
    subtitle: String,
    imageUrl: String,
    sortOrder: Int = 0,
    isActive: Boolean = true,
    dealId: String = "",
) {
    try {
        supabase.postgrest.rpc(
            "create_banner",
            CreateBannerParams(
                adminId = adminUid,
                title = title,
                subtitle = subtitle,
                imageUrl = imageUrl,
                sortOrder = sortOrder,
                isActive = isActive,
                dealId = dealId,
            ),
        )
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not save the banner."))
    }
}

suspend fun setBannerDeal(adminUid: String, id: String, dealId: String) {
    try {
        supabase.postgrest.rpc(
            "set_banner_deal",
            SetBannerDealParams(adminId = adminUid, id = id, dealId = dealId),
        )
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not link the banner to the deal."))
    }
}

suspend fun setBannerActive(adminUid: String, id: String, isActive: Boolean) {
    try {
        supabase.postgrest.rpc(
            "set_banner_active",
            SetBannerActiveParams(adminId = adminUid, id = id, isActive = isActive),
        )
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not change the banner status."))
    }
}

suspend fun deleteBanner(adminUid: String, id: String) {
    try {
        supabase.postgrest.rpc("delete_banner", DeleteBannerParams(adminId = adminUid, id = id))
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, "Could not delete the banner."))
    }
}

/** Uploads a banner image chosen in the admin form and returns its stable object URL. */
class SupabaseBannerImageUploader {

    suspend fun uploadBannerImage(imageBytes: ByteArray): String {
        val type = validateImageUpload(imageBytes)
        val path = "banner_${getCurrentTimeMillis()}.${type.extension}"
        val bucket = supabase.storage.from(BANNER_IMAGE_BUCKET)
        bucket.upload(path, imageBytes) {
            upsert = true
            contentType = type.contentType
        }
        return bucket.publicUrl(path)
    }
}
