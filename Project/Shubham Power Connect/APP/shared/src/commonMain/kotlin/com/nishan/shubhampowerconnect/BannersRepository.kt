package com.nishan.shubhampowerconnect

/** Repository for promo banners shown on the home screen. */
object BannersRepository {
    suspend fun listActiveBanners(): AppResult<List<Banner>> =
        appResultOf("Could not load the banners.") {
            com.nishan.shubhampowerconnect.listActiveBanners()
        }

    suspend fun listAllBanners(adminUid: String): AppResult<List<Banner>> =
        appResultOf("Could not load the banners.") {
            com.nishan.shubhampowerconnect.listAllBanners(adminUid)
        }

    suspend fun createBanner(
        adminUid: String,
        title: String,
        subtitle: String,
        imageUrl: String,
        sortOrder: Int = 0,
        isActive: Boolean = true,
        dealId: String = "",
    ): AppResult<Unit> = mutate("Could not save the banner.") {
        com.nishan.shubhampowerconnect.createBanner(
            adminUid = adminUid,
            title = title,
            subtitle = subtitle,
            imageUrl = imageUrl,
            sortOrder = sortOrder,
            isActive = isActive,
            dealId = dealId,
        )
    }

    suspend fun setBannerDeal(
        adminUid: String,
        id: String,
        dealId: String,
    ): AppResult<Unit> = mutate("Could not link the deal.") {
        com.nishan.shubhampowerconnect.setBannerDeal(adminUid, id, dealId)
    }

    suspend fun setBannerActive(
        adminUid: String,
        id: String,
        isActive: Boolean,
    ): AppResult<Unit> = mutate("Could not change the banner status.") {
        com.nishan.shubhampowerconnect.setBannerActive(adminUid, id, isActive)
    }

    suspend fun deleteBanner(adminUid: String, id: String): AppResult<Unit> =
        mutate("Could not delete the banner.") {
            com.nishan.shubhampowerconnect.deleteBanner(adminUid, id)
        }

    suspend fun uploadBannerImage(imageBytes: ByteArray): AppResult<String> =
        appResultOf("Could not upload the banner picture.") {
            SupabaseBannerImageUploader().uploadBannerImage(imageBytes)
        }

    private suspend fun mutate(
        fallback: String,
        block: suspend () -> Unit,
    ): AppResult<Unit> = appResultOf(fallback) {
        block()
        CatalogRepository.invalidate()
    }
}
