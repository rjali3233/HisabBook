package com.hisabbook.app.ui.onboarding

import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.domain.AppLanguage
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.SelectableOptionCard
import com.hisabbook.app.ui.theme.HisabMotion
import com.hisabbook.app.ui.theme.HisabRadius
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.theme.ThemeMode

@StringRes
private fun Currency.nameRes(): Int = when (this) {
    Currency.PKR -> R.string.currency_pkr
    Currency.USD -> R.string.currency_usd
    Currency.GBP -> R.string.currency_gbp
    Currency.SAR -> R.string.currency_sar
    Currency.AED -> R.string.currency_aed
    Currency.EUR -> R.string.currency_eur
}

@StringRes
private fun ThemeMode.labelRes(): Int = when (this) {
    ThemeMode.LIGHT -> R.string.theme_light
    ThemeMode.DARK -> R.string.theme_dark
    ThemeMode.SYSTEM -> R.string.theme_system
}

@Composable
fun OnboardingScreen(viewModel: OnboardingViewModel = hiltViewModel()) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val themeMode by viewModel.themeMode.collectAsStateWithLifecycle()
    val c = HisabTheme.colors

    BackHandler(enabled = state.step != OnboardingStep.Welcome) { viewModel.onBack() }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(c.background)
            .systemBarsPadding()
            .imePadding()
            .padding(horizontal = 24.dp)
    ) {
        if (state.step != OnboardingStep.Welcome) {
            ProgressHeader(step = state.step)
        }

        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
        ) {
            AnimatedContent(
                targetState = state.step,
                transitionSpec = {
                    fadeIn(tween(HisabMotion.Medium)) togetherWith fadeOut(tween(HisabMotion.Short))
                },
                label = "onboarding-step"
            ) { step ->
                when (step) {
                    OnboardingStep.Welcome -> WelcomeStep()
                    OnboardingStep.Shop -> ShopStep(
                        name = state.shopName,
                        phone = state.phone,
                        nameError = state.nameError,
                        phoneError = state.phoneError,
                        onNameChange = viewModel::onShopNameChange,
                        onPhoneChange = viewModel::onPhoneChange
                    )
                    OnboardingStep.Currency -> CurrencyStep(state.currency, viewModel::onCurrencySelected)
                    OnboardingStep.Language -> LanguageStep(language, viewModel::onLanguageSelected)
                    OnboardingStep.Theme -> ThemeStep(
                        selected = themeMode,
                        onSelect = viewModel::onThemeSelected,
                        saveError = state.saveError
                    )
                }
            }
        }

        Footer(
            step = state.step,
            saving = state.saving,
            onBack = viewModel::onBack,
            onNext = viewModel::onNext
        )
    }
}

