package com.nishan.shubhampowerconnect

import io.github.jan.supabase.postgrest.postgrest
import io.github.jan.supabase.postgrest.rpc
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Catalog metadata used by the admin panel (and later by the product form and
 * filters). Rows are never written directly: every mutation goes through an RPC
 * that checks in the database that the caller is an active ADMIN.
 */

@Serializable
data class Brand(
    val id: String,
    val name: String,
    @SerialName("country_of_origin") val countryOfOrigin: String = "",
    @SerialName("is_active") val isActive: Boolean = true,
    val version: Int = 1,
)

@Serializable
data class Category(
    val id: String,
    val name: String,
    @SerialName("is_brand_exclusive") val isBrandExclusive: Boolean = false,
    @SerialName("associated_brand_id") val associatedBrandId: String? = null,
    @SerialName("associated_brand_name") val associatedBrandName: String? = null,
    @SerialName("is_active") val isActive: Boolean = true,
    val version: Int = 1,
)

@Serializable
data class Grade(
    val id: String,
    val name: String,
    @SerialName("is_brand_exclusive") val isBrandExclusive: Boolean = false,
    @SerialName("associated_brand_id") val associatedBrandId: String? = null,
    @SerialName("associated_brand_name") val associatedBrandName: String? = null,
    @SerialName("is_active") val isActive: Boolean = true,
    val version: Int = 1,
)

@Serializable
private data class BrandParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_name") val name: String,
    @SerialName("p_country") val country: String,
)

@Serializable
private data class UpdateBrandParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_id") val id: String,
    @SerialName("p_name") val name: String,
    @SerialName("p_country") val country: String,
    @SerialName("p_expected_version") val expectedVersion: Int,
)

@Serializable
private data class EntryParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_name") val name: String,
    @SerialName("p_is_brand_exclusive") val isBrandExclusive: Boolean,
    @SerialName("p_brand_id") val brandId: String?,
)

@Serializable
private data class UpdateEntryParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_id") val id: String,
    @SerialName("p_name") val name: String,
    @SerialName("p_is_brand_exclusive") val isBrandExclusive: Boolean,
    @SerialName("p_brand_id") val brandId: String?,
    @SerialName("p_expected_version") val expectedVersion: Int,
)

@Serializable
data class Product(
    val id: String,
    val name: String,
    val description: String = "",
    @SerialName("brand_id") val brandId: String = "",
    @SerialName("brand_name") val brandName: String = "",
    @SerialName("category_id") val categoryId: String = "",
    @SerialName("category_name") val categoryName: String = "",
    @SerialName("grade_id") val gradeId: String = "",
    @SerialName("grade_name") val gradeName: String = "",
    val price: Double = 0.0,
    @SerialName("image_url") val imageUrl: String = "",
    @SerialName("is_active") val isActive: Boolean = true,
    @SerialName("stock_quantity") val stockQuantity: Int = 0,
    val version: Int = 1,
)

@Serializable
private data class ProductParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_name") val name: String,
    @SerialName("p_description") val description: String,
    @SerialName("p_brand_id") val brandId: String?,
    @SerialName("p_category_id") val categoryId: String?,
    @SerialName("p_grade_id") val gradeId: String?,
    @SerialName("p_price") val price: Double,
    @SerialName("p_image_url") val imageUrl: String,
    @SerialName("p_stock_quantity") val stockQuantity: Int,
)

@Serializable
private data class UpdateProductParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_id") val id: String,
    @SerialName("p_name") val name: String,
    @SerialName("p_description") val description: String,
    @SerialName("p_brand_id") val brandId: String?,
    @SerialName("p_category_id") val categoryId: String?,
    @SerialName("p_grade_id") val gradeId: String?,
    @SerialName("p_price") val price: Double,
    @SerialName("p_image_url") val imageUrl: String,
    @SerialName("p_expected_version") val expectedVersion: Int,
)

@Serializable
private data class ActiveParams(
    @SerialName("p_admin_id") val adminId: String,
    @SerialName("p_id") val id: String,
    @SerialName("p_is_active") val isActive: Boolean,
)

// Reads ---------------------------------------------------------------------

suspend fun listBrands(): List<Brand> = catalogCall("Could not load brands.") {
    supabase.postgrest.rpc("list_brands").decodeList<Brand>()
}

suspend fun listCategories(): List<Category> = catalogCall("Could not load categories.") {
    supabase.postgrest.rpc("list_categories").decodeList<Category>()
}

suspend fun listGrades(): List<Grade> = catalogCall("Could not load grades.") {
    supabase.postgrest.rpc("list_grades").decodeList<Grade>()
}

suspend fun listProducts(): List<Product> = catalogCall("Could not load products.") {
    supabase.postgrest.rpc("list_products").decodeList<Product>()
}

// Brands --------------------------------------------------------------------

