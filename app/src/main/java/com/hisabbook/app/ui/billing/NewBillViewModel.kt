package com.hisabbook.app.ui.billing

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CategoryDao
import com.hisabbook.app.data.db.CategoryWithCount
import com.hisabbook.app.data.db.CustomerDao
import com.hisabbook.app.data.db.CustomerEntity
import com.hisabbook.app.data.db.CustomerFilter
import com.hisabbook.app.data.db.CustomerSort
import com.hisabbook.app.data.db.CustomerSummary
import com.hisabbook.app.data.db.ProductDao
import com.hisabbook.app.data.db.ProductSummary
import com.hisabbook.app.data.db.SaleDao
import com.hisabbook.app.data.db.SaleDraft
import com.hisabbook.app.data.db.SaveSaleResult
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.db.UnitDao
import com.hisabbook.app.data.db.UnitEntity
import com.hisabbook.app.domain.Backdating
import com.hisabbook.app.domain.BillCalculator
import com.hisabbook.app.domain.BillIssue
import com.hisabbook.app.domain.BillLine
import com.hisabbook.app.domain.BillTotals
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.EntryTiming
import com.hisabbook.app.domain.LedgerProblem
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.TimingResult
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.util.UUID
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** How the bill is paid. Full = cash sale, Credit = udhaar, Partial = part now and the rest on credit. */
enum class PaymentMode { Full, Credit, Partial }

data class SavedBill(
    val billNumber: Long,
    val totalMinor: Long,
    val paidMinor: Long,
    val remainingMinor: Long,
    val customerName: String?
)

