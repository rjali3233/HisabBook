package com.hisabbook.app.ui.products

import android.net.Uri
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.BuiltInUnits
import com.hisabbook.app.data.db.CategoryDao
import com.hisabbook.app.data.db.CategoryEntity
import com.hisabbook.app.data.db.CategoryResult
import com.hisabbook.app.data.db.CustomUnitResult
import com.hisabbook.app.data.db.ProductDao
import com.hisabbook.app.data.db.ProductEntity
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.db.UnitDao
import com.hisabbook.app.data.db.UnitDimension
import com.hisabbook.app.data.db.UnitEntity
import com.hisabbook.app.data.files.ProductImageStore
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.CustomUnitDefinition
import com.hisabbook.app.domain.OptionalAmount
import com.hisabbook.app.domain.ProductValidation
import com.hisabbook.app.domain.Quantity
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProductFormState(
    val isEdit: Boolean = false,
    val loading: Boolean = false,
    val name: String = "",
    val categoryId: Long? = null,
    val unitId: Long? = null,
    val selling: String = "",
    val purchase: String = "",
    val trackStock: Boolean = false,
    val minStock: String = "",
    val barcode: String = "",
    val imageName: String? = null,
    /** Unit the product had when the form opened (edit mode); used to warn that the price meaning changes. */
    val originalUnitId: Long? = null,
    val nameError: Boolean = false,
    val unitError: Boolean = false,
    val sellingError: Boolean = false,
    val purchaseError: Boolean = false,
    val minStockError: Boolean = false,
    val barcodeDuplicate: Boolean = false,
    val imageError: Boolean = false,
    val saving: Boolean = false,
    val saveError: Boolean = false,
    val saved: Boolean = false
)

