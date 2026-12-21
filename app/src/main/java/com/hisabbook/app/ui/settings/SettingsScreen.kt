package com.hisabbook.app.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.domain.AppLanguage
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SelectableOptionCard
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.icons.HisabIcons
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.theme.ThemeMode

private fun Currency.nameRes(): Int = when (this) {
    Currency.PKR -> R.string.currency_pkr
    Currency.USD -> R.string.currency_usd
    Currency.GBP -> R.string.currency_gbp
    Currency.SAR -> R.string.currency_sar
    Currency.AED -> R.string.currency_aed
    Currency.EUR -> R.string.currency_eur
}

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onOpenCategories: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val c = HisabTheme.colors
    val theme by viewModel.themeMode.collectAsStateWithLifecycle()
    val language by viewModel.language.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val allowNegative by viewModel.allowNegativeStock.collectAsStateWithLifecycle()
    val form by viewModel.form.collectAsStateWithLifecycle()

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        ScreenTopBar(title = stringResource(R.string.settings_title), onBack = onBack)

        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // ---- Language ---------------------------------------------------------------------------------
            SectionTitle(HisabIcons.Language, R.string.settings_section_language)
            // Language names are shown in their own language on purpose, so they can be found from either UI.
            SelectableOptionCard(
                title = "English",
                selected = language == AppLanguage.ENGLISH,
                onClick = { viewModel.setLanguage(AppLanguage.ENGLISH) }
            )
            SelectableOptionCard(
                title = "اردو",
                selected = language == AppLanguage.URDU,
                onClick = { viewModel.setLanguage(AppLanguage.URDU) }
            )
            Note(R.string.settings_language_note)

            // ---- Appearance -------------------------------------------------------------------------------
            SectionTitle(HisabIcons.Theme, R.string.settings_section_appearance)
            SelectableOptionCard(
                title = stringResource(R.string.theme_system),
                selected = theme == ThemeMode.SYSTEM,
                onClick = { viewModel.setThemeMode(ThemeMode.SYSTEM) }
            )
            SelectableOptionCard(
                title = stringResource(R.string.theme_light),
                selected = theme == ThemeMode.LIGHT,
                onClick = { viewModel.setThemeMode(ThemeMode.LIGHT) }
            )
            SelectableOptionCard(
                title = stringResource(R.string.theme_dark),
                selected = theme == ThemeMode.DARK,
                onClick = { viewModel.setThemeMode(ThemeMode.DARK) }
            )

            // ---- Currency (read-only) ---------------------------------------------------------------------
            SectionTitle(HisabIcons.Cash, R.string.settings_section_currency)
            PremiumCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        stringResource(currency.nameRes()),
                        style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                        color = c.textPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Text("${currency.code} ${currency.symbol}".isolateLtr(), style = HisabText.money, color = c.highlight)
                }
                Text(
                    stringResource(R.string.settings_currency_locked),
                    style = HisabText.metadata,
                    color = c.textSecondary,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }

            // ---- Shop information -------------------------------------------------------------------------
            SectionTitle(HisabIcons.Invoice, R.string.settings_section_shop)
            PremiumCard {
                PremiumTextField(
                    value = form.name,
                    onValueChange = viewModel::onNameChange,
                    label = stringResource(R.string.shop_name),
                    errorText = if (form.nameError) stringResource(R.string.shop_name_error) else null
                )
                Spacer(Modifier.height(10.dp))
                PremiumTextField(
                    value = form.phone,
                    onValueChange = viewModel::onPhoneChange,
                    label = stringResource(R.string.shop_phone),
                    keyboardType = KeyboardType.Phone,
                    forceLtr = true,
                    errorText = if (form.phoneError) stringResource(R.string.shop_phone_error) else null
                )
                Spacer(Modifier.height(12.dp))
                PrimaryActionButton(
                    text = stringResource(R.string.settings_shop_save),
                    onClick = viewModel::saveShop,
                    enabled = form.loaded && form.dirty && !form.saving,
                    modifier = Modifier.fillMaxWidth(),
                    icon = HisabIcons.Check
                )
                if (form.saved) {
                    StatusLine(HisabIcons.Success, R.string.settings_saved, c.success)
                } else if (form.saveFailed) {
                    StatusLine(HisabIcons.Error, R.string.settings_save_failed, c.danger)
                }
            }

            // ---- App preferences --------------------------------------------------------------------------
            SectionTitle(HisabIcons.Settings, R.string.settings_section_preferences)
            PremiumCard {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f).padding(end = 12.dp)) {
                        Text(
                            stringResource(R.string.negative_stock_title),
                            style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                            color = c.textPrimary
                        )
                        Text(
                            stringResource(
                                if (allowNegative) R.string.negative_stock_on else R.string.negative_stock_off
                            ),
                            style = HisabText.metadata,
                            color = c.textSecondary
                        )
                    }
                    Switch(
                        checked = allowNegative,
                        onCheckedChange = viewModel::setAllowNegativeStock,
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = c.onAccent, checkedTrackColor = c.accent,
                            uncheckedThumbColor = c.textSecondary, uncheckedTrackColor = c.elevated,
                            uncheckedBorderColor = c.border
                        )
                    )
                }
            }
            PremiumCard(onClick = onOpenCategories) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(HisabIcons.Product, contentDescription = null, tint = c.accent, modifier = Modifier.size(22.dp))
                    Text(
                        stringResource(R.string.categories_title),
                        style = HisabText.body.copy(fontWeight = FontWeight.SemiBold),
                        color = c.textPrimary,
                        modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                    )
                    // ChevronForward is auto-mirrored, so it points the right way in both directions.
                    Icon(HisabIcons.ChevronForward, contentDescription = null, tint = c.textSecondary)
                }
            }
        }
    }
}

@Composable
private fun SectionTitle(icon: ImageVector, titleRes: Int) {
    val c = HisabTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 2.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = c.accent, modifier = Modifier.size(20.dp))
        Text(
            stringResource(titleRes),
            style = HisabText.sectionHeading,
            color = c.textPrimary,
            modifier = Modifier.padding(start = 10.dp)
        )
    }
}

@Composable
private fun Note(textRes: Int) {
    Text(
        stringResource(textRes),
        style = HisabText.metadata,
        color = HisabTheme.colors.textSecondary,
        modifier = Modifier.padding(horizontal = 4.dp)
    )
}

@Composable
private fun StatusLine(icon: ImageVector, textRes: Int, color: androidx.compose.ui.graphics.Color) {
    Row(
        modifier = Modifier.padding(top = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(18.dp))
        Text(
            stringResource(textRes),
            style = HisabText.supporting,
            color = color,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}
