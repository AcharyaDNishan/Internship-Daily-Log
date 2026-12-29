package com.nishan.shubhampowerconnect

/**
 * Repository for admin catalog work: raw lists (including hidden rows) and the
 * brand, category, grade, product and stock mutations. Server-side admin
 * checks stay in the RPCs behind [CatalogApi].
 *
 * Every method returns an [AppResult]. Every successful mutation calls
 * [CatalogRepository.invalidate] so the storefront cache reloads on the next
 * refresh.
 */
object CatalogAdminRepository {
    suspend fun uploadProductImage(
        productName: String,
        imageBytes: ByteArray,
    ): AppResult<String> = appResultOf("Could not upload the product picture.") {
        SupabaseProductImageUploader().uploadProductImage(productName, imageBytes)
    }

    suspend fun listBrands(): AppResult<List<Brand>> =
        appResultOf("Could not load brands.") { com.nishan.shubhampowerconnect.listBrands() }

    suspend fun listCategories(): AppResult<List<Category>> =
        appResultOf("Could not load categories.") {
            com.nishan.shubhampowerconnect.listCategories()
        }

    suspend fun listGrades(): AppResult<List<Grade>> =
        appResultOf("Could not load grades.") { com.nishan.shubhampowerconnect.listGrades() }

    suspend fun listProducts(): AppResult<List<Product>> =
        appResultOf("Could not load products.") { com.nishan.shubhampowerconnect.listProducts() }

    suspend fun createBrand(
        adminUid: String,
        name: String,
        countryOfOrigin: String,
    ): AppResult<Unit> = mutate("Could not save the brand.") {
        com.nishan.shubhampowerconnect.createBrand(adminUid, name, countryOfOrigin)
    }

    suspend fun updateBrand(
        adminUid: String,
        id: String,
        name: String,
        countryOfOrigin: String,
        expectedVersion: Int,
    ): AppResult<Unit> = mutate("Could not update the brand.") {
        com.nishan.shubhampowerconnect.updateBrand(
            adminUid, id, name, countryOfOrigin, expectedVersion,
        )
    }

    suspend fun setBrandActive(
        adminUid: String,
        id: String,
        isActive: Boolean,
    ): AppResult<Unit> = mutate("Could not change the brand status.") {
        com.nishan.shubhampowerconnect.setBrandActive(adminUid, id, isActive)
    }

    suspend fun createCategory(
        adminUid: String,
        name: String,
        isBrandExclusive: Boolean,
        brandId: String?,
    ): AppResult<Unit> = mutate("Could not save the category.") {
        com.nishan.shubhampowerconnect.createCategory(
            adminUid, name, isBrandExclusive, brandId,
        )
    }

    suspend fun updateCategory(
        adminUid: String,
        id: String,
        name: String,
        isBrandExclusive: Boolean,
        brandId: String?,
        expectedVersion: Int,
    ): AppResult<Unit> = mutate("Could not update the category.") {
        com.nishan.shubhampowerconnect.updateCategory(
            adminUid, id, name, isBrandExclusive, brandId, expectedVersion,
        )
    }

    suspend fun setCategoryActive(
        adminUid: String,
        id: String,
        isActive: Boolean,
    ): AppResult<Unit> = mutate("Could not change the category status.") {
        com.nishan.shubhampowerconnect.setCategoryActive(adminUid, id, isActive)
    }

    suspend fun createGrade(
        adminUid: String,
        name: String,
        isBrandExclusive: Boolean,
        brandId: String?,
    ): AppResult<Unit> = mutate("Could not save the grade.") {
        com.nishan.shubhampowerconnect.createGrade(
            adminUid, name, isBrandExclusive, brandId,
        )
    }

    suspend fun updateGrade(
        adminUid: String,
        id: String,
        name: String,
        isBrandExclusive: Boolean,
        brandId: String?,
        expectedVersion: Int,
    ): AppResult<Unit> = mutate("Could not update the grade.") {
        com.nishan.shubhampowerconnect.updateGrade(
            adminUid, id, name, isBrandExclusive, brandId, expectedVersion,
        )
    }

    suspend fun setGradeActive(
        adminUid: String,
        id: String,
        isActive: Boolean,
    ): AppResult<Unit> = mutate("Could not change the grade status.") {
        com.nishan.shubhampowerconnect.setGradeActive(adminUid, id, isActive)
    }

    suspend fun createProduct(
        adminUid: String,
        name: String,
        description: String,
        brandId: String?,
        categoryId: String?,
        gradeId: String?,
        price: Double,
        imageUrl: String,
        stockQuantity: Int,
    ): AppResult<Unit> = mutate("Could not save the product.") {
        com.nishan.shubhampowerconnect.createProduct(
            adminUid = adminUid,
            name = name,
            description = description,
            brandId = brandId,
            categoryId = categoryId,
            gradeId = gradeId,
            price = price,
            imageUrl = imageUrl,
            stockQuantity = stockQuantity,
        )
    }

    suspend fun updateProduct(
        adminUid: String,
        id: String,
        name: String,
        description: String,
        brandId: String?,
        categoryId: String?,
        gradeId: String?,
        price: Double,
        imageUrl: String,
        expectedVersion: Int,
    ): AppResult<Unit> = mutate("Could not update the product.") {
        com.nishan.shubhampowerconnect.updateProduct(
            adminUid = adminUid,
            id = id,
            name = name,
            description = description,
            brandId = brandId,
            categoryId = categoryId,
            gradeId = gradeId,
            price = price,
            imageUrl = imageUrl,
            expectedVersion = expectedVersion,
        )
    }

    suspend fun setProductActive(
        adminUid: String,
        id: String,
        isActive: Boolean,
    ): AppResult<Unit> = mutate("Could not change the product status.") {
        com.nishan.shubhampowerconnect.setProductActive(adminUid, id, isActive)
    }

    suspend fun setStock(
        adminUid: String,
        productId: String,
        quantity: Int,
    ): AppResult<Unit> = mutate("Could not update the stock.") {
        com.nishan.shubhampowerconnect.setStock(adminUid, productId, quantity)
    }

    private suspend fun mutate(
        fallback: String,
        block: suspend () -> Unit,
    ): AppResult<Unit> = appResultOf(fallback) {
        block()
        CatalogRepository.invalidate()
    }
}
