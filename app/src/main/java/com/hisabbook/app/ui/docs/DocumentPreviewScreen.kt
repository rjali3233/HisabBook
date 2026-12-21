package com.hisabbook.app.ui.docs

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hisabbook.app.R
import com.hisabbook.app.data.docs.DocFailure
import com.hisabbook.app.data.docs.DocumentOutput
import com.hisabbook.app.data.docs.DocumentPrintAdapter
import com.hisabbook.app.data.docs.MAX_FOOTER_LENGTH
import com.hisabbook.app.domain.docs.DocLanguage
import com.hisabbook.app.domain.docs.DocNumbers
import com.hisabbook.app.ui.components.DateRangeFilter
import com.hisabbook.app.ui.components.EmptyState
import com.hisabbook.app.ui.components.HisabChip
import com.hisabbook.app.ui.components.LoadingState
import com.hisabbook.app.ui.components.PrimaryActionButton
import com.hisabbook.app.ui.components.ReportPresets
import com.hisabbook.app.ui.components.ScreenTopBar
import com.hisabbook.app.ui.components.SecondaryActionButton
<<<<<<< HEAD
import com.hisabbook.app.ui.components.HisabDialog
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import kotlinx.coroutines.launch
import com.hisabbook.app.ui.icons.HisabIcons

/**
 * Preview before sharing, saving or printing. The in-app chrome is Warm Obsidian Luxury; the page itself is the
 * printable document on white paper. The PDF is generated once by [DocumentViewModel] and only displayed here.
 */
