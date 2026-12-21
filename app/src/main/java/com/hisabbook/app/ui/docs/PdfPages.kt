package com.hisabbook.app.ui.docs

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import com.hisabbook.app.ui.theme.HisabTheme
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

/**
 * Android's PdfRenderer over one PDF file. PdfRenderer allows one open page at a time, so renders are serialised
 * with a mutex and run on a background dispatcher; bitmaps are cached so scrolling does not re-render.
 */
class PdfPageSource(file: File) : AutoCloseable {
    private val fd: ParcelFileDescriptor = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
    private val renderer = PdfRenderer(fd)
    private val mutex = Mutex()
    val pageCount: Int = renderer.pageCount

    // Roughly 24 MB of page bitmaps at most.
    private val cache = object : LruCache<String, Bitmap>(24 * 1024 * 1024) {
        override fun sizeOf(key: String, value: Bitmap) = value.byteCount
    }

    suspend fun render(index: Int, widthPx: Int): Bitmap {
        val key = "$index@$widthPx"
        cache.get(key)?.let { return it }
        return mutex.withLock {
            cache.get(key)?.let { return@withLock it }
            withContext(Dispatchers.Default) {
                renderer.openPage(index).use { page ->
                    val h = (widthPx.toLong() * page.height / page.width).toInt().coerceAtLeast(1)
                    val bmp = Bitmap.createBitmap(widthPx, h, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    cache.put(key, bmp)
                    bmp
                }
            }
        }
    }

    override fun close() {
        runCatching { renderer.close() }
        runCatching { fd.close() }
    }
}

const val MIN_ZOOM = 1f
const val MAX_ZOOM = 4f

/** Scrollable pages with pinch zoom (two fingers; one finger still scrolls) and horizontal pan when zoomed. */
@Composable
fun PdfPagesView(
    file: File,
    zoom: Float,
    onZoomChange: (Float) -> Unit,
    listState: LazyListState,
    modifier: Modifier = Modifier
) {
    val source = remember(file) { PdfPageSource(file) }
    DisposableEffect(source) { onDispose { source.close() } }
    val c = HisabTheme.colors
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        if (event.changes.size >= 2) {
                            val z = event.calculateZoom()
                            if (z != 1f) {
                                onZoomChange((zoom * z).coerceIn(MIN_ZOOM, MAX_ZOOM))
                                event.changes.forEach { it.consume() }
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val pageWidth = (maxWidth - 32.dp) * zoom
        val widthPx = with(density) { pageWidth.roundToPx() }
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            LazyColumn(
                state = listState,
                modifier = Modifier.width(pageWidth + 32.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(14.dp)
            ) {
                items(source.pageCount, key = { it }) { index ->
                    val bitmap by produceState<Bitmap?>(null, source, index, widthPx) {
                        value = runCatching { source.render(index, widthPx) }.getOrNull()
                    }
                    // The printable page is white paper; the surrounding app stays Warm Obsidian.
                    Box(
                        Modifier
                            .fillMaxWidth()
                            .aspectRatio(595.28f / 841.89f)
                            .clip(RoundedCornerShape(6.dp))
                            .background(androidx.compose.ui.graphics.Color.White)
                            .border(1.dp, c.border, RoundedCornerShape(6.dp))
                    ) {
                        bitmap?.let {
                            Image(it.asImageBitmap(), contentDescription = null, contentScale = ContentScale.FillWidth, modifier = Modifier.fillMaxWidth())
                        }
                    }
                }
            }
        }
    }
}
