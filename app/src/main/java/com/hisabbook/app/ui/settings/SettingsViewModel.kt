package com.hisabbook.app.ui.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.db.ShopEntity
import com.hisabbook.app.data.db.StockDao
import com.hisabbook.app.data.prefs.SettingsRepository
import com.hisabbook.app.domain.AppLanguage
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.ui.onboarding.OnboardingValidation
import com.hisabbook.app.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Editable copy of the shop details. [loaded] stays false until the saved shop has been copied in once. */
data class ShopFormState(
    val loaded: Boolean = false,
    val name: String = "",
    val phone: String = "",
    val nameError: Boolean = false,
    val phoneError: Boolean = false,
    val dirty: Boolean = false,
    val saving: Boolean = false,
    val saved: Boolean = false,
    val saveFailed: Boolean = false
)

/**
 * Settings never touches financial data. It changes: language and theme (DataStore), the shop name and phone
 * (the one `shop` row), and the existing "allow negative stock" switch. The currency is shown but not editable,
 * because ledger rows carry no currency column (see DEVELOPMENT_STATUS.md, Stage 7).
 */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val shopDao: ShopDao,
    private val stockDao: StockDao
) : ViewModel() {

    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ThemeMode.SYSTEM)

    val language: StateFlow<AppLanguage> = settings.language
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), AppLanguage.ENGLISH)

    val allowNegativeStock: StateFlow<Boolean> = stockDao.observeAllowNegative()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), true)

    private var shop: ShopEntity? = null

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Currency.Default)

    private val _form = MutableStateFlow(ShopFormState())
    val form: StateFlow<ShopFormState> = _form.asStateFlow()

    init {
        viewModelScope.launch {
            shopDao.observeShop().collect { s ->
                shop = s
                // Copy into the form only once, so typing is never overwritten by a database refresh.
                if (s != null && !_form.value.loaded) {
                    _form.value = ShopFormState(loaded = true, name = s.name, phone = s.phone.orEmpty())
                }
            }
        }
    }

    fun setLanguage(language: AppLanguage) {
        viewModelScope.launch { settings.setLanguage(language) }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun setAllowNegativeStock(allow: Boolean) {
        viewModelScope.launch { stockDao.setAllowNegative(allow) }
    }

    fun onNameChange(value: String) = _form.update {
        it.copy(name = value, nameError = false, dirty = true, saved = false, saveFailed = false)
    }

    fun onPhoneChange(value: String) = _form.update {
        it.copy(phone = value, phoneError = false, dirty = true, saved = false, saveFailed = false)
    }

    fun saveShop() {
        val current = shop ?: return
        val f = _form.value
        if (f.saving) return
        val nameOk = OnboardingValidation.isValidName(f.name)
        val phoneOk = OnboardingValidation.isValidPhone(f.phone)
        if (!nameOk || !phoneOk) {
            _form.update { it.copy(nameError = !nameOk, phoneError = !phoneOk) }
            return
        }
        val cleanName = OnboardingValidation.cleanName(f.name)
        val cleanPhone = OnboardingValidation.normalizePhone(f.phone).ifBlank { null }
        _form.update { it.copy(saving = true, saveFailed = false) }
        viewModelScope.launch {
            val ok = runCatching {
                shopDao.update(current.copy(name = cleanName, phone = cleanPhone, updatedAt = System.currentTimeMillis()))
            }.isSuccess
            _form.update {
                if (ok) it.copy(saving = false, saved = true, dirty = false, name = cleanName, phone = cleanPhone.orEmpty())
                else it.copy(saving = false, saveFailed = true)
            }
        }
    }
}
