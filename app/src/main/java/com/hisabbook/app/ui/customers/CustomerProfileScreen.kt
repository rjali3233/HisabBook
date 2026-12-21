package com.hisabbook.app.ui.customers

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.data.db.CustomerDeleteResult
import com.hisabbook.app.ui.components.lastUdhaarValue
import com.hisabbook.app.data.db.LedgerRow
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.data.repo.LedgerActionResult
import com.hisabbook.app.domain.LedgerFilter
import com.hisabbook.app.domain.Money
import com.hisabbook.app.ui.components.BalanceCard
import com.hisabbook.app.ui.components.ConfirmationDialog
import com.hisabbook.app.ui.components.DateRangeFilter
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.ReasonDialog
import com.hisabbook.app.ui.components.FinancialSummaryCard
import com.hisabbook.app.ui.components.DateCorrectionDialog
import com.hisabbook.app.ui.components.dateCorrectionError
import com.hisabbook.app.data.db.DateCorrectionResult
import com.hisabbook.app.ui.components.dateOrUnavailable
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PremiumCard
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
import com.hisabbook.app.ui.i18n.formatDate
import com.hisabbook.app.ui.i18n.formatDateTime
import com.hisabbook.app.ui.i18n.isolateLtr
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import com.hisabbook.app.ui.icons.HisabIcons
<<<<<<< HEAD
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.components.InitialsAvatar
import com.hisabbook.app.ui.components.SectionHeader
import com.hisabbook.app.ui.components.StatTile
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.theme.HisabRadius
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height

