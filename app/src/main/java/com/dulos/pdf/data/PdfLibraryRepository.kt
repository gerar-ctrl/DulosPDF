package com.dulos.pdf.data

import android.content.Context
import android.net.Uri
import com.dulos.pdf.model.DocumentReadingState
import com.dulos.pdf.model.DocumentSource
import com.dulos.pdf.model.PdfDocumentItem
import com.dulos.pdf.model.ReadingTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext

/**
 * Single source of truth for the local PDF library, per-document persisted state,
 * and global offline app preferences.
 */
class PdfLibraryRepository(context: Context) {

    private val appContext = context.applicationContext
    private val db = DulosDatabaseHelper(appContext)
    private val scanner = LocalPdfScanner(appContext)
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _documents = MutableStateFlow<List<PdfDocumentItem>>(emptyList())
    val documents: StateFlow<List<PdfDocumentItem>> = _documents.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _globalTheme = MutableStateFlow(
        ReadingTheme.fromId(prefs.getString(KEY_GLOBAL_THEME, ReadingTheme.LIGHT.id))
    )
    val globalTheme: StateFlow<ReadingTheme> = _globalTheme.asStateFlow()

    fun setGlobalTheme(theme: ReadingTheme) {
        _globalTheme.value = theme
        prefs.edit().putString(KEY_GLOBAL_THEME, theme.id).apply()
    }

    fun getDefaultFontId(): String =
        prefs.getString(KEY_DEFAULT_FONT_ID, DocumentReadingState.DEFAULT_FONT_ID)
            ?: DocumentReadingState.DEFAULT_FONT_ID

    fun getDefaultFontSize(): Float =
        prefs.getFloat(KEY_DEFAULT_FONT_SIZE, DocumentReadingState.DEFAULT_FONT_SIZE_SP)
            .coerceIn(DocumentReadingState.MIN_FONT_SIZE_SP, DocumentReadingState.MAX_FONT_SIZE_SP)

    fun saveReaderDefaults(fontId: String, fontSizeSp: Float, theme: ReadingTheme) {
        prefs.edit()
            .putString(KEY_DEFAULT_FONT_ID, fontId)
            .putFloat(KEY_DEFAULT_FONT_SIZE, fontSizeSp)
            .putString(KEY_GLOBAL_THEME, theme.id)
            .apply()
        _globalTheme.value = theme
    }

    suspend fun refreshLibrary() = withContext(Dispatchers.IO) {
        _isScanning.value = true
        try {
            val scanned = scanner.scanLocalPdfs()
            val savedStates = db.getAllDocumentStates().associateBy { it.uriString }
            val merged = LinkedHashMap<String, PdfDocumentItem>()

            // Merge scanned items with saved reading progress & favorites
            for (item in scanned) {
                val saved = savedStates[item.uriString]
                merged[item.uriString] = if (saved != null) {
                    item.copy(
                        displayName = item.displayName.ifBlank { saved.displayName },
                        pageCount = saved.pageCount,
                        lastPage = saved.lastPage,
                        lastOpenedAt = saved.lastOpenedAt,
                        isFavorite = saved.isFavorite
                    )
                } else {
                    item
                }
            }

            // Include previously opened or favorited documents that are still accessible
            for ((uriStr, saved) in savedStates) {
                if (merged.containsKey(uriStr)) continue
                if (saved.lastOpenedAt <= 0L && !saved.isFavorite) continue
                val uri = Uri.parse(uriStr)
                val resolved = scanner.resolveDocumentMetadata(uri, DocumentSource.SAF)
                if (resolved != null) {
                    merged[uriStr] = resolved.copy(
                        displayName = resolved.displayName.ifBlank { saved.displayName },
                        pageCount = saved.pageCount,
                        lastPage = saved.lastPage,
                        lastOpenedAt = saved.lastOpenedAt,
                        isFavorite = saved.isFavorite
                    )
                }
            }

            _documents.value = merged.values.sortedWith(
                compareByDescending<PdfDocumentItem> { it.lastOpenedAt }
                    .thenByDescending { it.lastModifiedMs }
            )
        } finally {
            _isScanning.value = false
        }
    }

