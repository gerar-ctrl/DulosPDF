package com.dulos.pdf.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import kotlin.math.roundToInt

data class ThumbnailResult(
    val bitmap: Bitmap?,
    val pageCount: Int
)

/**
 * Generates and caches lightweight cover thumbnails (page 0) for the local PDF library.
 * Keeps RAM minimal by caching compressed JPEGs on disk and capping in-memory cache at 6 MB.
 */
class ThumbnailCache(context: Context) {

    private val appContext = context.applicationContext
    private val cacheDir = File(appContext.cacheDir, "pdf_thumbs").apply { mkdirs() }

    private val memoryCache = object : LruCache<String, Bitmap>(6 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int =
            (value.allocationByteCount / 1024).coerceAtLeast(1)
    }

    suspend fun getOrGenerateThumbnail(uriString: String): ThumbnailResult = withContext(Dispatchers.IO) {
        val key = sha256(uriString)
        memoryCache.get(key)?.let { cached ->
            if (!cached.isRecycled) {
                return@withContext ThumbnailResult(cached, 0)
            }
        }

        val diskFile = File(cacheDir, "$key.jpg")
        if (diskFile.exists() && diskFile.length() > 0L) {
            val decoded = BitmapFactory.decodeFile(diskFile.absolutePath)
            if (decoded != null) {
                memoryCache.put(key, decoded)
                return@withContext ThumbnailResult(decoded, 0)
            }
        }

        return@withContext try {
            val uri = Uri.parse(uriString)
            appContext.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                PdfRenderer(pfd).use { pdfRenderer ->
                    val count = pdfRenderer.pageCount
                    if (count <= 0) return@withContext ThumbnailResult(null, 0)
                    pdfRenderer.openPage(0).use { page ->
                        val ratio = if (page.height > 0) {
                            page.width.toFloat() / page.height.toFloat()
                        } else {
                            0.707f
                        }
                        val width = THUMB_WIDTH_PX
                        val height = (width / ratio).roundToInt().coerceIn(140, 360)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bmp)
                        canvas.drawColor(Color.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)

                        runCatching {
                            FileOutputStream(diskFile).use { out ->
                                bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
                            }
                        }
                        memoryCache.put(key, bmp)
                        ThumbnailResult(bmp, count)
                    }
                }
            } ?: ThumbnailResult(null, 0)
        } catch (_: Exception) {
            ThumbnailResult(null, 0)
        }
    }

    private fun sha256(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return digest.joinToString("") { "%02x".format(it) }.take(32)
    }

    companion object {
        private const val THUMB_WIDTH_PX = 220
    }
}
