package com.dulos.pdf.ui.reader

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.SwapVert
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.dulos.pdf.engine.PdfPageRenderer
import com.dulos.pdf.model.ClassicScrollMode
import com.dulos.pdf.model.PageFitMode
import com.dulos.pdf.model.ReaderViewMode
import com.dulos.pdf.model.ReadingTheme
import com.dulos.pdf.model.TextAlignmentMode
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
    onToggleFullscreen: () -> Unit,
    onSetFullscreen: (Boolean) -> Unit,
    onPageFitModeChange: (PageFitMode) -> Unit,
    onTogglePageFitMode: () -> Unit,
    onOpenScannedZoom: () -> Unit,
    onReturnToClassic: () -> Unit,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onFontSelected: (String) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onMarginChange: (Int) -> Unit,
    onAlignmentChange: (TextAlignmentMode) -> Unit,
    onThemeSelected: (ReadingTheme) -> Unit,
    onBrightnessChange: (Float?) -> Unit,
    onClassicScrollModeChange: (ClassicScrollMode) -> Unit,
    onToggleClassicScrollMode: () -> Unit,
    onToggleBookmark: () -> Unit,
    onLoadToc: () -> Unit,
    onEnsurePageTextLoaded: () -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSelectSearchMatch: (Int) -> Unit,
    onClearSearch: () -> Unit
) {
    val context = LocalContext.current
    val extra = LocalDulosColors.current

    var showTypographySheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }
    var showSearchSheet by remember { mutableStateOf(false) }
    var showTocSheet by remember { mutableStateOf(false) }
    var showShareSelectSheet by remember { mutableStateOf(false) }
    var initialShareText by remember { mutableStateOf<String?>(null) }
    var geminiParagraph by remember { mutableStateOf<String?>(null) }

    // Independent local reader brightness & true immersive fullscreen insets
    ReaderBrightnessEffect(brightnessOverride = state.localBrightness)
    ImmersiveFullscreenEffect(isFullscreen = state.isFullscreen)

    // System Back button handling inside Reader:
    // Close overlays or exit fullscreen first, then go back to Library cleanly.
    BackHandler {
        when {
            geminiParagraph != null -> geminiParagraph = null
            showShareSelectSheet -> {
                showShareSelectSheet = false
                initialShareText = null
            }
            showTypographySheet -> showTypographySheet = false
            showSearchSheet -> showSearchSheet = false
            showTocSheet -> showTocSheet = false
            showJumpDialog -> showJumpDialog = false
            state.isFullscreen -> onSetFullscreen(false)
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
            Toast.makeText(context, "No hay texto seleccionable en esta página", Toast.LENGTH_SHORT).show()
        }
    }

    val shareToWhatsApp: (String) -> Unit = { text ->
        shareTextToWhatsApp(
            context = context,
            documentTitle = Formatters.cleanPdfTitle(state.documentTitle),
            text = text
        )
    }

    val openShareSelectSheet: (String?) -> Unit = { preselected ->
        initialShareText = preselected
        onEnsurePageTextLoaded()
        showShareSelectSheet = true
    }

    val sendToGemini: (String, String) -> Unit = { paragraph, instruction ->
        launchGeminiWithPrompt(
            context = context,
            documentTitle = Formatters.cleanPdfTitle(state.documentTitle),
            pageNumber = state.currentPage + 1,
            paragraph = paragraph,
            instruction = instruction
        )
    }

    val showChrome = !state.isFullscreen || state.errorMessage != null || state.isLoadingDocument

    // Structured vertical Column ensures ZERO overlap between top bar, content, and bottom bar.
    // In Fullscreen mode, top and bottom bars collapse completely so ONLY the text/page fills the screen.
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(extra.paperBackground)
    ) {
        AnimatedVisibility(
            visible = showChrome,
            modifier = Modifier.zIndex(2f),
            enter = fadeIn() + expandVertically(expandFrom = Alignment.Top),
            exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Top)
        ) {
            ReaderTopBar(
                title = Formatters.cleanPdfTitle(state.documentTitle),
                viewMode = state.viewMode,
                onBackToLibrary = onBackToLibrary,
                onToggleReflow = onToggleReflowMode,
                onEnterFullscreen = {
                    onSetFullscreen(true)
                    Toast.makeText(context, "Pantalla completa: toca el texto para volver a mostrar controles", Toast.LENGTH_SHORT).show()
                },
                onOpenTypography = { showTypographySheet = true },
                onRequestClose = onRequestTopRightClose
            )
        }

        // Main reading viewport — strictly clipped to bounds so 3D book flip or zoom never overlaps toolbars
        Box(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .clipToBounds()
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
                                pageFitMode = state.pageFitMode,
                                isFullscreen = state.isFullscreen,
                                readingTheme = state.themeMode,
                                onVisiblePageChanged = onVisiblePageChanged,
                                onToggleFullscreen = onToggleFullscreen,
                                onLongPressPage = { openShareSelectSheet(null) },
                                modifier = Modifier.fillMaxSize()
                            )
                        }

                        ReaderViewMode.REFLOW -> {
                            ReflowReaderView(
                                pageIndex = state.currentPage,
                                pageCount = state.pageCount,
                                pageJumpToken = state.pageJumpToken,
                                scrollMode = state.classicScrollMode,
                                content = state.reflowContent,
                                reflowPages = state.reflowPages,
                                isLoading = state.isReflowLoading,
                                isFullscreen = state.isFullscreen,
                                pageFitMode = state.pageFitMode,
                                fontSizeSp = state.fontSizeSp,
                                fontId = state.fontId,
                                lineHeightMultiplier = state.lineHeightMultiplier,
                                marginDp = state.marginDp,
                                textAlignment = state.textAlignment,
                                searchQuery = state.searchQuery,
                                ocrEngineName = state.ocrEngineName,
                                onVisiblePageChanged = onVisiblePageChanged,
                                onToggleFullscreen = onToggleFullscreen,
                                onPreviousPage = { onJumpToPage(state.currentPage - 1) },
                                onNextPage = { onJumpToPage(state.currentPage + 1) },
                                onOpenScannedZoom = onOpenScannedZoom,
                                onReturnToClassic = onReturnToClassic,
                                onCopyText = copyToClipboard,
                                onShareText = shareText,
                                onSelectPortion = { portion -> openShareSelectSheet(portion) },
                                onAskGemini = { paragraph -> geminiParagraph = paragraph },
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
                                onToggleBars = onToggleFullscreen,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }

        // Clean, consistent bottom bar (completely hidden in Fullscreen mode)
        if (state.pageCount > 0 && state.errorMessage == null) {
            AnimatedVisibility(
                visible = !state.isFullscreen,
                modifier = Modifier.zIndex(2f),
                enter = fadeIn() + expandVertically(expandFrom = Alignment.Bottom),
                exit = fadeOut() + shrinkVertically(shrinkTowards = Alignment.Bottom)
            ) {
                ReaderBottomBar(
                    currentPage = state.currentPage,
                    pageCount = state.pageCount,
                    viewMode = state.viewMode,
                    scrollMode = state.classicScrollMode,
                    pageFitMode = state.pageFitMode,
                    fontSizeSp = state.fontSizeSp,
                    isBookmarked = state.bookmarks.contains(state.currentPage),
                    hasActiveSearch = state.searchQuery.isNotBlank(),
                    onDecreaseFont = onDecreaseFont,
                    onIncreaseFont = onIncreaseFont,
                    onToggleScrollMode = {
                        onToggleClassicScrollMode()
                        val msg = if (state.classicScrollMode == ClassicScrollMode.CONTINUOUS) {
                            "Modo Hojear como libro: desliza de lado a lado para pasar las hojas"
                        } else {
                            "Modo Deslizar hacia abajo activado"
                        }
                        Toast.makeText(context, msg, Toast.LENGTH_SHORT).show()
                    },
                    onTogglePageFitMode = {
                        onTogglePageFitMode()
                        val nextMsg = if (state.pageFitMode == PageFitMode.FIT_SCREEN) {
                            "Modo Mostrar bordes: desliza horizontalmente para ver bordes y tablas anchas"
                        } else {
                            "Modo Ajustar a pantalla activado"
                        }
                        Toast.makeText(context, nextMsg, Toast.LENGTH_SHORT).show()
                    },
                    onJumpPageClick = { showJumpDialog = true },
                    onSliderPageChange = onJumpToPage,
                    onSearchClick = { showSearchSheet = true },
                    onTocClick = {
                        onLoadToc()
                        showTocSheet = true
                    },
                    onToggleBookmark = onToggleBookmark,
                    onAskGeminiCurrentPage = { openShareSelectSheet(null) },
                    onShareCurrentPage = { openShareSelectSheet(null) }
                )
            }
        }
    }

    if (showTypographySheet) {
        TypographySettingsSheet(
            state = state,
            onDismiss = { showTypographySheet = false },
            onEnterFullscreen = { onSetFullscreen(true) },
            onPageFitModeChange = onPageFitModeChange,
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

    if (showShareSelectSheet) {
        val pageContent = state.reflowPages[state.currentPage]
            ?: state.reflowContent?.takeIf { it.pageIndex == state.currentPage }
        ShareAndSelectTextSheet(
            pageNumber = state.currentPage + 1,
            content = pageContent,
            isLoading = state.isReflowLoading,
            initialSelectedText = initialShareText,
            onDismiss = {
                showShareSelectSheet = false
                initialShareText = null
            },
            onCopyText = copyToClipboard,
            onShareToWhatsApp = shareToWhatsApp,
            onShareText = shareText,
            onAskGemini = { selectedText -> geminiParagraph = selectedText }
        )
    }

    val selectedParagraphForGemini = geminiParagraph
    if (selectedParagraphForGemini != null) {
        AskGeminiSheet(
            paragraph = selectedParagraphForGemini,
            onDismiss = { geminiParagraph = null },
            onSendToGemini = { instruction ->
                geminiParagraph = null
                sendToGemini(selectedParagraphForGemini, instruction)
            }
        )
    }
}

@Composable
private fun ReaderTopBar(
    title: String,
    viewMode: ReaderViewMode,
    onBackToLibrary: () -> Unit,
    onToggleReflow: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onOpenTypography: () -> Unit,
    onRequestClose: () -> Unit
) {
    val extra = LocalDulosColors.current
    val isReflowActive = viewMode == ReaderViewMode.REFLOW

    Surface(
        color = extra.toolbarSurface,
        shadowElevation = 2.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 4.dp, vertical = 4.dp),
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

                Spacer(modifier = Modifier.width(4.dp))

                // Star Feature Button: Very prominent "A+ Reflujo" pill toggle
                Surface(
                    onClick = onToggleReflow,
                    shape = RoundedCornerShape(18.dp),
                    color = if (isReflowActive) extra.accent else extra.accentContainer,
                    border = BorderStroke(
                        width = 1.dp,
                        color = extra.accent
                    )
                ) {
                    Text(
                        text = if (isReflowActive) "Clásico" else "A+ Reflujo",
                        color = if (isReflowActive) Color.White else extra.onAccentContainer,
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                    )
                }

                // Fullscreen (Text-Only) button
                IconButton(onClick = onEnterFullscreen) {
                    Icon(
                        imageVector = Icons.Rounded.Fullscreen,
                        contentDescription = "Pantalla completa (solo texto)",
                        tint = extra.readerText
                    )
                }

                // Typography / Borders / Theme / Brightness settings button
                IconButton(onClick = onOpenTypography) {
                    Icon(
                        imageVector = Icons.Rounded.TextFields,
                        contentDescription = "Presentación, tipografía y brillo",
                        tint = extra.readerText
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
    viewMode: ReaderViewMode,
    scrollMode: ClassicScrollMode,
    pageFitMode: PageFitMode,
    fontSizeSp: Float,
    isBookmarked: Boolean,
    hasActiveSearch: Boolean,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onToggleScrollMode: () -> Unit,
    onTogglePageFitMode: () -> Unit,
    onJumpPageClick: () -> Unit,
    onSliderPageChange: (Int) -> Unit,
    onSearchClick: () -> Unit,
    onTocClick: () -> Unit,
    onToggleBookmark: () -> Unit,
    onAskGeminiCurrentPage: () -> Unit,
    onShareCurrentPage: () -> Unit
) {
    val extra = LocalDulosColors.current
    val showingEdges = pageFitMode == PageFitMode.SHOW_EDGES
    val isBookFlip = scrollMode == ClassicScrollMode.BOOK_FLIP

    Surface(
        color = extra.toolbarSurface,
        shadowElevation = 3.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
        ) {
            HorizontalDivider(color = extra.subtleBorder)

            // Compact inline A-/A+ and Fit/Show-Edges bar when in Reflow mode (zero overlap!)
            if (viewMode == ReaderViewMode.REFLOW) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Surface(
                            color = extra.accentContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable(onClick = onDecreaseFont)
                        ) {
                            Text(
                                text = "A-",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = extra.onAccentContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                        Text(
                            text = "${fontSizeSp.roundToInt()}sp",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = extra.readerText
                        )
                        Surface(
                            color = extra.accentContainer,
                            shape = RoundedCornerShape(8.dp),
                            modifier = Modifier.clickable(onClick = onIncreaseFont)
                        ) {
                            Text(
                                text = "A+",
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp,
                                color = extra.onAccentContainer,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        // One-tap toggle: Deslizar vs Hojear como libro
                        Surface(
                            onClick = onToggleScrollMode,
                            shape = RoundedCornerShape(10.dp),
                            color = if (isBookFlip) extra.accentContainer else extra.paperBackground,
                            border = BorderStroke(1.dp, if (isBookFlip) extra.accent else extra.subtleBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (isBookFlip) Icons.AutoMirrored.Rounded.MenuBook else Icons.Rounded.SwapVert,
                                    contentDescription = null,
                                    tint = if (isBookFlip) extra.onAccentContainer else extra.readerText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (isBookFlip) "Libro" else "Deslizar",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isBookFlip) extra.onAccentContainer else extra.readerText
                                )
                            }
                        }

                        // One-tap toggle: Ajustado vs Bordes visibles
                        Surface(
                            onClick = onTogglePageFitMode,
                            shape = RoundedCornerShape(10.dp),
                            color = if (showingEdges) extra.accentContainer else extra.paperBackground,
                            border = BorderStroke(1.dp, if (showingEdges) extra.accent else extra.subtleBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (showingEdges) Icons.Rounded.AspectRatio else Icons.Rounded.FitScreen,
                                    contentDescription = null,
                                    tint = if (showingEdges) extra.onAccentContainer else extra.readerText,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = if (showingEdges) "Bordes" else "Ajustado",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (showingEdges) extra.onAccentContainer else extra.readerText
                                )
                            }
                        }
                    }
                }
            }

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
                        .height(26.dp)
                        .padding(horizontal = 16.dp)
                )
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                // Page indicator (e.g., 19 / 59) — tap to jump to page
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
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    val iconBtnMod = Modifier.size(38.dp)
                    if (viewMode == ReaderViewMode.CLASSIC) {
                        IconButton(onClick = onToggleScrollMode, modifier = iconBtnMod) {
                            Icon(
                                imageVector = if (isBookFlip) Icons.AutoMirrored.Rounded.MenuBook else Icons.Rounded.SwapVert,
                                contentDescription = if (isBookFlip) "Modo Hojear como libro" else "Modo Deslizar hacia abajo",
                                tint = if (isBookFlip) extra.accent else extra.readerText
                            )
                        }
                        IconButton(onClick = onTogglePageFitMode, modifier = iconBtnMod) {
                            Icon(
                                imageVector = if (showingEdges) Icons.Rounded.AspectRatio else Icons.Rounded.FitScreen,
                                contentDescription = if (showingEdges) "Mostrar bordes activo" else "Ajustar a pantalla",
                                tint = if (showingEdges) extra.accent else extra.readerText
                            )
                        }
                    }
                    IconButton(onClick = onSearchClick, modifier = iconBtnMod) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "Buscar texto en el documento",
                            tint = if (hasActiveSearch) extra.accent else extra.readerText
                        )
                    }
                    IconButton(onClick = onTocClick, modifier = iconBtnMod) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.FormatListBulleted,
                            contentDescription = "Índice y marcadores",
                            tint = extra.readerText
                        )
                    }
                    IconButton(onClick = onToggleBookmark, modifier = iconBtnMod) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Marcar página actual",
                            tint = if (isBookmarked) extra.accent else extra.readerText
                        )
                    }
                    IconButton(onClick = onAskGeminiCurrentPage, modifier = iconBtnMod) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = "Explicar en Gemini (10+ ejemplos)",
                            tint = extra.accent
                        )
                    }
                    IconButton(onClick = onShareCurrentPage, modifier = iconBtnMod) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Seleccionar y compartir texto",
                            tint = extra.readerText
                        )
                    }
                }
            }
        }
    }
}