@Composable
private fun ProgressHeader(step: OnboardingStep) {
    val c = HisabTheme.colors
    val total = OnboardingStep.entries.size - 1 // Welcome is not counted
    val current = step.ordinal
    Column(Modifier.padding(top = 16.dp, bottom = 8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            for (i in 1..total) {
                Box(
                    Modifier
                        .weight(1f)
                        .height(4.dp)
                        .clip(RoundedCornerShape(2.dp))
                        .background(if (i <= current) c.accent else c.border)
                )
            }
        }
        Text(
            stringResource(R.string.step_counter, current, total),
            style = HisabText.metadata,
            color = c.textSecondary,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun StepHeader(@StringRes title: Int, @StringRes subtitle: Int) {
    val c = HisabTheme.colors
    Column(Modifier.padding(top = 16.dp, bottom = 24.dp)) {
        Text(stringResource(title), style = HisabText.screenTitle, color = c.textPrimary)
        Text(
            stringResource(subtitle),
            style = HisabText.body,
            color = c.textSecondary,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
private fun WelcomeStep() {
    val c = HisabTheme.colors
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 96.dp),
        horizontalAlignment = Alignment.Start
    ) {
        Box(
            Modifier.size(64.dp).clip(RoundedCornerShape(HisabRadius.card)).background(c.accent),
            contentAlignment = Alignment.Center
        ) {
            Text("H", style = HisabText.dashboardBalance, color = c.onAccent)
        }
        Spacer(Modifier.height(32.dp))
        Text(stringResource(R.string.welcome_title), style = HisabText.dashboardBalance, color = c.textPrimary)
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.welcome_tagline), style = HisabText.body, color = c.textSecondary)
    }
}

@Composable
private fun ShopStep(
    name: String,
    phone: String,
    nameError: Boolean,
    phoneError: Boolean,
    onNameChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit
) {
    Column {
        StepHeader(R.string.shop_title, R.string.shop_subtitle)
        PremiumTextField(
            value = name,
            onValueChange = onNameChange,
            label = stringResource(R.string.shop_name),
            errorText = if (nameError) stringResource(R.string.shop_name_error) else null
        )
        Spacer(Modifier.height(12.dp))
        PremiumTextField(
            value = phone,
            onValueChange = onPhoneChange,
            label = stringResource(R.string.shop_phone),
            keyboardType = KeyboardType.Phone,
            forceLtr = true,
            errorText = if (phoneError) stringResource(R.string.shop_phone_error) else null
        )
    }
}

@Composable
private fun CurrencyStep(selected: Currency, onSelect: (Currency) -> Unit) {
    val c = HisabTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StepHeader(R.string.currency_title, R.string.currency_subtitle)
        Currency.entries.forEach { currency ->
            SelectableOptionCard(
                title = stringResource(currency.nameRes()),
                subtitle = currency.code,
                selected = currency == selected,
                onClick = { onSelect(currency) },
                leading = {
                    Box(
                        Modifier.size(44.dp).clip(RoundedCornerShape(14.dp)).background(c.elevated),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(currency.symbol, style = HisabText.money, color = c.textPrimary)
                    }
                }
            )
        }
        Text(
            stringResource(R.string.currency_note),
            style = HisabText.supporting,
            color = c.textSecondary,
            modifier = Modifier.padding(top = 4.dp)
        )
    }
}

@Composable
private fun LanguageStep(selected: AppLanguage, onSelect: (AppLanguage) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StepHeader(R.string.language_title, R.string.language_subtitle)
        // Each language is always shown in its own script so it can be recognised whatever is selected now.
        SelectableOptionCard(
            title = "English",
            selected = selected == AppLanguage.ENGLISH,
            onClick = { onSelect(AppLanguage.ENGLISH) }
        )
        SelectableOptionCard(
            title = "اردو",
            selected = selected == AppLanguage.URDU,
            onClick = { onSelect(AppLanguage.URDU) }
        )
    }
}

@Composable
private fun ThemeStep(selected: ThemeMode, onSelect: (ThemeMode) -> Unit, saveError: Boolean) {
    val c = HisabTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        StepHeader(R.string.theme_title, R.string.theme_subtitle)
        ThemeMode.entries.forEach { mode ->
            SelectableOptionCard(
                title = stringResource(mode.labelRes()),
                selected = mode == selected,
                onClick = { onSelect(mode) }
            )
        }
        if (saveError) {
            Text(
                stringResource(R.string.save_error),
                style = HisabText.supporting,
                color = c.danger,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }
}

@Composable
private fun Footer(step: OnboardingStep, saving: Boolean, onBack: () -> Unit, onNext: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        when (step) {
            OnboardingStep.Welcome -> PrimaryActionButton(
                text = stringResource(R.string.get_started),
                onClick = onNext,
                modifier = Modifier.weight(1f)
            )
            else -> {
                SecondaryActionButton(
                    text = stringResource(R.string.back),
                    onClick = onBack,
                    enabled = !saving,
                    modifier = Modifier.weight(1f)
                )
                PrimaryActionButton(
                    text = stringResource(if (step == OnboardingStep.Theme) R.string.finish else R.string.next),
                    onClick = onNext,
                    enabled = !saving,
                    modifier = Modifier.weight(1f)
                )
            }
        }
    }
}
