package com.dulos.pdf.ui.util

import java.text.DecimalFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object Formatters {
    private val sizeDecimalFormat = DecimalFormat("0.#")

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return "—"
        val kb = bytes / 1024.0
        if (kb < 1024.0) {
            return "${kb.toInt().coerceAtLeast(1)} KB"
        }
        val mb = kb / 1024.0
        if (mb < 1024.0) {
            return "${sizeDecimalFormat.format(mb)} MB"
        }
        val gb = mb / 1024.0
        return "${sizeDecimalFormat.format(gb)} GB"
    }

    fun cleanPdfTitle(fileName: String): String {
        val trimmed = fileName.trim()
        if (trimmed.isEmpty()) return "Documento sin título"
        return if (trimmed.lowercase(Locale.ROOT).endsWith(".pdf")) {
            trimmed.dropLast(4).trim().ifEmpty { trimmed }
        } else {
            trimmed
        }
    }

    fun formatPagesLabel(pageCount: Int): String = when {
        pageCount <= 0 -> "PDF"
        pageCount == 1 -> "1 pág."
        else -> "$pageCount págs."
    }

    fun formatShortDate(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val sdf = SimpleDateFormat("dd MMM yyyy", Locale("es", "ES"))
        return sdf.format(Date(timestampMs))
    }

    fun buildSnippet(text: String, query: String, radius: Int = 45): String {
        if (query.isBlank() || text.isBlank()) return ""
        val normalized = text.replace(Regex("\\s+"), " ").trim()
        val idx = normalized.indexOf(query.trim(), ignoreCase = true)
        if (idx < 0) return normalized.take(radius * 2)
        val start = (idx - radius).coerceAtLeast(0)
        val end = (idx + query.length + radius).coerceAtMost(normalized.length)
        val prefix = if (start > 0) "…" else ""
        val suffix = if (end < normalized.length) "…" else ""
        return prefix + normalized.substring(start, end).trim() + suffix
    }
}
