package com.hisabbook.app.ui.home

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CustomerDao
import com.hisabbook.app.data.db.CustomerFilter
import com.hisabbook.app.data.db.CustomerSort
import com.hisabbook.app.data.db.CustomerSummary
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.repo.DashboardData
import com.hisabbook.app.data.repo.ReportsRepository
import com.hisabbook.app.domain.Currency
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** [loaded] is false until the first database read finishes, so empty states never flash while loading. */
data class HomeUi(val loaded: Boolean = false, val data: DashboardData? = null)

@HiltViewModel
class HomeViewModel @Inject constructor(
    repository: ReportsRepository,
    shopDao: ShopDao,
    private val customerDao: CustomerDao
) : ViewModel() {

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    /** Re-emits after every saved bill, payment, stock change or date correction, and at midnight. */
    val ui: StateFlow<HomeUi> = repository.observeDashboard()
        .map { HomeUi(loaded = true, data = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HomeUi())

    /** Customers who owe money, for the "Receive payment" picker. */
    fun owingCustomers(query: String): Flow<List<CustomerSummary>> =
        customerDao.observeList(query, CustomerFilter.Outstanding, CustomerSort.Balance)
}
