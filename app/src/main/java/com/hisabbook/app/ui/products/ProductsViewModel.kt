package com.hisabbook.app.ui.products

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CategoryDao
import com.hisabbook.app.data.db.CategoryWithCount
import com.hisabbook.app.data.db.ProductDao
import com.hisabbook.app.data.db.ProductSummary
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.domain.Currency
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface ProductsUiState {
    data object Loading : ProductsUiState
    data class Loaded(val items: List<ProductSummary>) : ProductsUiState
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class ProductsViewModel @Inject constructor(
    private val dao: ProductDao,
    categoryDao: CategoryDao,
    shopDao: ShopDao
) : ViewModel() {

    val query = MutableStateFlow("")
    val categoryId = MutableStateFlow<Long?>(null)
    val archived = MutableStateFlow(false)

    val categories: StateFlow<List<CategoryWithCount>> = categoryDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    val uiState: StateFlow<ProductsUiState> =
        combine(query.debounce(150), categoryId, archived) { q, c, a -> Triple(q, c, a) }
            .flatMapLatest { (q, c, a) -> dao.observeList(q, c, a) }
            .map<List<ProductSummary>, ProductsUiState> { ProductsUiState.Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProductsUiState.Loading)

    /** Archiving keeps price history and every bill; deleting stays on the detail screen where its safety check lives. */
    fun setArchived(productId: Long, archived: Boolean) {
        viewModelScope.launch { dao.setArchived(productId, archived, System.currentTimeMillis()) }
    }

    fun showAll() {
        categoryId.value = null
        archived.value = false
    }

    fun showCategory(id: Long) {
        categoryId.value = id
        archived.value = false
    }

    fun showArchived() {
        categoryId.value = null
        archived.value = true
    }
}
