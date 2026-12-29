package com.dulos.pdf.engine

import android.graphics.Bitmap

/**
 * Result produced by an offline OCR implementation for scanned PDF pages.
 */
sealed interface OcrResult {
    data class Success(val extractedText: String) : OcrResult
    data class NotConfigured(val message: String) : OcrResult
    data class Failure(val reason: String) : OcrResult
}

/**
 * Extension point prepared for future offline OCR engines (e.g., ML Kit Text Recognition
 * or Tesseract LSTM) without changing the reader architecture.
 */
interface OfflineOcrEngine {
    val isAvailable: Boolean
    val engineName: String
    suspend fun recognizePage(pageBitmap: Bitmap): OcrResult
}

/**
 * Default zero-footprint stub used until an offline OCR model pack is integrated.
 */
class StubOfflineOcrEngine : OfflineOcrEngine {
    override val isAvailable: Boolean = false
    override val engineName: String = "OCR Offline (próximamente)"

    override suspend fun recognizePage(pageBitmap: Bitmap): OcrResult {
        return OcrResult.NotConfigured(
            "La arquitectura OCR offline está lista para integrar reconocimiento de texto local sin internet."
        )
    }
}