@Composable
fun CustomerProfileScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onNewUdhaar: (Long) -> Unit,
    onReceivePayment: (Long) -> Unit,
    onAddPreviousUdhaar: (Long) -> Unit,
    onAddOpeningBalance: (Long) -> Unit,
    onStatement: (Long) -> Unit,
    onBills: (Long) -> Unit,
    onOpenBill: (Long) -> Unit,
    onPaymentReceipt: (Long) -> Unit,
    viewModel: CustomerProfileViewModel = hiltViewModel()
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    var confirmArchive by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var blocked by remember { mutableStateOf<CustomerDeleteResult.Restricted?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val msgDeleted = stringResource(R.string.customer_deleted)
    val msgDeleteFailed = stringResource(R.string.customer_delete_failed)
    val msgArchived = stringResource(R.string.customer_archived_msg)
    var adjustOpen by remember { mutableStateOf(false) }
    var adjustResult by remember { mutableStateOf<LedgerActionResult?>(null) }
    var reverseTarget by remember { mutableStateOf<LedgerRow?>(null) }
    var reverseResult by remember { mutableStateOf<LedgerActionResult?>(null) }
    var dateTarget by remember { mutableStateOf<LedgerRow?>(null) }
    var dateResult by remember { mutableStateOf<DateCorrectionResult?>(null) }
    var dateBusy by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.background)) {
        val p = profile
        ScreenTopBar(title = p?.customer?.name.orEmpty(), onBack = onBack)
        if (p == null) {
            LoadingState()
        } else {
            val customer = p.customer
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val (amount, statusRes, statusColor) = when {
                        p.balanceMinor > 0 -> Triple(Money.format(p.balanceMinor, currency), R.string.owes_you, c.accent)
                        p.balanceMinor == 0L -> Triple(Money.format(0, currency), R.string.settled, c.success)
                        else -> Triple(Money.format(-p.balanceMinor, currency), R.string.advance_paid, c.success)
                    }
                    PremiumCard(shape = RoundedCornerShape(HisabRadius.balanceCard)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InitialsAvatar(customer.name, size = 64.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    customer.name,
                                    style = HisabText.sectionHeading.copy(fontWeight = FontWeight.Bold), color = c.textPrimary,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                if (!customer.phone.isNullOrBlank()) {
                                    Text(customer.phone.isolateLtr(), style = HisabText.supporting, color = c.textSecondary, maxLines = 1)
                                }
                                if (customer.archived) {
                                    StatusChip(stringResource(R.string.archived_badge), c.warning)
                                }
                            }
                        }
                        Text(
                            stringResource(R.string.current_balance),
                            style = HisabText.supporting, color = c.textSecondary,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                        Text(
                            amount.isolateLtr(),
                            style = HisabText.dashboardBalance,
                            color = if (p.balanceMinor > 0) c.highlight else c.textPrimary,
                            maxLines = 1
                        )
                        StatusChip(stringResource(statusRes), statusColor, Modifier.padding(top = 6.dp))
                        if (!customer.archived) {
                            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                PrimaryActionButton(
                                    stringResource(R.string.receive_payment),
                                    { onReceivePayment(customer.id) },
                                    Modifier.weight(1f),
                                    icon = HisabIcons.Payment
                                )
                                SecondaryActionButton(
                                    stringResource(R.string.new_udhaar),
                                    { onNewUdhaar(customer.id) },
                                    Modifier.weight(1f),
                                    icon = HisabIcons.Udhaar
                                )
                            }
                        }
                    }
                }
                item {
                    // The sale date and the payment date are kept apart: a payment never moves the udhaar date.
                    PremiumCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatTile(
                                    stringResource(R.string.total_credit_sales),
                                    Money.format(p.totalCreditSalesMinor, currency),
                                    Modifier.weight(1f).fillMaxHeight(), c.accent
                                )
                                StatTile(
                                    stringResource(R.string.total_payments),
                                    Money.format(p.totalPaymentsMinor, currency),
                                    Modifier.weight(1f).fillMaxHeight(), c.success
                                )
                            }
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatTile(
                                    stringResource(R.string.last_udhaar),
                                    lastUdhaarValue(p.lastUdhaarTime, p.balanceMinor, p.ledgerEntryCount > 0 || p.transactionCount > 0, locale),
                                    Modifier.weight(1f).fillMaxHeight()
                                )
                                StatTile(
                                    stringResource(R.string.last_payment),
                                    p.lastPaymentTime?.let { dateOrUnavailable(it, locale) } ?: stringResource(R.string.no_payment_yet),
                                    Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatTile(
                                    stringResource(R.string.transaction_count),
                                    p.transactionCount.toString(),
                                    Modifier.weight(1f).fillMaxHeight()
                                )
                                StatTile(
                                    stringResource(R.string.last_transaction),
                                    p.lastTransactionTime?.let { dateOrUnavailable(it, locale) } ?: stringResource(R.string.none_yet),
                                    Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
                if (!customer.address.isNullOrBlank() || !customer.notes.isNullOrBlank()) {
                    item {
                        PremiumCard {
                            if (!customer.address.isNullOrBlank()) {
                                Text(stringResource(R.string.customer_address), style = HisabText.metadata, color = c.textSecondary)
                                Text(customer.address, style = HisabText.body, color = c.textPrimary)
                            }
                            if (!customer.notes.isNullOrBlank()) {
                                Text(
                                    stringResource(R.string.customer_notes),
                                    style = HisabText.metadata, color = c.textSecondary,
                                    modifier = Modifier.padding(top = if (customer.address.isNullOrBlank()) 0.dp else 12.dp)
                                )
                                Text(customer.notes, style = HisabText.body, color = c.textPrimary)
                            }
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryActionButton(
                            stringResource(R.string.view_statement),
                            { onStatement(customer.id) },
                            Modifier.weight(1f),
                            icon = HisabIcons.Invoice
                        )
                        SecondaryActionButton(
                            stringResource(R.string.customer_bills),
                            { onBills(customer.id) },
                            Modifier.weight(1f),
                            icon = HisabIcons.Billing
                        )
                    }
                }
                item {
                    // Everything else lives in one quiet card of visible icon actions (never behind a long-press).
                    PremiumCard {
                        if (!customer.archived) {
                            Row(Modifier.fillMaxWidth()) {
                                CardActionButton(HisabIcons.Calendar, stringResource(R.string.action_add_previous), { onAddPreviousUdhaar(customer.id) }, Modifier.weight(1f))
                                CardActionButton(HisabIcons.Add, stringResource(R.string.action_add_opening), { onAddOpeningBalance(customer.id) }, Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth()) {
                                CardActionButton(HisabIcons.Edit, stringResource(R.string.adjust_balance), { adjustResult = null; adjustOpen = true }, Modifier.weight(1f))
                                CardActionButton(HisabIcons.Edit, stringResource(R.string.edit_customer), { onEdit(customer.id) }, Modifier.weight(1f))
                            }
                        } else {
                            Row(Modifier.fillMaxWidth()) {
                                CardActionButton(HisabIcons.Edit, stringResource(R.string.edit_customer), { onEdit(customer.id) }, Modifier.weight(1f))
                            }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            if (customer.archived) {
                                CardActionButton(HisabIcons.Archive, stringResource(R.string.unarchive_customer), { viewModel.setArchived(false) }, Modifier.weight(1f))
                            } else {
                                CardActionButton(HisabIcons.Archive, stringResource(R.string.archive_customer), { confirmArchive = true }, Modifier.weight(1f))
                            }
                            CardActionButton(HisabIcons.Delete, stringResource(R.string.delete_customer), { confirmDelete = true }, Modifier.weight(1f), tint = c.danger)
                        }
                    }
                }
                item { SectionHeader(stringResource(R.string.ledger_title), Modifier.padding(top = 8.dp)) }
                item {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            LedgerFilter.All to R.string.ledger_filter_all,
                            LedgerFilter.Sales to R.string.ledger_filter_sales,
                            LedgerFilter.Payments to R.string.ledger_filter_payments,
                            LedgerFilter.Corrections to R.string.ledger_filter_corrections,
                            LedgerFilter.Previous to R.string.ledger_filter_previous
                        ).forEach { (f, label) ->
                            HisabChip(stringResource(label), filter == f, { viewModel.filter.value = f })
                        }
                    }
                }
                item {
                    DateRangeFilter(selection = selection, onSelect = { viewModel.selection.value = it })
                }
                if (ledger.isEmpty()) {
                    item {
                        val anyFilter = filter != LedgerFilter.All || selection.preset != com.hisabbook.app.domain.DatePreset.AllTime
                        Text(
                            stringResource(if (anyFilter) R.string.ledger_no_match else R.string.ledger_empty),
                            style = HisabText.body,
                            color = c.textSecondary
                        )
                    }
                } else {
                    ledgerGroups(
                        rows = ledger, currency = currency, locale = locale,
                        onOpenBill = onOpenBill,
                        onPaymentReceipt = onPaymentReceipt,
                        onReverse = { reverseResult = null; reverseTarget = it },
                        onCorrectDate = { dateResult = null; dateTarget = it }
                    )
                }
            }
        }
    }

    if (adjustOpen) {
        AdjustmentDialog(
            currency = currency,
            busy = busy,
            result = adjustResult,
            onSubmit = { direction, amount, note, requestId ->
                busy = true
                viewModel.adjust(amount, direction, note, requestId) { r ->
                    busy = false
                    if (r is LedgerActionResult.Success) { adjustOpen = false; adjustResult = null } else adjustResult = r
                }
            },
            onDismiss = { adjustOpen = false; adjustResult = null }
        )
    }

    dateTarget?.let { target ->
        DateCorrectionDialog(
            currentEffectiveMillis = target.entry.entryTime,
            locale = locale,
            errorText = dateCorrectionError(dateResult),
            busy = dateBusy,
            onConfirm = { day, reason ->
                dateBusy = true
                viewModel.correctDate(target, day, reason) { r ->
                    dateBusy = false
                    if (r is DateCorrectionResult.Saved) { dateTarget = null; dateResult = null } else dateResult = r
                }
            },
            onDismiss = { dateTarget = null; dateResult = null }
        )
    }

    reverseTarget?.let { target ->
        val isSale = target.entry.type == LedgerType.SALE
        ReasonDialog(
            title = stringResource(if (isSale) R.string.reverse_bill_title else R.string.reverse_payment_title),
            body = stringResource(if (isSale) R.string.reverse_bill_body else R.string.reverse_payment_body),
            confirmText = stringResource(R.string.reverse),
            errorText = reversalErrorText(reverseResult),
            busy = busy,
            onConfirm = { reason ->
                busy = true
                viewModel.reverse(target.entry.id, reason) { r ->
                    busy = false
                    // "Already reversed" means the goal is met; close and let the list show the badge.
                    if (r is LedgerActionResult.Success || r is LedgerActionResult.AlreadyDone) {
                        reverseTarget = null; reverseResult = null
                    } else reverseResult = r
                }
            },
            onDismiss = { reverseTarget = null; reverseResult = null }
        )
    }


    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.delete_customer_title),
            body = stringResource(R.string.delete_customer_body),
            confirmText = stringResource(R.string.delete_customer),
            dismissText = stringResource(R.string.cancel),
            destructive = true,
