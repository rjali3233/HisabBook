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
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.PaymentRules
import com.hisabbook.app.ui.components.ConfirmFact
import com.hisabbook.app.ui.components.HistoricalConfirmDialog
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.TransactionDateField
import com.hisabbook.app.ui.components.backdateErrorText
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.MoneyInput
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.i18n.formatLocalDate
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme

@Composable
fun ReceivePaymentScreen(
    onDone: () -> Unit,
    viewModel: ReceivePaymentViewModel = hiltViewModel()
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val s by viewModel.state.collectAsStateWithLifecycle()
    val c = HisabTheme.colors

    LaunchedEffect(s.saved) { if (s.saved) onDone() }

    Column(Modifier.fillMaxSize().background(c.background).imePadding()) {
        val p = profile
        ScreenTopBar(
            title = stringResource(R.string.receive_payment),
            subtitle = p?.customer?.name,
            onBack = onDone
        )
        if (p == null) {
            LoadingState()
            return@Column
        }
        val balance = p.balanceMinor
        val entered = PaymentRules.check(s.amount, s.note).amountMinor

        Column(
            Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp, vertical = 8.dp)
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
                    stringResource(
                        when {
                            balance > 0 -> R.string.owes_you
                            balance < 0 -> R.string.advance_paid
                            else -> R.string.settled
                        }
                    ),
                    style = HisabText.metadata, color = c.textSecondary
                )
            }
            Spacer(Modifier.height(16.dp))

            MoneyInput(
                value = s.amount,
                onValueChange = viewModel::onAmount,
                label = stringResource(R.string.label_required, stringResource(R.string.payment_amount)),
                currencySymbol = currency.symbol,
                errorText = when {
                    s.amountTooLarge -> stringResource(R.string.amount_too_large)
                    s.amountInvalid -> stringResource(R.string.amount_error)
                    else -> null
                }
            )
            if (balance > 0) {
                Spacer(Modifier.height(8.dp))
                Row { HisabChip(stringResource(R.string.payment_full_balance), false, viewModel::fillFullBalance) }
            }
            Spacer(Modifier.height(12.dp))
            TransactionDateField(
                date = s.date,
                time = s.time,
                onDateChange = viewModel::onDate,
                onTimeChange = viewModel::onTime,
                label = stringResource(R.string.payment_date_label),
                errorText = backdateErrorText(s.dateProblem)
            )
            Spacer(Modifier.height(12.dp))
            PremiumTextField(
                value = s.note,
                onValueChange = viewModel::onNote,
                label = stringResource(R.string.label_optional, stringResource(R.string.payment_note)),
                singleLine = false,
                minLines = 2,
                errorText = if (s.noteTooLong) stringResource(R.string.reason_too_long) else null
            )

            // Live result with the same rules the save step uses.
            if (entered != null) {
                val after = PaymentRules.balanceAfter(balance, entered)
                if (after != null) {
                    Text(
                        stringResource(
                            if (after < 0) R.string.payment_after_advance else R.string.payment_after_owes,
                            Money.format(Math.abs(after), currency).isolateLtr()
                        ),
                        style = HisabText.supporting.copy(fontWeight = FontWeight.SemiBold),
                        color = if (after < 0) c.success else c.highlight,
                        modifier = Modifier.padding(top = 12.dp, start = 4.dp)
                    )
                }
                if (PaymentRules.isAdvance(balance, entered)) {
                    Text(
                        stringResource(R.string.payment_advance_warning),
                        style = HisabText.metadata, color = c.warning,
                        modifier = Modifier.padding(top = 4.dp, start = 4.dp)
                    )
                }
            }
            if (s.unavailable) {
                Text(
                    stringResource(R.string.payment_error_unavailable),
                    style = HisabText.supporting, color = c.danger, modifier = Modifier.padding(top = 12.dp)
                )
            }
            if (s.failed) {
                Text(
                    stringResource(R.string.payment_error_save),
                    style = HisabText.supporting, color = c.danger, modifier = Modifier.padding(top = 12.dp)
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
                text = stringResource(if (s.saving) R.string.bill_saving else R.string.payment_save),
                onClick = viewModel::save,
                modifier = Modifier.weight(1.4f),
                enabled = !s.saving && !p.customer.archived
            )
        }
    }

    val confirmAmount = PaymentRules.check(s.amount, s.note).amountMinor
    val ownerProfile = profile
    if (s.confirming && confirmAmount != null) {
        val locale = LocalConfiguration.current.locales[0]
        val facts = listOfNotNull(
            ownerProfile?.customer?.name?.let { ConfirmFact(stringResource(R.string.confirm_customer), it) },
            ConfirmFact(stringResource(R.string.confirm_amount), Money.format(confirmAmount, currency).isolateLtr()),
            ConfirmFact(stringResource(R.string.confirm_payment_date), formatLocalDate(s.date, locale))
        )
        HistoricalConfirmDialog(
            title = stringResource(R.string.confirm_payment_title),
            facts = facts,
            note = stringResource(R.string.confirm_payment_note, formatLocalDate(java.time.LocalDate.now(), locale)),
            confirmText = stringResource(R.string.confirm_save),
            busy = s.saving,
            onConfirm = viewModel::confirmHistorical,
            onDismiss = viewModel::dismissConfirm
        )
    }
}
