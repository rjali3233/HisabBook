package com.hisabbook.app.data.files

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Helpers that need no Context, so composables can load thumbnails from the app's files directory. */
object ProductImages {
    const val DIR = "product_images"
    private const val MAX_STORED_PX = 1024

    fun file(filesDir: File, name: String): File = File(File(filesDir, DIR), name)

    /** Decodes a down-sampled bitmap whose longest side is close to [targetPx]. Null if the file is missing or unreadable. */
    fun decode(file: File, targetPx: Int): Bitmap? {
        if (!file.exists()) return null
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= max(targetPx, 1)) sample *= 2
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeFile(file.absolutePath, opts)
    }

    internal fun maxStoredPx() = MAX_STORED_PX
}

/**
 * Copies a picked photo into the app's private storage, scaled down and re-encoded as JPEG, so product
 * photos survive even if the original is deleted from the gallery. Only the file NAME is stored in the database.
 */
@Singleton
class ProductImageStore @Inject constructor(@ApplicationContext private val context: Context) {

    private val dir: File get() = File(context.filesDir, ProductImages.DIR).also { it.mkdirs() }

    /** Returns the stored file name, or null if the picked file could not be read as an image. */
    suspend fun import(uri: Uri): String? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, bounds) }
            if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return@runCatching null

            val limit = ProductImages.maxStoredPx()
            var sample = 1
            while (max(bounds.outWidth, bounds.outHeight) / (sample * 2) >= limit) sample *= 2
            val decoded = resolver.openInputStream(uri)?.use {
                BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = sample })
            } ?: return@runCatching null

            val rotation = resolver.openInputStream(uri)?.use { stream ->
                when (ExifInterface(stream).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f

            val scale = limit.toFloat() / max(decoded.width, decoded.height)
            val matrix = Matrix().apply {
                if (scale < 1f) postScale(scale, scale)
                if (rotation != 0f) postRotate(rotation)
            }
            val finalBitmap = Bitmap.createBitmap(decoded, 0, 0, decoded.width, decoded.height, matrix, true)

            val name = "p_${UUID.randomUUID()}.jpg"
            FileOutputStream(File(dir, name)).use { finalBitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            name
        }.getOrNull()
    }

    /** Synchronous variant for places that cannot suspend, such as ViewModel.onCleared. A file delete is fast. */
    fun deleteNow(name: String?) {
        if (name.isNullOrBlank()) return
        runCatching { ProductImages.file(context.filesDir, name).delete() }
    }

    suspend fun delete(name: String?) {
        if (name.isNullOrBlank()) return
        withContext(Dispatchers.IO) { runCatching { ProductImages.file(context.filesDir, name).delete() } }
    }
}
