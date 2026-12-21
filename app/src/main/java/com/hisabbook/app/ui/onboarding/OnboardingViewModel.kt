package com.hisabbook.app.ui.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.db.ShopEntity
import com.hisabbook.app.data.prefs.SettingsRepository
import com.hisabbook.app.domain.AppLanguage
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.ui.theme.ThemeMode
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class OnboardingStep { Welcome, Shop, Currency, Language, Theme }

data class OnboardingUiState(
    val step: OnboardingStep = OnboardingStep.Welcome,
    val shopName: String = "",
    val phone: String = "",
    val currency: Currency = Currency.Default,
    val nameError: Boolean = false,
    val phoneError: Boolean = false,
    val saving: Boolean = false,
    val saveError: Boolean = false
)

@HiltViewModel
class OnboardingViewModel @Inject constructor(
    private val settings: SettingsRepository,
    private val shopDao: ShopDao
) : ViewModel() {

    private val _uiState = MutableStateFlow(OnboardingUiState())
    val uiState: StateFlow<OnboardingUiState> = _uiState.asStateFlow()

    val language: StateFlow<AppLanguage> = settings.language
        .stateIn(viewModelScope, SharingStarted.Eagerly, AppLanguage.ENGLISH)
    val themeMode: StateFlow<ThemeMode> = settings.themeMode
        .stateIn(viewModelScope, SharingStarted.Eagerly, ThemeMode.SYSTEM)

    fun onShopNameChange(value: String) = _uiState.update {
        it.copy(shopName = value.take(OnboardingValidation.MAX_NAME_LENGTH + 10), nameError = false)
    }

    /** Only characters that can be part of a phone number are accepted. */
    fun onPhoneChange(value: String) = _uiState.update {
        it.copy(
            phone = value.filter { ch -> Character.isDigit(ch) || ch in "+- ()" }.take(24),
            phoneError = false
        )
    }

    fun onCurrencySelected(currency: Currency) = _uiState.update { it.copy(currency = currency) }

    /** Applied immediately and persisted, so the rest of onboarding already shows the chosen language. */
    fun onLanguageSelected(language: AppLanguage) {
        viewModelScope.launch { settings.setLanguage(language) }
    }

    fun onThemeSelected(mode: ThemeMode) {
        viewModelScope.launch { settings.setThemeMode(mode) }
    }

    fun onBack() = _uiState.update { s ->
        val prev = OnboardingStep.entries.getOrNull(s.step.ordinal - 1)
        if (prev == null || s.saving) s else s.copy(step = prev, saveError = false)
    }

    fun onNext() {
        val s = _uiState.value
        if (s.saving) return
        when (s.step) {
            OnboardingStep.Shop -> {
                val nameOk = OnboardingValidation.isValidName(s.shopName)
                val phoneOk = OnboardingValidation.isValidPhone(s.phone)
                if (!nameOk || !phoneOk) {
                    _uiState.update { it.copy(nameError = !nameOk, phoneError = !phoneOk) }
                } else advance()
            }
            OnboardingStep.Theme -> finish()
            else -> advance()
        }
    }

    private fun advance() = _uiState.update { s ->
        val next = OnboardingStep.entries.getOrNull(s.step.ordinal + 1)
        if (next == null) s else s.copy(step = next)
    }

    /** Guarded against double taps: a second call while saving is ignored, so only one shop row is created. */
    private fun finish() {
        val s = _uiState.value
        if (s.saving) return
        _uiState.update { it.copy(saving = true, saveError = false) }
        viewModelScope.launch {
            try {
                val now = System.currentTimeMillis()
                val phone = OnboardingValidation.normalizePhone(s.phone).ifEmpty { null }
                shopDao.insert(
                    ShopEntity(
                        name = OnboardingValidation.cleanName(s.shopName),
                        phone = phone,
                        currencyCode = s.currency.code,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                // MainViewModel observes the shop table and swaps onboarding for the main app.
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _uiState.update { it.copy(saving = false, saveError = true) }
            }
        }
    }
}
