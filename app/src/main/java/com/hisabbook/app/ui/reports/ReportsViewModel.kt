package com.hisabbook.app.ui.reports

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.db.ReportsDao
import com.hisabbook.app.data.docs.CsvFailure
import com.hisabbook.app.data.docs.CsvResult
import com.hisabbook.app.data.docs.DocumentOutput
import com.hisabbook.app.data.docs.ReportCsvService
import com.hisabbook.app.data.db.ShopDao
import com.hisabbook.app.data.repo.BusinessReport
import com.hisabbook.app.data.repo.ReportsRepository
import com.hisabbook.app.domain.Currency
import com.hisabbook.app.domain.DatePreset
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.domain.TransactionRow
import com.hisabbook.app.domain.TrendGranularity
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import java.time.ZoneId
import javax.inject.Inject
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReportsUi(val loaded: Boolean = false, val report: BusinessReport? = null)

/** State of the CSV export started from the Export section. */
sealed interface CsvExportState {
    data object Idle : CsvExportState
    data object Generating : CsvExportState
    /** The file exists in the app cache; the user now chooses Save (system file picker) or Share (share sheet). */
    data class Ready(val file: File, val fileName: String, val records: Int) : CsvExportState
    data class Failed(val reason: CsvFailure) : CsvExportState
}

/** One-shot toasts. "Shared" is never claimed: only the Android share sheet knows whether anything was sent. */
enum class ExportMessage { SaveCancelled, Saved, SaveNoSpace, SaveFailed, NoShareApp }

@HiltViewModel
class ReportsViewModel @Inject constructor(
    repository: ReportsRepository,
    shopDao: ShopDao,
    private val csvService: ReportCsvService
) : ViewModel() {

    /** The shop uses the device time zone (no separate business time zone setting exists). */
    val zone: ZoneId = ZoneId.systemDefault()

    /** Default period is This Month. */
    val selection = MutableStateFlow(RangeSelection(DatePreset.ThisMonth))

    /** Null means "choose automatically from the length of the period". */
    val granularity = MutableStateFlow<TrendGranularity?>(null)

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    val range: StateFlow<DateRange> = selection
        .map { it.resolve(System.currentTimeMillis(), zone) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, RangeSelection(DatePreset.ThisMonth).resolve(System.currentTimeMillis(), zone))

    /** Re-queried when the period changes AND after every saved bill, payment, stock change or date correction. */
    val ui: StateFlow<ReportsUi> = repository.observeReport(range)
        .map { ReportsUi(loaded = true, report = it) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ReportsUi())

    fun select(s: RangeSelection) {
        selection.value = s
        granularity.value = null
    }

    fun clearFilter() = select(RangeSelection(DatePreset.ThisMonth))

    // ---- CSV export -------------------------------------------------------------------------------------------
    private val _csv = MutableStateFlow<CsvExportState>(CsvExportState.Idle)
    val csv: StateFlow<CsvExportState> = _csv.asStateFlow()

    private val _messages = Channel<ExportMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    /** Builds the CSV for the period and filters selected RIGHT NOW (read from the database, never all-time by default). */
    fun exportCsv() {
        if (_csv.value is CsvExportState.Generating) return
        _csv.value = CsvExportState.Generating
        val sel = selection.value
        viewModelScope.launch {
            _csv.value = when (val r = csvService.create(sel, zone)) {
                is CsvResult.Ready -> CsvExportState.Ready(r.file, r.fileName, r.records)
                is CsvResult.Failed -> CsvExportState.Failed(r.reason)
            }
        }
    }

    fun dismissCsv() { _csv.value = CsvExportState.Idle }

    /** Copies the CSV to the place the user picked with the system file picker. A null Uri means the picker was cancelled. */
    fun saveCsvTo(context: android.content.Context, destination: android.net.Uri?) {
        val ready = _csv.value as? CsvExportState.Ready ?: return
        if (destination == null) { _messages.trySend(ExportMessage.SaveCancelled); return }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            _messages.trySend(
                when (DocumentOutput.copyTo(context, ready.file, destination)) {
                    DocumentOutput.SaveResult.Saved -> ExportMessage.Saved
                    DocumentOutput.SaveResult.OutOfSpace -> ExportMessage.SaveNoSpace
                    DocumentOutput.SaveResult.Failed -> ExportMessage.SaveFailed
                }
            )
        }
    }

    fun noShareApp() { _messages.trySend(ExportMessage.NoShareApp) }
}

/** All transactions, newest first, loaded one page at a time. */
data class TransactionsUi(
    val loaded: Boolean = false,
    val rows: List<TransactionRow> = emptyList(),
    val hasMore: Boolean = false
)

@HiltViewModel
class TransactionsViewModel @Inject constructor(
    private val repository: ReportsRepository,
    dao: ReportsDao,
    shopDao: ShopDao
) : ViewModel() {

    private val _ui = MutableStateFlow(TransactionsUi())
    val ui = _ui.asStateFlow()
    private var pages = 1

    val currency: StateFlow<Currency> = shopDao.observeShop()
        .map { Currency.fromCode(it?.currencyCode) }
        .stateIn(viewModelScope, SharingStarted.Eagerly, Currency.Default)

    init {
        // Refresh the pages already loaded whenever something is saved.
        viewModelScope.launch { dao.changes.collect { reload() } }
    }

    fun loadMore() {
        if (!_ui.value.hasMore) return
        pages++
        viewModelScope.launch { reload() }
    }

    private suspend fun reload() {
        val size = ReportsRepository.PAGE_SIZE * pages
        val rows = repository.transactions(size, 0)
        val total = repository.transactionCount()
        _ui.update { TransactionsUi(loaded = true, rows = rows, hasMore = rows.size < total) }
    }
}