@Composable
fun DocumentPreviewScreen(
    onBack: () -> Unit,
    viewModel: DocumentViewModel = hiltViewModel()
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = HisabTheme.colors
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableFloatStateOf(1f) }
    val listState = rememberLazyListState()
    var renameOpen by rememberSaveable { mutableStateOf(false) }
    var footerOpen by rememberSaveable { mutableStateOf(false) }
    var pendingName by rememberSaveable { mutableStateOf("") }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        viewModel.saveTo(context, uri)
    }

    val msgs = mapOf(
        DocMessage.SaveCancelled to stringResource(R.string.doc_save_cancelled),
        DocMessage.Saved to stringResource(R.string.doc_saved),
        DocMessage.SaveNoSpace to stringResource(R.string.doc_save_no_space),
        DocMessage.SaveFailed to stringResource(R.string.doc_save_failed),
        DocMessage.NoShareApp to stringResource(R.string.doc_share_no_app),
        DocMessage.ImagesFailed to stringResource(R.string.doc_images_failed)
    )
    LaunchedEffect(Unit) {
        viewModel.messages.collect { Toast.makeText(context, msgs.getValue(it), Toast.LENGTH_LONG).show() }
    }
    LaunchedEffect(ui.doc) { zoom = 1f }

    val doc = ui.doc
    val chooserTitle = stringResource(R.string.doc_share_title)

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(
            title = doc?.title ?: stringResource(R.string.doc_preview_title),
            subtitle = doc?.let { listOfNotNull(it.customerName, it.number).joinToString("  |  ") },
            onBack = onBack
        )

        // Language of the DOCUMENT (can differ from the app language).
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HisabChip(stringResource(R.string.doc_language_english), ui.language == DocLanguage.ENGLISH, { viewModel.setLanguage(DocLanguage.ENGLISH) })
            HisabChip(stringResource(R.string.doc_language_urdu), ui.language == DocLanguage.URDU, { viewModel.setLanguage(DocLanguage.URDU) })
            if (ui.kind == DocKind.Sale || ui.kind == DocKind.Payment) {
                HisabChip(stringResource(R.string.doc_footer_edit), false, { footerOpen = true })
            }
        }
        if (ui.kind == DocKind.Statement) {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                DateRangeFilter(selection = ui.selection, onSelect = { viewModel.setSelection(it) })
            }
        }
        if (ui.kind == DocKind.Report) {
            // Same period chips as the Reports screen; changing one rebuilds the PDF from the database.
            Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                DateRangeFilter(selection = ui.selection, onSelect = { viewModel.setSelection(it) }, presets = ReportPresets)
            }
        }
        if (doc?.urduFontMissing == true) {
            Text(
                stringResource(R.string.doc_urdu_font_missing),
                style = HisabText.metadata, color = c.warning,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                ui.loading -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    LoadingState()
                    Text(stringResource(R.string.doc_generating), style = HisabText.body, color = c.textSecondary)
                }
                ui.error != null -> EmptyState(
                    title = stringResource(R.string.doc_error_title),
                    body = stringResource(errorText(ui.error!!)),
                    actionText = stringResource(R.string.doc_retry),
                    onAction = { viewModel.regenerate() }
                )
                doc != null -> PdfPagesView(doc.file, zoom, { zoom = it }, listState, Modifier.fillMaxSize())
            }
        }

        if (doc != null && !ui.loading) {
            // Page navigation and zoom
            val current = (listState.firstVisibleItemIndex + 1).coerceIn(1, doc.pageCount)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = current > 1, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { scope.launch { listState.animateScrollToItem(current - 2) } }
                    ) { Text(stringResource(R.string.doc_prev_page), color = c.accent) }
                    Text(stringResource(R.string.doc_page_of, current, doc.pageCount), style = HisabText.supporting, color = c.textSecondary,
                        modifier = Modifier.semantics { contentDescription = "page $current of ${doc.pageCount}" })
                    TextButton(
                        enabled = current < doc.pageCount, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { scope.launch { listState.animateScrollToItem(current) } }
                    ) { Text(stringResource(R.string.doc_next_page), color = c.accent) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = zoom > MIN_ZOOM, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { zoom = (zoom - 0.5f).coerceAtLeast(MIN_ZOOM) }) { Text("-", color = c.accent, style = HisabText.sectionHeading) }
                    TextButton(enabled = zoom < MAX_ZOOM, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { zoom = (zoom + 0.5f).coerceAtMost(MAX_ZOOM) }) { Text("+", color = c.accent, style = HisabText.sectionHeading) }
                }
            }

            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryActionButton(
                        stringResource(R.string.doc_share_pdf),
                        {
                            val ok = DocumentOutput.share(context, listOf(doc.file), "application/pdf", doc.title + " " + doc.number, chooserTitle)
                            if (!ok) viewModel.noShareApp()
                        },
                        Modifier.weight(1f),
                        icon = HisabIcons.Share
                    )
                    SecondaryActionButton(
                        stringResource(if (ui.preparingImages) R.string.doc_preparing_images else R.string.doc_share_image),
                        {
                            viewModel.prepareImages { files ->
                                val ok = DocumentOutput.share(context, files, "image/png", doc.title + " " + doc.number, chooserTitle)
                                if (!ok) viewModel.noShareApp()
                            }
                        },
                        Modifier.weight(1f), enabled = !ui.preparingImages
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryActionButton(
                        stringResource(R.string.doc_save),
                        { pendingName = doc.suggestedFileName.removeSuffix(".pdf"); renameOpen = true },
                        Modifier.weight(1f),
                        icon = HisabIcons.Download
                    )
                    SecondaryActionButton(
                        stringResource(R.string.doc_print),
                        {
                            DocumentOutput.print(context, doc.suggestedFileName.removeSuffix(".pdf"),
                                DocumentPrintAdapter(context, viewModel.service(), doc, doc.suggestedFileName.removeSuffix(".pdf")))
                        },
                        Modifier.weight(1f),
                        icon = HisabIcons.Print
                    )
                }
            }
        }
    }

    if (renameOpen && doc != null) {
        HisabDialog(
            title = stringResource(R.string.doc_save),
            onDismissRequest = { renameOpen = false },
            confirmText = stringResource(R.string.doc_choose_location),
            onConfirm = {
                renameOpen = false
                saveLauncher.launch(DocNumbers.cleanFileName(pendingName, doc.suggestedFileName))
            },
            dismissText = stringResource(R.string.cancel),
            icon = HisabIcons.Download
        ) {
            PremiumTextField(
                value = pendingName,
                onValueChange = { pendingName = it.take(80) },
                label = stringResource(R.string.doc_file_name)
            )
            Text(
                stringResource(R.string.doc_save_hint),
                style = HisabText.metadata, color = c.textSecondary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    if (footerOpen) {
        var text by rememberSaveable { mutableStateOf(ui.footer) }
        HisabDialog(
            title = stringResource(R.string.doc_footer_edit),
            onDismissRequest = { footerOpen = false },
            confirmText = stringResource(R.string.save),
            onConfirm = { footerOpen = false; viewModel.saveFooter(text) },
            dismissText = stringResource(R.string.cancel),
            icon = HisabIcons.Edit
        ) {
            PremiumTextField(
                value = text,
                onValueChange = { text = it.take(MAX_FOOTER_LENGTH) },
                label = stringResource(R.string.doc_footer_edit),
                singleLine = false,
                minLines = 2
            )
            Text(
                stringResource(R.string.doc_footer_hint, MAX_FOOTER_LENGTH),
                style = HisabText.metadata, color = c.textSecondary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
=======
<<<<<<< HEAD
import com.hisabbook.app.ui.components.HisabDialog
import com.hisabbook.app.ui.components.PremiumTextField
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import kotlinx.coroutines.launch
import com.hisabbook.app.ui.icons.HisabIcons

/**
 * Preview before sharing, saving or printing. The in-app chrome is Warm Obsidian Luxury; the page itself is the
 * printable document on white paper. The PDF is generated once by [DocumentViewModel] and only displayed here.
 */
@Composable
fun DocumentPreviewScreen(
    onBack: () -> Unit,
    viewModel: DocumentViewModel = hiltViewModel()
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = HisabTheme.colors
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableFloatStateOf(1f) }
    val listState = rememberLazyListState()
    var renameOpen by rememberSaveable { mutableStateOf(false) }
    var footerOpen by rememberSaveable { mutableStateOf(false) }
    var pendingName by rememberSaveable { mutableStateOf("") }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        viewModel.saveTo(context, uri)
    }

    val msgs = mapOf(
        DocMessage.SaveCancelled to stringResource(R.string.doc_save_cancelled),
        DocMessage.Saved to stringResource(R.string.doc_saved),
        DocMessage.SaveNoSpace to stringResource(R.string.doc_save_no_space),
        DocMessage.SaveFailed to stringResource(R.string.doc_save_failed),
        DocMessage.NoShareApp to stringResource(R.string.doc_share_no_app),
        DocMessage.ImagesFailed to stringResource(R.string.doc_images_failed)
    )
    LaunchedEffect(Unit) {
        viewModel.messages.collect { Toast.makeText(context, msgs.getValue(it), Toast.LENGTH_LONG).show() }
    }
    LaunchedEffect(ui.doc) { zoom = 1f }

    val doc = ui.doc
    val chooserTitle = stringResource(R.string.doc_share_title)

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(
            title = doc?.title ?: stringResource(R.string.doc_preview_title),
            subtitle = doc?.let { listOfNotNull(it.customerName, it.number).joinToString("  |  ") },
            onBack = onBack
        )

        // Language of the DOCUMENT (can differ from the app language).
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HisabChip(stringResource(R.string.doc_language_english), ui.language == DocLanguage.ENGLISH, { viewModel.setLanguage(DocLanguage.ENGLISH) })
            HisabChip(stringResource(R.string.doc_language_urdu), ui.language == DocLanguage.URDU, { viewModel.setLanguage(DocLanguage.URDU) })
            if (ui.kind == DocKind.Sale || ui.kind == DocKind.Payment) {
                HisabChip(stringResource(R.string.doc_footer_edit), false, { footerOpen = true })
            }
        }
        if (ui.kind == DocKind.Statement) {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                DateRangeFilter(selection = ui.selection, onSelect = { viewModel.setSelection(it) })
            }
        }
        if (ui.kind == DocKind.Report) {
            // Same period chips as the Reports screen; changing one rebuilds the PDF from the database.
            Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                DateRangeFilter(selection = ui.selection, onSelect = { viewModel.setSelection(it) }, presets = ReportPresets)
            }
        }
        if (doc?.urduFontMissing == true) {
            Text(
                stringResource(R.string.doc_urdu_font_missing),
                style = HisabText.metadata, color = c.warning,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                ui.loading -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    LoadingState()
                    Text(stringResource(R.string.doc_generating), style = HisabText.body, color = c.textSecondary)
                }
                ui.error != null -> EmptyState(
                    title = stringResource(R.string.doc_error_title),
                    body = stringResource(errorText(ui.error!!)),
                    actionText = stringResource(R.string.doc_retry),
                    onAction = { viewModel.regenerate() }
                )
                doc != null -> PdfPagesView(doc.file, zoom, { zoom = it }, listState, Modifier.fillMaxSize())
            }
        }

        if (doc != null && !ui.loading) {
            // Page navigation and zoom
            val current = (listState.firstVisibleItemIndex + 1).coerceIn(1, doc.pageCount)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = current > 1, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { scope.launch { listState.animateScrollToItem(current - 2) } }
                    ) { Text(stringResource(R.string.doc_prev_page), color = c.accent) }
                    Text(stringResource(R.string.doc_page_of, current, doc.pageCount), style = HisabText.supporting, color = c.textSecondary,
                        modifier = Modifier.semantics { contentDescription = "page $current of ${doc.pageCount}" })
                    TextButton(
                        enabled = current < doc.pageCount, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { scope.launch { listState.animateScrollToItem(current) } }
                    ) { Text(stringResource(R.string.doc_next_page), color = c.accent) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = zoom > MIN_ZOOM, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { zoom = (zoom - 0.5f).coerceAtLeast(MIN_ZOOM) }) { Text("-", color = c.accent, style = HisabText.sectionHeading) }
                    TextButton(enabled = zoom < MAX_ZOOM, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { zoom = (zoom + 0.5f).coerceAtMost(MAX_ZOOM) }) { Text("+", color = c.accent, style = HisabText.sectionHeading) }
                }
            }

            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryActionButton(
                        stringResource(R.string.doc_share_pdf),
                        {
                            val ok = DocumentOutput.share(context, listOf(doc.file), "application/pdf", doc.title + " " + doc.number, chooserTitle)
                            if (!ok) viewModel.noShareApp()
                        },
                        Modifier.weight(1f),
                        icon = HisabIcons.Share
                    )
                    SecondaryActionButton(
                        stringResource(if (ui.preparingImages) R.string.doc_preparing_images else R.string.doc_share_image),
                        {
                            viewModel.prepareImages { files ->
                                val ok = DocumentOutput.share(context, files, "image/png", doc.title + " " + doc.number, chooserTitle)
                                if (!ok) viewModel.noShareApp()
                            }
                        },
                        Modifier.weight(1f), enabled = !ui.preparingImages
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryActionButton(
                        stringResource(R.string.doc_save),
                        { pendingName = doc.suggestedFileName.removeSuffix(".pdf"); renameOpen = true },
                        Modifier.weight(1f),
                        icon = HisabIcons.Download
                    )
                    SecondaryActionButton(
                        stringResource(R.string.doc_print),
                        {
                            DocumentOutput.print(context, doc.suggestedFileName.removeSuffix(".pdf"),
                                DocumentPrintAdapter(context, viewModel.service(), doc, doc.suggestedFileName.removeSuffix(".pdf")))
                        },
                        Modifier.weight(1f),
                        icon = HisabIcons.Print
                    )
                }
            }
        }
    }

    if (renameOpen && doc != null) {
        HisabDialog(
            title = stringResource(R.string.doc_save),
            onDismissRequest = { renameOpen = false },
            confirmText = stringResource(R.string.doc_choose_location),
            onConfirm = {
                renameOpen = false
                saveLauncher.launch(DocNumbers.cleanFileName(pendingName, doc.suggestedFileName))
            },
            dismissText = stringResource(R.string.cancel),
            icon = HisabIcons.Download
        ) {
            PremiumTextField(
                value = pendingName,
                onValueChange = { pendingName = it.take(80) },
                label = stringResource(R.string.doc_file_name)
            )
            Text(
                stringResource(R.string.doc_save_hint),
                style = HisabText.metadata, color = c.textSecondary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
    }

    if (footerOpen) {
        var text by rememberSaveable { mutableStateOf(ui.footer) }
        HisabDialog(
            title = stringResource(R.string.doc_footer_edit),
            onDismissRequest = { footerOpen = false },
            confirmText = stringResource(R.string.save),
            onConfirm = { footerOpen = false; viewModel.saveFooter(text) },
            dismissText = stringResource(R.string.cancel),
            icon = HisabIcons.Edit
        ) {
            PremiumTextField(
                value = text,
                onValueChange = { text = it.take(MAX_FOOTER_LENGTH) },
                label = stringResource(R.string.doc_footer_edit),
                singleLine = false,
                minLines = 2
            )
            Text(
                stringResource(R.string.doc_footer_hint, MAX_FOOTER_LENGTH),
                style = HisabText.metadata, color = c.textSecondary,
                modifier = Modifier.padding(top = 8.dp)
            )
        }
=======
import com.hisabbook.app.ui.theme.HisabText
import com.hisabbook.app.ui.theme.HisabTheme
import kotlinx.coroutines.launch
import com.hisabbook.app.ui.icons.HisabIcons

/**
 * Preview before sharing, saving or printing. The in-app chrome is Warm Obsidian Luxury; the page itself is the
 * printable document on white paper. The PDF is generated once by [DocumentViewModel] and only displayed here.
 */
@Composable
fun DocumentPreviewScreen(
    onBack: () -> Unit,
    viewModel: DocumentViewModel = hiltViewModel()
) {
    val ui by viewModel.state.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val c = HisabTheme.colors
    val scope = rememberCoroutineScope()
    var zoom by remember { mutableFloatStateOf(1f) }
    val listState = rememberLazyListState()
    var renameOpen by rememberSaveable { mutableStateOf(false) }
    var footerOpen by rememberSaveable { mutableStateOf(false) }
    var pendingName by rememberSaveable { mutableStateOf("") }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")) { uri ->
        viewModel.saveTo(context, uri)
    }

    val msgs = mapOf(
        DocMessage.SaveCancelled to stringResource(R.string.doc_save_cancelled),
        DocMessage.Saved to stringResource(R.string.doc_saved),
        DocMessage.SaveNoSpace to stringResource(R.string.doc_save_no_space),
        DocMessage.SaveFailed to stringResource(R.string.doc_save_failed),
        DocMessage.NoShareApp to stringResource(R.string.doc_share_no_app),
        DocMessage.ImagesFailed to stringResource(R.string.doc_images_failed)
    )
    LaunchedEffect(Unit) {
        viewModel.messages.collect { Toast.makeText(context, msgs.getValue(it), Toast.LENGTH_LONG).show() }
    }
    LaunchedEffect(ui.doc) { zoom = 1f }

    val doc = ui.doc
    val chooserTitle = stringResource(R.string.doc_share_title)

    Column(Modifier.fillMaxSize().background(c.background)) {
        ScreenTopBar(
            title = doc?.title ?: stringResource(R.string.doc_preview_title),
            subtitle = doc?.let { listOfNotNull(it.customerName, it.number).joinToString("  |  ") },
            onBack = onBack
        )

        // Language of the DOCUMENT (can differ from the app language).
        Row(Modifier.padding(horizontal = 20.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            HisabChip(stringResource(R.string.doc_language_english), ui.language == DocLanguage.ENGLISH, { viewModel.setLanguage(DocLanguage.ENGLISH) })
            HisabChip(stringResource(R.string.doc_language_urdu), ui.language == DocLanguage.URDU, { viewModel.setLanguage(DocLanguage.URDU) })
            if (ui.kind == DocKind.Sale || ui.kind == DocKind.Payment) {
                HisabChip(stringResource(R.string.doc_footer_edit), false, { footerOpen = true })
            }
        }
        if (ui.kind == DocKind.Statement) {
            Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                DateRangeFilter(selection = ui.selection, onSelect = { viewModel.setSelection(it) })
            }
        }
        if (ui.kind == DocKind.Report) {
            // Same period chips as the Reports screen; changing one rebuilds the PDF from the database.
            Box(Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) {
                DateRangeFilter(selection = ui.selection, onSelect = { viewModel.setSelection(it) }, presets = ReportPresets)
            }
        }
        if (doc?.urduFontMissing == true) {
            Text(
                stringResource(R.string.doc_urdu_font_missing),
                style = HisabText.metadata, color = c.warning,
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
            )
        }

        Box(Modifier.weight(1f).fillMaxWidth()) {
            when {
                ui.loading -> Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
                    LoadingState()
                    Text(stringResource(R.string.doc_generating), style = HisabText.body, color = c.textSecondary)
                }
                ui.error != null -> EmptyState(
                    title = stringResource(R.string.doc_error_title),
                    body = stringResource(errorText(ui.error!!)),
                    actionText = stringResource(R.string.doc_retry),
                    onAction = { viewModel.regenerate() }
                )
                doc != null -> PdfPagesView(doc.file, zoom, { zoom = it }, listState, Modifier.fillMaxSize())
            }
        }

        if (doc != null && !ui.loading) {
            // Page navigation and zoom
            val current = (listState.firstVisibleItemIndex + 1).coerceIn(1, doc.pageCount)
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        enabled = current > 1, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { scope.launch { listState.animateScrollToItem(current - 2) } }
                    ) { Text(stringResource(R.string.doc_prev_page), color = c.accent) }
                    Text(stringResource(R.string.doc_page_of, current, doc.pageCount), style = HisabText.supporting, color = c.textSecondary,
                        modifier = Modifier.semantics { contentDescription = "page $current of ${doc.pageCount}" })
                    TextButton(
                        enabled = current < doc.pageCount, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { scope.launch { listState.animateScrollToItem(current) } }
                    ) { Text(stringResource(R.string.doc_next_page), color = c.accent) }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(enabled = zoom > MIN_ZOOM, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { zoom = (zoom - 0.5f).coerceAtLeast(MIN_ZOOM) }) { Text("-", color = c.accent, style = HisabText.sectionHeading) }
                    TextButton(enabled = zoom < MAX_ZOOM, modifier = Modifier.heightIn(min = 48.dp),
                        onClick = { zoom = (zoom + 0.5f).coerceAtMost(MAX_ZOOM) }) { Text("+", color = c.accent, style = HisabText.sectionHeading) }
                }
            }

            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryActionButton(
                        stringResource(R.string.doc_share_pdf),
                        {
                            val ok = DocumentOutput.share(context, listOf(doc.file), "application/pdf", doc.title + " " + doc.number, chooserTitle)
                            if (!ok) viewModel.noShareApp()
                        },
                        Modifier.weight(1f),
                        icon = HisabIcons.Share
                    )
                    SecondaryActionButton(
                        stringResource(if (ui.preparingImages) R.string.doc_preparing_images else R.string.doc_share_image),
                        {
                            viewModel.prepareImages { files ->
                                val ok = DocumentOutput.share(context, files, "image/png", doc.title + " " + doc.number, chooserTitle)
                                if (!ok) viewModel.noShareApp()
                            }
                        },
                        Modifier.weight(1f), enabled = !ui.preparingImages
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SecondaryActionButton(
                        stringResource(R.string.doc_save),
                        { pendingName = doc.suggestedFileName.removeSuffix(".pdf"); renameOpen = true },
                        Modifier.weight(1f),
                        icon = HisabIcons.Download
                    )
                    SecondaryActionButton(
                        stringResource(R.string.doc_print),
                        {
                            DocumentOutput.print(context, doc.suggestedFileName.removeSuffix(".pdf"),
                                DocumentPrintAdapter(context, viewModel.service(), doc, doc.suggestedFileName.removeSuffix(".pdf")))
                        },
                        Modifier.weight(1f),
                        icon = HisabIcons.Print
                    )
                }
            }
        }
    }

    if (renameOpen && doc != null) {
        AlertDialog(
            onDismissRequest = { renameOpen = false },
            containerColor = c.surface,
            title = { Text(stringResource(R.string.doc_save), color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = pendingName, onValueChange = { pendingName = it.take(80) }, singleLine = true,
                        label = { Text(stringResource(R.string.doc_file_name)) }
                    )
                    Text(stringResource(R.string.doc_save_hint), style = HisabText.metadata, color = c.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    renameOpen = false
                    saveLauncher.launch(DocNumbers.cleanFileName(pendingName, doc.suggestedFileName))
                }) { Text(stringResource(R.string.doc_choose_location), color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { renameOpen = false }) { Text(stringResource(R.string.cancel), color = c.textSecondary) } }
        )
    }

    if (footerOpen) {
        var text by rememberSaveable { mutableStateOf(ui.footer) }
        AlertDialog(
            onDismissRequest = { footerOpen = false },
            containerColor = c.surface,
            title = { Text(stringResource(R.string.doc_footer_edit), color = c.textPrimary) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = text, onValueChange = { text = it.take(MAX_FOOTER_LENGTH) }, minLines = 2, maxLines = 3)
                    Text(stringResource(R.string.doc_footer_hint, MAX_FOOTER_LENGTH), style = HisabText.metadata, color = c.textSecondary)
                }
            },
            confirmButton = {
                TextButton(onClick = { footerOpen = false; viewModel.saveFooter(text) }) { Text(stringResource(R.string.save), color = c.accent) }
            },
            dismissButton = { TextButton(onClick = { footerOpen = false }) { Text(stringResource(R.string.cancel), color = c.textSecondary) } }
        )
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
>>>>>>> branch 'main' of https://github.com/rjali3233/HisabBook.git
    }
}

private fun errorText(f: DocFailure): Int = when (f) {
    DocFailure.NotFound -> R.string.doc_err_not_found
    DocFailure.MissingCustomer -> R.string.doc_err_customer
    DocFailure.NotAPayment -> R.string.doc_err_not_payment
    DocFailure.Inconsistent -> R.string.doc_err_inconsistent
    DocFailure.OutOfSpace -> R.string.doc_err_space
    DocFailure.RenderFailed -> R.string.doc_err_render
}
