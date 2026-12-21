package com.hisabbook.app.ui.expenses

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.R
import com.hisabbook.app.data.db.AddExpenseResult
import com.hisabbook.app.data.db.ExpenseDao
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.db.VoidExpenseResult
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DatePreset
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.ExpenseProblem
import com.hisabbook.app.domain.ExpenseRecord
import com.hisabbook.app.domain.ExpenseRules
import com.hisabbook.app.domain.ExpenseSummary
import com.hisabbook.app.domain.RangeSelection
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ExpenseFormState(
    val open: Boolean = false,
    val amount: String = "",
    val category: String = "",
    val description: String = "",
    val date: LocalDate = LocalDate.now(),
    val time: LocalTime? = null,
    val problems: Set<ExpenseProblem> = emptySet(),
    val saving: Boolean = false
)

/** One-shot result shown as a short message (success or failure) after an action. */
data class ExpenseMessage(@StringRes val textRes: Int, val isError: Boolean)

@HiltViewModel
class ExpensesViewModel @Inject constructor(
    private val dao: ExpenseDao,
    shopDao: ShopDao
) : ViewModel() {

    /** The shop uses the device time zone (Pakistan Standard Time on a phone in Pakistan; no DST). */
    val zone: ZoneId = ZoneId.systemDefault()

    val selection = MutableStateFlow(RangeSelection(DatePreset.ThisMonth))

    val range: StateFlow<DateRange> = selection
        .map { it.resolve(System.currentTimeMillis(), zone) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RangeSelection(DatePreset.ThisMonth).resolve(System.currentTimeMillis(), zone))

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    /** Re-queried after EVERY committed write (db.changes), so a saved or voided expense is reflected at once. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val list: StateFlow<List<ExpenseRecord>?> = range.flatMapLatest { dao.observeList(it) }
        .map<List<ExpenseRecord>, List<ExpenseRecord>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @OptIn(ExperimentalCoroutinesApi::class)
    val summary: StateFlow<ExpenseSummary> = range.flatMapLatest { dao.observeSummary(it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ExpenseSummary.Empty)

    private val _form = MutableStateFlow(ExpenseFormState())
    val form: StateFlow<ExpenseFormState> = _form.asStateFlow()

    private val _recentCategories = MutableStateFlow<List<String>>(emptyList())
    val recentCategories: StateFlow<List<String>> = _recentCategories.asStateFlow()

    private val _message = MutableStateFlow<ExpenseMessage?>(null)
    val message: StateFlow<ExpenseMessage?> = _message.asStateFlow()

    private var requestId: String = UUID.randomUUID().toString()
    private var voiding = false

    fun select(s: RangeSelection) { selection.value = s }
    fun clearFilter() = select(RangeSelection(DatePreset.ThisMonth))
    fun messageShown() { _message.value = null }

    fun openForm() {
        requestId = UUID.randomUUID().toString()
        _form.value = ExpenseFormState(open = true, date = LocalDate.now(zone))
        viewModelScope.launch { _recentCategories.value = runCatching { dao.recentCategories() }.getOrDefault(emptyList()) }
    }

    fun closeForm() { if (!_form.value.saving) _form.value = ExpenseFormState() }

    fun onAmount(v: String) = _form.update { it.copy(amount = v, problems = it.problems - ExpenseProblem.AmountInvalid - ExpenseProblem.AmountTooLarge) }
    fun onCategory(v: String) = _form.update { it.copy(category = v.take(ExpenseRules.CATEGORY_MAX + 1), problems = it.problems - ExpenseProblem.CategoryMissing - ExpenseProblem.CategoryTooLong) }
    fun onDescription(v: String) = _form.update { it.copy(description = v.take(ExpenseRules.DESCRIPTION_MAX + 1), problems = it.problems - ExpenseProblem.DescriptionTooLong) }
    fun onDate(v: LocalDate) = _form.update { it.copy(date = v, problems = it.problems - ExpenseProblem.DateInFuture - ExpenseProblem.DateTooOld - ExpenseProblem.DateMissing) }
    fun onTime(v: LocalTime?) = _form.update { it.copy(time = v) }

    fun save() {
        val s = _form.value
        if (s.saving) return
        val now = System.currentTimeMillis()
        val check = ExpenseRules.check(s.amount, s.category, s.description, s.date, s.time, now, zone)
        val amount = check.amountMinor
        val timing = check.timing
        if (!check.isValid || amount == null || timing == null) {
            _form.update { it.copy(problems = check.problems) }
            return
        }
        _form.update { it.copy(saving = true, problems = emptySet()) }
        viewModelScope.launch {
            try {
                when (dao.add(requestId, check.category, check.description, amount, timing)) {
                    is AddExpenseResult.Saved, is AddExpenseResult.AlreadySaved -> {
                        _form.value = ExpenseFormState()
                        _message.value = ExpenseMessage(R.string.expense_saved, false)
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _form.update { it.copy(saving = false) }
                _message.value = ExpenseMessage(R.string.expense_failed, true)
            }
        }
    }

    /** Voids (never deletes) a posted expense. The list and every total refresh from the database change. */
    fun void(id: Long, reason: String, onDone: (reasonMissing: Boolean) -> Unit) {
        val clean = ExpenseRules.voidReason(reason)
        if (clean == null) { onDone(true); return }
        if (voiding) return
        voiding = true
        viewModelScope.launch {
            try {
                _message.value = when (dao.void(id, clean)) {
                    VoidExpenseResult.Voided -> ExpenseMessage(R.string.expense_voided_msg, false)
                    VoidExpenseResult.AlreadyVoided -> ExpenseMessage(R.string.expense_already_voided, false)
                    VoidExpenseResult.NotFound, VoidExpenseResult.ReasonRequired -> ExpenseMessage(R.string.expense_void_failed, true)
                }
                onDone(false)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _message.value = ExpenseMessage(R.string.expense_void_failed, true)
                onDone(false)
            } finally {
                voiding = false
            }
        }
    }
}
