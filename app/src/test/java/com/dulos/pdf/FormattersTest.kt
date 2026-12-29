package com.dulos.pdf

import com.dulos.pdf.model.PdfDocumentItem
import com.dulos.pdf.ui.util.Formatters
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormattersTest {

    @Test
    fun `cleans pdf extension case-insensitively`() {
        assertEquals("Manual de Kotlin", Formatters.cleanPdfTitle("Manual de Kotlin.pdf"))
        assertEquals("INFORME_2026", Formatters.cleanPdfTitle("INFORME_2026.PDF"))
        assertEquals("Documento sin título", Formatters.cleanPdfTitle("   "))
    }

    @Test
    fun `formats file sizes cleanly`() {
        assertEquals("—", Formatters.formatFileSize(0))
        assertEquals("1 KB", Formatters.formatFileSize(512))
        assertEquals("500 KB", Formatters.formatFileSize(500 * 1024L))
        assertEquals("2.5 MB", Formatters.formatFileSize((2.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun `calculates reading progress accurately`() {
        val doc = PdfDocumentItem(
            uriString = "content://test/1",
            displayName = "Libro.pdf",
            sizeBytes = 1024L,
            lastModifiedMs = 1000L,
            pageCount = 100,
            lastPage = 24, // 0-indexed page 25 of 100
            lastOpenedAt = 5000L
        )
        assertEquals(25, doc.progressPercent)
        assertEquals(0.25f, doc.readingProgress, 0.001f)
    }

    @Test
    fun `builds search snippet around matching term`() {
        val text = "En un lugar de la Mancha, de cuyo nombre no quiero acordarme, vivía un hidalgo."
        val snippet = Formatters.buildSnippet(text, "Mancha", radius = 15)
        assertTrue(snippet.contains("Mancha", ignoreCase = true))
    }
}
