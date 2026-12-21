package com.hisabbook.app.ui.customers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CustomerDao
import com.hisabbook.app.data.db.CustomerDeleteResult
import com.hisabbook.app.data.db.CustomerProfile
import com.hisabbook.app.data.db.LedgerDao
import com.hisabbook.app.data.db.LedgerRow
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.repo.LedgerActionResult
import com.hisabbook.app.data.repo.LedgerRepository
import com.hisabbook.app.data.repo.ReportsRepository
import com.hisabbook.app.data.db.DateCorrectionResult
import com.hisabbook.app.domain.AdjustmentDirection
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.LedgerFilter
import com.hisabbook.app.domain.LedgerMath
import com.hisabbook.app.domain.RangeSelection
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class CustomerProfileViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val dao: CustomerDao,
    ledgerDao: LedgerDao,
    private val ledgerRepository: LedgerRepository,
    private val reportsRepository: ReportsRepository,
    shopDao: ShopDao
) : ViewModel() {

    val customerId: Long = savedStateHandle.get<Long>("id") ?: -1L

    val profile: StateFlow<CustomerProfile?> = dao.observeProfile(customerId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val filter = MutableStateFlow(LedgerFilter.All)
    val selection = MutableStateFlow(RangeSelection())

    /** Newest first. Each row's balance is the true balance even when a filter or date range hides other rows. */
    val ledger: StateFlow<List<LedgerRow>> =
        combine(ledgerDao.observeLedger(customerId), filter, selection) { all, f, sel ->
            val range = sel.resolve(System.currentTimeMillis(), ZoneId.systemDefault())
            LedgerMath.view(all, f, range)
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    /** Archiving keeps all history; customers with financial records are never deleted. */
    fun setArchived(archived: Boolean) {
        viewModelScope.launch { dao.setArchived(customerId, archived, System.currentTimeMillis()) }
    }

    /**
     * Permanent delete only for a customer with no financial history (checked inside one transaction). Otherwise the
     * screen explains why and offers to archive instead.
     */
    fun delete(onResult: (CustomerDeleteResult) -> Unit) {
        viewModelScope.launch {
            val result = try {
                dao.deleteIfUnused(customerId)
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                CustomerDeleteResult.Failed
            }
            onResult(result)
        }
    }

    fun adjust(
        amountText: String,
        direction: AdjustmentDirection,
        note: String,
        requestId: String,
        onResult: (LedgerActionResult) -> Unit
    ) {
        viewModelScope.launch { onResult(ledgerRepository.adjust(customerId, amountText, direction, note, requestId)) }
    }

    fun reverse(entryId: Long, reason: String, onResult: (LedgerActionResult) -> Unit) {
        viewModelScope.launch { onResult(ledgerRepository.reverseEntry(entryId, reason)) }
    }

    /** Re-dates one ledger entry (a credit sale through its bill). Amounts and balances never change. */
    fun correctDate(row: LedgerRow, newDate: java.time.LocalDate, reason: String, onResult: (DateCorrectionResult) -> Unit) {
        viewModelScope.launch {
            onResult(
                reportsRepository.correctLedgerEntryDate(row.entry.id, row.entry.type, row.entry.saleId, newDate, reason)
            )
        }
    }
}
