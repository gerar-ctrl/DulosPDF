package com.dulos.pdf.engine

import com.dulos.pdf.model.ReflowBlock
import com.dulos.pdf.model.ReflowBlockType
import com.dulos.pdf.model.ReflowPageContent
import kotlin.math.abs

/**
 * Geometric line extracted from a PDF page for reflow reconstruction.
 */
data class ExtractedLine(
    val text: String,
    val fontSizePt: Float,
    val yPosition: Float,
    val xStart: Float,
    val lineHeightPt: Float,
    val isTabular: Boolean = false
)

/**
 * Pure Kotlin PDF Reflow Engine.
 * Transforms fixed-layout PDF lines into clean, mobile-friendly semantic blocks
 * (headings, paragraphs, bullet lists, tables) with consistent visual hierarchy.
 */
object PdfReflowEngine {

    private val bulletRegex = Regex("^([•●▪◦‣\\-*–—]|(\\d{1,3}[.)])|([a-zA-Z][.)]))\\s+.+")
    private val chapterHeadingRegex = Regex(
        "^(CAP[IÍ]TULO|CHAPTER|SECCI[OÓ]N|PARTE|UNIDAD|TEMA|ANEXO|PR[OÓ]LOGO|INTRODUCCI[OÓ]N|CONCLUSI[OÓ]N)\\b.*",
        RegexOption.IGNORE_CASE
    )
    private val pageNumberOnlyRegex = Regex("^[-–—\\s]*\\d{1,5}[-–—\\s]*$")
    private val hyphenEndRegex = Regex(".*\\p{L}-$")
    private val lowercaseStartRegex = Regex("^\\p{Ll}.*")

    fun reflowStructuredLines(
        pageIndex: Int,
        rawLines: List<ExtractedLine>,
        hasEmbeddedImages: Boolean = false
    ): ReflowPageContent {
        val cleanedLines = rawLines
            .map { it.copy(text = normalizeWhitespace(it.text)) }
            .filter { it.text.isNotBlank() }

        val rawText = cleanedLines.joinToString("\n") { it.text }
        val meaningfulChars = rawText.count { it.isLetterOrDigit() }

        if (meaningfulChars < MIN_MEANINGFUL_CHARS) {
            return ReflowPageContent(
                pageIndex = pageIndex,
                blocks = emptyList(),
                rawText = rawText,
                isLikelyScanned = true,
                hasEmbeddedImages = hasEmbeddedImages
            )
        }

        // Remove isolated page numbers at the very top or bottom of the page
        val bodyLines = stripStandalonePageNumbers(cleanedLines)
        if (bodyLines.isEmpty()) {
            return ReflowPageContent(
                pageIndex = pageIndex,
                blocks = emptyList(),
                rawText = rawText,
                isLikelyScanned = true,
                hasEmbeddedImages = hasEmbeddedImages
            )
        }

        val medianFontSize = computeMedianFontSize(bodyLines)
        val medianLineGap = computeMedianLineGap(bodyLines, medianFontSize)

        val blocks = mutableListOf<ReflowBlock>()
        var blockId = 0

        var currentType: ReflowBlockType? = null
        val buffer = StringBuilder()
        var previousLine: ExtractedLine? = null

        fun flushBuffer() {
            val content = buffer.toString().trim()
            if (content.isNotEmpty() && currentType != null) {
                blocks.add(ReflowBlock(id = blockId++, type = currentType!!, text = content))
            }
            buffer.clear()
            currentType = null
        }

        for (line in bodyLines) {
            val lineType = classifyLine(line, medianFontSize)
            val prev = previousLine

            val startsNewBlock = when {
                prev == null -> true
                lineType == ReflowBlockType.TABLE_ROW || currentType == ReflowBlockType.TABLE_ROW -> true
                lineType == ReflowBlockType.HEADING_1 || lineType == ReflowBlockType.HEADING_2 -> {
                    // Only merge consecutive heading lines when font size matches closely and gap is tight
                    val fontSizeChanged = abs(line.fontSizePt - prev.fontSizePt) > 1.2f
                    currentType != lineType || fontSizeChanged || isLargeVerticalGap(prev, line, medianLineGap)
                }
                currentType == ReflowBlockType.HEADING_1 || currentType == ReflowBlockType.HEADING_2 -> true
                lineType == ReflowBlockType.BULLET_ITEM -> true
                isLargeVerticalGap(prev, line, medianLineGap) -> true
                isLikelyParagraphBreak(prev, line) -> true
                else -> false
            }

            if (startsNewBlock) {
                flushBuffer()
                currentType = lineType
                buffer.append(line.text)
            } else {
                appendJoinedLine(buffer, line.text)
            }

            previousLine = line
        }

        flushBuffer()

        return ReflowPageContent(
            pageIndex = pageIndex,
            blocks = blocks,
            rawText = rawText,
            isLikelyScanned = false,
            hasEmbeddedImages = hasEmbeddedImages
        )
    }

