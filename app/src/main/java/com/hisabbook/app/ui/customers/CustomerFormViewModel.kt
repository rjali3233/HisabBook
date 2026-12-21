package com.hisabbook.app.ui.customers

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.CustomerDao
import com.hisabbook.app.data.db.CustomerEntity
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.domain.Backdating
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.CustomerInput
import com.hisabbook.app.domain.EntryTiming
import com.hisabbook.app.domain.LedgerProblem
import com.hisabbook.app.domain.TimingResult
import com.hisabbook.app.ui.onboarding.OnboardingValidation
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.LocalDate
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CustomerFormState(
    val isEdit: Boolean = false,
    val loading: Boolean = false,
    val name: String = "",
    val phone: String = "",
    val address: String = "",
    val notes: String = "",
    val opening: String = "",
    /** Shown read-only when editing. */
    val openingMinor: Long = 0,
    val nameError: Boolean = false,
    val phoneError: Boolean = false,
    val duplicatePhone: Boolean = false,
    val openingError: Boolean = false,
    val openingTooLarge: Boolean = false,
    val saving: Boolean = false,
    val saveError: Boolean = false,
    val saved: Boolean = false,
    /** Effective date of the opening balance (new customers only). Defaults to today; may be in the past. */
    val openingDate: LocalDate = LocalDate.now(),
    val openingDateProblem: LedgerProblem? = null,
    /** True while the "record a historical opening balance?" confirmation is showing. */
    val confirming: Boolean = false
)

@HiltViewModel
class CustomerFormViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val dao: CustomerDao,
    shopDao: ShopDao
) : ViewModel() {

    private val customerId: Long = savedStateHandle.get<Long>("id") ?: -1L
    private var original: CustomerEntity? = null

    private val _state = MutableStateFlow(CustomerFormState(isEdit = customerId > 0, loading = customerId > 0))
    val state: StateFlow<CustomerFormState> = _state.asStateFlow()

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    init {
        if (customerId > 0) {
            viewModelScope.launch {
                val c = dao.getCustomer(customerId)
                original = c
                _state.update {
                    if (c == null) it.copy(loading = false)
                    else it.copy(
                        loading = false,
                        name = c.name,
                        phone = c.phone.orEmpty(),
                        address = c.address.orEmpty(),
                        notes = c.notes.orEmpty(),
                        openingMinor = c.openingBalanceMinor
                    )
                }
            }
        }
    }

    fun onName(v: String) = _state.update { it.copy(name = v.take(80), nameError = false) }
    fun onPhone(v: String) = _state.update {
        it.copy(
            phone = v.filter { ch -> Character.isDigit(ch) || ch in "+- ()" }.take(24),
            phoneError = false,
            duplicatePhone = false
        )
    }
    fun onAddress(v: String) = _state.update { it.copy(address = v.take(200)) }
    fun onNotes(v: String) = _state.update { it.copy(notes = v.take(500)) }
    fun onOpening(v: String) = _state.update { it.copy(opening = v, openingError = false, openingTooLarge = false) }
    fun onOpeningDate(d: LocalDate) = _state.update { it.copy(openingDate = d, openingDateProblem = null, saveError = false) }
    fun dismissConfirm() = _state.update { if (it.saving) it else it.copy(confirming = false) }
    fun confirmOpening() = persist(_state.value)

    fun save() {
        val s = _state.value
        if (s.saving || s.loading) return

        val nameOk = OnboardingValidation.isValidName(s.name)
        val phoneOk = OnboardingValidation.isValidPhone(s.phone)
        var openingMinor = 0L
        var openingInvalid = false
        var openingTooLarge = false
        if (!s.isEdit) {
            when (val o = CustomerInput.parseOpening(s.opening)) {
                CustomerInput.Opening.None -> Unit
                is CustomerInput.Opening.Amount -> openingMinor = o.minor
                CustomerInput.Opening.Invalid -> openingInvalid = true
                CustomerInput.Opening.TooLarge -> openingTooLarge = true
            }
        }
        if (!nameOk || !phoneOk || openingInvalid || openingTooLarge) {
            _state.update {
                it.copy(
                    nameError = !nameOk, phoneError = !phoneOk,
                    openingError = openingInvalid, openingTooLarge = openingTooLarge
                )
            }
            return
        }

        // An opening balance carries its effective date. A date before today needs a confirmation first.
        if (!s.isEdit && openingMinor > 0) {
            val r = Backdating.resolve(s.openingDate, null, System.currentTimeMillis(), ZoneId.systemDefault())
            if (r !is TimingResult.Ok) {
                _state.update { it.copy(openingDateProblem = Backdating.problemOf(r)) }
                return
            }
            if (r.timing.historical) {
                _state.update { it.copy(confirming = true) }
                return
            }
        }
        persist(s)
    }

    /** The one place that writes. `saving` blocks a second tap (button or dialog). */
    private fun persist(s: CustomerFormState) {
        if (s.saving || s.loading) return
        var openingMinor = 0L
        if (!s.isEdit) {
            (CustomerInput.parseOpening(s.opening) as? CustomerInput.Opening.Amount)?.let { openingMinor = it.minor }
        }
        _state.update { it.copy(saving = true, saveError = false) }
        viewModelScope.launch {
            try {
                val phone = OnboardingValidation.normalizePhone(s.phone).ifEmpty { null }
                if (phone != null && dao.phoneExists(phone, if (s.isEdit) customerId else -1L)) {
                    _state.update { it.copy(saving = false, confirming = false, duplicatePhone = true) }
                    return@launch
                }
                val now = System.currentTimeMillis()
                val name = OnboardingValidation.cleanName(s.name)
                val address = s.address.trim().ifEmpty { null }
                val notes = s.notes.trim().ifEmpty { null }
                if (s.isEdit) {
                    dao.updateDetails(customerId, name, phone, address, notes, now)
                } else {
                    val timing: EntryTiming? = if (openingMinor > 0) {
                        (Backdating.resolve(s.openingDate, null, now, ZoneId.systemDefault()) as? TimingResult.Ok)?.timing
                            ?: throw IllegalStateException("opening date is not valid")
                    } else null
                    dao.insert(
                        CustomerEntity(
                            name = name, phone = phone, address = address, notes = notes,
                            openingBalanceMinor = openingMinor, createdAt = now, updatedAt = now
                        ),
                        timing
                    )
                }
                _state.update { it.copy(saving = false, confirming = false, saved = true) }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _state.update { it.copy(saving = false, confirming = false, saveError = true) }
            }
        }
    }
}
