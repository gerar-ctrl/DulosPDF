package com.dulos.pdf

import com.dulos.pdf.engine.ExtractedLine
import com.dulos.pdf.engine.PdfReflowEngine
import com.dulos.pdf.model.ReflowBlockType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PdfReflowEngineTest {

    @Test
    fun `reconstructs heading, merged hyphenated paragraph, and bullet list`() {
        val lines = listOf(
            ExtractedLine("15", fontSizePt = 9f, yPosition = 30f, xStart = 280f, lineHeightPt = 10f),
            ExtractedLine("Capítulo 1: Introducción", fontSizePt = 18f, yPosition = 90f, xStart = 50f, lineHeightPt = 20f),
            ExtractedLine("Este es un párrafo de ejem-", fontSizePt = 11f, yPosition = 130f, xStart = 50f, lineHeightPt = 14f),
            ExtractedLine("plo que continúa en la siguiente línea", fontSizePt = 11f, yPosition = 145f, xStart = 50f, lineHeightPt = 14f),
            ExtractedLine("sin cortes artificiales.", fontSizePt = 11f, yPosition = 160f, xStart = 50f, lineHeightPt = 14f),
            ExtractedLine("• Primer punto importante", fontSizePt = 11f, yPosition = 190f, xStart = 60f, lineHeightPt = 14f),
            ExtractedLine("• Segundo punto importante", fontSizePt = 11f, yPosition = 206f, xStart = 60f, lineHeightPt = 14f),
            ExtractedLine("- 15 -", fontSizePt = 9f, yPosition = 760f, xStart = 270f, lineHeightPt = 10f)
        )

        val result = PdfReflowEngine.reflowStructuredLines(pageIndex = 14, rawLines = lines)

        assertFalse(result.isLikelyScanned)
        assertEquals(4, result.blocks.size)
        assertEquals(ReflowBlockType.HEADING_1, result.blocks[0].type)
        assertEquals("Capítulo 1: Introducción", result.blocks[0].text)

        assertEquals(ReflowBlockType.PARAGRAPH, result.blocks[1].type)
        assertEquals(
            "Este es un párrafo de ejemplo que continúa en la siguiente línea sin cortes artificiales.",
            result.blocks[1].text
        )

        assertEquals(ReflowBlockType.BULLET_ITEM, result.blocks[2].type)
        assertEquals("• Primer punto importante", result.blocks[2].text)

        assertEquals(ReflowBlockType.BULLET_ITEM, result.blocks[3].type)
        assertEquals("• Segundo punto importante", result.blocks[3].text)
    }

    @Test
    fun `detects scanned page when extracted text is empty or minimal`() {
        val lines = listOf(
            ExtractedLine("12", fontSizePt = 10f, yPosition = 750f, xStart = 280f, lineHeightPt = 12f)
        )

        val result = PdfReflowEngine.reflowStructuredLines(
            pageIndex = 3,
            rawLines = lines,
            hasEmbeddedImages = true
        )

        assertTrue(result.isLikelyScanned)
        assertTrue(result.hasEmbeddedImages)
        assertTrue(result.blocks.isEmpty())
    }

    @Test
    fun `separates paragraphs when vertical gap exceeds normal leading`() {
        val lines = listOf(
            ExtractedLine("Primera línea del primer párrafo con texto suficiente.", fontSizePt = 11f, yPosition = 100f, xStart = 50f, lineHeightPt = 14f),
            ExtractedLine("Segunda línea del mismo párrafo.", fontSizePt = 11f, yPosition = 115f, xStart = 50f, lineHeightPt = 14f),
            ExtractedLine("Nuevo párrafo separado verticalmente.", fontSizePt = 11f, yPosition = 148f, xStart = 50f, lineHeightPt = 14f)
        )

        val result = PdfReflowEngine.reflowStructuredLines(pageIndex = 0, rawLines = lines)

        assertFalse(result.isLikelyScanned)
        assertEquals(2, result.blocks.size)
        assertEquals(
            "Primera línea del primer párrafo con texto suficiente. Segunda línea del mismo párrafo.",
            result.blocks[0].text
        )
        assertEquals("Nuevo párrafo separado verticalmente.", result.blocks[1].text)
    }

    @Test
    fun `plain text fallback merges wrapped lines and preserves empty-line paragraph breaks`() {
        val raw = """
            PRÓLOGO

            La lectura cómoda en teléfonos mó-
            viles requiere un buen motor de reflujo.

            Segundo párrafo completo.
        """.trimIndent()

        val result = PdfReflowEngine.reflowPlainText(pageIndex = 0, plainText = raw)

        assertFalse(result.isLikelyScanned)
        assertEquals(3, result.blocks.size)
        assertEquals(ReflowBlockType.HEADING_2, result.blocks[0].type)
        assertEquals(
            "La lectura cómoda en teléfonos móviles requiere un buen motor de reflujo.",
            result.blocks[1].text
        )
        assertEquals("Segundo párrafo completo.", result.blocks[2].text)
    }

    @Test
    fun `preserves tabular rows separately and keeps distinct heading sizes apart`() {
        val lines = listOf(
            ExtractedLine("NUEVA GRAMÁTICA GUARANÍ", fontSizePt = 13.5f, yPosition = 40f, xStart = 40f, lineHeightPt = 15f),
            ExtractedLine("Capítulo 2 · Reglas de oro", fontSizePt = 18f, yPosition = 70f, xStart = 40f, lineHeightPt = 20f),
            ExtractedLine("ñande  |  ñãnde  |  La ñ ya nasaliza la a.", fontSizePt = 11f, yPosition = 110f, xStart = 40f, lineHeightPt = 14f, isTabular = true),
            ExtractedLine("porã  |  pora  |  La r es oral.", fontSizePt = 11f, yPosition = 126f, xStart = 40f, lineHeightPt = 14f, isTabular = true)
        )

        val result = PdfReflowEngine.reflowStructuredLines(pageIndex = 18, rawLines = lines)

        assertFalse(result.isLikelyScanned)
        assertEquals(4, result.blocks.size)
        assertEquals(ReflowBlockType.HEADING_2, result.blocks[0].type)
        assertEquals(ReflowBlockType.HEADING_1, result.blocks[1].type)
        assertEquals(ReflowBlockType.TABLE_ROW, result.blocks[2].type)
        assertEquals(ReflowBlockType.TABLE_ROW, result.blocks[3].type)
    }
}
