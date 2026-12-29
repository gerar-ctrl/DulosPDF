package com.dulos.pdf.ui.reader

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dulos.pdf.engine.PdfPageRenderer
import com.dulos.pdf.model.ReaderViewMode
import com.dulos.pdf.ui.theme.LocalDulosColors
import com.dulos.pdf.ui.util.Formatters
import kotlin.math.roundToInt

@Composable
fun ReaderScreen(
    state: ReaderUiState,
    renderer: PdfPageRenderer?,
    onBackToLibrary: () -> Unit,
    onRequestTopRightClose: () -> Unit,
    onVisiblePageChanged: (Int) -> Unit,
    onJumpToPage: (Int) -> Unit,
    onToggleReflowMode: () -> Unit,
    onOpenScannedZoom: () -> Unit,
    onReturnToClassic: () -> Unit,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onFontSelected: (String) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onMarginChange: (Int) -> Unit,
    onAlignmentChange: (com.dulos.pdf.model.TextAlignmentMode) -> Unit,
    onThemeSelected: (com.dulos.pdf.model.ReadingTheme) -> Unit,
    onBrightnessChange: (Float?) -> Unit,
    onClassicScrollModeChange: (com.dulos.pdf.model.ClassicScrollMode) -> Unit,
    onToggleBookmark: () -> Unit,
    onToggleFavorite: () -> Unit,
    onLoadToc: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSearchMatch: (Int) -> Unit,
    onClearSearch: () -> Unit
) {
    val context = LocalContext.current
    val extra = LocalDulosColors.current

    var barsVisible by remember { mutableStateOf(true) }
    var showTypographySheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }

    // Local independent reader brightness
    ReaderBrightnessEffect(brightnessOverride = state.localBrightness)

    // System Back button handling inside Reader:
    // Close open overlays first, then go back to Library cleanly.
    BackHandler {
        when {
            showTypographySheet -> showTypographySheet = false
            showSearchSheet -> showSearchSheet = false
            showTocSheet -> showTocSheet = false
            showJumpDialog -> showJumpDialog = false
            state.viewMode == ReaderViewMode.SCANNED_ZOOM -> onReturnToClassic()
            else -> onBackToLibrary()
        }
    }

    val copyToClipboard: (String) -> Unit = { text ->
        if (text.isNotBlank()) {
            val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Dulos PDF", text))
            Toast.makeText(context, "Texto copiado al portapapeles", Toast.LENGTH_SHORT).show()
        }
    }

    val shareText: (String) -> Unit = { text ->
        if (text.isNotBlank()) {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, Formatters.cleanPdfTitle(state.documentTitle))
                putExtra(Intent.EXTRA_TEXT, text)
            }
            context.startActivity(Intent.createChooser(sendIntent, "Compartir texto desde Dulos PDF"))
        } else {
            Toast.makeText(context, "Activa Modo Lectura para compartir el texto de esta página", Toast.LENGTH_SHORT).show()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(extra.paperBackground)
    ) {
        when {
            state.isLoadingDocument -> {
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = extra.accent)
                        Text(
                            text = "Abriendo documento…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extra.readerSecondaryText
                        )
                    }
                }
            }

            state.errorMessage != null || renderer == null -> {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "No se pudo abrir el PDF",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = extra.readerText
                        )
                        Text(
                            text = state.errorMessage ?: "Error desconocido al leer el archivo.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extra.readerSecondaryText
                        )
                        Button(
                            onClick = onBackToLibrary,
                            colors = ButtonDefaults.buttonColors(containerColor = extra.accent)
                        ) {
                            Text("Volver a la biblioteca")
                        }
                    }
                }
            }

            else -> {
                when (state.viewMode) {
                    ReaderViewMode.CLASSIC -> {
                        ClassicPdfView(
                            renderer = renderer,
                            pageCount = state.pageCount,
                            currentPage = state.currentPage,
                            pageJumpToken = state.pageJumpToken,
                            scrollMode = state.classicScrollMode,
                            readingTheme = state.themeMode,
                            onVisiblePageChanged = onVisiblePageChanged,
                            onToggleBars = { barsVisible = !barsVisible },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    ReaderViewMode.REFLOW -> {
                        ReflowReaderView(
                            pageIndex = state.currentPage,
                            pageCount = state.pageCount,
                            content = state.reflowContent,
                            isLoading = state.isReflowLoading,
                            fontSizeSp = state.fontSizeSp,
                            fontId = state.fontId,
                            lineHeightMultiplier = state.lineHeightMultiplier,
                            marginDp = state.marginDp,
                            textAlignment = state.textAlignment,
                            searchQuery = state.searchQuery,
                            ocrEngineName = state.ocrEngineName,
                            onDecreaseFont = onDecreaseFont,
                            onIncreaseFont = onIncreaseFont,
                            onOpenTypographySheet = { showTypographySheet = true },
                            onPreviousPage = { onJumpToPage(state.currentPage - 1) },
                            onNextPage = { onJumpToPage(state.currentPage + 1) },
                            onOpenScannedZoom = onOpenScannedZoom,
                            onReturnToClassic = onReturnToClassic,
                            onCopyText = copyToClipboard,
                            onShareText = shareText,
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    ReaderViewMode.SCANNED_ZOOM -> {
                        ScannedZoomView(
                            renderer = renderer,
                            pageIndex = state.currentPage,
                            pageCount = state.pageCount,
                            readingTheme = state.themeMode,
                            onPreviousPage = { onJumpToPage(state.currentPage - 1) },
                            onNextPage = { onJumpToPage(state.currentPage + 1) },
                            onToggleBars = { barsVisible = !barsVisible },
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }

        // Top Reader Bar (always visible in Reflow or when barsVisible == true)
        val showTopBar = barsVisible || state.viewMode == ReaderViewMode.REFLOW || state.errorMessage != null
        AnimatedVisibility(
            visible = showTopBar,
            enter = fadeIn() + slideInVertically { -it },
            exit = fadeOut() + slideOutVertically { -it },
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            ReaderTopBar(
                title = Formatters.cleanPdfTitle(state.documentTitle),
                viewMode = state.viewMode,
                isFavorite = state.isFavorite,
                onBackToLibrary = onBackToLibrary,
                onToggleReflow = onToggleReflowMode,
                onOpenTypography = { showTypographySheet = true },
                onToggleFavorite = onToggleFavorite,
                onRequestClose = onRequestTopRightClose
            )
        }

        // Discreet Acrobat-style Bottom Reader Bar
        if (state.pageCount > 0 && state.errorMessage == null) {
            AnimatedVisibility(
                visible = barsVisible || state.viewMode == ReaderViewMode.REFLOW,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it },
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                ReaderBottomBar(
                    currentPage = state.currentPage,
                    pageCount = state.pageCount,
                    isBookmarked = state.bookmarks.contains(state.currentPage),
                    hasActiveSearch = state.searchQuery.isNotBlank(),
                    onJumpPageClick = { showJumpDialog = true },
                    onSliderPageChange = onJumpToPage,
                    onSearchClick = { showSearchSheet = true },
                    onTocClick = {
                        onLoadToc()
                        showTocSheet = true
                    },
                    onToggleBookmark = onToggleBookmark,
                    onShareCurrentPage = {
                        val pageText = state.reflowContent?.rawText.orEmpty()
                        shareText(pageText)
                    }
                )
            }
        }
    }

    if (showTypographySheet) {
        TypographySettingsSheet(
            state = state,
            onDismiss = { showTypographySheet = false },
            onDecreaseFont = onDecreaseFont,
            onIncreaseFont = onIncreaseFont,
            onFontSizeChange = onFontSizeChange,
            onFontSelected = onFontSelected,
            onLineHeightChange = onLineHeightChange,
            onMarginChange = onMarginChange,
            onAlignmentChange = onAlignmentChange,
            onThemeSelected = onThemeSelected,
            onBrightnessChange = onBrightnessChange,
            onClassicScrollModeChange = onClassicScrollModeChange
        )
    }

    if (showJumpDialog && state.pageCount > 0) {
        JumpToPageDialog(
            currentPage = state.currentPage,
            pageCount = state.pageCount,
            onDismiss = { showJumpDialog = false },
            onJumpToPage = onJumpToPage
        )
    }

    if (showSearchSheet) {
        InDocumentSearchSheet(
            query = state.searchQuery,
            isSearching = state.isSearching,
            matches = state.searchMatches,
            onQueryChange = onSearchQueryChange,
            onSelectMatch = onSelectSearchMatch,
            onClearSearch = onClearSearch,
            onDismiss = { showSearchSheet = false }
        )
    }

    if (showTocSheet) {
        TocAndBookmarksSheet(
            currentPage = state.currentPage,
            tocEntries = state.tocEntries,
            isTocLoading = state.isTocLoading,
            bookmarks = state.bookmarks,
            onToggleCurrentBookmark = onToggleBookmark,
            onJumpToPage = onJumpToPage,
            onDismiss = { showTocSheet = false }
        )
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    viewMode: ReaderViewMode,
    isFavorite: Boolean,
    onBackToLibrary: () -> Unit,
    onToggleReflow: () -> Unit,
    onOpenTypography: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRequestClose: () -> Unit
) {
    val extra = LocalDulosColors.current
    val isReflowActive = viewMode == ReaderViewMode.REFLOW

    Surface(
        color = extra.toolbarSurface.copy(alpha = 0.97f),
        shadowElevation = 3.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 6.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackToLibrary) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver a la biblioteca",
                        tint = extra.readerText
                    )
                }

                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = extra.readerText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(6.dp))

                // Star Feature Button: Very prominent "A+ Reflujo" pill toggle
                Surface(
                    onClick = onToggleReflow,
                    shape = RoundedCornerShape(20.dp),
                    color = if (isReflowActive) extra.accent else extra.accentContainer,
                    border = BorderStroke(
                        width = 1.dp,
                        color = extra.accent
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (isReflowActive) "Clásico" else "A+ Reflujo",
                            color = if (isReflowActive) Color.White else extra.onAccentContainer,
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.sp
                        )
                    }
                }

                // Typography / Theme / Brightness settings button
                IconButton(onClick = onOpenTypography) {
                    Icon(
                        imageVector = Icons.Rounded.TextFields,
                        contentDescription = "Tipografía, tema y brillo",
                        tint = extra.readerText
                    )
                }

                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = "Favorito",
                        tint = if (isFavorite) Color(0xFFD99A00) else extra.readerText
                    )
                }

                // Mandatory top-right "X" button with confirmation dialog
                IconButton(onClick = onRequestClose) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Cerrar o salir de Dulos PDF",
                        tint = extra.accent
                    )
                }
            }
            HorizontalDivider(color = extra.subtleBorder)
        }
    }
}

