package com.nishan.shubhampowerconnect

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Storefront catalog data, loaded once and kept current with stock changes. */
data class CatalogState(
    val products: List<Product> = emptyList(),
    val brands: List<Brand> = emptyList(),
    val categories: List<Category> = emptyList(),
    val grades: List<Grade> = emptyList(),
    val banners: List<Banner> = emptyList(),
    val deals: List<Deal> = emptyList(),
    val dealProductIds: Set<String> = emptySet(),
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
)

/**
 * Read-side repository for the shop catalog. It exposes one [StateFlow] that
 * screens collect, backed by an in-memory cache and an on-device snapshot.
 *
 * Cache rules:
 * - [refresh] uses the cached data while it is younger than
 *   [CatalogCache.FRESH_MILLIS]. Pass `force = true` to fetch anyway.
 * - A failed fetch keeps the cached data and reports [CatalogState.errorMessage].
 * - [invalidate] marks the cache stale and deletes the saved snapshot; the next
 *   refresh fetches from the server while the current screen keeps its data.
 * - [clear] drops the cached data too, and runs on sign-out.
 */
object CatalogRepository {
    private val _state = MutableStateFlow(CatalogState())
    val state: StateFlow<CatalogState> = _state.asStateFlow()

    private val refreshMutex = Mutex()
    private var storage: CatalogStorage? = null
    private var loadedAtMillis: Long = 0L

    /** Connects the device snapshot slot used by [restore] and [refresh]. */
    fun attach(storage: CatalogStorage) {
        this.storage = storage
    }

    /** Loads the saved snapshot when it is still usable. Returns true on success. */
    fun restore(nowMillis: Long = getCurrentTimeMillis()): Boolean {
        if (loadedAtMillis > 0L) return true
        val raw = runCatching { storage?.read() }.getOrNull() ?: return false
        val snapshot = CatalogCache.decode(raw, nowMillis)
        if (snapshot == null) {
            runCatching { storage?.clear() }
            return false
        }
        loadedAtMillis = snapshot.savedAtMillis
        _state.value = CatalogState(
            products = snapshot.products,
            brands = snapshot.brands,
            categories = snapshot.categories,
            grades = snapshot.grades,
            banners = snapshot.banners,
            deals = snapshot.deals,
            dealProductIds = snapshot.dealProductIds,
            isLoading = false,
        )
        return true
    }

    /** True when the cached data is still inside the fresh window. */
    fun isFresh(nowMillis: Long = getCurrentTimeMillis()): Boolean =
        loadedAtMillis > 0L && CatalogCache.isFresh(loadedAtMillis, nowMillis)

    /**
     * Loads active products, filters, banners and running deals. Skips the
     * network while the cache is fresh unless [force] is true.
     */
    suspend fun refresh(force: Boolean = false, nowMillis: Long = getCurrentTimeMillis()) {
        refreshMutex.withLock {
            if (!force) {
                if (loadedAtMillis == 0L) restore(nowMillis)
                if (isFresh(nowMillis)) return
            }
            _state.update { it.copy(isLoading = true, errorMessage = null) }
            try {
                val products = listProducts().filter { it.isActive }
                val brands = listBrands().filter { it.isActive }
                val categories = listCategories().filter { it.isActive }
                val grades = listGrades().filter { it.isActive }
                val banners = runCatching { listActiveBanners() }.getOrDefault(emptyList())
                val deals = runCatching { listActiveDeals() }.getOrDefault(emptyList())
                val dealProductIds = if (deals.isEmpty()) {
                    emptySet()
                } else {
                    runCatching {
                        deals.flatMap { deal -> listDealProducts(deal.id) }
                            .map { it.id }
                            .toSet()
                    }.getOrDefault(emptySet())
                }
                loadedAtMillis = nowMillis
                _state.update {
                    it.copy(
                        products = products,
                        brands = brands,
                        categories = categories,
                        grades = grades,
                        banners = banners,
                        deals = deals,
                        dealProductIds = dealProductIds,
                        isLoading = false,
                        errorMessage = null,
                    )
                }
                saveSnapshot()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                val error = AppError.from(e, "Could not load products.")
                _state.update {
                    it.copy(
                        isLoading = false,
                        errorMessage = error.message,
                    )
                }
            }
        }
    }

    /** Patches one product's stock when Realtime reports a change. */
    fun applyStockChange(change: StockChange) {
        _state.update { current ->
            current.copy(
                products = current.products.map { product ->
                    if (product.id == change.productId) {
                        product.copy(stockQuantity = change.quantity)
                    } else {
                        product
                    }
                }
            )
        }
        saveSnapshot()
    }

    /** Realtime stock changes for every product. */
    fun inventoryChanges(): kotlinx.coroutines.flow.Flow<StockChange> =
        com.nishan.shubhampowerconnect.inventoryChanges()

    /**
     * Marks the cache stale and deletes the saved snapshot. Called after admin
     * catalog/deal/banner edits so the next refresh reloads from the server.
     */
    fun invalidate() {
        loadedAtMillis = 0L
        runCatching { storage?.clear() }
    }

    /** Drops the in-memory data too. Called on sign-out. */
    fun clear() {
        loadedAtMillis = 0L
        _state.value = CatalogState()
        runCatching { storage?.clear() }
    }

    private fun saveSnapshot() {
        if (loadedAtMillis <= 0L) return
        val current = _state.value
        val raw = CatalogCache.encode(
            CatalogSnapshot(
                savedAtMillis = loadedAtMillis,
                products = current.products,
                brands = current.brands,
                categories = current.categories,
                grades = current.grades,
                banners = current.banners,
                deals = current.deals,
                dealProductIds = current.dealProductIds,
            )
        ) ?: return
        runCatching { storage?.write(raw) }
    }
}
