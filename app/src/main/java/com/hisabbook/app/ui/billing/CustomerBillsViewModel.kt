package com.hisabbook.app.ui.billing

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.BillDao
import com.hisabbook.app.data.db.SaleSummary
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class CustomerBillsViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    billDao: BillDao
) : ViewModel() {
    private val customerId: Long = savedStateHandle.get<Long>("id") ?: -1L

    /** Null until the first read finishes. Newest bill first, including fully paid and reversed bills. */
    val bills: StateFlow<List<SaleSummary>?> = billDao.observeForCustomer(customerId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