data class NewBillState(
    val requestId: String = UUID.randomUUID().toString(),
    val customer: CustomerEntity? = null,
    val lines: List<BillLine> = emptyList(),
    val nextLineKey: Long = 1,
    val billDiscountText: String = "",
    val mode: PaymentMode = PaymentMode.Full,
    val paidText: String = "",
    val saving: Boolean = false,
    val saveFailed: Boolean = false,
    val showErrors: Boolean = false,
    val serverIssues: List<BillIssue> = emptyList(),
    val saved: SavedBill? = null,
    /** The day the sale really happened. Defaults to today; a past day records a backdated bill. */
    val date: LocalDate = LocalDate.now(),
    /** Optional clock time of the sale. */
    val time: LocalTime? = null,
    val dateProblem: LedgerProblem? = null,
    /** True while the "record a historical bill?" confirmation is showing. */
    val confirming: Boolean = false
) {
    /** Null while the text is not a valid amount; a blank field means no discount. */
    val billDiscountMinor: Long? get() =
        if (billDiscountText.isBlank()) 0L else Money.parseToMinor(billDiscountText)

    val paidInputMinor: Long? get() =
        if (paidText.isBlank()) 0L else Money.parseToMinor(paidText)

    val discountInvalid: Boolean get() = billDiscountMinor == null
    val paidInvalid: Boolean get() = mode == PaymentMode.Partial && paidInputMinor == null

    /** Totals are always computed by the shared calculator; invalid text counts as 0 and is reported separately. */
    fun totals(): BillTotals {
        val discount = billDiscountMinor ?: 0L
        val withoutPayment = BillCalculator.compute(lines, discount, 0, customer != null)
        val paid = when (mode) {
            PaymentMode.Full -> withoutPayment.grandTotalMinor
            PaymentMode.Credit -> 0L
            PaymentMode.Partial -> paidInputMinor ?: 0L
        }
        return BillCalculator.compute(lines, discount, paid, customer != null)
    }
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class NewBillViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val customerDao: CustomerDao,
    private val productDao: ProductDao,
    private val saleDao: SaleDao,
    categoryDao: CategoryDao,
    unitDao: UnitDao,
    shopDao: ShopDao
) : ViewModel() {

    private val _state = MutableStateFlow(NewBillState())
    val state: StateFlow<NewBillState> = _state.asStateFlow()

    val customerQuery = MutableStateFlow("")
    val productQuery = MutableStateFlow("")
    val productCategory = MutableStateFlow<Long?>(null)

    val customers: StateFlow<List<CustomerSummary>> = customerQuery.debounce(150)
        .flatMapLatest { customerDao.observeList(it, CustomerFilter.All, CustomerSort.Name) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    /** Live balance of the selected customer (null for a cash sale). */
    val selectedBalance: StateFlow<Long?> = _state.map { it.customer?.id }
        .distinctUntilChanged()
        .flatMapLatest { id -> if (id == null) flowOf(null) else customerDao.observeProfile(id).map { it?.balanceMinor } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val products: StateFlow<List<ProductSummary>> =
        combine(productQuery.debounce(150), productCategory) { q, c -> q to c }
            .flatMapLatest { (q, c) -> productDao.observeList(q, c, false) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val categories: StateFlow<List<CategoryWithCount>> = categoryDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    val units: StateFlow<List<UnitEntity>> = unitDao.observeAll()
        .stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    init {
        // Opened from a customer's profile ("New Udhaar"): preselect that customer and default to credit.
        val customerId = savedStateHandle.get<Long>("customerId") ?: -1L
        if (customerId > 0) {
            viewModelScope.launch {
                val customer = customerDao.getCustomer(customerId)
                if (customer != null && !customer.archived) {
                    _state.update { it.copy(customer = customer, mode = PaymentMode.Credit) }
                }
            }
        } else if (savedStateHandle.get<String>("mode") == "credit") {
            // Dashboard "New Udhaar": start in credit mode; the customer is picked on the bill screen.
            _state.update { it.copy(mode = PaymentMode.Credit) }
        }
    }

    fun selectCustomer(customer: CustomerEntity?) {
        _state.update {
            // A credit bill cannot exist without a customer, so removing the customer falls back to a cash sale.
            it.copy(customer = customer, mode = if (customer == null && it.mode != PaymentMode.Full) PaymentMode.Full else it.mode)
        }
    }

    fun setMode(mode: PaymentMode) = _state.update { it.copy(mode = mode) }
    fun onPaidText(text: String) = _state.update { it.copy(paidText = text) }
    fun onBillDiscountText(text: String) = _state.update { it.copy(billDiscountText = text) }

    /** Adds a new line (key 0) or replaces the line with the same key. */
    fun upsertLine(line: BillLine) = _state.update { s ->
        if (line.key == 0L) {
            s.copy(lines = s.lines + line.copy(key = s.nextLineKey), nextLineKey = s.nextLineKey + 1)
        } else {
            s.copy(lines = s.lines.map { if (it.key == line.key) line else it })
        }
    }

    fun removeLine(key: Long) = _state.update { s -> s.copy(lines = s.lines.filterNot { it.key == key }) }

    fun onDate(d: LocalDate) = _state.update { it.copy(date = d, dateProblem = null, saveFailed = false) }
    fun onTime(v: LocalTime?) = _state.update { it.copy(time = v, dateProblem = null, saveFailed = false) }

    /**
     * Save button. Checks the bill, then the date. A bill dated before today asks for confirmation first; a bill
     * for today saves at once, exactly as before.
     */
    fun save() {
        val s = _state.value
        if (s.saving || s.saved != null) return
        val totals = s.totals()
        if (s.discountInvalid || s.paidInvalid || !totals.isValid) {
            _state.update { it.copy(showErrors = true) }
            return
        }
        val timing = when (val r = Backdating.resolve(s.date, s.time, System.currentTimeMillis(), ZoneId.systemDefault())) {
            is TimingResult.Ok -> r.timing
            else -> {
                _state.update { it.copy(dateProblem = Backdating.problemOf(r)) }
                return
            }
        }
        if (timing.historical) {
            _state.update { it.copy(confirming = true) }
            return
        }
        commit(timing)
    }

    /** "Yes, record it" in the historical confirmation. Re-resolves the date so the stored moment is never stale. */
    fun confirmHistorical() {
        val s = _state.value
        if (s.saving || s.saved != null) return
        val timing = (Backdating.resolve(s.date, s.time, System.currentTimeMillis(), ZoneId.systemDefault()) as? TimingResult.Ok)?.timing
        if (timing == null) {
            _state.update { it.copy(confirming = false, dateProblem = LedgerProblem.DateInFuture) }
            return
        }
        commit(timing)
    }

    fun dismissConfirm() = _state.update { if (it.saving) it else it.copy(confirming = false) }

    /** The one place that writes. `saving` blocks a second tap; the request id makes a retry store one bill. */
    private fun commit(timing: EntryTiming) {
        val s = _state.value
        if (s.saving || s.saved != null) return
        val totals = s.totals()
        _state.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            val draft = SaleDraft(
                requestId = s.requestId,
                customerId = s.customer?.id,
                saleTime = timing.effectiveMillis,
                lines = s.lines,
                billDiscountMinor = totals.billDiscountMinor,
                paidMinor = totals.paidMinor,
                currencyCode = currency.value.code,
                timing = timing
            )
            val result = runCatching { saleDao.save(draft) }
            result.onFailure { _state.update { it.copy(saving = false, confirming = false, saveFailed = true) } }
            result.onSuccess { r ->
                when (r) {
                    is SaveSaleResult.Saved -> _state.update {
                        it.copy(
                            saving = false,
                            confirming = false,
                            saved = SavedBill(
                                r.billNumber, r.totals.grandTotalMinor, r.totals.paidMinor,
                                r.totals.remainingMinor, s.customer?.name
                            )
                        )
                    }
                    is SaveSaleResult.AlreadySaved -> _state.update {
                        // The bill exists already; show what this screen computed for it.
                        it.copy(
                            saving = false,
                            confirming = false,
                            saved = SavedBill(
                                r.billNumber, totals.grandTotalMinor, totals.paidMinor,
                                totals.remainingMinor, s.customer?.name
                            )
                        )
                    }
                    is SaveSaleResult.Invalid -> _state.update {
                        it.copy(saving = false, confirming = false, showErrors = true, serverIssues = r.issues)
                    }
                }
            }
        }
    }

    /** Starts an empty bill with a fresh request id. */
    fun startNewBill() {
        _state.value = NewBillState()
        productQuery.value = ""
        productCategory.value = null
        customerQuery.value = ""
    }
}