=======
<<<<<<< HEAD
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import com.hisabbook.app.ui.components.CardActionButton
import com.hisabbook.app.ui.components.InitialsAvatar
import com.hisabbook.app.ui.components.SectionHeader
import com.hisabbook.app.ui.components.StatTile
import com.hisabbook.app.ui.components.StatusChip
import com.hisabbook.app.ui.theme.HisabRadius
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.height

@Composable
fun CustomerProfileScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onNewUdhaar: (Long) -> Unit,
    onReceivePayment: (Long) -> Unit,
    onAddPreviousUdhaar: (Long) -> Unit,
    onAddOpeningBalance: (Long) -> Unit,
    onStatement: (Long) -> Unit,
    onBills: (Long) -> Unit,
    onOpenBill: (Long) -> Unit,
    onPaymentReceipt: (Long) -> Unit,
    viewModel: CustomerProfileViewModel = hiltViewModel()
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    var confirmArchive by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var blocked by remember { mutableStateOf<CustomerDeleteResult.Restricted?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val msgDeleted = stringResource(R.string.customer_deleted)
    val msgDeleteFailed = stringResource(R.string.customer_delete_failed)
    val msgArchived = stringResource(R.string.customer_archived_msg)
    var adjustOpen by remember { mutableStateOf(false) }
    var adjustResult by remember { mutableStateOf<LedgerActionResult?>(null) }
    var reverseTarget by remember { mutableStateOf<LedgerRow?>(null) }
    var reverseResult by remember { mutableStateOf<LedgerActionResult?>(null) }
    var dateTarget by remember { mutableStateOf<LedgerRow?>(null) }
    var dateResult by remember { mutableStateOf<DateCorrectionResult?>(null) }
    var dateBusy by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.background)) {
        val p = profile
        ScreenTopBar(title = p?.customer?.name.orEmpty(), onBack = onBack)
        if (p == null) {
            LoadingState()
        } else {
            val customer = p.customer
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val (amount, statusRes, statusColor) = when {
                        p.balanceMinor > 0 -> Triple(Money.format(p.balanceMinor, currency), R.string.owes_you, c.accent)
                        p.balanceMinor == 0L -> Triple(Money.format(0, currency), R.string.settled, c.success)
                        else -> Triple(Money.format(-p.balanceMinor, currency), R.string.advance_paid, c.success)
                    }
                    PremiumCard(shape = RoundedCornerShape(HisabRadius.balanceCard)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            InitialsAvatar(customer.name, size = 64.dp)
                            Spacer(Modifier.width(14.dp))
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    customer.name,
                                    style = HisabText.sectionHeading.copy(fontWeight = FontWeight.Bold), color = c.textPrimary,
                                    maxLines = 2, overflow = TextOverflow.Ellipsis
                                )
                                if (!customer.phone.isNullOrBlank()) {
                                    Text(customer.phone.isolateLtr(), style = HisabText.supporting, color = c.textSecondary, maxLines = 1)
                                }
                                if (customer.archived) {
                                    StatusChip(stringResource(R.string.archived_badge), c.warning)
                                }
                            }
                        }
                        Text(
                            stringResource(R.string.current_balance),
                            style = HisabText.supporting, color = c.textSecondary,
                            modifier = Modifier.padding(top = 16.dp)
                        )
                        Text(
                            amount.isolateLtr(),
                            style = HisabText.dashboardBalance,
                            color = if (p.balanceMinor > 0) c.highlight else c.textPrimary,
                            maxLines = 1
                        )
                        StatusChip(stringResource(statusRes), statusColor, Modifier.padding(top = 6.dp))
                        if (!customer.archived) {
                            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                PrimaryActionButton(
                                    stringResource(R.string.receive_payment),
                                    { onReceivePayment(customer.id) },
                                    Modifier.weight(1f),
                                    icon = HisabIcons.Payment
                                )
                                SecondaryActionButton(
                                    stringResource(R.string.new_udhaar),
                                    { onNewUdhaar(customer.id) },
                                    Modifier.weight(1f),
                                    icon = HisabIcons.Udhaar
                                )
                            }
                        }
                    }
                }
                item {
                    // The sale date and the payment date are kept apart: a payment never moves the udhaar date.
                    PremiumCard {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatTile(
                                    stringResource(R.string.total_credit_sales),
                                    Money.format(p.totalCreditSalesMinor, currency),
                                    Modifier.weight(1f).fillMaxHeight(), c.accent
                                )
                                StatTile(
                                    stringResource(R.string.total_payments),
                                    Money.format(p.totalPaymentsMinor, currency),
                                    Modifier.weight(1f).fillMaxHeight(), c.success
                                )
                            }
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatTile(
                                    stringResource(R.string.last_udhaar),
                                    lastUdhaarValue(p.lastUdhaarTime, p.balanceMinor, p.ledgerEntryCount > 0 || p.transactionCount > 0, locale),
                                    Modifier.weight(1f).fillMaxHeight()
                                )
                                StatTile(
                                    stringResource(R.string.last_payment),
                                    p.lastPaymentTime?.let { dateOrUnavailable(it, locale) } ?: stringResource(R.string.no_payment_yet),
                                    Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                            Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                StatTile(
                                    stringResource(R.string.transaction_count),
                                    p.transactionCount.toString(),
                                    Modifier.weight(1f).fillMaxHeight()
                                )
                                StatTile(
                                    stringResource(R.string.last_transaction),
                                    p.lastTransactionTime?.let { dateOrUnavailable(it, locale) } ?: stringResource(R.string.none_yet),
                                    Modifier.weight(1f).fillMaxHeight()
                                )
                            }
                        }
                    }
                }
                if (!customer.address.isNullOrBlank() || !customer.notes.isNullOrBlank()) {
                    item {
                        PremiumCard {
                            if (!customer.address.isNullOrBlank()) {
                                Text(stringResource(R.string.customer_address), style = HisabText.metadata, color = c.textSecondary)
                                Text(customer.address, style = HisabText.body, color = c.textPrimary)
                            }
                            if (!customer.notes.isNullOrBlank()) {
                                Text(
                                    stringResource(R.string.customer_notes),
                                    style = HisabText.metadata, color = c.textSecondary,
                                    modifier = Modifier.padding(top = if (customer.address.isNullOrBlank()) 0.dp else 12.dp)
                                )
                                Text(customer.notes, style = HisabText.body, color = c.textPrimary)
                            }
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryActionButton(
                            stringResource(R.string.view_statement),
                            { onStatement(customer.id) },
                            Modifier.weight(1f),
                            icon = HisabIcons.Invoice
                        )
                        SecondaryActionButton(
                            stringResource(R.string.customer_bills),
                            { onBills(customer.id) },
                            Modifier.weight(1f),
                            icon = HisabIcons.Billing
                        )
                    }
                }
                item {
                    // Everything else lives in one quiet card of visible icon actions (never behind a long-press).
                    PremiumCard {
                        if (!customer.archived) {
                            Row(Modifier.fillMaxWidth()) {
                                CardActionButton(HisabIcons.Calendar, stringResource(R.string.action_add_previous), { onAddPreviousUdhaar(customer.id) }, Modifier.weight(1f))
                                CardActionButton(HisabIcons.Add, stringResource(R.string.action_add_opening), { onAddOpeningBalance(customer.id) }, Modifier.weight(1f))
                            }
                            Row(Modifier.fillMaxWidth()) {
                                CardActionButton(HisabIcons.Edit, stringResource(R.string.adjust_balance), { adjustResult = null; adjustOpen = true }, Modifier.weight(1f))
                                CardActionButton(HisabIcons.Edit, stringResource(R.string.edit_customer), { onEdit(customer.id) }, Modifier.weight(1f))
                            }
                        } else {
                            Row(Modifier.fillMaxWidth()) {
                                CardActionButton(HisabIcons.Edit, stringResource(R.string.edit_customer), { onEdit(customer.id) }, Modifier.weight(1f))
                            }
                        }
                        Row(Modifier.fillMaxWidth()) {
                            if (customer.archived) {
                                CardActionButton(HisabIcons.Archive, stringResource(R.string.unarchive_customer), { viewModel.setArchived(false) }, Modifier.weight(1f))
                            } else {
                                CardActionButton(HisabIcons.Archive, stringResource(R.string.archive_customer), { confirmArchive = true }, Modifier.weight(1f))
                            }
                            CardActionButton(HisabIcons.Delete, stringResource(R.string.delete_customer), { confirmDelete = true }, Modifier.weight(1f), tint = c.danger)
                        }
                    }
                }
                item { SectionHeader(stringResource(R.string.ledger_title), Modifier.padding(top = 8.dp)) }
                item {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            LedgerFilter.All to R.string.ledger_filter_all,
                            LedgerFilter.Sales to R.string.ledger_filter_sales,
                            LedgerFilter.Payments to R.string.ledger_filter_payments,
                            LedgerFilter.Corrections to R.string.ledger_filter_corrections,
                            LedgerFilter.Previous to R.string.ledger_filter_previous
                        ).forEach { (f, label) ->
                            HisabChip(stringResource(label), filter == f, { viewModel.filter.value = f })
                        }
                    }
                }
                item {
                    DateRangeFilter(selection = selection, onSelect = { viewModel.selection.value = it })
                }
                if (ledger.isEmpty()) {
                    item {
                        val anyFilter = filter != LedgerFilter.All || selection.preset != com.hisabbook.app.domain.DatePreset.AllTime
                        Text(
                            stringResource(if (anyFilter) R.string.ledger_no_match else R.string.ledger_empty),
                            style = HisabText.body,
                            color = c.textSecondary
                        )
                    }
                } else {
                    ledgerGroups(
                        rows = ledger, currency = currency, locale = locale,
                        onOpenBill = onOpenBill,
                        onPaymentReceipt = onPaymentReceipt,
                        onReverse = { reverseResult = null; reverseTarget = it },
                        onCorrectDate = { dateResult = null; dateTarget = it }
                    )
                }
            }
        }
    }

    if (adjustOpen) {
        AdjustmentDialog(
            currency = currency,
            busy = busy,
            result = adjustResult,
            onSubmit = { direction, amount, note, requestId ->
                busy = true
                viewModel.adjust(amount, direction, note, requestId) { r ->
                    busy = false
                    if (r is LedgerActionResult.Success) { adjustOpen = false; adjustResult = null } else adjustResult = r
                }
            },
            onDismiss = { adjustOpen = false; adjustResult = null }
        )
    }

    dateTarget?.let { target ->
        DateCorrectionDialog(
            currentEffectiveMillis = target.entry.entryTime,
            locale = locale,
            errorText = dateCorrectionError(dateResult),
            busy = dateBusy,
            onConfirm = { day, reason ->
                dateBusy = true
                viewModel.correctDate(target, day, reason) { r ->
                    dateBusy = false
                    if (r is DateCorrectionResult.Saved) { dateTarget = null; dateResult = null } else dateResult = r
                }
            },
            onDismiss = { dateTarget = null; dateResult = null }
        )
    }

    reverseTarget?.let { target ->
        val isSale = target.entry.type == LedgerType.SALE
        ReasonDialog(
            title = stringResource(if (isSale) R.string.reverse_bill_title else R.string.reverse_payment_title),
            body = stringResource(if (isSale) R.string.reverse_bill_body else R.string.reverse_payment_body),
            confirmText = stringResource(R.string.reverse),
            errorText = reversalErrorText(reverseResult),
            busy = busy,
            onConfirm = { reason ->
                busy = true
                viewModel.reverse(target.entry.id, reason) { r ->
                    busy = false
                    // "Already reversed" means the goal is met; close and let the list show the badge.
                    if (r is LedgerActionResult.Success || r is LedgerActionResult.AlreadyDone) {
                        reverseTarget = null; reverseResult = null
                    } else reverseResult = r
                }
            },
            onDismiss = { reverseTarget = null; reverseResult = null }
        )
    }


    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.delete_customer_title),
            body = stringResource(R.string.delete_customer_body),
            confirmText = stringResource(R.string.delete_customer),
            dismissText = stringResource(R.string.cancel),
            destructive = true,
