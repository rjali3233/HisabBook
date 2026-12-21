package com.hisabbook.app.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.hisabbook.app.R
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.CustomerStatusKind
import com.hisabbook.app.domain.CustomerStatusMath
import com.hisabbook.app.domain.Money
import com.hisabbook.app.domain.isKnownTime
import java.util.Locale

/**
 * The status line under a customer. It follows the LEDGER balance (see [CustomerStatusMath]), never only the date of
 * the last credit sale: Rs. 440 of opening balance reads "Outstanding Rs. 440", not "No udhaar yet".
 */
@Composable
fun customerStatusLine(
    balanceMinor: Long, ledgerEntryCount: Int, lastUdhaarTime: Long?, currency: Currency, locale: Locale
): String {
    val status = CustomerStatusMath.of(balanceMinor, ledgerEntryCount)
    val amount = Money.format(status.amountMinor, currency)
    return when (status.kind) {
        CustomerStatusKind.Outstanding ->
            if (isKnownTime(lastUdhaarTime)) stringResource(R.string.customer_status_outstanding_since, amount, dateOrUnavailable(lastUdhaarTime, locale))
            else stringResource(R.string.customer_status_outstanding, amount)
        CustomerStatusKind.PaidInAdvance -> stringResource(R.string.customer_status_advance, amount)
        CustomerStatusKind.Settled -> stringResource(R.string.customer_status_settled)
        CustomerStatusKind.NoHistory -> stringResource(R.string.no_udhaar_yet)
    }
}

/**
 * Value of a "Last udhaar" field. A date when a credit sale or previous udhaar exists. Without one, money that is still
 * owed came from an opening balance or an adjustment, so "No udhaar yet" is shown only when the customer truly has
 * no outstanding balance and no ledger history.
 */
@Composable
fun lastUdhaarValue(lastUdhaarTime: Long?, balanceMinor: Long, hasHistory: Boolean, locale: Locale): String = when {
    lastUdhaarTime != null -> dateOrUnavailable(lastUdhaarTime, locale)
    balanceMinor > 0L -> stringResource(R.string.last_udhaar_from_balance)
    hasHistory -> stringResource(R.string.last_udhaar_no_sale)
    else -> stringResource(R.string.no_udhaar_yet)
}
