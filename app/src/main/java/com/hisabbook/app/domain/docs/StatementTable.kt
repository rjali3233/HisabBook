package com.hisabbook.app.domain.docs

import com.hisabbook.app.data.db.LedgerEntryEntity
import com.hisabbook.app.data.db.LedgerType
import com.hisabbook.app.domain.BillNumber
import com.hisabbook.app.domain.SaleStatus

enum class LineKind { Opening, CreditSale, CashSale, CashSaleVoid, Payment, Adjustment, Reversal, PreviousUdhaar, OpeningEntry }

/** One printed row of a statement. Debit raises what the customer owes, credit lowers it. */
data class StatementLine(
    val kind: LineKind,
    /** Effective business date; null for the opening row of an all-time statement. */
    val timeMillis: Long?,
    val description: String,
    /** Second, smaller line: note, or the partial-payment split of a bill. */
    val detail: String?,
    val debitMinor: Long,
    val creditMinor: Long,
    /** Customer balance after this row. */
    val balanceMinor: Long
)

data class StatementTable(
    val lines: List<StatementLine>,
    val openingMinor: Long,
    val totalDebitsMinor: Long,
    val totalCreditsMinor: Long,
    val closingMinor: Long
) {
    /** Opening + debits - credits must equal the closing balance (spec 5.4). */
    val reconciles: Boolean get() = Math.addExact(openingMinor, totalDebitsMinor) - totalCreditsMinor == closingMinor
}

/**
 * Turns the Stage 7 [com.hisabbook.app.domain.Statement] (opening balance, ledger rows, running balance) into the
 * printed rows. Nothing is recomputed from products or the customer's current balance.
 *
 * Fully paid bills of a named customer have no ledger row by design (only the credit part of a bill is a ledger
 * entry). They are listed as "Cash Sale" rows with the bill total as debit and the same amount as credit, so they
 * are visible but cannot change the balance. Partly paid bills show the counter payment in the row's detail line.
 */
object StatementTables {

    fun build(data: StatementData, lang: DocLanguage): StatementTable {
        val s = DocStrings.of(lang)
        val f = DocFormat(lang, data.currency, data.zone)
        val st = data.statement
        val range = st.range

        val billBySale = data.bills.associateBy { it.saleId }
        val memos = data.bills
            .filter { it.remainingMinor == 0L && range.contains(it.timeMillis) }
            .sortedWith(compareBy({ it.timeMillis }, { it.saleId }))

        val lines = ArrayList<StatementLine>()
        lines += StatementLine(
            LineKind.Opening, range.fromMillis, s.openingBalance, null, 0, 0, st.openingBalanceMinor
        )

        var balance = st.openingBalanceMinor
        var debits = 0L
        var credits = 0L
        var mi = 0

        fun addMemo(b: StatementBill) {
            val label = s.cashSale + " " + BillNumber.format(b.billNumber)
            if (b.status == SaleStatus.REVERSED) {
                lines += StatementLine(
                    LineKind.CashSaleVoid, b.timeMillis, label + " (" + s.reversedTag + ")", s.noBalanceEffect, 0, 0, balance
                )
            } else {
                // Debit and credit are equal: the sale was paid at once. Net effect on the balance is zero.
                debits = Math.addExact(debits, b.totalMinor)
                credits = Math.addExact(credits, b.totalMinor)
                lines += StatementLine(LineKind.CashSale, b.timeMillis, label, null, b.totalMinor, b.totalMinor, balance)
            }
        }

        for (row in st.rows) {
            val e = row.entry
            while (mi < memos.size && memos[mi].timeMillis < e.entryTime) addMemo(memos[mi++])
            val amount = e.amountMinor
            val debit = if (amount > 0) amount else 0L
            val credit = if (amount < 0) Math.negateExact(amount) else 0L
            debits = Math.addExact(debits, debit)
            credits = Math.addExact(credits, credit)
            balance = row.runningBalanceMinor
            lines += StatementLine(
                kind = kindOf(e),
                timeMillis = e.entryTime,
                description = describe(e, s),
                detail = detail(e, billBySale[e.saleId], f, s),
                debitMinor = debit,
                creditMinor = credit,
                balanceMinor = balance
            )
        }
        while (mi < memos.size) addMemo(memos[mi++])

        return StatementTable(lines, st.openingBalanceMinor, debits, credits, st.closingBalanceMinor)
    }

    private fun kindOf(e: LedgerEntryEntity): LineKind = when (e.type) {
        LedgerType.SALE -> LineKind.CreditSale
        LedgerType.PAYMENT -> LineKind.Payment
        LedgerType.ADJUSTMENT -> LineKind.Adjustment
        LedgerType.REVERSAL -> LineKind.Reversal
        // The folded opening figure is its own header row; an opening entry that stays a row is an ordinary line.
        LedgerType.OPENING -> LineKind.OpeningEntry
        LedgerType.PREVIOUS -> LineKind.PreviousUdhaar
    }

    private fun describe(e: LedgerEntryEntity, s: DocStrings): String {
        val bill = e.billNumber?.let { BillNumber.format(it) }
        val base = when (e.type) {
            LedgerType.SALE -> s.creditSale + (bill?.let { " $it" } ?: "")
            LedgerType.PAYMENT -> s.paymentRow
            LedgerType.ADJUSTMENT -> s.adjustment
            LedgerType.REVERSAL ->
                if (e.billNumber != null) s.reversalOfBill + " " + bill else s.reversalOfPayment
            LedgerType.OPENING -> s.openingBalance
            LedgerType.PREVIOUS -> s.previousUdhaar
        }
        return if (e.reversed) base + " (" + s.reversedTag + ")" else base
    }

    private fun detail(e: LedgerEntryEntity, bill: StatementBill?, f: DocFormat, s: DocStrings): String? {
        val parts = ArrayList<String>()
        if (e.type == LedgerType.SALE && bill != null && bill.paidMinor > 0) {
            parts += s.billTotalLabel + " " + f.money(bill.totalMinor) + ", " + s.paidAtCounter + " " + f.money(bill.paidMinor)
        }
        e.note?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += it }
        e.memo?.trim()?.takeIf { it.isNotEmpty() }?.let { parts += it }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" - ")
    }
}