=======

@Composable
fun CustomerProfileScreen(
    onBack: () -> Unit,
    onEdit: (Long) -> Unit,
    onNewUdhaar: (Long) -> Unit,
    onReceivePayment: (Long) -> Unit,
    onAddPreviousUdhaar: (Long) -> Unit,
    onAddOpeningBalance: (Long) -> Unit,
    onStatement: (Long) -> Unit,
    onBills: (Long) -> Unit,
    onOpenBill: (Long) -> Unit,
    onPaymentReceipt: (Long) -> Unit,
    viewModel: CustomerProfileViewModel = hiltViewModel()
) {
    val profile by viewModel.profile.collectAsStateWithLifecycle()
    val ledger by viewModel.ledger.collectAsStateWithLifecycle()
    val currency by viewModel.currency.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val selection by viewModel.selection.collectAsStateWithLifecycle()
    val locale = LocalConfiguration.current.locales[0]
    val c = HisabTheme.colors
    var confirmArchive by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var blocked by remember { mutableStateOf<CustomerDeleteResult.Restricted?>(null) }
    val context = androidx.compose.ui.platform.LocalContext.current
    val msgDeleted = stringResource(R.string.customer_deleted)
    val msgDeleteFailed = stringResource(R.string.customer_delete_failed)
    val msgArchived = stringResource(R.string.customer_archived_msg)
    var adjustOpen by remember { mutableStateOf(false) }
    var adjustResult by remember { mutableStateOf<LedgerActionResult?>(null) }
    var reverseTarget by remember { mutableStateOf<LedgerRow?>(null) }
    var reverseResult by remember { mutableStateOf<LedgerActionResult?>(null) }
    var dateTarget by remember { mutableStateOf<LedgerRow?>(null) }
    var dateResult by remember { mutableStateOf<DateCorrectionResult?>(null) }
    var dateBusy by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(c.background)) {
        val p = profile
        ScreenTopBar(title = p?.customer?.name.orEmpty(), onBack = onBack)
        if (p == null) {
            LoadingState()
        } else {
            val customer = p.customer
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    val (amount, status, statusColor) = when {
                        p.balanceMinor > 0 -> Triple(Money.format(p.balanceMinor, currency), stringResource(R.string.owes_you), c.warning)
                        p.balanceMinor == 0L -> Triple(Money.format(0, currency), stringResource(R.string.settled), c.success)
                        else -> Triple(Money.format(-p.balanceMinor, currency), stringResource(R.string.advance_paid), c.textSecondary)
                    }
                    BalanceCard(
                        label = stringResource(R.string.current_balance),
                        amount = amount,
                        status = if (customer.archived) stringResource(R.string.archived_badge) + " · " + status else status,
                        statusColor = statusColor
                    )
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FinancialSummaryCard(
                                stringResource(R.string.total_credit_sales),
                                Money.format(p.totalCreditSalesMinor, currency).isolateLtr(),
                                Modifier.weight(1f)
                            )
                            FinancialSummaryCard(
                                stringResource(R.string.total_payments),
                                Money.format(p.totalPaymentsMinor, currency).isolateLtr(),
                                Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FinancialSummaryCard(
                                stringResource(R.string.transaction_count),
                                p.transactionCount.toString(),
                                Modifier.weight(1f)
                            )
                            FinancialSummaryCard(
                                stringResource(R.string.last_transaction),
                                p.lastTransactionTime?.let { dateOrUnavailable(it, locale) } ?: stringResource(R.string.none_yet),
                                Modifier.weight(1f)
                            )
                        }
                        // The sale date and the payment date are kept apart: a payment never moves the udhaar date.
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            FinancialSummaryCard(
                                stringResource(R.string.last_udhaar),
                                lastUdhaarValue(p.lastUdhaarTime, p.balanceMinor, p.ledgerEntryCount > 0 || p.transactionCount > 0, locale),
                                Modifier.weight(1f)
                            )
                            FinancialSummaryCard(
                                stringResource(R.string.last_payment),
                                p.lastPaymentTime?.let { dateOrUnavailable(it, locale) } ?: stringResource(R.string.no_payment_yet),
                                Modifier.weight(1f)
                            )
                        }
                    }
                }
                if (!customer.phone.isNullOrBlank() || !customer.address.isNullOrBlank() || !customer.notes.isNullOrBlank()) {
                    item {
                        PremiumCard {
                            if (!customer.phone.isNullOrBlank()) {
                                Text(stringResource(R.string.customer_phone), style = HisabText.metadata, color = c.textSecondary)
                                Text(customer.phone.isolateLtr(), style = HisabText.body, color = c.textPrimary)
                            }
                            if (!customer.address.isNullOrBlank()) {
                                Text(
                                    stringResource(R.string.customer_address),
                                    style = HisabText.metadata, color = c.textSecondary,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                                Text(customer.address, style = HisabText.body, color = c.textPrimary)
                            }
                            if (!customer.notes.isNullOrBlank()) {
                                Text(
                                    stringResource(R.string.customer_notes),
                                    style = HisabText.metadata, color = c.textSecondary,
                                    modifier = Modifier.padding(top = 12.dp)
                                )
                                Text(customer.notes, style = HisabText.body, color = c.textPrimary)
                            }
                        }
                    }
                }
                if (!customer.archived) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            PrimaryActionButton(
                                stringResource(R.string.receive_payment),
                                { onReceivePayment(customer.id) },
                                Modifier.fillMaxWidth(),
                                icon = HisabIcons.Payment
                            )
                            SecondaryActionButton(
                                stringResource(R.string.new_udhaar),
                                { onNewUdhaar(customer.id) },
                                Modifier.fillMaxWidth(),
                                icon = HisabIcons.Udhaar
                            )
                        }
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryActionButton(
                            stringResource(R.string.view_statement),
                            { onStatement(customer.id) },
                            Modifier.weight(1f),
                            icon = HisabIcons.Invoice
                        )
                        SecondaryActionButton(
                            stringResource(R.string.customer_bills),
                            { onBills(customer.id) },
                            Modifier.weight(1f),
                            icon = HisabIcons.Billing
                        )
                    }
                }
                if (!customer.archived) {
                    item {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            SecondaryActionButton(
                                stringResource(R.string.action_add_previous),
                                { onAddPreviousUdhaar(customer.id) },
                                Modifier.weight(1f),
                                icon = HisabIcons.Calendar
                            )
                            SecondaryActionButton(
                                stringResource(R.string.action_add_opening),
                                { onAddOpeningBalance(customer.id) },
                                Modifier.weight(1f),
                                icon = HisabIcons.Add
                            )
                        }
                    }
                    item {
                        SecondaryActionButton(
                            stringResource(R.string.adjust_balance),
                            { adjustResult = null; adjustOpen = true },
                            Modifier.fillMaxWidth(),
                            icon = HisabIcons.Edit
                        )
                    }
                }
                item {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        SecondaryActionButton(
                            stringResource(R.string.edit_customer),
                            { onEdit(customer.id) },
                            Modifier.weight(1f),
                            icon = HisabIcons.Edit
                        )
                        if (customer.archived) {
                            SecondaryActionButton(
                                stringResource(R.string.unarchive_customer),
                                { viewModel.setArchived(false) },
                                Modifier.weight(1f),
                                icon = HisabIcons.Archive
                            )
                        } else {
                            SecondaryActionButton(
                                stringResource(R.string.archive_customer),
                                { confirmArchive = true },
                                Modifier.weight(1f),
                                icon = HisabIcons.Archive
                            )
                        }
                    }
                }
                item {
                    SecondaryActionButton(
                        stringResource(R.string.delete_customer),
                        { confirmDelete = true },
                        Modifier.fillMaxWidth(),
                        icon = HisabIcons.Delete
                    )
                }
                item {
                    Text(
                        stringResource(R.string.ledger_title),
                        style = HisabText.sectionHeading,
                        color = c.textPrimary,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }
                item {
                    Row(
                        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            LedgerFilter.All to R.string.ledger_filter_all,
                            LedgerFilter.Sales to R.string.ledger_filter_sales,
                            LedgerFilter.Payments to R.string.ledger_filter_payments,
                            LedgerFilter.Corrections to R.string.ledger_filter_corrections,
                            LedgerFilter.Previous to R.string.ledger_filter_previous
                        ).forEach { (f, label) ->
                            HisabChip(stringResource(label), filter == f, { viewModel.filter.value = f })
                        }
                    }
                }
                item {
                    DateRangeFilter(selection = selection, onSelect = { viewModel.selection.value = it })
                }
                if (ledger.isEmpty()) {
                    item {
                        val anyFilter = filter != LedgerFilter.All || selection.preset != com.hisabbook.app.domain.DatePreset.AllTime
                        Text(
                            stringResource(if (anyFilter) R.string.ledger_no_match else R.string.ledger_empty),
                            style = HisabText.body,
                            color = c.textSecondary
                        )
                    }
                } else {
                    ledgerGroups(
                        rows = ledger, currency = currency, locale = locale,
                        onOpenBill = onOpenBill,
                        onPaymentReceipt = onPaymentReceipt,
                        onReverse = { reverseResult = null; reverseTarget = it },
                        onCorrectDate = { dateResult = null; dateTarget = it }
                    )
                }
            }
        }
    }

    if (adjustOpen) {
        AdjustmentDialog(
            currency = currency,
            busy = busy,
            result = adjustResult,
            onSubmit = { direction, amount, note, requestId ->
                busy = true
                viewModel.adjust(amount, direction, note, requestId) { r ->
                    busy = false
                    if (r is LedgerActionResult.Success) { adjustOpen = false; adjustResult = null } else adjustResult = r
                }
            },
            onDismiss = { adjustOpen = false; adjustResult = null }
        )
    }

    dateTarget?.let { target ->
        DateCorrectionDialog(
            currentEffectiveMillis = target.entry.entryTime,
            locale = locale,
            errorText = dateCorrectionError(dateResult),
            busy = dateBusy,
            onConfirm = { day, reason ->
                dateBusy = true
                viewModel.correctDate(target, day, reason) { r ->
                    dateBusy = false
                    if (r is DateCorrectionResult.Saved) { dateTarget = null; dateResult = null } else dateResult = r
                }
            },
            onDismiss = { dateTarget = null; dateResult = null }
        )
    }

    reverseTarget?.let { target ->
        val isSale = target.entry.type == LedgerType.SALE
        ReasonDialog(
            title = stringResource(if (isSale) R.string.reverse_bill_title else R.string.reverse_payment_title),
            body = stringResource(if (isSale) R.string.reverse_bill_body else R.string.reverse_payment_body),
            confirmText = stringResource(R.string.reverse),
            errorText = reversalErrorText(reverseResult),
            busy = busy,
            onConfirm = { reason ->
                busy = true
                viewModel.reverse(target.entry.id, reason) { r ->
                    busy = false
                    // "Already reversed" means the goal is met; close and let the list show the badge.
                    if (r is LedgerActionResult.Success || r is LedgerActionResult.AlreadyDone) {
                        reverseTarget = null; reverseResult = null
                    } else reverseResult = r
                }
            },
            onDismiss = { reverseTarget = null; reverseResult = null }
        )
    }


    if (confirmDelete) {
        ConfirmationDialog(
            title = stringResource(R.string.delete_customer_title),
            body = stringResource(R.string.delete_customer_body),
            confirmText = stringResource(R.string.delete_customer),
            dismissText = stringResource(R.string.cancel),
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
            onConfirm = {
                confirmDelete = false
                viewModel.delete { result ->
                    when (result) {
                        CustomerDeleteResult.Deleted -> {
                            android.widget.Toast.makeText(context, msgDeleted, android.widget.Toast.LENGTH_SHORT).show()
                            onBack()
                        }
                        is CustomerDeleteResult.Restricted -> blocked = result
                        CustomerDeleteResult.NotFound -> onBack()
                        CustomerDeleteResult.Failed ->
                            android.widget.Toast.makeText(context, msgDeleteFailed, android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            },
            onDismiss = { confirmDelete = false }
        )
    }
    blocked?.let { b ->
        val archived = profile?.customer?.archived == true
        val balanceText = if (b.balanceMinor > 0) " " + stringResource(R.string.customer_delete_blocked_balance, Money.format(b.balanceMinor, currency)) else ""
        ConfirmationDialog(
            title = stringResource(R.string.customer_delete_blocked_title),
            body = stringResource(R.string.customer_delete_blocked_body, b.ledgerEntries, b.bills) + balanceText,
            confirmText = stringResource(if (archived) R.string.close else R.string.customer_archive_instead),
            dismissText = stringResource(if (archived) R.string.cancel else R.string.close),
            onConfirm = {
                blocked = null
                if (!archived) {
                    viewModel.setArchived(true)
                    android.widget.Toast.makeText(context, msgArchived, android.widget.Toast.LENGTH_SHORT).show()
                }
            },
            onDismiss = { blocked = null }
        )
    }

    if (confirmArchive) {
        ConfirmationDialog(
            title = stringResource(R.string.archive_title),
            body = stringResource(R.string.archive_body),
            confirmText = stringResource(R.string.archive_customer),
            dismissText = stringResource(R.string.cancel),
            onConfirm = { confirmArchive = false; viewModel.setArchived(true) },
            onDismiss = { confirmArchive = false }
        )
    }
}
