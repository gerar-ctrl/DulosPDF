package com.dulos.pdf.engine

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import kotlin.math.roundToInt

/**
 * Thread-safe, low-RAM wrapper around Android's native [PdfRenderer].
 * Uses a bounded [LruCache] sized proportionally to available heap so mid/low-end
 * devices remain smooth even on multi-hundred-page PDFs.
 */
class PdfPageRenderer(
    private val context: Context,
    private val uri: Uri
) : Closeable {

    private val mutex = Mutex()
    private var fileDescriptor: ParcelFileDescriptor? = null
    private var renderer: PdfRenderer? = null
    private val pageRatios = mutableMapOf<Int, Float>()

    private val bitmapCache: LruCache<String, Bitmap> = run {
        val maxMemKb = (Runtime.getRuntime().maxMemory() / 1024L).toInt()
        val cacheSizeKb = (maxMemKb / 8).coerceIn(8_192, 28_672)
        object : LruCache<String, Bitmap>(cacheSizeKb) {
            override fun sizeOf(key: String, value: Bitmap): Int {
                return (value.allocationByteCount / 1024).coerceAtLeast(1)
            }
        }
    }

    @Volatile
    var pageCount: Int = 0
        private set

    @Volatile
    var isOpen: Boolean = false
        private set

    suspend fun open(): Result<Int> = withContext(Dispatchers.IO) {
        mutex.withLock {
            runCatching {
                closeInternal()
                val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                    ?: error("No se pudo abrir el archivo PDF.")
                val pdfRenderer = PdfRenderer(pfd)
                fileDescriptor = pfd
                renderer = pdfRenderer
                pageCount = pdfRenderer.pageCount
                isOpen = true
                pageCount
            }.onFailure {
                closeInternal()
            }
        }
    }

    suspend fun getPageAspectRatio(pageIndex: Int): Float {
        pageRatios[pageIndex]?.let { return it }
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                pageRatios[pageIndex]?.let { return@withLock it }
                val pdfRenderer = renderer ?: return@withLock DEFAULT_ASPECT_RATIO
                if (pageIndex !in 0 until pdfRenderer.pageCount) return@withLock DEFAULT_ASPECT_RATIO
                try {
                    pdfRenderer.openPage(pageIndex).use { page ->
                        val ratio = if (page.height > 0) {
                            page.width.toFloat() / page.height.toFloat()
                        } else {
                            DEFAULT_ASPECT_RATIO
                        }
                        pageRatios[pageIndex] = ratio
                        ratio
                    }
                } catch (_: Exception) {
                    DEFAULT_ASPECT_RATIO
                }
            }
        }
    }

    /**
     * Renders a PDF page into an ARGB_8888 bitmap (required by Android PdfRenderer)
     * capped to [maxWidthPx] to keep memory usage strictly bounded.
     */
    suspend fun renderPage(
        pageIndex: Int,
        targetWidthPx: Int
    ): Bitmap? {
        val clampedWidth = targetWidthPx.coerceIn(320, MAX_RENDER_WIDTH_PX)
        val bucketWidth = ((clampedWidth + 63) / 64) * 64
        val cacheKey = "${pageIndex}_$bucketWidth"

        bitmapCache.get(cacheKey)?.let { cached ->
            if (!cached.isRecycled) return cached
        }

        return withContext(Dispatchers.IO) {
            mutex.withLock {
                bitmapCache.get(cacheKey)?.let { cached ->
                    if (!cached.isRecycled) return@withLock cached
                }
                val pdfRenderer = renderer ?: return@withLock null
                if (pageIndex !in 0 until pdfRenderer.pageCount) return@withLock null

                try {
                    pdfRenderer.openPage(pageIndex).use { page ->
                        val ratio = if (page.height > 0) {
                            page.width.toFloat() / page.height.toFloat()
                        } else {
                            DEFAULT_ASPECT_RATIO
                        }
                        pageRatios[pageIndex] = ratio

                        val bmpWidth = bucketWidth
                        val bmpHeight = (bmpWidth / ratio).roundToInt().coerceIn(200, MAX_RENDER_HEIGHT_PX)

                        val bitmap = Bitmap.createBitmap(bmpWidth, bmpHeight, Bitmap.Config.ARGB_8888)
                        val canvas = Canvas(bitmap)
                        canvas.drawColor(Color.WHITE)

                        page.render(bitmap, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmapCache.put(cacheKey, bitmap)
                        bitmap
                    }
                } catch (_: OutOfMemoryError) {
                    bitmapCache.evictAll()
                    null
                } catch (_: Exception) {
                    null
                }
            }
        }
    }

    fun clearMemoryCache() {
        bitmapCache.evictAll()
    }

    override fun close() {
        closeInternal()
    }

    private fun closeInternal() {
        isOpen = false
        bitmapCache.evictAll()
        pageRatios.clear()
        try {
            renderer?.close()
        } catch (_: Exception) {
        }
        renderer = null
        try {
            fileDescriptor?.close()
        } catch (_: Exception) {
        }
        fileDescriptor = null
    }

    companion object {
        private const val DEFAULT_ASPECT_RATIO = 0.707f // A4 portrait
        private const val MAX_RENDER_WIDTH_PX = 1600
        private const val MAX_RENDER_HEIGHT_PX = 2800
    }
}
