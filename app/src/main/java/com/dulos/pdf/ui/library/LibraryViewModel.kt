package com.dulos.pdf.ui.library

import android.app.Application
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dulos.pdf.DulosPdfApp
import com.dulos.pdf.model.DocumentSource
import com.dulos.pdf.model.PdfDocumentItem
import com.dulos.pdf.model.ReadingTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class LibraryTab(val label: String) {
    RECENTS("Recientes"),
    ALL("Todos los PDFs"),
    FAVORITES("Favoritos")
}

data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.RECENTS,
    val searchQuery: String = "",
    val documents: List<PdfDocumentItem> = emptyList(),
    val recentCount: Int = 0,
    val allCount: Int = 0,
    val favoriteCount: Int = 0,
    val isScanning: Boolean = false,
    val theme: ReadingTheme = ReadingTheme.LIGHT
)

class LibraryViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application as DulosPdfApp
    private val repository = app.repository
    val thumbnailCache = app.thumbnailCache

    private val _selectedTab = MutableStateFlow(LibraryTab.ALL)
    private val _searchQuery = MutableStateFlow("")

    val uiState: StateFlow<LibraryUiState> = combine(
        _selectedTab,
        _searchQuery,
        repository.documents,
        repository.isScanning,
        repository.globalTheme
    ) { tab, query, allDocs, scanning, theme ->
        val recents = allDocs
            .filter { it.lastOpenedAt > 0L }
            .sortedByDescending { it.lastOpenedAt }
        val favorites = allDocs
            .filter { it.isFavorite }
            .sortedByDescending { it.lastOpenedAt.coerceAtLeast(it.lastModifiedMs) }

        val baseList = when (tab) {
            LibraryTab.RECENTS -> recents
            LibraryTab.ALL -> allDocs
            LibraryTab.FAVORITES -> favorites
        }

        val cleanQuery = query.trim()
        val filtered = if (cleanQuery.isEmpty()) {
            baseList
        } else {
            baseList.filter { it.displayName.contains(cleanQuery, ignoreCase = true) }
        }

        LibraryUiState(
            selectedTab = tab,
            searchQuery = query,
            documents = filtered,
            recentCount = recents.size,
            allCount = allDocs.size,
            favoriteCount = favorites.size,
            isScanning = scanning,
            theme = theme
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState()
    )

    init {
        refreshLibrary()
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            repository.refreshLibrary()
        }
    }

    fun selectTab(tab: LibraryTab) {
        _selectedTab.value = tab
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun cycleTheme() {
        val next = when (repository.globalTheme.value) {
            ReadingTheme.LIGHT -> ReadingTheme.SEPIA
            ReadingTheme.SEPIA -> ReadingTheme.DARK
            ReadingTheme.DARK -> ReadingTheme.LIGHT
        }
        repository.setGlobalTheme(next)
    }

    fun setTheme(theme: ReadingTheme) {
        repository.setGlobalTheme(theme)
    }

    fun toggleFavorite(item: PdfDocumentItem) {
        viewModelScope.launch {
            repository.toggleFavorite(item)
        }
    }

    fun removeFromRecents(item: PdfDocumentItem) {
        viewModelScope.launch {
            repository.removeFromRecents(item.uriString)
        }
    }

    fun updateCachedPageCount(uriString: String, pageCount: Int) {
        if (pageCount <= 0) return
        viewModelScope.launch {
            repository.updateCachedPageCount(uriString, pageCount)
        }
    }

    fun registerPickedUri(uri: Uri, onReady: (PdfDocumentItem) -> Unit) {
        viewModelScope.launch {
            val item = repository.resolveAndRegisterDocument(uri, DocumentSource.SAF)
            onReady(item)
        }
    }
}
