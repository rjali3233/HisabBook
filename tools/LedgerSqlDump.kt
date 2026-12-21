import com.hisabbook.app.data.db.*
fun main() {
    val sep = "\n-----\n"
    println((BuiltInUnits.insertStatements()).joinToString(sep))
    println("=====")
    println(SalesSchema.statements.joinToString(sep))
    println("=====")
    println(LedgerSchema.statements.joinToString(sep))
    println("=====")
    println(listOf(LedgerSql.SELECT_SALE_FOR_REVERSAL, LedgerSql.SELECT_SALE_LEDGER_ENTRY, LedgerSql.SELECT_SALE_STOCK_MOVEMENTS, LedgerSql.MARK_SALE_REVERSED, LedgerSql.SELECT_ENTRY_FOR_REVERSAL, LedgerSql.ENTRY_ALREADY_REVERSED, LedgerSql.SELECT_LEDGER, LedgerSql.SELECT_PROFILE_TOTALS).joinToString(sep))
}