private const val GEMINI_PACKAGE_NAME = "com.google.android.apps.bard"
private const val GEMINI_WEB_URL = "https://gemini.google.com/app"
private const val WHATSAPP_PACKAGE_NAME = "com.whatsapp"
private const val WHATSAPP_BUSINESS_PACKAGE_NAME = "com.whatsapp.w4b"

internal fun shareTextToWhatsApp(
    context: Context,
    documentTitle: String,
    text: String
) {
    val clean = text.trim()
    if (clean.isBlank()) {
        Toast.makeText(context, "Selecciona primero una porción de texto", Toast.LENGTH_SHORT).show()
        return
    }
    val hostContext: Context = context.findActivity() ?: context
    val pm = hostContext.packageManager

    for (pkg in listOf(WHATSAPP_PACKAGE_NAME, WHATSAPP_BUSINESS_PACKAGE_NAME)) {
        val waIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            setPackage(pkg)
            putExtra(Intent.EXTRA_SUBJECT, documentTitle)
            putExtra(Intent.EXTRA_TEXT, clean)
        }
        if (waIntent.resolveActivity(pm) != null) {
            if (runCatching { hostContext.startActivity(waIntent) }.isSuccess) return
        }
    }

    // Fallback to standard Android share sheet if WhatsApp is not installed
    val fallback = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        putExtra(Intent.EXTRA_SUBJECT, documentTitle)
        putExtra(Intent.EXTRA_TEXT, clean)
    }
    hostContext.startActivity(Intent.createChooser(fallback, "Compartir texto desde Dulos PDF"))
}

