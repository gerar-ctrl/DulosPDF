package com.dulos.pdf.ui.reader

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dulos.pdf.DulosPdfApp
import com.dulos.pdf.engine.PdfPageRenderer
import com.dulos.pdf.engine.PdfTextExtractor
import com.dulos.pdf.model.ClassicScrollMode
import com.dulos.pdf.model.DocumentReadingState
import com.dulos.pdf.model.PageFitMode
import com.dulos.pdf.model.ReaderViewMode
import com.dulos.pdf.model.ReadingTheme
import com.dulos.pdf.model.ReflowPageContent
import com.dulos.pdf.model.SearchMatch
import com.dulos.pdf.model.TextAlignmentMode
import com.dulos.pdf.model.TocEntry
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ReaderUiState(
    val uriString: String = "",
    val documentTitle: String = "",
    val isLoadingDocument: Boolean = true,
    val errorMessage: String? = null,
    val pageCount: Int = 0,
    val currentPage: Int = 0,
    val pageJumpToken: Long = 0L,
    val viewMode: ReaderViewMode = ReaderViewMode.CLASSIC,
    val classicScrollMode: ClassicScrollMode = ClassicScrollMode.CONTINUOUS,
    val pageFitMode: PageFitMode = PageFitMode.FIT_SCREEN,
    val isFullscreen: Boolean = false,
    val fontSizeSp: Float = DocumentReadingState.DEFAULT_FONT_SIZE_SP,
    val fontId: String = DocumentReadingState.DEFAULT_FONT_ID,
    val lineHeightMultiplier: Float = DocumentReadingState.DEFAULT_LINE_HEIGHT,
    val marginDp: Int = DocumentReadingState.DEFAULT_MARGIN_DP,
    val textAlignment: TextAlignmentMode = TextAlignmentMode.START,
    val themeMode: ReadingTheme = ReadingTheme.LIGHT,
    val isFavorite: Boolean = false,
    val bookmarks: Set<Int> = emptySet(),
    val localBrightness: Float? = null,
    val isReflowLoading: Boolean = false,
    val reflowContent: ReflowPageContent? = null,
    val reflowPages: Map<Int, ReflowPageContent> = emptyMap(),
    val tocEntries: List<TocEntry> = emptyList(),
    val isTocLoading: Boolean = false,
    val searchQuery: String = "",
    val isSearching: Boolean = false,
    val searchMatches: List<SearchMatch> = emptyList(),
    val activeSearchMatchIndex: Int = -1,
    val ocrEngineName: String = "",
    val isOcrAvailable: Boolean = false
)

class ReaderViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DulosPdfApp
    private val repository = app.repository

    private val _uiState = MutableStateFlow(
        ReaderUiState(
            themeMode = repository.globalTheme.value,
            ocrEngineName = app.ocrEngine.engineName,
            isOcrAvailable = app.ocrEngine.isAvailable
        )
    )
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    @Volatile
    var pageRenderer: PdfPageRenderer? = null
        private set

    private var textExtractor: PdfTextExtractor? = null
    private var saveJob: Job? = null
    private var reflowJob: Job? = null
    private var searchJob: Job? = null
    private var tocLoaded = false
    private var sizeBytes: Long = 0L

    init {
        viewModelScope.launch {
            repository.globalTheme.collect { theme ->
                _uiState.update { state ->
                    if (state.themeMode == theme) state else state.copy(themeMode = theme)
                }
            }
        }
    }

    fun openDocument(uriString: String, displayName: String) {
        if (_uiState.value.uriString == uriString && pageRenderer?.isOpen == true) return

        closeDocumentInternal(saveFirst = _uiState.value.uriString.isNotBlank())

        _uiState.update {
            it.copy(
                uriString = uriString,
                documentTitle = displayName,
                isLoadingDocument = true,
                errorMessage = null,
                pageCount = 0,
                currentPage = 0,
                reflowContent = null,
                reflowPages = emptyMap(),
                tocEntries = emptyList(),
                searchMatches = emptyList(),
                searchQuery = "",
                activeSearchMatchIndex = -1
            )
        }

        viewModelScope.launch {
            val savedState = repository.getOrCreateDocumentState(uriString, displayName)
            sizeBytes = savedState.sizeBytes

            val uri = Uri.parse(uriString)
            val renderer = PdfPageRenderer(app, uri)
            val openResult = renderer.open()

            if (openResult.isFailure) {
                renderer.close()
                _uiState.update {
                    it.copy(
                        isLoadingDocument = false,
                        errorMessage = openResult.exceptionOrNull()?.localizedMessage
                            ?: "No se pudo abrir este archivo PDF. Verifica que el archivo exista y no esté protegido con contraseña."
                    )
                }
                return@launch
            }

            val totalPages = openResult.getOrDefault(0)
            if (totalPages <= 0) {
                renderer.close()
                _uiState.update {
                    it.copy(
                        isLoadingDocument = false,
                        errorMessage = "El archivo PDF no contiene páginas visibles."
                    )
                }
                return@launch
            }

            pageRenderer = renderer
            textExtractor = PdfTextExtractor(app, uri)
            tocLoaded = false

            val safePage = savedState.lastPage.coerceIn(0, totalPages - 1)
            val restoredMode = if (savedState.viewMode == ReaderViewMode.SCANNED_ZOOM) {
                ReaderViewMode.REFLOW
            } else {
                savedState.viewMode
            }

            _uiState.update {
                it.copy(
                    uriString = uriString,
                    documentTitle = displayName.ifBlank { savedState.displayName },
                    isLoadingDocument = false,
                    errorMessage = null,
                    pageCount = totalPages,
                    currentPage = safePage,
                    pageJumpToken = System.nanoTime(),
                    viewMode = restoredMode,
                    classicScrollMode = savedState.classicScrollMode,
                    pageFitMode = savedState.pageFitMode,
                    isFullscreen = false,
                    fontSizeSp = savedState.fontSizeSp,
                    fontId = savedState.fontId,
                    lineHeightMultiplier = savedState.lineHeightMultiplier,
                    marginDp = savedState.marginDp,
                    textAlignment = savedState.textAlignment,
                    themeMode = repository.globalTheme.value,
                    isFavorite = savedState.isFavorite,
                    bookmarks = savedState.bookmarks
                )
            }

            persistStateNow()

            if (restoredMode == ReaderViewMode.REFLOW) {
                loadReflowPage(safePage)
            }
        }
    }

    fun onVisiblePageChanged(pageIndex: Int) {
        val count = _uiState.value.pageCount
        if (count <= 0) return
        val clamped = pageIndex.coerceIn(0, count - 1)
        if (_uiState.value.currentPage == clamped) return

        _uiState.update { it.copy(currentPage = clamped) }
        scheduleSave()

        if (_uiState.value.viewMode == ReaderViewMode.REFLOW) {
            loadReflowPage(clamped)
        }
    }

    fun jumpToPage(pageIndex: Int) {
        val count = _uiState.value.pageCount
        if (count <= 0) return
        val clamped = pageIndex.coerceIn(0, count - 1)
        _uiState.update {
            it.copy(
                currentPage = clamped,
                pageJumpToken = System.nanoTime()
            )
        }
        scheduleSave()
        if (_uiState.value.viewMode == ReaderViewMode.REFLOW) {
            loadReflowPage(clamped)
        }
    }

    fun toggleReflowMode() {
        val current = _uiState.value
        val nextMode = when (current.viewMode) {
            ReaderViewMode.CLASSIC -> ReaderViewMode.REFLOW
            ReaderViewMode.REFLOW -> ReaderViewMode.CLASSIC
            ReaderViewMode.SCANNED_ZOOM -> ReaderViewMode.CLASSIC
        }
        _uiState.update {
            it.copy(
                viewMode = nextMode,
                pageJumpToken = System.nanoTime()
            )
        }
        scheduleSave()
        if (nextMode == ReaderViewMode.REFLOW) {
            loadReflowPage(current.currentPage)
        }
    }

    fun openScannedZoomMode() {
        _uiState.update { it.copy(viewMode = ReaderViewMode.SCANNED_ZOOM) }
    }

    fun returnToClassicMode() {
        _uiState.update {
            it.copy(
                viewMode = ReaderViewMode.CLASSIC,
                pageJumpToken = System.nanoTime()
            )
        }
        scheduleSave()
    }

    fun setClassicScrollMode(mode: ClassicScrollMode) {
        _uiState.update {
            it.copy(
                classicScrollMode = mode,
                pageJumpToken = System.nanoTime()
            )
        }
        scheduleSave()
    }

    fun toggleClassicScrollMode() {
        val next = when (_uiState.value.classicScrollMode) {
            ClassicScrollMode.CONTINUOUS -> ClassicScrollMode.BOOK_FLIP
            ClassicScrollMode.BOOK_FLIP -> ClassicScrollMode.CONTINUOUS
        }
        setClassicScrollMode(next)
    }

    fun setPageFitMode(mode: PageFitMode) {
        _uiState.update { it.copy(pageFitMode = mode) }
        scheduleSave()
    }

    fun togglePageFitMode() {
        val next = when (_uiState.value.pageFitMode) {
            PageFitMode.FIT_SCREEN -> PageFitMode.SHOW_EDGES
            PageFitMode.SHOW_EDGES -> PageFitMode.FIT_SCREEN
        }
        setPageFitMode(next)
    }

    fun toggleFullscreen() {
        _uiState.update { it.copy(isFullscreen = !it.isFullscreen) }
    }

    fun setFullscreen(enabled: Boolean) {
        _uiState.update { it.copy(isFullscreen = enabled) }
    }

    fun increaseFontSize() {
        setFontSize(_uiState.value.fontSizeSp + 2f)
    }

    fun decreaseFontSize() {
        setFontSize(_uiState.value.fontSizeSp - 2f)
    }

    fun setFontSize(sizeSp: Float) {
        val clamped = sizeSp.coerceIn(
            DocumentReadingState.MIN_FONT_SIZE_SP,
            DocumentReadingState.MAX_FONT_SIZE_SP
        )
        _uiState.update { it.copy(fontSizeSp = clamped) }
        scheduleSave()
    }

    fun setFontId(fontId: String) {
        _uiState.update { it.copy(fontId = fontId) }
        scheduleSave()
    }

    fun setLineHeightMultiplier(multiplier: Float) {
        val clamped = multiplier.coerceIn(
            DocumentReadingState.MIN_LINE_HEIGHT,
            DocumentReadingState.MAX_LINE_HEIGHT
        )
        _uiState.update { it.copy(lineHeightMultiplier = clamped) }
        scheduleSave()
    }

    fun setMarginDp(marginDp: Int) {
        val clamped = marginDp.coerceIn(
            DocumentReadingState.MIN_MARGIN_DP,
            DocumentReadingState.MAX_MARGIN_DP
        )
        _uiState.update { it.copy(marginDp = clamped) }
        scheduleSave()
    }

    fun setTextAlignment(alignment: TextAlignmentMode) {
        _uiState.update { it.copy(textAlignment = alignment) }
        scheduleSave()
    }

    fun setTheme(theme: ReadingTheme) {
        _uiState.update { it.copy(themeMode = theme) }
        repository.setGlobalTheme(theme)
        scheduleSave()
    }

    fun setLocalBrightness(brightness: Float?) {
        _uiState.update { it.copy(localBrightness = brightness?.coerceIn(0.05f, 1.0f)) }
    }

    fun toggleBookmarkForCurrentPage() {
        val page = _uiState.value.currentPage
        _uiState.update { state ->
            val updated = state.bookmarks.toMutableSet()
            if (!updated.add(page)) {
                updated.remove(page)
            }
            state.copy(bookmarks = updated)
        }
        scheduleSave()
    }

    fun toggleFavorite() {
        _uiState.update { it.copy(isFavorite = !it.isFavorite) }
        scheduleSave()
    }

    fun loadTocIfNeeded() {
        if (tocLoaded) return
        val extractor = textExtractor ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isTocLoading = true) }
            val entries = extractor.extractTableOfContents()
            tocLoaded = true
            _uiState.update { it.copy(tocEntries = entries, isTocLoading = false) }
        }
    }

    fun searchInDocument(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
        searchJob?.cancel()
        val clean = query.trim()
        if (clean.length < 2) {
            _uiState.update {
                it.copy(isSearching = false, searchMatches = emptyList(), activeSearchMatchIndex = -1)
            }
            return
        }

        val extractor = textExtractor ?: return
        searchJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearching = true) }
            delay(250)
            val results = extractor.searchInDocument(clean)
            _uiState.update {
                it.copy(
                    isSearching = false,
                    searchMatches = results,
                    activeSearchMatchIndex = if (results.isNotEmpty()) 0 else -1
                )
            }
        }
    }

    fun selectSearchMatch(index: Int) {
        val matches = _uiState.value.searchMatches
        if (index !in matches.indices) return
        val match = matches[index]
        _uiState.update { it.copy(activeSearchMatchIndex = index) }
        jumpToPage(match.pageIndex)
    }

    fun clearSearch() {
        searchJob?.cancel()
        _uiState.update {
            it.copy(
                searchQuery = "",
                isSearching = false,
                searchMatches = emptyList(),
                activeSearchMatchIndex = -1
            )
        }
    }

    fun ensurePageTextLoaded(pageIndex: Int = _uiState.value.currentPage) {
        val count = _uiState.value.pageCount
        if (count <= 0) return
        val clamped = pageIndex.coerceIn(0, count - 1)
        loadReflowPage(clamped)
    }

    private fun loadReflowPage(pageIndex: Int) {
        val extractor = textExtractor ?: return
        val existing = _uiState.value.reflowPages[pageIndex]
        if (existing != null) {
            _uiState.update { it.copy(isReflowLoading = false, reflowContent = existing) }
        }
        reflowJob?.cancel()
        reflowJob = viewModelScope.launch {
            if (existing == null) {
                _uiState.update { it.copy(isReflowLoading = true) }
            }
            val content = existing ?: extractor.extractReflowPage(pageIndex)
            _uiState.update { state ->
                val updatedMap = pruneNeighborCache(
                    current = state.reflowPages + (pageIndex to content),
                    centerPage = pageIndex
                )
                state.copy(
                    isReflowLoading = false,
                    reflowContent = content,
                    reflowPages = updatedMap
                )
            }

            // Prefetch adjacent pages (+1 and -1) into reflowPages so Book Flip reveals real text underneath
            val total = _uiState.value.pageCount
            val neighbors = listOf(pageIndex + 1, pageIndex - 1).filter { it in 0 until total }
            for (neighbor in neighbors) {
                if (_uiState.value.reflowPages.containsKey(neighbor)) continue
                launch {
                    val neighborContent = extractor.extractReflowPage(neighbor)
                    _uiState.update { state ->
                        val updatedMap = pruneNeighborCache(
                            current = state.reflowPages + (neighbor to neighborContent),
                            centerPage = state.currentPage
                        )
                        state.copy(reflowPages = updatedMap)
                    }
                }
            }
        }
    }

    private fun pruneNeighborCache(
        current: Map<Int, ReflowPageContent>,
        centerPage: Int
    ): Map<Int, ReflowPageContent> {
        if (current.size <= 7) return current
        return current.filterKeys { kotlin.math.abs(it - centerPage) <= 3 }
    }

    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch {
            delay(250)
            persistStateNow()
        }
    }

    fun persistStateNow() {
        val state = _uiState.value
        if (state.uriString.isBlank() || state.pageCount <= 0) return
        val toSave = DocumentReadingState(
            uriString = state.uriString,
            displayName = state.documentTitle,
            sizeBytes = sizeBytes,
            pageCount = state.pageCount,
            lastPage = state.currentPage,
            viewMode = if (state.viewMode == ReaderViewMode.SCANNED_ZOOM) {
                ReaderViewMode.REFLOW
            } else {
                state.viewMode
            },
            classicScrollMode = state.classicScrollMode,
            pageFitMode = state.pageFitMode,
            fontSizeSp = state.fontSizeSp,
            fontId = state.fontId,
            lineHeightMultiplier = state.lineHeightMultiplier,
            marginDp = state.marginDp,
            textAlignment = state.textAlignment,
            themeMode = state.themeMode,
            isFavorite = state.isFavorite,
            bookmarks = state.bookmarks,
            lastOpenedAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            repository.saveDocumentState(toSave)
        }
    }

    fun closeDocument() {
        closeDocumentInternal(saveFirst = true)
    }

    private fun closeDocumentInternal(saveFirst: Boolean) {
        if (saveFirst) {
            persistStateNow()
        }
        reflowJob?.cancel()
        searchJob?.cancel()
        pageRenderer?.close()
        pageRenderer = null
        textExtractor?.close()
        textExtractor = null
        tocLoaded = false
        _uiState.update {
            it.copy(
                uriString = "",
                pageCount = 0,
                reflowContent = null,
                reflowPages = emptyMap(),
                tocEntries = emptyList(),
                searchMatches = emptyList(),
                searchQuery = "",
                localBrightness = null
            )
        }
    }

    override fun onCleared() {
        closeDocumentInternal(saveFirst = true)
        super.onCleared()
    }
}
