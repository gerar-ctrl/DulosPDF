package com.dulos.pdf.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dulos.pdf.model.ClassicScrollMode
import com.dulos.pdf.model.PageFitMode
import com.dulos.pdf.model.ReflowBlock
import com.dulos.pdf.model.ReflowBlockType
import com.dulos.pdf.model.ReflowPageContent
import com.dulos.pdf.model.TextAlignmentMode
import com.dulos.pdf.ui.theme.LocalDulosColors
import com.dulos.pdf.ui.theme.ReadingFonts
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Consistent, clean offline Reflow Reading Mode.
 * - Supports BOTH "Deslizar hacia abajo" (vertical scroll) AND "Hojear como libro"
 *   (HorizontalPager with realistic 3D page-turn animation + prefetched adjacent pages).
 * - Supports "Pantalla completa / Solo texto" (tap once anywhere on text to toggle bars).
 * - Supports "Ajustar a pantalla" (zero horizontal scroll) AND "Mostrar bordes"
 *   (full-width sheet with visible borders and horizontal scroll so wide tables never clip).
 * - Long-press any paragraph to copy or share it directly to Gemini, Notes, etc.
 */
@Composable
fun ReflowReaderView(
    pageIndex: Int,
    pageCount: Int,
    pageJumpToken: Long,
    scrollMode: ClassicScrollMode,
    content: ReflowPageContent?,
    reflowPages: Map<Int, ReflowPageContent>,
    isLoading: Boolean,
    isFullscreen: Boolean,
    pageFitMode: PageFitMode,
    fontSizeSp: Float,
    fontId: String,
    lineHeightMultiplier: Float,
    marginDp: Int,
    textAlignment: TextAlignmentMode,
    searchQuery: String,
    ocrEngineName: String,
    onVisiblePageChanged: (Int) -> Unit,
    onToggleFullscreen: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenScannedZoom: () -> Unit,
    onReturnToClassic: () -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onSelectPortion: (String) -> Unit,
    onAskGemini: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalDulosColors.current
    val fontOption = remember(fontId) { ReadingFonts.findById(fontId) }
    val coroutineScope = rememberCoroutineScope()

    val containerModifier = modifier
        .fillMaxSize()
        .background(
            if (scrollMode == ClassicScrollMode.BOOK_FLIP || (pageFitMode == PageFitMode.SHOW_EDGES && !isFullscreen)) {
                if (extra.isDark) Color(0xFF0A0A0D) else extra.subtleBorder
            } else {
                extra.paperBackground
            }
        )
        .let { if (isFullscreen) it.safeDrawingPadding() else it }

    BoxWithConstraints(modifier = containerModifier) {
        val viewportWidth = maxWidth
        val showEdgesCanvasWidth = (viewportWidth * 1.48f).coerceAtLeast(540.dp)

        if (scrollMode == ClassicScrollMode.BOOK_FLIP && pageCount > 0) {
            // True Book-Flip mode ("Hojear como libro") with 3D spine page-turn!
            val pagerState = rememberPagerState(
                initialPage = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                pageCount = { pageCount }
            )

            LaunchedEffect(pageJumpToken, scrollMode) {
                val target = pageIndex.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                if (pagerState.currentPage != target) {
                    pagerState.scrollToPage(target)
                }
            }

            LaunchedEffect(pagerState) {
                snapshotFlow { pagerState.currentPage }
                    .distinctUntilChanged()
                    .collect { idx ->
                        if (idx in 0 until pageCount) {
                            onVisiblePageChanged(idx)
                        }
                    }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier.fillMaxSize(),
                beyondViewportPageCount = 1,
                userScrollEnabled = pageFitMode == PageFitMode.FIT_SCREEN
            ) { pagerPage ->
                val pageContent = reflowPages[pagerPage] ?: if (pagerPage == pageIndex) content else null
                val pageIsLoading = pageContent == null && (pagerPage == pageIndex && isLoading || !reflowPages.containsKey(pagerPage))

                Surface(
                    color = extra.paperBackground,
                    shape = RoundedCornerShape(if (isFullscreen) 0.dp else 4.dp),
                    border = if (isFullscreen) null else BorderStroke(1.dp, extra.subtleBorder),
                    shadowElevation = if (isFullscreen) 0.dp else 2.dp,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            horizontal = if (isFullscreen) 0.dp else 6.dp,
                            vertical = if (isFullscreen) 0.dp else 6.dp
                        )
                        .bookPageFlipTransition(pagerState, pagerPage)
                ) {
                    ReflowSinglePageBody(
                        pageIndex = pagerPage,
                        pageCount = pageCount,
                        content = pageContent,
                        isLoading = pageIsLoading,
                        isFullscreen = isFullscreen,
                        isBookFlipMode = true,
                        pageFitMode = pageFitMode,
                        showEdgesCanvasWidth = showEdgesCanvasWidth,
                        fontFamily = fontOption.fontFamily,
                        fontSizeSp = fontSizeSp,
                        lineHeightMultiplier = lineHeightMultiplier,
                        marginDp = marginDp,
                        textAlignment = textAlignment,
                        searchQuery = searchQuery,
                        ocrEngineName = ocrEngineName,
                        onToggleFullscreen = onToggleFullscreen,
                        onPreviousPage = {
                            if (pagerPage > 0) {
                                coroutineScope.launch { pagerState.animateScrollToPage(pagerPage - 1) }
                            }
                        },
                        onNextPage = {
                            if (pagerPage < pageCount - 1) {
                                coroutineScope.launch { pagerState.animateScrollToPage(pagerPage + 1) }
                            }
                        },
                        onOpenScannedZoom = onOpenScannedZoom,
                        onReturnToClassic = onReturnToClassic,
                        onCopyText = onCopyText,
                        onShareText = onShareText,
                        onSelectPortion = onSelectPortion,
                        onAskGemini = onAskGemini
                    )
                }
            }
        } else {
            // Vertical reading mode ("Deslizar hacia abajo")
            ReflowSinglePageBody(
                pageIndex = pageIndex,
                pageCount = pageCount,
                content = content,
                isLoading = isLoading,
                isFullscreen = isFullscreen,
                isBookFlipMode = false,
                pageFitMode = pageFitMode,
                showEdgesCanvasWidth = showEdgesCanvasWidth,
                fontFamily = fontOption.fontFamily,
                fontSizeSp = fontSizeSp,
                lineHeightMultiplier = lineHeightMultiplier,
                marginDp = marginDp,
                textAlignment = textAlignment,
                searchQuery = searchQuery,
                ocrEngineName = ocrEngineName,
                onToggleFullscreen = onToggleFullscreen,
                onPreviousPage = onPreviousPage,
                onNextPage = onNextPage,
                onOpenScannedZoom = onOpenScannedZoom,
                onReturnToClassic = onReturnToClassic,
                onCopyText = onCopyText,
                onShareText = onShareText,
                onSelectPortion = onSelectPortion,
                onAskGemini = onAskGemini
            )
        }
    }
}