@Composable
private fun ReaderBottomBar(
    currentPage: Int,
    pageCount: Int,
    isBookmarked: Boolean,
    hasActiveSearch: Boolean,
    onJumpPageClick: () -> Unit,
    onSliderPageChange: (Int) -> Unit,
    onSearchClick: () -> Unit,
    onTocClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    onShareCurrentPage: () -> Unit
) {
    val extra = LocalDulosColors.current

    Surface(
        color = extra.toolbarSurface.copy(alpha = 0.96f),
        shadowElevation = 4.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(color = extra.subtleBorder)

            if (pageCount > 1) {
                Slider(
                    value = currentPage.toFloat(),
                    onValueChange = { onSliderPageChange(it.roundToInt()) },
                    valueRange = 0f..(pageCount - 1).toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = extra.accent,
                        activeTrackColor = extra.accent,
                        inactiveTrackColor = extra.subtleBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(28.dp)
                        .padding(horizontal = 16.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Page indicator (e.g., 12 / 340) — tap to jump to page
                Surface(
                    color = extra.paperBackground,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, extra.subtleBorder),
                    modifier = Modifier.clickable(onClick = onJumpPageClick)
                ) {
                    Text(
                        text = "${currentPage + 1} / $pageCount",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = extra.readerText,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(onClick = onSearchClick) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar texto en el documento",
                            tint = if (hasActiveSearch) extra.accent else extra.readerText
                        )
                    }
                    IconButton(onClick = onTocClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = "Índice y marcadores",
                            tint = extra.readerText
                        )
                    }
                    IconButton(onClick = onToggleBookmark) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Marcar página actual",
                            tint = if (isBookmarked) extra.accent else extra.readerText
                        )
                    }
                    IconButton(onClick = onShareCurrentPage) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Compartir texto",
                            tint = extra.readerText
                        )
                    }
                }
            }
        }
    }
}
