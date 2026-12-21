package com.hisabbook.app.ui.billing

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.BillDao
import com.hisabbook.app.data.db.SaleDetail
import com.hisabbook.app.data.repo.LedgerActionResult
import com.hisabbook.app.data.repo.LedgerRepository
import com.hisabbook.app.data.repo.ReportsRepository
import com.hisabbook.app.data.db.DateCorrectionResult
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** [loaded] is false until the first database read finishes, so "not found" is never shown while loading. */
data class BillDetailUi(val loaded: Boolean = false, val detail: SaleDetail? = null)

@HiltViewModel
class BillDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    billDao: BillDao,
    private val ledgerRepository: LedgerRepository,
    private val reportsRepository: ReportsRepository
) : ViewModel() {

    private val saleId: Long = savedStateHandle.get<Long>("id") ?: -1L

    val ui: StateFlow<BillDetailUi> = billDao.observeDetail(saleId)
        .map { BillDetailUi(true, it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), BillDetailUi())

    fun reverse(reason: String, onResult: (LedgerActionResult) -> Unit) {
        viewModelScope.launch { onResult(ledgerRepository.reverseSale(saleId, reason)) }
    }

    /** Re-dates this bill (audit row only; amounts, balance and original timestamps are untouched). */
    fun correctDate(day: java.time.LocalDate, reason: String, onResult: (DateCorrectionResult) -> Unit) {
        viewModelScope.launch { onResult(reportsRepository.correctBillDate(saleId, day, reason)) }
    }
}
