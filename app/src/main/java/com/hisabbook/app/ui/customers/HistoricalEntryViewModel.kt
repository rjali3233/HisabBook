package com.hisabbook.app.ui.customers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CustomerDao
import com.hisabbook.app.data.db.CustomerProfile
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.repo.HistoricalOutcome
import com.hisabbook.app.data.repo.LedgerRepository
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.HistoricalCheck
import com.hisabbook.app.domain.HistoricalRules
import com.hisabbook.app.domain.LedgerProblem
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

/** Previous = "Add Previous Udhaar" (an old debt with an optional time and note). Opening = "Add Opening Balance". */
enum class HistoricalKind { Previous, Opening }

data class HistoricalFormState(
    val kind: HistoricalKind = HistoricalKind.Previous,
    val amount: String = "",
    val description: String = "",
    val memo: String = "",
    /** The business day. Defaults to today; the user may pick any past day. */
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime? = null,
    val amountInvalid: Boolean = false,
    val amountTooLarge: Boolean = false,
    val descriptionProblem: LedgerProblem? = null,
    val memoTooLong: Boolean = false,
    val dateProblem: LedgerProblem? = null,
    val unavailable: Boolean = false,
    val failed: Boolean = false,
    /** Looking for a similar existing entry before the confirmation shows. */
    val checking: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val confirming: Boolean = false,
    /** An un-reversed entry with the same customer, amount and day already exists (a hint, not a block). */
    val similarFound: Boolean = false
)

@HiltViewModel
class HistoricalEntryViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    dao: CustomerDao,
    private val repository: LedgerRepository,
    shopDao: ShopDao
) : ViewModel() {

    private val customerId: Long = savedStateHandle.get<Long>("id") ?: -1L
    private val kind: HistoricalKind =
        if (savedStateHandle.get<String>("kind") == "opening") HistoricalKind.Opening else HistoricalKind.Previous

    /** Created once per form and kept across process death, so a retry after a crash stores one entry. */
    private val requestId: String = savedStateHandle.get<String>("historical_request")
        ?: UUID.randomUUID().toString().also { savedStateHandle["historical_request"] = it }

    val profile: StateFlow<CustomerProfile?> = dao.observeProfile(customerId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    private val _state = MutableStateFlow(HistoricalFormState(kind = kind))
    val state: StateFlow<HistoricalFormState> = _state.asStateFlow()

    fun onAmount(v: String) = _state.update {
        it.copy(
            amount = v.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' || ch == '\u066B' }.take(15),
            amountInvalid = false, amountTooLarge = false, failed = false
        )
    }

    fun onDescription(v: String) = _state.update {
        it.copy(description = v.take(HistoricalRules.DESCRIPTION_MAX), descriptionProblem = null, failed = false)
    }

    fun onMemo(v: String) = _state.update { it.copy(memo = v.take(HistoricalRules.MEMO_MAX), memoTooLong = false, failed = false) }
    fun onDate(d: LocalDate) = _state.update { it.copy(date = d, dateProblem = null, failed = false) }
    fun onTime(v: LocalTime?) = _state.update { it.copy(time = v, dateProblem = null, failed = false) }

    private fun check(s: HistoricalFormState): HistoricalCheck {
        val now = System.currentTimeMillis()
        val zone = ZoneId.systemDefault()
        return when (kind) {
            HistoricalKind.Previous ->
                HistoricalRules.previousUdhaar(s.amount, s.description, s.memo, s.date, s.time, now, zone)
            HistoricalKind.Opening ->
                HistoricalRules.opening(s.amount, s.description, s.date, now, zone)
        }
    }

    private fun HistoricalFormState.applyProblems(problems: Set<LedgerProblem>) = copy(
        amountInvalid = LedgerProblem.AmountInvalid in problems,
        amountTooLarge = LedgerProblem.AmountTooLarge in problems,
        descriptionProblem = problems.firstOrNull {
            it == LedgerProblem.DescriptionMissing || it == LedgerProblem.DescriptionTooLong
        },
        memoTooLong = LedgerProblem.MemoTooLong in problems,
        dateProblem = problems.firstOrNull {
            it == LedgerProblem.DateInFuture || it == LedgerProblem.DateTooOld || it == LedgerProblem.DateMissing
        }
    )

    /**
     * Save button. Validates, and when the date is before today looks for a similar existing entry and then asks
     * for confirmation. An entry dated today is saved at once.
     */
    fun save() {
        val s = _state.value
        if (s.saving || s.saved || s.checking) return
        val check = check(s)
        if (!check.isValid) {
            _state.update { it.applyProblems(check.problems) }
            return
        }
        if (HistoricalRules.needsConfirmation(check.timing)) {
            val amount = check.amountMinor ?: return
            val timing = check.timing ?: return
            _state.update { it.copy(checking = true, failed = false, unavailable = false) }
            viewModelScope.launch {
                val type = if (kind == HistoricalKind.Previous) LedgerType.PREVIOUS else LedgerType.OPENING
                val similar = repository.similarExists(customerId, type, amount, timing)
                _state.update { it.copy(checking = false, confirming = true, similarFound = similar) }
            }
            return
        }
        commit()
    }

    fun confirm() = commit()

    fun dismissConfirm() = _state.update { if (it.saving) it else it.copy(confirming = false) }

    /** The one place that writes. `saving` blocks a second tap; the request id makes a retry store one entry. */
    private fun commit() {
        val s = _state.value
        if (s.saving || s.saved) return
        _state.update { it.copy(saving = true, failed = false, unavailable = false) }
        viewModelScope.launch {
            val r = when (kind) {
                HistoricalKind.Previous -> repository.addPreviousUdhaar(
                    customerId, s.amount, s.description, s.memo, s.date, s.time, requestId
                )
                HistoricalKind.Opening -> repository.addOpeningBalance(
                    customerId, s.amount, s.description, s.date, requestId
                )
            }
            _state.update {
                when (r) {
                    is HistoricalOutcome.Saved -> it.copy(saving = false, saved = true, confirming = false)
                    is HistoricalOutcome.Invalid -> it.copy(saving = false, confirming = false).applyProblems(r.problems)
                    HistoricalOutcome.Unavailable -> it.copy(saving = false, confirming = false, unavailable = true)
                    HistoricalOutcome.Failed -> it.copy(saving = false, confirming = false, failed = true)
                }
            }
        }
    }
}
