package com.nishan.shubhampowerconnect

/** Repository for deal pricing and admin deal management. */
object DealsRepository {
    suspend fun listActiveDeals(): AppResult<List<Deal>> =
        appResultOf("Could not load the deals.") {
            com.nishan.shubhampowerconnect.listActiveDeals()
        }

    suspend fun getProductPrice(productId: String): AppResult<ProductPrice?> =
        appResultOf("Could not load the price.") {
            com.nishan.shubhampowerconnect.getProductPrice(productId)
        }

    suspend fun getDeal(dealId: String): AppResult<Deal?> =
        appResultOf("Could not load the deal.") {
            com.nishan.shubhampowerconnect.getDeal(dealId)
        }

    suspend fun listAllDeals(adminUid: String): AppResult<List<Deal>> =
        appResultOf("Could not load the deals.") {
            com.nishan.shubhampowerconnect.listAllDeals(adminUid)
        }

    suspend fun listDealProducts(dealId: String): AppResult<List<Product>> =
        appResultOf("Could not load the deal items.") {
            com.nishan.shubhampowerconnect.listDealProducts(dealId)
        }

    suspend fun createDeal(
        adminUid: String,
        title: String,
        scope: String,
        discountType: String,
        discountValue: Double,
        startsAt: Long,
        endsAt: Long,
        productIds: List<String> = emptyList(),
        categoryIds: List<String> = emptyList(),
    ): AppResult<Unit> = mutate("Could not save the deal.") {
        com.nishan.shubhampowerconnect.createDeal(
            adminUid = adminUid,
            title = title,
            scope = scope,
            discountType = discountType,
            discountValue = discountValue,
            startsAt = startsAt,
            endsAt = endsAt,
            productIds = productIds,
            categoryIds = categoryIds,
        )
    }

    suspend fun setDealActive(
        adminUid: String,
        id: String,
        isActive: Boolean,
    ): AppResult<Unit> = mutate("Could not change the deal status.") {
        com.nishan.shubhampowerconnect.setDealActive(adminUid, id, isActive)
    }

    suspend fun deleteDeal(adminUid: String, id: String): AppResult<Unit> =
        mutate("Could not delete the deal.") {
            com.nishan.shubhampowerconnect.deleteDeal(adminUid, id)
        }

    private suspend fun mutate(
        fallback: String,
        block: suspend () -> Unit,
    ): AppResult<Unit> = appResultOf(fallback) {
        block()
        CatalogRepository.invalidate()
    }
}