    suspend fun resolveAndRegisterDocument(
        uri: Uri,
        source: DocumentSource = DocumentSource.SAF
    ): PdfDocumentItem = withContext(Dispatchers.IO) {
        val uriStr = uri.toString()
        val metadata = scanner.resolveDocumentMetadata(uri, source)
            ?: PdfDocumentItem(
                uriString = uriStr,
                displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Documento.pdf",
                sizeBytes = 0L,
                lastModifiedMs = System.currentTimeMillis(),
                source = source
            )

        val existing = db.getDocumentState(uriStr)
        val now = System.currentTimeMillis()
        val state = (existing ?: DocumentReadingState(
            uriString = uriStr,
            displayName = metadata.displayName,
            sizeBytes = metadata.sizeBytes,
            fontSizeSp = getDefaultFontSize(),
            fontId = getDefaultFontId(),
            themeMode = _globalTheme.value
        )).copy(
            displayName = metadata.displayName.ifBlank { existing?.displayName.orEmpty() },
            sizeBytes = if (metadata.sizeBytes > 0L) metadata.sizeBytes else existing?.sizeBytes ?: 0L,
            lastOpenedAt = now
        )

        db.upsertDocumentState(state)

        val item = metadata.copy(
            pageCount = state.pageCount,
            lastPage = state.lastPage,
            lastOpenedAt = state.lastOpenedAt,
            isFavorite = state.isFavorite
        )

        updateInMemoryItem(item)
        item
    }

    suspend fun getOrCreateDocumentState(uriString: String, displayName: String = ""): DocumentReadingState =
        withContext(Dispatchers.IO) {
            db.getDocumentState(uriString) ?: DocumentReadingState(
                uriString = uriString,
                displayName = displayName,
                fontSizeSp = getDefaultFontSize(),
                fontId = getDefaultFontId(),
                themeMode = _globalTheme.value,
                lastOpenedAt = System.currentTimeMillis()
            )
        }

    suspend fun saveDocumentState(state: DocumentReadingState) = withContext(Dispatchers.IO) {
        db.upsertDocumentState(state)
        saveReaderDefaults(state.fontId, state.fontSizeSp, state.themeMode)
        val current = _documents.value.firstOrNull { it.uriString == state.uriString }
        val updated = (current ?: PdfDocumentItem(
            uriString = state.uriString,
            displayName = state.displayName,
            sizeBytes = state.sizeBytes,
            lastModifiedMs = System.currentTimeMillis()
        )).copy(
            pageCount = state.pageCount,
            lastPage = state.lastPage,
            lastOpenedAt = state.lastOpenedAt,
            isFavorite = state.isFavorite
        )
        updateInMemoryItem(updated)
    }

    suspend fun toggleFavorite(item: PdfDocumentItem) = withContext(Dispatchers.IO) {
        val nextFav = !item.isFavorite
        val existing = db.getDocumentState(item.uriString)
        if (existing != null) {
            db.updateFavorite(item.uriString, nextFav)
        } else {
            db.upsertDocumentState(
                DocumentReadingState(
                    uriString = item.uriString,
                    displayName = item.displayName,
                    sizeBytes = item.sizeBytes,
                    pageCount = item.pageCount,
                    lastPage = item.lastPage,
                    fontSizeSp = getDefaultFontSize(),
                    fontId = getDefaultFontId(),
                    themeMode = _globalTheme.value,
                    isFavorite = nextFav,
                    lastOpenedAt = item.lastOpenedAt
                )
            )
        }
        updateInMemoryItem(item.copy(isFavorite = nextFav))
    }

    suspend fun removeFromRecents(uriString: String) = withContext(Dispatchers.IO) {
        db.clearRecentTimestamp(uriString)
        _documents.value = _documents.value.map { doc ->
            if (doc.uriString == uriString) doc.copy(lastOpenedAt = 0L) else doc
        }
    }

    suspend fun updateCachedPageCount(uriString: String, pageCount: Int) = withContext(Dispatchers.IO) {
        if (pageCount <= 0) return@withContext
        db.updatePageCount(uriString, pageCount)
        _documents.value = _documents.value.map { doc ->
            if (doc.uriString == uriString && doc.pageCount != pageCount) {
                doc.copy(pageCount = pageCount)
            } else {
                doc
            }
        }
    }

    private fun updateInMemoryItem(updated: PdfDocumentItem) {
        val list = _documents.value.toMutableList()
        val idx = list.indexOfFirst { it.uriString == updated.uriString }
        if (idx >= 0) {
            list[idx] = updated
        } else {
            list.add(0, updated)
        }
        _documents.value = list
    }

    companion object {
        private const val PREFS_NAME = "dulos_pdf_prefs"
        private const val KEY_GLOBAL_THEME = "global_theme"
        private const val KEY_DEFAULT_FONT_ID = "default_font_id"
        private const val KEY_DEFAULT_FONT_SIZE = "default_font_size"
    }
}
