package com.dulos.pdf

import android.app.Application
import com.dulos.pdf.data.PdfLibraryRepository
import com.dulos.pdf.engine.OfflineOcrEngine
import com.dulos.pdf.engine.StubOfflineOcrEngine
import com.dulos.pdf.engine.ThumbnailCache
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader

class DulosPdfApp : Application() {

    lateinit var repository: PdfLibraryRepository
        private set

    lateinit var thumbnailCache: ThumbnailCache
        private set

    lateinit var ocrEngine: OfflineOcrEngine
        private set

    override fun onCreate() {
        super.onCreate()
        // Initialize PDFBox font/encoding resources once for offline text extraction
        PDFBoxResourceLoader.init(applicationContext)
        repository = PdfLibraryRepository(applicationContext)
        thumbnailCache = ThumbnailCache(applicationContext)
        ocrEngine = StubOfflineOcrEngine()
    }
}