/**
 * Builds the full prompt (instruction + source context + paragraph), copies it to the clipboard
 * as a safety net, and launches Gemini (native app if installed, otherwise Gemini web) directly
 * on top of Dulos PDF's activity stack (without FLAG_ACTIVITY_NEW_TASK) so pressing Back returns
 * the user seamlessly to the exact reading position in Dulos PDF.
 */
internal fun launchGeminiWithPrompt(
    context: Context,
    documentTitle: String,
    pageNumber: Int,
    paragraph: String,
    instruction: String
) {
    val cleanParagraph = paragraph.trim()
    if (cleanParagraph.isBlank()) return

    val cleanInstruction = instruction.trim().ifBlank { DEFAULT_GEMINI_TEN_EXAMPLES_PROMPT }
    val fullPrompt = buildString {
        append(cleanInstruction)
        if (documentTitle.isNotBlank()) {
            append("\n\n(Fuente: ")
            append(documentTitle)
            append(", página ")
            append(pageNumber)
            append(")")
        }
        append("\n\n\"")
        append(cleanParagraph)
        append("\"")
    }

    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("Dulos PDF → Gemini", fullPrompt))

    val hostContext: Context = context.findActivity() ?: context
    val pm = hostContext.packageManager

    // 1. Prefer sending directly to the official Gemini app via ACTION_SEND (pre-fills prompt & returns on Back)
    val geminiSendIntent = Intent(Intent.ACTION_SEND).apply {
        type = "text/plain"
        setPackage(GEMINI_PACKAGE_NAME)
        putExtra(Intent.EXTRA_SUBJECT, documentTitle)
        putExtra(Intent.EXTRA_TEXT, fullPrompt)
    }
    if (geminiSendIntent.resolveActivity(pm) != null) {
        val launched = runCatching { hostContext.startActivity(geminiSendIntent) }.isSuccess
        if (launched) return
    }

    // 2. If Gemini app is installed without ACTION_SEND, launch it directly (prompt is already in clipboard)
    val geminiLaunchIntent = pm.getLaunchIntentForPackage(GEMINI_PACKAGE_NAME)
    if (geminiLaunchIntent != null) {
        if (hostContext is Activity) {
            geminiLaunchIntent.flags = geminiLaunchIntent.flags and Intent.FLAG_ACTIVITY_NEW_TASK.inv()
        }
        val launched = runCatching { hostContext.startActivity(geminiLaunchIntent) }.isSuccess
        if (launched) {
            Toast.makeText(
                context,
                "Prompt y texto copiados. Pégalos en Gemini (Atrás para volver a Dulos PDF).",
                Toast.LENGTH_LONG
            ).show()
            return
        }
    }

    // 3. Fallback: open Gemini on the web in the same task stack so Back returns directly to Dulos PDF
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse(GEMINI_WEB_URL))
    val openedWeb = runCatching { hostContext.startActivity(webIntent) }.isSuccess
    if (openedWeb) {
        Toast.makeText(
            context,
            "Prompt y texto copiados. Pégalos en Gemini (Atrás para volver a Dulos PDF).",
            Toast.LENGTH_LONG
        ).show()
    } else {
        // 4. Last resort: standard Android share sheet
        val fallbackShare = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, fullPrompt)
        }
        hostContext.startActivity(Intent.createChooser(fallbackShare, "Enviar a Gemini"))
    }
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