suspend fun createBrand(adminUid: String, name: String, countryOfOrigin: String) {
    catalogCall("Could not save the brand.") {
        supabase.postgrest.rpc(
            "create_brand",
            BrandParams(adminId = adminUid, name = name, country = countryOfOrigin),
        )
    }
}

suspend fun updateBrand(
    adminUid: String,
    id: String,
    name: String,
    countryOfOrigin: String,
    expectedVersion: Int,
) {
    catalogCall("Could not update the brand.") {
        supabase.postgrest.rpc(
            "update_brand",
            UpdateBrandParams(
                adminId = adminUid,
                id = id,
                name = name,
                country = countryOfOrigin,
                expectedVersion = expectedVersion,
            ),
        )
    }
}

suspend fun setBrandActive(adminUid: String, id: String, isActive: Boolean) {
    catalogCall("Could not change the brand status.") {
        supabase.postgrest.rpc(
            "set_brand_active",
            ActiveParams(adminId = adminUid, id = id, isActive = isActive),
        )
    }
}

// Categories ----------------------------------------------------------------

suspend fun createCategory(
    adminUid: String,
    name: String,
    isBrandExclusive: Boolean,
    brandId: String?,
) {
    catalogCall("Could not save the category.") {
        supabase.postgrest.rpc(
            "create_category",
            EntryParams(
                adminId = adminUid,
                name = name,
                isBrandExclusive = isBrandExclusive,
                brandId = brandId,
            ),
        )
    }
}

suspend fun updateCategory(
    adminUid: String,
    id: String,
    name: String,
    isBrandExclusive: Boolean,
    brandId: String?,
    expectedVersion: Int,
) {
    catalogCall("Could not update the category.") {
        supabase.postgrest.rpc(
            "update_category",
            UpdateEntryParams(
                adminId = adminUid,
                id = id,
                name = name,
                isBrandExclusive = isBrandExclusive,
                brandId = brandId,
                expectedVersion = expectedVersion,
            ),
        )
    }
}

suspend fun setCategoryActive(adminUid: String, id: String, isActive: Boolean) {
    catalogCall("Could not change the category status.") {
        supabase.postgrest.rpc(
            "set_category_active",
            ActiveParams(adminId = adminUid, id = id, isActive = isActive),
        )
    }
}

// Grades --------------------------------------------------------------------

suspend fun createGrade(
    adminUid: String,
    name: String,
    isBrandExclusive: Boolean,
    brandId: String?,
) {
    catalogCall("Could not save the grade.") {
        supabase.postgrest.rpc(
            "create_grade",
            EntryParams(
                adminId = adminUid,
                name = name,
                isBrandExclusive = isBrandExclusive,
                brandId = brandId,
            ),
        )
    }
}

suspend fun updateGrade(
    adminUid: String,
    id: String,
    name: String,
    isBrandExclusive: Boolean,
    brandId: String?,
    expectedVersion: Int,
) {
    catalogCall("Could not update the grade.") {
        supabase.postgrest.rpc(
            "update_grade",
            UpdateEntryParams(
                adminId = adminUid,
                id = id,
                name = name,
                isBrandExclusive = isBrandExclusive,
                brandId = brandId,
                expectedVersion = expectedVersion,
            ),
        )
    }
}

suspend fun setGradeActive(adminUid: String, id: String, isActive: Boolean) {
    catalogCall("Could not change the grade status.") {
        supabase.postgrest.rpc(
            "set_grade_active",
            ActiveParams(adminId = adminUid, id = id, isActive = isActive),
        )
    }
}

// Products ------------------------------------------------------------------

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
) {
    catalogCall("Could not save the product.") {
        supabase.postgrest.rpc(
            "create_product",
            ProductParams(
                adminId = adminUid,
                name = name,
                description = description,
                brandId = brandId,
                categoryId = categoryId,
                gradeId = gradeId,
                price = price,
                imageUrl = imageUrl,
                stockQuantity = stockQuantity,
            ),
        )
    }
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
) {
    catalogCall("Could not update the product.") {
        supabase.postgrest.rpc(
            "update_product",
            UpdateProductParams(
                adminId = adminUid,
                id = id,
                name = name,
                description = description,
                brandId = brandId,
                categoryId = categoryId,
                gradeId = gradeId,
                price = price,
                imageUrl = imageUrl,
                expectedVersion = expectedVersion,
            ),
        )
    }
}

suspend fun setProductActive(adminUid: String, id: String, isActive: Boolean) {
    catalogCall("Could not change the product status.") {
        supabase.postgrest.rpc(
            "set_product_active",
            ActiveParams(adminId = adminUid, id = id, isActive = isActive),
        )
    }
}

/** Runs an RPC and turns database/PostgREST errors into a message the UI can show. */
private suspend fun <T> catalogCall(fallback: String, block: suspend () -> T): T =
    try {
        block()
    } catch (e: Exception) {
        throw IllegalStateException(readableError(e, fallback))
    }
