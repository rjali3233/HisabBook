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
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.domain.LedgerValidation
import com.hisabbook.app.domain.LedgerProblem
import com.hisabbook.app.domain.Money
import com.hisabbook.app.ui.components.ConfirmFact
import com.hisabbook.app.ui.components.HistoricalConfirmDialog
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.MoneyInput
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.components.TransactionDateField
import com.hisabbook.app.ui.components.backdateErrorText
import com.hisabbook.app.ui.i18n.formatLocalDate
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import java.time.LocalDate

/**
 * "Add Previous Udhaar" and "Add Opening Balance": record a debt the customer already had, on its original date.
 * No bill, no products, no stock and no sale are created; the entry is a ledger row of its own kind.
 */
@Composable
fun HistoricalEntryScreen(
    onDone: () -> Unit,
    viewModel: HistoricalEntryViewModel = hiltViewModel()
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val s by viewModel.state.collectAsStateWithLifecycle()
    val c = HisabTheme.colors
    val locale = LocalConfiguration.current.locales[0]
    val previous = s.kind == HistoricalKind.Previous

    LaunchedEffect(s.saved) { if (s.saved) onDone() }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        val p = profile
        ScreenTopBar(
            title = stringResource(if (previous) R.string.previous_udhaar_title else R.string.opening_add_title),
            subtitle = p?.customer?.name,
            onBack = onDone
        )
        if (p == null) {
            LoadingState()
            return@Column
        }
        val balance = p.balanceMinor
        val entered = Money.parseToMinor(s.amount)?.takeIf { it > 0 && it <= LedgerValidation.MAX_ADJUSTMENT_MINOR }

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            PremiumCard {
                Text(stringResource(R.string.payment_balance_now), style = HisabText.supporting, color = c.textSecondary)
                Text(
                    Money.format(Math.abs(balance), currency).isolateLtr(),
                    style = HisabText.dashboardBalance,
                    color = when {
                        balance > 0 -> c.highlight
                        balance < 0 -> c.success
                        else -> c.textSecondary
                    }
                )
                Text(
                    stringResource(if (previous) R.string.previous_udhaar_info else R.string.opening_info),
                    style = HisabText.metadata, color = c.textSecondary
                )
            }

            MoneyInput(
                value = s.amount,
                onValueChange = viewModel::onAmount,
                label = stringResource(
                    R.string.label_required,
                    stringResource(if (previous) R.string.previous_amount else R.string.opening_amount)
                ),
                currencySymbol = currency.symbol,
                errorText = when {
                    s.amountTooLarge -> stringResource(R.string.amount_too_large)
                    s.amountInvalid -> stringResource(R.string.amount_error)
                    else -> null
                }
            )

            TransactionDateField(
                date = s.date,
                time = s.time,
                onDateChange = viewModel::onDate,
                onTimeChange = viewModel::onTime,
                label = stringResource(if (previous) R.string.previous_date_label else R.string.opening_date_label),
                allowTime = previous,
                errorText = backdateErrorText(s.dateProblem)
            )

            PremiumTextField(
                value = s.description,
                onValueChange = viewModel::onDescription,
                label = if (previous) stringResource(R.string.label_required, stringResource(R.string.previous_description))
                else stringResource(R.string.label_optional, stringResource(R.string.opening_description)),
                hint = if (previous) stringResource(R.string.previous_description_hint) else null,
                singleLine = true,
                errorText = when (s.descriptionProblem) {
                    LedgerProblem.DescriptionMissing -> stringResource(R.string.previous_error_description)
                    LedgerProblem.DescriptionTooLong -> stringResource(R.string.previous_error_description_long)
                    else -> null
                }
            )
            if (previous) {
                PremiumTextField(
                    value = s.memo,
                    onValueChange = viewModel::onMemo,
                    label = stringResource(R.string.label_optional, stringResource(R.string.previous_note)),
                    singleLine = false,
                    minLines = 2,
                    errorText = if (s.memoTooLong) stringResource(R.string.reason_too_long) else null
                )
            }

            // Live result: the total always rises by exactly the amount, whatever the date.
            if (entered != null) {
                val after = runCatching { Math.addExact(balance, entered) }.getOrNull()
                if (after != null) {
                    Text(
                        stringResource(R.string.historical_after_owes, Money.format(after, currency).isolateLtr()),
                        style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold),
                        color = c.highlight,
                        modifier = Modifier.padding(start = 4.dp)
                    )
                }
            }
            if (s.unavailable) {
                Text(stringResource(R.string.customer_archived_restore_first), style = HisabText.supporting, color = c.danger)
            }
            if (s.failed) {
                Text(stringResource(R.string.historical_save_failed), style = HisabText.supporting, color = c.danger)
            }
            Spacer(Modifier.height(8.dp))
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
                        previous -> R.string.previous_save
                        else -> R.string.opening_save
                    }
                ),
                onClick = viewModel::save,
                modifier = Modifier.weight(1.4f),
                enabled = !s.saving && !s.checking && !p.customer.archived
            )
        }
    }

    val confirmAmount = Money.parseToMinor(s.amount)?.takeIf { it > 0 && it <= LedgerValidation.MAX_ADJUSTMENT_MINOR }
    val owner = profile
    if (s.confirming && confirmAmount != null) {
        val facts = listOfNotNull(
            owner?.customer?.name?.let { ConfirmFact(stringResource(R.string.confirm_customer), it) },
            ConfirmFact(stringResource(R.string.confirm_amount), Money.format(confirmAmount, currency).isolateLtr()),
            ConfirmFact(
                stringResource(if (previous) R.string.confirm_udhaar_date else R.string.confirm_opening_date),
                formatLocalDate(s.date, locale)
            )
        )
        HistoricalConfirmDialog(
            title = stringResource(if (previous) R.string.confirm_previous_title else R.string.confirm_opening_title),
            facts = facts,
            note = stringResource(
                if (previous) R.string.confirm_previous_note else R.string.confirm_opening_note,
                formatLocalDate(LocalDate.now(), locale)
            ),
            confirmText = stringResource(R.string.confirm_save),
            busy = s.saving,
            warning = if (s.similarFound) stringResource(R.string.confirm_similar) else null,
            onConfirm = viewModel::confirm,
            onDismiss = viewModel::dismissConfirm
        )
    }
}
