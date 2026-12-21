package com.hisabbook.app.ui.customers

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.domain.CustomerInput
import com.hisabbook.app.domain.Money
import com.hisabbook.app.ui.components.InitialsAvatar
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.MoneyInput
import com.hisabbook.app.ui.components.ConfirmFact
import com.hisabbook.app.ui.components.HistoricalConfirmDialog
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.TransactionDateField
import com.hisabbook.app.ui.components.backdateErrorText
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.i18n.formatLocalDate
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

@Composable
fun CustomerFormScreen(
    onDone: () -> Unit,
    viewModel: CustomerFormViewModel = hiltViewModel()
) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val c = HisabTheme.colors

    LaunchedEffect(s.saved) { if (s.saved) onDone() }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        ScreenTopBar(
            title = stringResource(if (s.isEdit) R.string.edit_customer else R.string.add_customer),
            subtitle = if (s.isEdit) null else stringResource(R.string.customer_form_subtitle),
            onBack = onDone
        )
        if (s.loading) {
            LoadingState()
            return@Column
        }
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // The badge follows what is typed, so the person sees who they are adding.
            Box(Modifier.fillMaxWidth().padding(bottom = 8.dp), contentAlignment = Alignment.Center) {
                InitialsAvatar(name = s.name, size = 72.dp)
            }

            SectionLabel(stringResource(R.string.form_required_section))
            PremiumTextField(
                value = s.name,
                onValueChange = viewModel::onName,
                label = stringResource(R.string.label_required, stringResource(R.string.customer_name)),
                errorText = if (s.nameError) stringResource(R.string.customer_name_error) else null
            )

            Spacer(Modifier.height(24.dp))
            SectionLabel(stringResource(R.string.form_optional_section))
            PremiumTextField(
                value = s.phone,
                onValueChange = viewModel::onPhone,
                label = stringResource(R.string.label_optional, stringResource(R.string.customer_phone)),
                keyboardType = KeyboardType.Phone,
                forceLtr = true,
                errorText = when {
                    s.phoneError -> stringResource(R.string.shop_phone_error)
                    s.duplicatePhone -> stringResource(R.string.customer_phone_duplicate)
                    else -> null
                }
            )
            Spacer(Modifier.height(12.dp))
            PremiumTextField(
                value = s.address,
                onValueChange = viewModel::onAddress,
                label = stringResource(R.string.label_optional, stringResource(R.string.customer_address)),
                singleLine = false,
                minLines = 2
            )
            Spacer(Modifier.height(12.dp))
            if (s.isEdit) {
                PremiumCard {
                    Text(stringResource(R.string.opening_balance), style = HisabText.supporting, color = c.textSecondary)
                    Text(
                        Money.format(s.openingMinor, currency).isolateLtr(),
                        style = HisabText.money,
                        color = c.textPrimary,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                    Text(
                        stringResource(R.string.opening_balance_locked),
                        style = HisabText.metadata,
                        color = c.textSecondary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
            } else {
                MoneyInput(
                    value = s.opening,
                    onValueChange = viewModel::onOpening,
                    label = stringResource(R.string.label_optional, stringResource(R.string.opening_balance)),
                    currencySymbol = currency.symbol,
                    hint = stringResource(R.string.opening_balance_hint),
                    errorText = when {
                        s.openingTooLarge -> stringResource(R.string.amount_too_large)
                        s.openingError -> stringResource(R.string.amount_error)
                        else -> null
                    }
                )
                // Live explanation: the balance is never created silently, it is a visible ledger entry.
                val opening = CustomerInput.parseOpening(s.opening)
                Text(
                    if (opening is CustomerInput.Opening.Amount) {
                        stringResource(R.string.opening_balance_preview, Money.format(opening.minor, currency).isolateLtr())
                    } else {
                        stringResource(R.string.opening_balance_ledger_note)
                    },
                    style = HisabText.metadata,
                    color = if (opening is CustomerInput.Opening.Amount) c.highlight else c.textSecondary,
                    modifier = Modifier.padding(top = 8.dp, start = 4.dp, end = 4.dp)
                )
                // The date an existing balance counts from (an old debt carries its real date, not today's).
                if (opening is CustomerInput.Opening.Amount) {
                    Spacer(Modifier.height(12.dp))
                    TransactionDateField(
                        date = s.openingDate,
                        time = null,
                        onDateChange = viewModel::onOpeningDate,
                        onTimeChange = {},
                        label = stringResource(R.string.opening_date_label),
                        allowTime = false,
                        errorText = backdateErrorText(s.openingDateProblem)
                    )
                }
            }
            Spacer(Modifier.height(12.dp))
            PremiumTextField(
                value = s.notes,
                onValueChange = viewModel::onNotes,
                label = stringResource(R.string.label_optional, stringResource(R.string.customer_notes)),
                singleLine = false,
                minLines = 3
            )
            if (s.saveError) {
                Text(
                    stringResource(R.string.save_customer_error),
                    style = HisabText.supporting,
                    color = c.danger,
                    modifier = Modifier.padding(top = 12.dp)
                )
            }
            Spacer(Modifier.height(16.dp))
        }

        Box(Modifier.fillMaxWidth().height(1.dp).background(c.border))
        Row(
            Modifier.fillMaxWidth().background(c.background).padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            SecondaryActionButton(stringResource(R.string.cancel), onDone, Modifier.weight(1f), enabled = !s.saving)
            PrimaryActionButton(
                text = stringResource(
                    when {
                        s.saving -> R.string.bill_saving
                        s.isEdit -> R.string.save
                        else -> R.string.save_customer
                    }
                ),
                onClick = viewModel::save,
                modifier = Modifier.weight(1.4f),
                enabled = !s.saving
            )
        }
    }

    val openingForDialog = CustomerInput.parseOpening(s.opening)
    if (s.confirming && openingForDialog is CustomerInput.Opening.Amount) {
        val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
        HistoricalConfirmDialog(
            title = stringResource(R.string.confirm_opening_title),
            facts = listOf(
                ConfirmFact(stringResource(R.string.confirm_customer), s.name.trim()),
                ConfirmFact(stringResource(R.string.confirm_amount), Money.format(openingForDialog.minor, currency).isolateLtr()),
                ConfirmFact(stringResource(R.string.confirm_opening_date), formatLocalDate(s.openingDate, locale))
            ),
            note = stringResource(R.string.confirm_opening_note, formatLocalDate(java.time.LocalDate.now(), locale)),
            confirmText = stringResource(R.string.confirm_save),
            busy = s.saving,
            onConfirm = viewModel::confirmOpening,
            onDismiss = viewModel::dismissConfirm
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold),
        color = HisabTheme.colors.highlight,
        modifier = Modifier.padding(bottom = 10.dp, start = 4.dp)
    )
}