@Composable
private fun ReflowSinglePageBody(
    pageIndex: Int,
    pageCount: Int,
    content: ReflowPageContent?,
    isLoading: Boolean,
    isFullscreen: Boolean,
    isBookFlipMode: Boolean,
    pageFitMode: PageFitMode,
    showEdgesCanvasWidth: Dp,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    marginDp: Int,
    textAlignment: TextAlignmentMode,
    searchQuery: String,
    ocrEngineName: String,
    onToggleFullscreen: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenScannedZoom: () -> Unit,
    onReturnToClassic: () -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onSelectPortion: (String) -> Unit,
    onAskGemini: (String) -> Unit
) {
    val extra = LocalDulosColors.current
    val listState = rememberLazyListState()
    val horizontalScrollState = rememberScrollState()
    var focusedBlockId by remember(pageIndex) { mutableStateOf<Int?>(null) }

    LaunchedEffect(pageIndex) {
        listState.scrollToItem(0)
        horizontalScrollState.scrollTo(0)
    }

    when {
        isLoading -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(extra.paperBackground),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(color = extra.accent)
                    Text(
                        text = "Cargando página ${pageIndex + 1}…",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extra.readerSecondaryText
                    )
                }
            }
        }

        content == null || content.isLikelyScanned -> {
            ScannedPageFallbackCard(
                pageIndex = pageIndex,
                pageCount = pageCount,
                ocrEngineName = ocrEngineName,
                onOpenScannedZoom = onOpenScannedZoom,
                onReturnToClassic = onReturnToClassic,
                onPreviousPage = onPreviousPage,
                onNextPage = onNextPage
            )
        }

        else -> {
            val blockSpacing = (fontSizeSp * 0.62f).coerceIn(10f, 22f).dp

            if (pageFitMode == PageFitMode.SHOW_EDGES) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .horizontalScroll(horizontalScrollState)
                        .padding(horizontal = 10.dp, vertical = if (isFullscreen) 10.dp else 8.dp)
                ) {
                    Surface(
                        color = extra.paperBackground,
                        shape = RoundedCornerShape(8.dp),
                        border = BorderStroke(1.2.dp, extra.subtleBorder),
                        shadowElevation = if (isFullscreen || isBookFlipMode) 0.dp else 2.dp,
                        modifier = Modifier.width(showEdgesCanvasWidth)
                    ) {
                        SelectionContainer {
                            LazyColumn(
                                state = listState,
                                modifier = Modifier.fillMaxSize(),
                                contentPadding = PaddingValues(
                                    top = 20.dp,
                                    bottom = 24.dp,
                                    start = marginDp.dp,
                                    end = marginDp.dp
                                ),
                                verticalArrangement = Arrangement.spacedBy(blockSpacing)
                            ) {
                                items(
                                    items = content.blocks,
                                    key = { "edge_p${pageIndex}_b${it.id}" }
                                ) { block ->
                                    val isSelected = focusedBlockId == block.id
                                    ReflowTextBlockItem(
                                        block = block,
                                        fontFamily = fontFamily,
                                        fontSizeSp = fontSizeSp,
                                        lineHeightMultiplier = lineHeightMultiplier,
                                        textAlignment = textAlignment,
                                        searchQuery = searchQuery,
                                        showEdgesMode = true,
                                        showQuickActions = isSelected,
                                        onSingleTap = {
                                            if (focusedBlockId != null) {
                                                focusedBlockId = null
                                            } else {
                                                onToggleFullscreen()
                                            }
                                        },
                                        onLongPress = {
                                            focusedBlockId = if (isSelected) null else block.id
                                        },
                                        onCopyParagraph = {
                                            onCopyText(block.text)
                                            focusedBlockId = null
                                        },
                                        onShareParagraph = {
                                            onShareText(block.text)
                                            focusedBlockId = null
                                        },
                                        onSelectPortionParagraph = {
                                            onSelectPortion(block.text)
                                            focusedBlockId = null
                                        },
                                        onAskGeminiParagraph = {
                                            onAskGemini(block.text)
                                            focusedBlockId = null
                                        }
                                    )
                                }

                                item(key = "edge_footer_$pageIndex") {
                                    ReflowPageFooter(
                                        pageIndex = pageIndex,
                                        pageCount = pageCount,
                                        minimal = isFullscreen || isBookFlipMode,
                                        isBookFlipMode = isBookFlipMode,
                                        onPreviousPage = onPreviousPage,
                                        onNextPage = onNextPage
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .background(extra.paperBackground),
                        contentPadding = PaddingValues(
                            top = if (isFullscreen) 18.dp else 16.dp,
                            bottom = 24.dp,
                            start = marginDp.dp,
                            end = marginDp.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy(blockSpacing)
                    ) {
                        items(
                            items = content.blocks,
                            key = { "fit_p${pageIndex}_b${it.id}" }
                        ) { block ->
                            val isSelected = focusedBlockId == block.id
                            ReflowTextBlockItem(
                                block = block,
                                fontFamily = fontFamily,
                                fontSizeSp = fontSizeSp,
                                lineHeightMultiplier = lineHeightMultiplier,
                                textAlignment = textAlignment,
                                searchQuery = searchQuery,
                                showEdgesMode = false,
                                showQuickActions = isSelected,
                                onSingleTap = {
                                    if (focusedBlockId != null) {
                                        focusedBlockId = null
                                    } else {
                                        onToggleFullscreen()
                                    }
                                },
                                onLongPress = {
                                    focusedBlockId = if (isSelected) null else block.id
                                },
                                onCopyParagraph = {
                                    onCopyText(block.text)
                                    focusedBlockId = null
                                },
                                onShareParagraph = {
                                    onShareText(block.text)
                                    focusedBlockId = null
                                },
                                onSelectPortionParagraph = {
                                    onSelectPortion(block.text)
                                    focusedBlockId = null
                                },
                                onAskGeminiParagraph = {
                                    onAskGemini(block.text)
                                    focusedBlockId = null
                                }
                            )
                        }

                        item(key = "fit_footer_$pageIndex") {
                            ReflowPageFooter(
                                pageIndex = pageIndex,
                                pageCount = pageCount,
                                minimal = isFullscreen || isBookFlipMode,
                                isBookFlipMode = isBookFlipMode,
                                onPreviousPage = onPreviousPage,
                                onNextPage = onNextPage
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ReflowPageFooter(
    pageIndex: Int,
    pageCount: Int,
    minimal: Boolean,
    isBookFlipMode: Boolean,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit
) {
    val extra = LocalDulosColors.current
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = extra.subtleBorder.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(10.dp))
        if (minimal) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onPreviousPage, enabled = pageIndex > 0) {
                    Text(if (isBookFlipMode) "‹ Hoja ant." else "← Anterior")
                }
                Text(
                    text = "${pageIndex + 1} / $pageCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.readerSecondaryText
                )
                TextButton(onClick = onNextPage, enabled = pageIndex < pageCount - 1) {
                    Text(if (isBookFlipMode) "Hoja sig. ›" else "Siguiente →")
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onPreviousPage,
                    enabled = pageIndex > 0,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Anterior")
                }

                Text(
                    text = "Pág. ${pageIndex + 1} / $pageCount",
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.readerSecondaryText
                )

                Button(
                    onClick = onNextPage,
                    enabled = pageIndex < pageCount - 1,
                    colors = ButtonDefaults.buttonColors(containerColor = extra.accent),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Siguiente")
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class, ExperimentalLayoutApi::class)
@Composable
private fun ReflowTextBlockItem(
    block: ReflowBlock,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    textAlignment: TextAlignmentMode,
    searchQuery: String,
    showEdgesMode: Boolean,
    showQuickActions: Boolean,
    onSingleTap: () -> Unit,
    onLongPress: () -> Unit,
    onCopyParagraph: () -> Unit,
    onShareParagraph: () -> Unit,
    onSelectPortionParagraph: () -> Unit,
    onAskGeminiParagraph: () -> Unit
) {
    val extra = LocalDulosColors.current

    val effectiveSizeSp = when (block.type) {
        ReflowBlockType.HEADING_1 -> (fontSizeSp * 1.32f).coerceAtMost(40f)
        ReflowBlockType.HEADING_2 -> (fontSizeSp * 1.15f).coerceAtMost(36f)
        ReflowBlockType.TABLE_ROW -> (fontSizeSp * 0.94f).coerceAtLeast(12f)
        ReflowBlockType.PARAGRAPH,
        ReflowBlockType.BULLET_ITEM,
        ReflowBlockType.CODE_OR_QUOTE -> fontSizeSp
    }

    val effectiveWeight = when (block.type) {
        ReflowBlockType.HEADING_1,
        ReflowBlockType.HEADING_2 -> FontWeight.Bold
        else -> FontWeight.Normal
    }

    val effectiveAlign = when {
        block.type == ReflowBlockType.HEADING_1 ||
            block.type == ReflowBlockType.HEADING_2 ||
            block.type == ReflowBlockType.TABLE_ROW -> TextAlign.Start
        textAlignment == TextAlignmentMode.JUSTIFY -> TextAlign.Justify
        else -> TextAlign.Start
    }

    val annotated = remember(block.text, searchQuery) {
        buildHighlightedText(
            text = block.text,
            query = searchQuery,
            highlightBg = Color(0xFFFFE082),
            highlightText = Color(0xFF1C1B1F)
        )
    }

    val topExtraPadding = when (block.type) {
        ReflowBlockType.HEADING_1 -> 8.dp
        ReflowBlockType.HEADING_2 -> 4.dp
        else -> 0.dp
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = topExtraPadding)
            .combinedClickable(
                onClick = onSingleTap,
                onLongClick = onLongPress
            )
            .let { mod ->
                if (showQuickActions) {
                    mod
                        .background(extra.accentContainer.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
                        .padding(8.dp)
                } else {
                    mod
                }
            }
    ) {
        if (block.type == ReflowBlockType.TABLE_ROW) {
            val cells = remember(block.text) {
                block.text.split(" | ").map { it.trim() }.filter { it.isNotEmpty() }
            }
            Surface(
                color = extra.cardSurface,
                shape = RoundedCornerShape(8.dp),
                border = BorderStroke(1.dp, extra.subtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (showEdgesMode && cells.size >= 2) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        cells.forEachIndexed { idx, cell ->
                            Text(
                                text = buildHighlightedText(
                                    text = cell,
                                    query = searchQuery,
                                    highlightBg = Color(0xFFFFE082),
                                    highlightText = Color(0xFF1C1B1F)
                                ),
                                fontFamily = fontFamily,
                                fontSize = effectiveSizeSp.sp,
                                fontWeight = if (idx == 0) FontWeight.SemiBold else FontWeight.Normal,
                                lineHeight = (effectiveSizeSp * lineHeightMultiplier).sp,
                                color = extra.readerText,
                                modifier = Modifier.weight(if (idx == cells.lastIndex) 1.6f else 1f)
                            )
                        }
                    }
                } else {
                    Text(
                        text = annotated,
                        fontFamily = fontFamily,
                        fontSize = effectiveSizeSp.sp,
                        lineHeight = (effectiveSizeSp * lineHeightMultiplier).sp,
                        color = extra.readerText,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp)
                    )
                }
            }
        } else {
            val startPadding = if (block.type == ReflowBlockType.BULLET_ITEM) 10.dp else 0.dp
            Text(
                text = annotated,
                fontFamily = fontFamily,
                fontSize = effectiveSizeSp.sp,
                fontWeight = effectiveWeight,
                lineHeight = (effectiveSizeSp * lineHeightMultiplier).sp,
                color = extra.readerText,
                textAlign = effectiveAlign,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = startPadding)
            )
        }

        if (showQuickActions) {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    onClick = onAskGeminiParagraph,
                    shape = RoundedCornerShape(10.dp),
                    color = extra.accentContainer,
                    border = BorderStroke(1.dp, extra.accent.copy(alpha = 0.55f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = extra.onAccentContainer,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Gemini",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = extra.onAccentContainer
                        )
                    }
                }
                TextButton(onClick = onSelectPortionParagraph) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Seleccionar / WhatsApp")
                }
                TextButton(onClick = onCopyParagraph) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Copiar")
                }
                TextButton(onClick = onShareParagraph) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text("Compartir")
                }
            }
        }
    }
}

