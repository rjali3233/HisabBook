package com.hisabbook.app.ui.customers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CustomerDao
import com.hisabbook.app.data.db.CustomerEntity
import com.hisabbook.app.data.db.LedgerDao
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DatePreset
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.domain.Statement
import com.hisabbook.app.domain.StatementBuilder
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class StatementViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    customerDao: CustomerDao,
    ledgerDao: LedgerDao,
    shopDao: ShopDao
) : ViewModel() {

    private val customerId: Long = savedStateHandle.get<Long>("id") ?: -1L

    val selection = MutableStateFlow(RangeSelection(DatePreset.ThisMonth))

    val customer: StateFlow<CustomerEntity?> = customerDao.observeProfile(customerId)
        .map { it?.customer }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val statement: StateFlow<Statement?> =
        combine(ledgerDao.observeLedger(customerId), selection) { all, sel ->
            val range = sel.resolve(System.currentTimeMillis(), ZoneId.systemDefault())
            StatementBuilder.build(all, range)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val shopName: StateFlow<String> = shopDao.observeShop()
        .map { it?.name.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.Eagerly, "")

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)
}
