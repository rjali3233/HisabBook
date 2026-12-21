package com.hisabbook.app.ui.inventory

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.AddStockResult
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.db.StockDao
import com.hisabbook.app.data.db.StockItem
import com.hisabbook.app.data.db.StockMovementRow
import com.hisabbook.app.data.db.UnitDao
import com.hisabbook.app.data.db.UnitEntity
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.Quantity
import com.hisabbook.app.domain.StockMath
import com.hisabbook.app.domain.StockMovementType
import com.hisabbook.app.domain.StockPlan
import com.hisabbook.app.domain.StockStatus
import com.hisabbook.app.domain.UnitMath
import com.hisabbook.app.domain.Valuation
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class StockFilter { All, Low, Out }

sealed interface InventoryUiState {
    data object Loading : InventoryUiState
    data class Loaded(
        val items: List<StockItem>,
        val totalCount: Int,
        val lowCount: Int,
        val outCount: Int,
        val valuation: Valuation
    ) : InventoryUiState
}

@HiltViewModel
class InventoryViewModel @Inject constructor(
    private val dao: StockDao,
    shopDao: ShopDao
) : ViewModel() {

    val query = MutableStateFlow("")
    val filter = MutableStateFlow(StockFilter.All)

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    val allowNegative: StateFlow<Boolean> = dao.observeAllowNegative()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    /** Counts and valuation always cover every tracked product; only the list follows the search and filter. */
    val uiState: StateFlow<InventoryUiState> = combine(dao.observeItems(), query, filter) { all, q, f ->
        val needle = q.trim()
        val shown = all.filter { item ->
            (needle.isEmpty() || item.product.name.contains(needle, ignoreCase = true) ||
                item.product.barcode?.contains(needle) == true) &&
                when (f) {
                    StockFilter.All -> true
                    StockFilter.Low -> item.status == StockStatus.Low
                    StockFilter.Out -> item.status == StockStatus.Out
                }
        }
        InventoryUiState.Loaded(
            items = shown,
            totalCount = all.size,
            lowCount = all.count { it.status == StockStatus.Low },
            outCount = all.count { it.status == StockStatus.Out },
            valuation = StockMath.valuation(all.map { it.levelMilli to it.product.purchasePriceMinor })
        ) as InventoryUiState
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), InventoryUiState.Loading)

    fun setAllowNegative(allow: Boolean) {
        viewModelScope.launch { dao.setAllowNegative(allow) }
    }
}

@HiltViewModel
class StockMovementsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    dao: StockDao,
    shopDao: ShopDao
) : ViewModel() {

    val productId: Long = savedStateHandle.get<Long>("id") ?: -1L

    /** Null while loading AND when the product is missing or not stock-tracked; see [loaded]. */
    val item: StateFlow<StockItem?> = dao.observeItem(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val movements: StateFlow<List<StockMovementRow>> = dao.observeMovements(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    private val stockDao = dao

    /** Cancels a manual movement with an opposite one (reason required). History and reports refresh from the DB change. */
    fun reverse(movementId: Long, reason: String, onResult: (com.hisabbook.app.data.db.ReverseStockResult) -> Unit) {
        viewModelScope.launch {
            val r = try {
                stockDao.reverseMovement(movementId, reason.trim())
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                null
            }
            if (r != null) onResult(r)
        }
    }
}

enum class StockFormError { Quantity, Unit, Note, Insufficient, Unavailable, Overflow, Generic }

data class StockFormState(
    val loading: Boolean = true,
    val item: StockItem? = null,
    val quantity: String = "",
    val unit: UnitEntity? = null,
    /** Only used by adjustments. */
    val increase: Boolean = true,
    val note: String = "",
    val quantityError: Boolean = false,
    val noteError: Boolean = false,
    val error: StockFormError? = null,
    val saving: Boolean = false,
    val saved: Boolean = false
)

@HiltViewModel
class StockFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val dao: StockDao,
    unitDao: UnitDao
) : ViewModel() {

    private val productId: Long = savedStateHandle.get<Long>("id") ?: -1L

    val type: StockMovementType = savedStateHandle.get<String>("type")
        ?.let { StockMovementType.fromDb(it) }
        ?.takeIf { it.isManual } ?: StockMovementType.STOCK_IN

    private val _state = MutableStateFlow(StockFormState())
    val state: StateFlow<StockFormState> = _state.asStateFlow()

    val allowNegative: StateFlow<Boolean> = dao.observeAllowNegative()
        .stateIn(viewModelScope, SharingStarted.Eagerly, true)

    /** Units the quantity may be entered in: the product's own unit and everything convertible to it. */
    val units: StateFlow<List<UnitEntity>> = combine(unitDao.observeAll(), _state.map { it.item?.unit }) { all, unit ->
        if (unit == null) emptyList() else UnitMath.compatibleUnits(unit, all)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    init {
        viewModelScope.launch {
            val item = dao.item(productId)
            _state.update { it.copy(loading = false, item = item, unit = item?.unit) }
        }
    }

    fun onQuantity(v: String) = _state.update {
        it.copy(quantity = v.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' || ch == '\u066B' }.take(15),
            quantityError = false, error = null)
    }

    fun onUnit(u: UnitEntity) = _state.update { it.copy(unit = u, error = null) }
    fun onIncrease(v: Boolean) = _state.update { it.copy(increase = v, error = null) }
    fun onNote(v: String) = _state.update { it.copy(note = v.take(200), noteError = false, error = null) }

    fun save() {
        val s = _state.value
        val item = s.item ?: return
        val unit = s.unit ?: return
        if (s.saving || s.saved) return
        val qty = Quantity.parseMilli(s.quantity)
        if (qty == null || qty <= 0) {
            _state.update { it.copy(quantityError = true) }
            return
        }
        if (type == StockMovementType.ADJUSTMENT && s.note.isBlank()) {
            _state.update { it.copy(noteError = true) }
            return
        }
        _state.update { it.copy(saving = true, error = null) }
        viewModelScope.launch {
            val r = runCatching {
                dao.addManual(
                    productId = item.product.id, type = type, increase = s.increase, qtyMilli = qty, qtyUnit = unit,
                    note = s.note, movementTime = System.currentTimeMillis()
                )
            }.getOrNull()
            _state.update {
                when (r) {
                    is AddStockResult.Saved -> it.copy(saving = false, saved = true)
                    is AddStockResult.Refused -> it.copy(saving = false, error = r.plan.toError())
                    AddStockResult.ProductUnavailable -> it.copy(saving = false, error = StockFormError.Unavailable)
                    null -> it.copy(saving = false, error = StockFormError.Generic)
                }
            }
        }
    }

    private fun StockPlan.toError(): StockFormError = when (this) {
        StockPlan.InvalidQuantity -> StockFormError.Quantity
        StockPlan.IncompatibleUnits -> StockFormError.Unit
        StockPlan.NoteRequired -> StockFormError.Note
        is StockPlan.InsufficientStock -> StockFormError.Insufficient
        StockPlan.Overflow -> StockFormError.Overflow
        StockPlan.NotManualType, is StockPlan.Ok -> StockFormError.Generic
    }
}
