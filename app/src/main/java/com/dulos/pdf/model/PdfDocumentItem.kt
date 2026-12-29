package com.dulos.pdf.model

enum class DocumentSource {
    MEDIA_STORE,
    SAF,
    INTENT
}

data class PdfDocumentItem(
    val uriString: String,
    val displayName: String,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val pageCount: Int = 0,
    val lastPage: Int = 0,
    val lastOpenedAt: Long = 0L,
    val isFavorite: Boolean = false,
    val source: DocumentSource = DocumentSource.MEDIA_STORE
) {
    /**
     * Reading progress from 0.0f to 1.0f.
     * When a document has been opened and has pages, page 0 counts as at least 1/pageCount.
     */
    val readingProgress: Float
        get() {
            if (pageCount <= 0 || lastOpenedAt <= 0L) return 0f
            val humanPage = (lastPage + 1).coerceIn(1, pageCount)
            return (humanPage.toFloat() / pageCount.toFloat()).coerceIn(0f, 1f)
        }

    val progressPercent: Int
        get() = (readingProgress * 100f).toInt().coerceIn(0, 100)
}