@Composable
private fun ScannedPageFallbackCard(
    pageIndex: Int,
    pageCount: Int,
    ocrEngineName: String,
    onOpenScannedZoom: () -> Unit,
    onReturnToClassic: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit
) {
    val extra = LocalDulosColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(extra.paperBackground)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            color = extra.cardSurface,
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.dp, extra.subtleBorder),
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(22.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    color = extra.accentContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.size(56.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.DocumentScanner,
                            contentDescription = null,
                            tint = extra.onAccentContainer,
                            modifier = Modifier.size(30.dp)
                        )
                    }
                }

                Text(
                    text = "Página escaneada (imagen)",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = extra.readerText,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = "La página ${pageIndex + 1} no contiene texto seleccionable embebido. Usa el modo de Zoom optimizado para leer la imagen con nitidez y alto contraste.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.readerSecondaryText,
                    textAlign = TextAlign.Center
                )

                Button(
                    onClick = onOpenScannedZoom,
                    colors = ButtonDefaults.buttonColors(containerColor = extra.accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.ZoomIn, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Zoom optimizado de lectura")
                }

                OutlinedButton(
                    onClick = onReturnToClassic,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Ver en Lector Clásico")
                }

                Surface(
                    color = extra.paperBackground,
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, extra.subtleBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Arquitectura preparada para $ocrEngineName sin conexión.",
                        style = MaterialTheme.typography.labelSmall,
                        color = extra.readerSecondaryText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(10.dp)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(onClick = onPreviousPage, enabled = pageIndex > 0) {
                        Text("← Pág. anterior")
                    }
                    TextButton(onClick = onNextPage, enabled = pageIndex < pageCount - 1) {
                        Text("Pág. siguiente →")
                    }
                }
            }
        }
    }
}

private fun buildHighlightedText(
    text: String,
    query: String,
    highlightBg: Color,
    highlightText: Color
): AnnotatedString {
    val cleanQuery = query.trim()
    if (cleanQuery.length < 2) return AnnotatedString(text)

    return buildAnnotatedString {
        append(text)
        var startIndex = 0
        while (startIndex < text.length) {
            val found = text.indexOf(cleanQuery, startIndex, ignoreCase = true)
            if (found < 0) break
            addStyle(
                style = SpanStyle(
                    background = highlightBg,
                    color = highlightText,
                    fontWeight = FontWeight.Bold
                ),
                start = found,
                end = found + cleanQuery.length
            )
            startIndex = found + cleanQuery.length
        }
    }
}