    /**
     * Fallback reflow when only plain text (without font geometry) is available.
     */
    fun reflowPlainText(
        pageIndex: Int,
        plainText: String,
        hasEmbeddedImages: Boolean = false
    ): ReflowPageContent {
        val rawLines = plainText.replace("\r\n", "\n").split('\n')
        val meaningfulChars = plainText.count { it.isLetterOrDigit() }
        if (meaningfulChars < MIN_MEANINGFUL_CHARS) {
            return ReflowPageContent(
                pageIndex = pageIndex,
                blocks = emptyList(),
                rawText = plainText.trim(),
                isLikelyScanned = true,
                hasEmbeddedImages = hasEmbeddedImages
            )
        }

        val blocks = mutableListOf<ReflowBlock>()
        var blockId = 0
        val paragraphBuilder = StringBuilder()

        fun flushParagraph() {
            val text = paragraphBuilder.toString().trim()
            if (text.isNotEmpty()) {
                val type = when {
                    bulletRegex.matches(text) -> ReflowBlockType.BULLET_ITEM
                    isAllCapsShortHeading(text) || chapterHeadingRegex.matches(text) -> ReflowBlockType.HEADING_2
                    else -> ReflowBlockType.PARAGRAPH
                }
                blocks.add(ReflowBlock(id = blockId++, type = type, text = text))
            }
            paragraphBuilder.clear()
        }

        for (raw in rawLines) {
            val line = normalizeWhitespace(raw)
            if (line.isBlank()) {
                flushParagraph()
                continue
            }
            if (pageNumberOnlyRegex.matches(line)) continue

            if (bulletRegex.matches(line)) {
                flushParagraph()
                blocks.add(ReflowBlock(id = blockId++, type = ReflowBlockType.BULLET_ITEM, text = line))
                continue
            }

            if (paragraphBuilder.isEmpty()) {
                paragraphBuilder.append(line)
            } else {
                appendJoinedLine(paragraphBuilder, line)
            }
        }
        flushParagraph()

        return ReflowPageContent(
            pageIndex = pageIndex,
            blocks = blocks,
            rawText = plainText.trim(),
            isLikelyScanned = blocks.isEmpty(),
            hasEmbeddedImages = hasEmbeddedImages
        )
    }

    private fun stripStandalonePageNumbers(lines: List<ExtractedLine>): List<ExtractedLine> {
        if (lines.size <= 2) return lines
        var start = 0
        var end = lines.size
        if (pageNumberOnlyRegex.matches(lines.first().text)) {
            start = 1
        }
        if (end - start > 1 && pageNumberOnlyRegex.matches(lines[end - 1].text)) {
            end -= 1
        }
        return lines.subList(start, end)
    }

    private fun computeMedianFontSize(lines: List<ExtractedLine>): Float {
        // Weight by character length so body text dominates over short headings
        val sizes = mutableListOf<Float>()
        for (line in lines) {
            if (line.fontSizePt <= 0f) continue
            val weight = (line.text.length / 10).coerceIn(1, 10)
            repeat(weight) { sizes.add(line.fontSizePt) }
        }
        if (sizes.isEmpty()) return 11f
        sizes.sort()
        return sizes[sizes.size / 2]
    }

