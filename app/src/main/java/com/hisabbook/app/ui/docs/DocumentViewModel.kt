package com.hisabbook.app.ui.docs

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hisabbook.app.data.docs.DocDataResult
import com.hisabbook.app.data.docs.DocFailure
import com.hisabbook.app.data.docs.DocGenResult
import com.hisabbook.app.data.docs.DocRequest
import com.hisabbook.app.data.docs.DocumentDataRepository
import com.hisabbook.app.data.docs.DocumentOutput
import com.hisabbook.app.data.docs.DocumentService
import com.hisabbook.app.data.docs.GeneratedDoc
import com.hisabbook.app.data.docs.MAX_FOOTER_LENGTH
import com.hisabbook.app.data.prefs.SettingsRepository
import com.hisabbook.app.domain.DatePreset
import com.hisabbook.app.domain.DateRange
import com.hisabbook.app.domain.RangeSelection
import com.hisabbook.app.domain.docs.DocLanguage
import dagger.hilt.android.lifecycle.HiltViewModel
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class DocKind { Sale, Payment, Statement, Report }

/** One-shot messages. They never say a file "was shared": only the Android share sheet knows that. */
enum class DocMessage { SaveCancelled, Saved, SaveNoSpace, SaveFailed, NoShareApp, ImagesFailed }

data class DocUiState(
    val kind: DocKind,
    val language: DocLanguage = DocLanguage.ENGLISH,
    val selection: RangeSelection = RangeSelection(DatePreset.ThisMonth),
    val loading: Boolean = true,
    val doc: GeneratedDoc? = null,
    val error: DocFailure? = null,
    val preparingImages: Boolean = false,
    val footer: String = ""
)

@HiltViewModel
class DocumentViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val service: DocumentService,
    private val data: DocumentDataRepository,
    private val settings: SettingsRepository
) : ViewModel() {

    private val kind: DocKind = when (savedStateHandle.get<String>("kind")) {
        "payment" -> DocKind.Payment
        "statement" -> DocKind.Statement
        "report" -> DocKind.Report
        else -> DocKind.Sale
    }
    private val id: Long = savedStateHandle.get<Long>("id") ?: -1L

    private val _state = MutableStateFlow(DocUiState(kind, selection = initialSelection(savedStateHandle)))
    val state: StateFlow<DocUiState> = _state.asStateFlow()

    private val _messages = Channel<DocMessage>(Channel.BUFFERED)
    val messages = _messages.receiveAsFlow()

    private var job: Job? = null

    init {
        viewModelScope.launch {
            // Documents default to the app language; the user can switch per document.
            val lang = DocLanguage.fromApp(settings.language.first())
            _state.update { it.copy(language = lang, footer = data.footerText().orEmpty()) }
            regenerate()
        }
    }

    private fun initialSelection(h: SavedStateHandle): RangeSelection {
        val preset = h.get<String>("preset")?.let { runCatching { DatePreset.valueOf(it) }.getOrNull() } ?: DatePreset.ThisMonth
        val from = h.get<Long>("from") ?: -1L
        val to = h.get<Long>("to") ?: -1L
        return if (preset == DatePreset.Custom && from >= 0 && to > from) RangeSelection(preset, DateRange(from, to))
        else RangeSelection(if (preset == DatePreset.Custom) DatePreset.ThisMonth else preset)
    }

    private fun request(): DocRequest = when (kind) {
        DocKind.Sale -> DocRequest.Sale(id)
        DocKind.Payment -> DocRequest.Payment(id)
        DocKind.Statement -> DocRequest.Statement(id, _state.value.selection)
        DocKind.Report -> DocRequest.Report(_state.value.selection)
    }

    /** Generates the PDF once per change of language / period / footer. Older runs are cancelled. */
    fun regenerate() {
        job?.cancel()
        _state.update { it.copy(loading = true, error = null) }
        job = viewModelScope.launch {
            val lang = _state.value.language
            val failure: DocFailure? = when (val loaded = service.load(request())) {
                is DocDataResult.Ready -> when (val g = service.generate(loaded.data, lang)) {
                    is DocGenResult.Ready -> {
                        _state.update { it.copy(loading = false, doc = g.doc, error = null) }
                        null
                    }
                    is DocGenResult.Failed -> g.reason
                }
                DocDataResult.NotFound -> DocFailure.NotFound
                DocDataResult.MissingCustomer -> DocFailure.MissingCustomer
                DocDataResult.NotAPayment -> DocFailure.NotAPayment
            }
            // A failure never leaves a stale document on screen: it could be mistaken for the requested one.
            if (failure != null) _state.update { it.copy(loading = false, doc = null, error = failure) }
        }
    }

    fun setLanguage(language: DocLanguage) {
        if (language == _state.value.language) return
        _state.update { it.copy(language = language) }
        regenerate()
    }

    fun setSelection(selection: RangeSelection) {
        _state.update { it.copy(selection = selection) }
        regenerate()
    }

    fun saveFooter(text: String) {
        viewModelScope.launch {
            data.setFooterText(text.take(MAX_FOOTER_LENGTH))
            _state.update { it.copy(footer = text.trim().take(MAX_FOOTER_LENGTH)) }
            regenerate()
        }
    }

    fun service(): DocumentService = service

    fun saveTo(context: android.content.Context, destination: android.net.Uri?) {
        val doc = _state.value.doc ?: return
        if (destination == null) { _messages.trySend(DocMessage.SaveCancelled); return }
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            val r = DocumentOutput.copyTo(context, doc.file, destination)
            _messages.trySend(
                when (r) {
                    DocumentOutput.SaveResult.Saved -> DocMessage.Saved
                    DocumentOutput.SaveResult.OutOfSpace -> DocMessage.SaveNoSpace
                    DocumentOutput.SaveResult.Failed -> DocMessage.SaveFailed
                }
            )
        }
    }

    /** Renders every page to a PNG and hands the files to [onReady] (called on the main thread). */
    fun prepareImages(onReady: (List<File>) -> Unit) {
        val doc = _state.value.doc ?: return
        if (_state.value.preparingImages) return
        _state.update { it.copy(preparingImages = true) }
        viewModelScope.launch {
            val files = runCatching { service.exportImages(doc) }.getOrNull()
            _state.update { it.copy(preparingImages = false) }
            if (files.isNullOrEmpty()) _messages.trySend(DocMessage.ImagesFailed) else onReady(files)
        }
    }

    fun noShareApp() { _messages.trySend(DocMessage.NoShareApp) }
}
