package com.hisabbook.app.ui.products

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.PriceHistoryRow
import com.hisabbook.app.data.db.ProductDao
import com.hisabbook.app.data.db.ProductDeleteResult
import com.hisabbook.app.data.db.ProductSummary
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.files.ProductImageStore
import com.hisabbook.app.domain.Currency
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class ProductDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val dao: ProductDao,
    private val imageStore: ProductImageStore,
    shopDao: ShopDao
) : ViewModel() {

    val productId: Long = savedStateHandle.get<Long>("id") ?: -1L

    val product: StateFlow<ProductSummary?> = dao.observeProduct(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val history: StateFlow<List<PriceHistoryRow>> = dao.observePriceHistory(productId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    private val _deleted = MutableStateFlow(false)
    val deleted: StateFlow<Boolean> = _deleted.asStateFlow()

    /** True after a delete was refused because the product has sales or stock history. */
    private val _deleteBlocked = MutableStateFlow(false)
    val deleteBlocked: StateFlow<Boolean> = _deleteBlocked.asStateFlow()

    fun setArchived(archived: Boolean) {
        viewModelScope.launch { dao.setArchived(productId, archived, System.currentTimeMillis()) }
    }

    fun delete() {
        viewModelScope.launch {
            when (val result = dao.delete(productId)) {
                is ProductDeleteResult.Deleted -> {
                    imageStore.delete(result.imageName)
                    _deleted.value = true
                }
                ProductDeleteResult.InUse -> _deleteBlocked.value = true
                ProductDeleteResult.NotFound -> _deleted.value = true
            }
        }
    }

    fun dismissDeleteBlocked() {
        _deleteBlocked.value = false
    }
}
