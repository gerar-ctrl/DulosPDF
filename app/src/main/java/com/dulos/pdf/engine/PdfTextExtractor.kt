package com.dulos.pdf.engine

import android.content.Context
import android.net.Uri
import android.util.LruCache
import com.dulos.pdf.model.PositionedWord
import com.dulos.pdf.model.ReflowPageContent
import com.dulos.pdf.model.SearchMatch
import com.dulos.pdf.model.TocEntry
import com.dulos.pdf.ui.util.Formatters
import com.tom_roush.pdfbox.io.MemoryUsageSetting
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.graphics.image.PDImageXObject
import com.tom_roush.pdfbox.pdmodel.interactive.documentnavigation.outline.PDOutlineItem
import com.tom_roush.pdfbox.text.PDFTextStripper
import com.tom_roush.pdfbox.text.TextPosition
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.Closeable
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

/**
 * Offline PDF text, outline (TOC), and search engine powered by pdfbox-android.
 * Opens the PDF using temp-file-backed memory settings to minimize RAM usage.
 */
class PdfTextExtractor(
    private val context: Context,
    private val uri: Uri
) : Closeable {

    private val mutex = Mutex()
    private var document: PDDocument? = null
    private var tempCopyFile: File? = null
    private val pageCache = LruCache<Int, ReflowPageContent>(12)

    @Volatile
    var isInitialized: Boolean = false
        private set

    private suspend fun ensureOpened(): PDDocument? {
        document?.let { return it }
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                document?.let { return@withLock it }
                try {
                    // Copy to a small private scratch file so PDFBox can use random-access
                    // temp-file memory mode instead of buffering the full PDF in RAM.
                    val scratch = File(context.cacheDir, "dulos_active_${System.nanoTime()}.pdf")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        FileOutputStream(scratch).use { output ->
                            input.copyTo(output, bufferSize = 32 * 1024)
                        }
                    } ?: return@withLock null

                    tempCopyFile = scratch
                    val loaded = PDDocument.load(scratch, MemoryUsageSetting.setupTempFileOnly())
                    document = loaded
                    isInitialized = true
                    loaded
                } catch (_: Exception) {
                    closeInternal()
                    null
                }
            }
        }
    }

    suspend fun extractReflowPage(pageIndex: Int): ReflowPageContent {
        pageCache.get(pageIndex)?.let { return it }

        val doc = ensureOpened() ?: return ReflowPageContent(
            pageIndex = pageIndex,
            blocks = emptyList(),
            rawText = "",
            isLikelyScanned = true,
            hasEmbeddedImages = false
        )

        return withContext(Dispatchers.IO) {
            mutex.withLock {
                pageCache.get(pageIndex)?.let { return@withLock it }
                if (pageIndex !in 0 until doc.numberOfPages) {
                    return@withLock ReflowPageContent(
                        pageIndex = pageIndex,
                        blocks = emptyList(),
                        rawText = "",
                        isLikelyScanned = true
                    )
                }

                try {
                    val stripper = StructuredLineStripper().apply {
                        sortByPosition = true
                        startPage = pageIndex + 1
                        endPage = pageIndex + 1
                    }
                    val plainText = stripper.getText(doc)
                    val hasImages = pageHasImages(doc.getPage(pageIndex))

                    val baseResult = if (stripper.capturedLines.isNotEmpty()) {
                        PdfReflowEngine.reflowStructuredLines(
                            pageIndex = pageIndex,
                            rawLines = stripper.capturedLines,
                            hasEmbeddedImages = hasImages
                        )
                    } else {
                        PdfReflowEngine.reflowPlainText(
                            pageIndex = pageIndex,
                            plainText = plainText,
                            hasEmbeddedImages = hasImages
                        )
                    }
                    val result = baseResult.copy(positionedWords = stripper.capturedWords.toList())

                    pageCache.put(pageIndex, result)
                    result
                } catch (_: Exception) {
                    ReflowPageContent(
                        pageIndex = pageIndex,
                        blocks = emptyList(),
                        rawText = "",
                        isLikelyScanned = true
                    )
                }
            }
        }
    }

    suspend fun extractTableOfContents(): List<TocEntry> {
        val doc = ensureOpened() ?: return emptyList()
        return withContext(Dispatchers.IO) {
            mutex.withLock {
                val outline = doc.documentCatalog?.documentOutline ?: return@withLock emptyList()
                val entries = mutableListOf<TocEntry>()
                collectOutline(doc, outline.firstChild, depth = 0, out = entries)
                entries
            }
        }
    }

    suspend fun searchInDocument(
        query: String,
        maxResults: Int = 60
    ): List<SearchMatch> {
        val cleanQuery = query.trim()
        if (cleanQuery.length < 2) return emptyList()
        val doc = ensureOpened() ?: return emptyList()

        return withContext(Dispatchers.IO) {
            val totalPages = doc.numberOfPages
            val matches = mutableListOf<SearchMatch>()

            for (pageIdx in 0 until totalPages) {
                coroutineContext.ensureActive()
                val pageText = mutex.withLock {
                    pageCache.get(pageIdx)?.rawText ?: run {
                        try {
                            val stripper = PDFTextStripper().apply {
                                sortByPosition = true
                                startPage = pageIdx + 1
                                endPage = pageIdx + 1
                            }
                            stripper.getText(doc)
                        } catch (_: Exception) {
                            ""
                        }
                    }
                }

                if (pageText.isBlank()) continue
                val count = countOccurrences(pageText, cleanQuery)
                if (count > 0) {
                    matches.add(
                        SearchMatch(
                            pageIndex = pageIdx,
                            snippet = Formatters.buildSnippet(pageText, cleanQuery),
                            matchCountOnPage = count
                        )
                    )
                    if (matches.size >= maxResults) break
                }
            }
            matches
        }
    }

    private fun countOccurrences(text: String, query: String): Int {
        var count = 0
        var startIndex = 0
        while (startIndex < text.length) {
            val found = text.indexOf(query, startIndex, ignoreCase = true)
            if (found < 0) break
            count++
            startIndex = found + query.length
        }
        return count
    }

    private fun collectOutline(
        doc: PDDocument,
        firstItem: PDOutlineItem?,
        depth: Int,
        out: MutableList<TocEntry>
    ) {
        if (depth > 4 || out.size > 300) return
        var current = firstItem
        while (current != null && out.size <= 300) {
            val title = current.title?.trim().orEmpty()
            val page = runCatching { current.findDestinationPage(doc) }.getOrNull()
            val pageIdx = if (page != null) doc.pages.indexOf(page) else -1
            if (title.isNotEmpty() && pageIdx >= 0) {
                out.add(TocEntry(title = title, pageIndex = pageIdx, depth = depth))
            }
            val child = current.firstChild
            if (child != null) {
                collectOutline(doc, child, depth + 1, out)
            }
            current = current.nextSibling
        }
    }

    private fun pageHasImages(page: PDPage): Boolean {
        return try {
            val resources = page.resources ?: return false
            resources.xObjectNames.any { name ->
                runCatching { resources.getXObject(name) is PDImageXObject }.getOrDefault(false)
            }
        } catch (_: Exception) {
            false
        }
    }

    override fun close() {
        closeInternal()
    }

    private fun closeInternal() {
        isInitialized = false
        pageCache.evictAll()
        try {
            document?.close()
        } catch (_: Exception) {
        }
        document = null
        try {
            tempCopyFile?.delete()
        } catch (_: Exception) {
        }
        tempCopyFile = null
    }

    private class StructuredLineStripper : PDFTextStripper() {
        val capturedLines = mutableListOf<ExtractedLine>()
        val capturedWords = mutableListOf<PositionedWord>()
        private var currentLineIndex = 0

        override fun writeString(text: String?, textPositions: MutableList<TextPosition>?) {
            val rawLine = text?.trim().orEmpty()
            if (rawLine.isNotEmpty() && !textPositions.isNullOrEmpty()) {
                val avgFontSize = textPositions
                    .map { it.fontSizeInPt.takeIf { s -> s > 0f } ?: it.heightDir }
                    .filter { it > 0f }
                    .average()
                    .toFloat()
                    .takeIf { !it.isNaN() && it > 0f } ?: 11f
                val first = textPositions.first()
                val avgHeight = textPositions.map { it.heightDir }.average().toFloat()
                    .takeIf { !it.isNaN() && it > 0f } ?: avgFontSize

                // Detect wide horizontal gaps between text runs (common in PDF tables)
                val (formattedText, columnBreaks) = formatWithColumnGaps(textPositions, avgFontSize)

                capturedLines.add(
                    ExtractedLine(
                        text = formattedText.ifBlank { rawLine },
                        fontSizePt = avgFontSize,
                        yPosition = first.yDirAdj,
                        xStart = first.xDirAdj,
                        lineHeightPt = avgHeight,
                        isTabular = columnBreaks >= 1
                    )
                )

                capturePositionedWords(textPositions, avgFontSize, currentLineIndex)
                currentLineIndex++
            }
            super.writeString(text, textPositions)
        }

        private fun capturePositionedWords(
            positions: List<TextPosition>,
            avgFontSize: Float,
            lineIdx: Int
        ) {
            val pageW = positions.firstOrNull()?.pageWidth?.takeIf { it > 1f } ?: return
            val pageH = positions.firstOrNull()?.pageHeight?.takeIf { it > 1f } ?: return
            val wordGapThreshold = (avgFontSize * 0.34f).coerceAtLeast(2.5f)

            val sb = StringBuilder()
            var minX = Float.MAX_VALUE
            var maxX = 0f
            var minTop = Float.MAX_VALUE
            var maxBottom = 0f
            var prevEndX = -1f

            fun flushWord() {
                val word = sb.toString().trim()
                if (word.isNotEmpty() && minX < Float.MAX_VALUE && maxX > minX) {
                    val normLeft = (minX / pageW).coerceIn(0f, 1f)
                    val normRight = (maxX / pageW).coerceIn(normLeft, 1f)
                    val normTop = (minTop / pageH).coerceIn(0f, 1f)
                    val normBottom = (maxBottom / pageH).coerceIn(normTop, 1f)
                    capturedWords.add(
                        PositionedWord(
                            text = word,
                            left = normLeft,
                            top = normTop,
                            right = normRight,
                            bottom = normBottom,
                            lineIndex = lineIdx
                        )
                    )
                }
                sb.clear()
                minX = Float.MAX_VALUE
                maxX = 0f
                minTop = Float.MAX_VALUE
                maxBottom = 0f
            }

            for (pos in positions) {
                val ch = pos.unicode ?: continue
                if (ch.isBlank()) {
                    flushWord()
                    prevEndX = pos.xDirAdj + pos.widthDirAdj
                    continue
                }
                val startX = pos.xDirAdj
                val endX = startX + pos.widthDirAdj.coerceAtLeast(1f)
                if (prevEndX >= 0f && (startX - prevEndX) > wordGapThreshold && sb.isNotEmpty()) {
                    flushWord()
                }
                val h = pos.heightDir.takeIf { it > 0.5f } ?: avgFontSize
                val topY = pos.yDirAdj - h * 1.05f
                val bottomY = pos.yDirAdj + h * 0.25f

                sb.append(ch)
                if (startX < minX) minX = startX
                if (endX > maxX) maxX = endX
                if (topY < minTop) minTop = topY
                if (bottomY > maxBottom) maxBottom = bottomY
                prevEndX = endX
            }
            flushWord()
        }

        private fun formatWithColumnGaps(
            positions: List<TextPosition>,
            avgFontSize: Float
        ): Pair<String, Int> {
            val sb = StringBuilder()
            var columnBreaks = 0
            var prevEndX = -1f
            val colGapThreshold = (avgFontSize * 1.9f).coerceAtLeast(16f)

            for (pos in positions) {
                val ch = pos.unicode ?: continue
                val startX = pos.xDirAdj
                if (prevEndX >= 0f) {
                    val gap = startX - prevEndX
                    if (gap > colGapThreshold && sb.isNotEmpty() && !sb.endsWith(" | ")) {
                        val trimmedEnd = sb.toString().trimEnd()
                        sb.clear()
                        sb.append(trimmedEnd)
                        sb.append("  |  ")
                        columnBreaks++
                    }
                }
                sb.append(ch)
                prevEndX = startX + pos.widthDirAdj
            }
            return sb.toString().trim() to columnBreaks
        }
    }
}