@HiltViewModel
class ProductFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val dao: ProductDao,
    private val unitDao: UnitDao,
    private val categoryDao: CategoryDao,
    private val imageStore: ProductImageStore,
    shopDao: ShopDao
) : ViewModel() {

    private val productId: Long = savedStateHandle.get<Long>("id") ?: -1L
    private var original: ProductEntity? = null

    /** Photos copied into app storage during this form session and not (yet) saved on a product. */
    private val pendingImages = mutableSetOf<String>()

    private val _state = MutableStateFlow(ProductFormState(isEdit = productId > 0, loading = true))
    val state: StateFlow<ProductFormState> = _state.asStateFlow()

    val units: StateFlow<List<UnitEntity>> = unitDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val categories: StateFlow<List<CategoryEntity>> = categoryDao.observeAll()
        .map { list -> list.map { it.category } }
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    init {
        viewModelScope.launch {
            if (productId > 0) {
                val summary = dao.get(productId)
                original = summary?.product
                _state.update {
                    val p = summary?.product
                    if (p == null) it.copy(loading = false)
                    else it.copy(
                        loading = false,
                        name = p.name,
                        categoryId = p.categoryId,
                        unitId = p.unitId,
                        originalUnitId = p.unitId,
                        selling = minorToInput(p.sellingPriceMinor),
                        purchase = p.purchasePriceMinor?.let { m -> minorToInput(m) }.orEmpty(),
                        trackStock = p.trackStock,
                        minStock = if (p.minStockMilli > 0) Quantity.formatMilli(p.minStockMilli) else "",
                        barcode = p.barcode.orEmpty(),
                        imageName = p.imageName
                    )
                }
            } else {
                val default = unitDao.all().firstOrNull { it.code == BuiltInUnits.DEFAULT_CODE }
                _state.update { it.copy(loading = false, unitId = default?.id) }
            }
        }
    }

    fun onName(v: String) = _state.update { it.copy(name = v.take(ProductValidation.MAX_PRODUCT_NAME), nameError = false) }
    fun onCategory(id: Long?) = _state.update { it.copy(categoryId = id) }
    fun onUnit(unit: UnitEntity) = _state.update { it.copy(unitId = unit.id, unitError = false) }
    fun onSelling(v: String) = _state.update { it.copy(selling = v, sellingError = false) }
    fun onPurchase(v: String) = _state.update { it.copy(purchase = v, purchaseError = false) }
    fun onTrackStock(v: Boolean) = _state.update { it.copy(trackStock = v, minStockError = false) }
    fun onMinStock(v: String) = _state.update { it.copy(minStock = v.take(16), minStockError = false) }
    fun onBarcode(v: String) = _state.update { it.copy(barcode = v.take(ProductValidation.MAX_BARCODE), barcodeDuplicate = false) }

    fun onImagePicked(uri: Uri) {
        viewModelScope.launch {
            val name = imageStore.import(uri)
            if (name == null) {
                _state.update { it.copy(imageError = true) }
                return@launch
            }
            // A photo picked earlier in this session but never saved is no longer needed.
            val previous = _state.value.imageName
            if (previous != null && previous in pendingImages) {
                pendingImages -= previous
                imageStore.delete(previous)
            }
            pendingImages += name
            _state.update { it.copy(imageName = name, imageError = false) }
        }
    }

    fun onImageRemoved() {
        val previous = _state.value.imageName
        if (previous != null && previous in pendingImages) {
            pendingImages -= previous
            viewModelScope.launch { imageStore.delete(previous) }
        }
        _state.update { it.copy(imageName = null, imageError = false) }
    }

    /**
     * [reference] and [amountRaw] are the optional definition "1 <name> = <amount> <reference>". Without a
     * reference the unit is a plain packaging-style unit that never converts.
     */
    suspend fun createCustomUnit(
        name: String,
        symbol: String,
        reference: UnitEntity?,
        amountRaw: String
    ): CustomUnitResult {
        if (!ProductValidation.isValidUnitName(name) || !ProductValidation.isValidUnitSymbol(symbol)) {
            return CustomUnitResult.Invalid
        }
        val derived = if (reference == null) null else {
            val amount = Quantity.parseMilli(amountRaw) ?: return CustomUnitResult.InvalidConversion
            CustomUnitDefinition.derive(reference, amount) ?: return CustomUnitResult.InvalidConversion
        }
        val id = unitDao.insertCustom(
            ProductValidation.cleanName(name),
            ProductValidation.cleanUnitSymbol(symbol),
            System.currentTimeMillis(),
            derived?.dimension ?: UnitDimension.OTHER,
            derived?.toBase ?: 1L
        ) ?: return CustomUnitResult.Duplicate
        _state.update { it.copy(unitId = id, unitError = false) }
        return CustomUnitResult.Created
    }

    suspend fun createCategory(name: String): CategoryResult {
        if (!ProductValidation.isValidCategoryName(name)) return CategoryResult.Invalid
        val id = categoryDao.insert(ProductValidation.cleanName(name), System.currentTimeMillis())
            ?: return CategoryResult.Duplicate
        _state.update { it.copy(categoryId = id) }
        return CategoryResult.Ok
    }

    fun save() {
        val s = _state.value
        if (s.saving || s.loading) return

        val nameOk = ProductValidation.isValidProductName(s.name)
        val unitId = s.unitId
        val selling = ProductValidation.parseSellingPrice(s.selling)
        val purchase = ProductValidation.parseOptionalAmount(s.purchase)
        val minParsed = Quantity.parseMilli(s.minStock.ifBlank { "0" })
        val minOk = !s.trackStock || minParsed != null

        if (!nameOk || unitId == null || selling == null || purchase is OptionalAmount.Invalid || !minOk) {
            _state.update {
                it.copy(
                    nameError = !nameOk,
                    unitError = unitId == null,
                    sellingError = selling == null,
                    purchaseError = purchase is OptionalAmount.Invalid,
                    minStockError = !minOk
                )
            }
            return
        }

        _state.update { it.copy(saving = true, saveError = false) }
        viewModelScope.launch {
            try {
                val barcode = ProductValidation.normalizeBarcode(s.barcode)
                if (barcode != null && dao.barcodeExists(barcode, if (s.isEdit) productId else -1L)) {
                    _state.update { it.copy(saving = false, barcodeDuplicate = true) }
                    return@launch
                }
                val now = System.currentTimeMillis()
                val old = original
                val product = ProductEntity(
                    id = if (s.isEdit) productId else 0,
                    name = ProductValidation.cleanName(s.name),
                    categoryId = s.categoryId,
                    unitId = unitId,
                    purchasePriceMinor = (purchase as? OptionalAmount.Value)?.minor,
                    sellingPriceMinor = selling,
                    trackStock = s.trackStock,
                    minStockMilli = minParsed ?: 0L,
                    barcode = barcode,
                    imageName = s.imageName,
                    archived = old?.archived ?: false,
                    createdAt = old?.createdAt ?: now,
                    updatedAt = now
                )
                if (s.isEdit) dao.update(product) else dao.insert(product)

                // The product is saved: keep its photo, discard every other photo this session created,
                // and remove the photo it used to have if it was replaced or removed.
                s.imageName?.let { pendingImages.remove(it) }
                pendingImages.toList().forEach { imageStore.delete(it) }
                pendingImages.clear()
                if (old?.imageName != null && old.imageName != s.imageName) imageStore.delete(old.imageName)

                _state.update { it.copy(saving = false, saved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(saving = false, saveError = true) }
            }
        }
    }

    override fun onCleared() {
        // Leaving the form without saving: remove photos that were copied but never attached to a product.
        if (!_state.value.saved) {
            val leftovers = pendingImages.toList()
            pendingImages.clear()
            leftovers.forEach { imageStore.deleteNow(it) }
        }
        super.onCleared()
    }

    private fun minorToInput(minor: Long): String {
        val whole = minor / 100
        val frac = minor % 100
        return if (frac == 0L) whole.toString() else "$whole.${frac.toString().padStart(2, '0')}"
    }
}
