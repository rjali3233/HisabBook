package com.hisabbook.app.ui.customers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CustomerDao
import com.hisabbook.app.data.db.CustomerProfile
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.repo.LedgerRepository
import com.hisabbook.app.data.repo.PaymentOutcome
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.HistoricalRules
import com.hisabbook.app.domain.LedgerProblem
import com.hisabbook.app.domain.PaymentRules
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PaymentFormState(
    val amount: String = "",
    val note: String = "",
    val amountInvalid: Boolean = false,
    val amountTooLarge: Boolean = false,
    val noteTooLong: Boolean = false,
    val unavailable: Boolean = false,
    val failed: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    /** Day the money was really received. Defaults to today; any past day is a historical payment. */
    val date: LocalDate = LocalDate.now(),
    /** Optional clock time of the payment. */
    val time: LocalTime? = null,
    val dateProblem: LedgerProblem? = null,
    /** True while the "record a historical payment?" confirmation is showing. */
    val confirming: Boolean = false
)

@HiltViewModel
class ReceivePaymentViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    dao: CustomerDao,
    private val repository: LedgerRepository,
    shopDao: ShopDao
) : ViewModel() {

    private val customerId: Long = savedStateHandle.get<Long>("id") ?: -1L

    /** Created once per form and kept across process death, so a retry after a crash stores one payment. */
    private val requestId: String = savedStateHandle.get<String>("payment_request")
        ?: UUID.randomUUID().toString().also { savedStateHandle["payment_request"] = it }

    val profile: StateFlow<CustomerProfile?> = dao.observeProfile(customerId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    private val _state = MutableStateFlow(PaymentFormState())
    val state: StateFlow<PaymentFormState> = _state.asStateFlow()

    fun onAmount(v: String) = _state.update {
        it.copy(
            amount = v.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' || ch == '\u066B' }.take(15),
            amountInvalid = false, amountTooLarge = false, failed = false
        )
    }

    fun onNote(v: String) = _state.update { it.copy(note = v.take(200), noteTooLong = false, failed = false) }

    /** "Full balance" shortcut: fills in what the customer currently owes. */
    fun fillFullBalance() {
        val balance = profile.value?.balanceMinor ?: return
        if (balance > 0) onAmount(PaymentRules.amountInput(balance))
    }

    fun onDate(d: LocalDate) = _state.update { it.copy(date = d, dateProblem = null, failed = false) }
    fun onTime(v: LocalTime?) = _state.update { it.copy(time = v, dateProblem = null, failed = false) }

    /** Save button. A payment dated before today first asks for confirmation; today's payment saves at once. */
    fun save() {
        val s = _state.value
        if (s.saving || s.saved) return
        val check = HistoricalRules.payment(s.amount, s.note, s.date, s.time, System.currentTimeMillis(), ZoneId.systemDefault())
        if (!check.isValid) {
            _state.update { it.applyProblems(check.problems) }
            return
        }
        if (HistoricalRules.needsConfirmation(check.timing)) {
            _state.update { it.copy(confirming = true) }
            return
        }
        commit()
    }

    fun confirmHistorical() = commit()

    fun dismissConfirm() = _state.update { if (it.saving) it else it.copy(confirming = false) }

    private fun PaymentFormState.applyProblems(problems: Set<LedgerProblem>) = copy(
        amountInvalid = LedgerProblem.AmountInvalid in problems,
        amountTooLarge = LedgerProblem.AmountTooLarge in problems,
        noteTooLong = LedgerProblem.NoteTooLong in problems,
        dateProblem = problems.firstOrNull {
            it == LedgerProblem.DateInFuture || it == LedgerProblem.DateTooOld || it == LedgerProblem.DateMissing
        }
    )

    /** The one place that writes. `saving` makes a second tap (button or dialog) do nothing, and the request id makes a retry idempotent. */
    private fun commit() {
        val s = _state.value
        if (s.saving || s.saved) return
        _state.update { it.copy(saving = true, failed = false, unavailable = false) }
        viewModelScope.launch {
            val r = repository.receivePayment(customerId, s.amount, s.note, requestId, s.date, s.time)
            _state.update {
                when (r) {
                    is PaymentOutcome.Saved -> it.copy(saving = false, saved = true, confirming = false)
                    is PaymentOutcome.Invalid -> it.copy(saving = false, confirming = false).applyProblems(r.problems)
                    PaymentOutcome.Unavailable -> it.copy(saving = false, confirming = false, unavailable = true)
                    PaymentOutcome.Failed -> it.copy(saving = false, confirming = false, failed = true)
                }
            }
        }
    }
}