    private fun computeMedianLineGap(lines: List<ExtractedLine>, medianFontSize: Float): Float {
        val gaps = mutableListOf<Float>()
        for (i in 1 until lines.size) {
            val delta = lines[i].yPosition - lines[i - 1].yPosition
            if (delta > 1f && delta < medianFontSize * 3.5f) {
                gaps.add(delta)
            }
        }
        if (gaps.isEmpty()) return medianFontSize * 1.25f
        gaps.sort()
        return gaps[gaps.size / 2]
    }

    private fun classifyLine(line: ExtractedLine, medianFontSize: Float): ReflowBlockType {
        val text = line.text
        if (line.isTabular && text.contains(" | ")) return ReflowBlockType.TABLE_ROW
        if (bulletRegex.matches(text)) return ReflowBlockType.BULLET_ITEM

        val ratio = if (medianFontSize > 0f) line.fontSizePt / medianFontSize else 1f
        if (ratio >= 1.32f && text.length <= 160) {
            return ReflowBlockType.HEADING_1
        }
        if ((ratio >= 1.14f && text.length <= 140) ||
            (chapterHeadingRegex.matches(text) && text.length <= 100) ||
            isAllCapsShortHeading(text)
        ) {
            return ReflowBlockType.HEADING_2
        }
        return ReflowBlockType.PARAGRAPH
    }

    private fun isAllCapsShortHeading(text: String): Boolean {
        if (text.length !in 4..75) return false
        val letters = text.filter { it.isLetter() }
        if (letters.length < 4) return false
        val upperRatio = letters.count { it.isUpperCase() }.toFloat() / letters.length.toFloat()
        return upperRatio >= 0.92f && !text.endsWith(".")
    }

    private fun isLargeVerticalGap(
        prev: ExtractedLine,
        current: ExtractedLine,
        medianGap: Float
    ): Boolean {
        val delta = current.yPosition - prev.yPosition
        if (delta < 0f) return true // Column jump or new section
        return delta > medianGap * 1.42f
    }

    private fun isLikelyParagraphBreak(prev: ExtractedLine, current: ExtractedLine): Boolean {
        val prevEndsSentence = prev.text.endsWith(".") ||
            prev.text.endsWith("!") ||
            prev.text.endsWith("?") ||
            prev.text.endsWith(":") ||
            prev.text.endsWith("»") ||
            prev.text.endsWith("\"")

        // First-line indentation indicates a new paragraph
        val indentDelta = current.xStart - prev.xStart
        if (indentDelta > 12f && prevEndsSentence) return true

        // Short line ending a sentence followed by capitalized new line
        val startsWithUpper = current.text.firstOrNull()?.isUpperCase() == true
        if (prevEndsSentence && prev.text.length < 48 && startsWithUpper && abs(indentDelta) < 40f) {
            return true
        }
        return false
    }

    internal fun appendJoinedLine(builder: StringBuilder, nextLine: String) {
        if (builder.isEmpty()) {
            builder.append(nextLine)
            return
        }
        val currentText = builder.toString()
        if (hyphenEndRegex.matches(currentText) && lowercaseStartRegex.matches(nextLine)) {
            // Re-join hyphenated word split across lines (e.g., "docu-\nmento" -> "documento")
            builder.deleteCharAt(builder.length - 1)
            builder.append(nextLine)
        } else {
            if (!currentText.endsWith(" ")) {
                builder.append(' ')
            }
            builder.append(nextLine)
        }
    }

    private fun normalizeWhitespace(input: String): String {
        return input
            .replace('\u00A0', ' ')
            .replace(Regex("[ \\t]+"), " ")
            .trim()
    }

    private const val MIN_MEANINGFUL_CHARS = 18
}
