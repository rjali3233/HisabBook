package com.hisabbook.app.ui.customers

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CustomerDao
import com.hisabbook.app.data.db.CustomerFilter
import com.hisabbook.app.data.db.CustomerSort
import com.hisabbook.app.data.db.CustomerSummary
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

sealed interface CustomersUiState {
    data object Loading : CustomersUiState
    data class Loaded(val items: List<CustomerSummary>) : CustomersUiState
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class CustomersViewModel @Inject constructor(
    private val dao: CustomerDao,
    shopDao: ShopDao
) : ViewModel() {

    /** Archiving keeps all history (same call the profile screen uses). Deleting stays on the profile, where the safe-delete check lives. */
    fun setArchived(customerId: Long, archived: Boolean) {
        viewModelScope.launch { dao.setArchived(customerId, archived, System.currentTimeMillis()) }
    }

    val query = MutableStateFlow("")
    val filter = MutableStateFlow(CustomerFilter.All)
    val sort = MutableStateFlow(CustomerSort.Name)

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    val uiState: StateFlow<CustomersUiState> =
        combine(query.debounce(150), filter, sort) { q, f, s -> Triple(q, f, s) }
            .flatMapLatest { (q, f, s) -> dao.observeList(q, f, s) }
            .map<List<CustomerSummary>, CustomersUiState> { CustomersUiState.Loaded(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), CustomersUiState.Loading)
}
