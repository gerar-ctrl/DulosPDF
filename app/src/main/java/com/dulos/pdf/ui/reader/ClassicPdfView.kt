package com.dulos.pdf.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dulos.pdf.engine.PdfPageRenderer
import com.dulos.pdf.model.ClassicScrollMode
import com.dulos.pdf.model.PageFitMode
import com.dulos.pdf.model.PositionedWord
import com.dulos.pdf.model.ReadingTheme
import com.dulos.pdf.model.ReflowPageContent
import com.dulos.pdf.ui.theme.LocalDulosColors
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min

/**
 * Classic faithful PDF viewer powered by Android's native [PdfRenderer].
 * - Zero overlap with top/bottom toolbars.
 * - Supports CONTINUOUS ("Deslizar hacia abajo") and BOOK_FLIP ("Hojear como libro" with 3D page-turn + tap zones).
 * - Supports FIT_SCREEN (fits cleanly inside phone width) and SHOW_EDGES
 *   (expanded canvas with visible borders and horizontal scroll to inspect edges/margins outside screen).
 * - Direct on-page manual finger text selection with native teardrop handles and Android floating toolbar.
 * - Smooth pinch-to-zoom (1x..4x) and double-tap zoom with full edge-to-edge panning.
 */
@Composable
fun ClassicPdfView(
    renderer: PdfPageRenderer,
    pageCount: Int,
    currentPage: Int,
    pageJumpToken: Long,
    scrollMode: ClassicScrollMode,
    pageFitMode: PageFitMode,
    isFullscreen: Boolean,
    readingTheme: ReadingTheme,
    reflowPages: Map<Int, ReflowPageContent> = emptyMap(),
    onVisiblePageChanged: (Int) -> Unit,
    onToggleFullscreen: () -> Unit,
    onCopyText: (String) -> Unit = {},
    onShareText: (String) -> Unit = {},
    onAskGemini: (String) -> Unit = {},
    onLongPressPage: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val extra = LocalDulosColors.current
    val pageColorFilter = remember(readingTheme) { buildPageColorFilter(readingTheme) }
    val coroutineScope = rememberCoroutineScope()

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }
    val horizontalScrollState = rememberScrollState()

    val pagerState = rememberPagerState(
        initialPage = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
        pageCount = { pageCount.coerceAtLeast(1) }
    )

    // Reset zoom when switching scroll mode, fit mode, or jumping pages
    LaunchedEffect(scrollMode, pageFitMode, pageJumpToken) {
        zoomScale = 1f
        panOffset = Offset.Zero
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .clipToBounds()
            .background(classicBackdropColor(readingTheme))
            .pointerInput(scrollMode, pageFitMode, pageCount) {
                detectTapGestures(
                    onTap = { tapOffset ->
                        if (scrollMode == ClassicScrollMode.BOOK_FLIP &&
                            zoomScale <= 1.05f &&
                            pageFitMode == PageFitMode.FIT_SCREEN &&
                            pageCount > 1
                        ) {
                            val relX = tapOffset.x / size.width.toFloat().coerceAtLeast(1f)
                            when {
                                relX > 0.78f && pagerState.currentPage < pageCount - 1 -> {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                    }
                                }
                                relX < 0.22f && pagerState.currentPage > 0 -> {
                                    coroutineScope.launch {
                                        pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                    }
                                }
                                else -> onToggleFullscreen()
                            }
                        } else {
                            onToggleFullscreen()
                        }
                    },
                    onDoubleTap = { tapOffset ->
                        if (zoomScale > 1.05f) {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        } else {
                            zoomScale = 2.2f
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            val maxX = (size.width * (zoomScale - 1f)) / 2f + 48f
                            val maxY = (size.height * (zoomScale - 1f)) / 2f + 48f
                            panOffset = Offset(
                                x = ((centerX - tapOffset.x) * 0.9f).coerceIn(-maxX, maxX),
                                y = ((centerY - tapOffset.y) * 0.6f).coerceIn(-maxY, maxY)
                            )
                        }
                    }
                )
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    do {
                        val event = awaitPointerEvent()
                        val pointerCount = event.changes.count { it.pressed }
                        if (pointerCount >= 2 || zoomScale > 1.02f) {
                            val zoomChange = event.calculateZoom()
                            val panChange = event.calculatePan()
                            val nextScale = (zoomScale * zoomChange).coerceIn(1f, 4f)
                            zoomScale = nextScale
                            if (nextScale > 1.02f) {
                                // Generous edge allowance so the user can pan completely past outer page borders
                                val maxX = (size.width * (nextScale - 1f)) / 2f + 64f
                                val maxY = (size.height * (nextScale - 1f)) / 2f + 64f
                                panOffset = Offset(
                                    x = (panOffset.x + panChange.x).coerceIn(-maxX, maxX),
                                    y = (panOffset.y + panChange.y).coerceIn(-maxY, maxY)
                                )
                                if (pointerCount >= 2) {
                                    event.changes.forEach { if (it.positionChanged()) it.consume() }
                                }
                            } else {
                                panOffset = Offset.Zero
                            }
                        }
                    } while (event.changes.any { it.pressed })
                }
            }
    ) {
        val density = LocalDensity.current
        val viewportWidthDp = maxWidth
        val showEdgesWidthDp = (viewportWidthDp * 1.45f).coerceAtLeast(520.dp)
        val targetWidthDp = if (pageFitMode == PageFitMode.SHOW_EDGES) showEdgesWidthDp else viewportWidthDp
        val viewportWidthPx = with(density) { targetWidthDp.toPx().toInt() }.coerceAtLeast(480)

        val renderWidthPx = if (zoomScale > 1.5f || pageFitMode == PageFitMode.SHOW_EDGES) {
            (viewportWidthPx * 1.35f).toInt().coerceAtMost(1600)
        } else {
            viewportWidthPx.coerceAtMost(1150)
        }

        val transformModifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                scaleX = zoomScale
                scaleY = zoomScale
                translationX = panOffset.x
                translationY = panOffset.y
            }

        if (scrollMode == ClassicScrollMode.CONTINUOUS) {
            val listState = rememberLazyListState(
                initialFirstVisibleItemIndex = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
            )

            LaunchedEffect(pageJumpToken) {
                val target = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
                if (listState.firstVisibleItemIndex != target) {
                    listState.scrollToItem(target)
                }
            }

            val visibleIndex by remember {
                derivedStateOf {
                    val layoutInfo = listState.layoutInfo
                    val items = layoutInfo.visibleItemsInfo
                    if (items.isEmpty()) {
                        listState.firstVisibleItemIndex
                    } else {
                        val viewportCenter = (layoutInfo.viewportStartOffset + layoutInfo.viewportEndOffset) / 2
                        items.minByOrNull { item ->
                            kotlin.math.abs((item.offset + item.size / 2) - viewportCenter)
                        }?.index ?: listState.firstVisibleItemIndex
                    }
                }
            }

            LaunchedEffect(listState) {
                snapshotFlow { visibleIndex }
                    .distinctUntilChanged()
                    .collect { idx ->
                        if (idx in 0 until pageCount) {
                            onVisiblePageChanged(idx)
                        }
                    }
            }

            val listContent: @Composable (Modifier) -> Unit = { mod ->
                LazyColumn(
                    state = listState,
                    modifier = mod,
                    contentPadding = PaddingValues(
                        top = if (isFullscreen) 8.dp else 12.dp,
                        bottom = if (isFullscreen) 8.dp else 16.dp,
                        start = if (pageFitMode == PageFitMode.SHOW_EDGES) 14.dp else 8.dp,
                        end = if (pageFitMode == PageFitMode.SHOW_EDGES) 14.dp else 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(count = pageCount, key = { it }) { pageIndex ->
                        PdfPageCard(
                            renderer = renderer,
                            pageIndex = pageIndex,
                            totalPages = pageCount,
                            renderWidthPx = renderWidthPx,
                            colorFilter = pageColorFilter,
                            showVisibleBorder = pageFitMode == PageFitMode.SHOW_EDGES,
                            showPageBadge = !isFullscreen,
                            positionedWords = reflowPages[pageIndex]?.positionedWords.orEmpty(),
                            onCopyText = onCopyText,
                            onShareText = onShareText,
                            onAskGemini = onAskGemini,
                            onFallbackLongPress = onLongPressPage
                        )
                    }
                }
            }

            if (pageFitMode == PageFitMode.SHOW_EDGES) {
                Box(
                    modifier = transformModifier.horizontalScroll(horizontalScrollState)
                ) {
                    listContent(Modifier.width(showEdgesWidthDp))
                }
            } else {
                listContent(transformModifier)
            }
        } else {
            LaunchedEffect(pageJumpToken, scrollMode) {
                val target = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0))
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
                modifier = transformModifier.clipToBounds(),
                beyondViewportPageCount = 1,
                userScrollEnabled = zoomScale <= 1.05f && pageFitMode == PageFitMode.FIT_SCREEN
            ) { pageIndex ->
                val leafModifier = Modifier
                    .fillMaxSize()
                    .bookPageFlipTransition(pagerState, pageIndex)
                    .background(classicBackdropColor(readingTheme))

                if (pageFitMode == PageFitMode.SHOW_EDGES) {
                    val verticalScrollState = rememberScrollState()
                    Box(
                        modifier = leafModifier
                            .horizontalScroll(horizontalScrollState)
                            .verticalScroll(verticalScrollState),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        Box(
                            modifier = Modifier
                                .width(showEdgesWidthDp)
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            PdfPageCard(
                                renderer = renderer,
                                pageIndex = pageIndex,
                                totalPages = pageCount,
                                renderWidthPx = renderWidthPx,
                                colorFilter = pageColorFilter,
                                showVisibleBorder = true,
                                showPageBadge = !isFullscreen,
                                fitWithinBounds = false,
                                positionedWords = reflowPages[pageIndex]?.positionedWords.orEmpty(),
                                onCopyText = onCopyText,
                                onShareText = onShareText,
                                onAskGemini = onAskGemini,
                                onFallbackLongPress = onLongPressPage
                            )
                        }
                    }
                } else {
                    Box(
                        modifier = leafModifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        PdfPageCard(
                            renderer = renderer,
                            pageIndex = pageIndex,
                            totalPages = pageCount,
                            renderWidthPx = renderWidthPx,
                            colorFilter = pageColorFilter,
                            showVisibleBorder = false,
                            showPageBadge = !isFullscreen,
                            fitWithinBounds = true,
                            positionedWords = reflowPages[pageIndex]?.positionedWords.orEmpty(),
                            onCopyText = onCopyText,
                            onShareText = onShareText,
                            onAskGemini = onAskGemini,
                            onFallbackLongPress = onLongPressPage
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PdfPageCard(
    renderer: PdfPageRenderer,
    pageIndex: Int,
    totalPages: Int,
    renderWidthPx: Int,
    colorFilter: ColorFilter?,
    showVisibleBorder: Boolean,
    showPageBadge: Boolean,
    fitWithinBounds: Boolean = false,
    positionedWords: List<PositionedWord> = emptyList(),
    onCopyText: (String) -> Unit = {},
    onShareText: (String) -> Unit = {},
    onAskGemini: (String) -> Unit = {},
    onFallbackLongPress: () -> Unit = {}
) {
    val extra = LocalDulosColors.current
    var aspectRatio by remember(pageIndex) { mutableFloatStateOf(0.707f) }
    var bitmap by remember(pageIndex, renderWidthPx) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(renderer, pageIndex, renderWidthPx) {
        aspectRatio = renderer.getPageAspectRatio(pageIndex)
        bitmap = renderer.renderPage(pageIndex, renderWidthPx)
    }

    val safeRatio = aspectRatio.coerceIn(0.45f, 1.85f)
    val cardModifier = if (fitWithinBounds) {
        // Fit strictly inside both available width AND height so Book Flip never overflows
        // over the top toolbar or gets cut off behind the bottom bar.
        Modifier.aspectRatio(safeRatio, matchHeightConstraintsFirst = false)
    } else {
        Modifier
            .fillMaxWidth()
            .aspectRatio(safeRatio)
    }

    Surface(
        modifier = cardModifier,
        shape = RoundedCornerShape(6.dp),
        color = extra.paperBackground,
        border = if (showVisibleBorder) BorderStroke(1.5.dp, extra.accent.copy(alpha = 0.45f)) else null,
        shadowElevation = 3.dp
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            val bmp = bitmap
            if (bmp != null && !bmp.isRecycled) {
                Image(
                    bitmap = bmp.asImageBitmap(),
                    contentDescription = "Página ${pageIndex + 1} de $totalPages",
                    contentScale = ContentScale.Fit,
                    colorFilter = colorFilter,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(extra.cardSurface),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(
                        color = extra.accent,
                        strokeWidth = 2.dp
                    )
                }
            }

            // Direct on-page manual text selection overlay (teardrop handles + native floating pill)
            ClassicTextSelectionOverlay(
                pageIndex = pageIndex,
                words = positionedWords,
                accentColor = extra.accent,
                onCopyText = onCopyText,
                onShareText = onShareText,
                onAskGemini = onAskGemini,
                onFallbackLongPress = onFallbackLongPress
            )

            if (showPageBadge) {
                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(6.dp),
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(8.dp)
                ) {
                    Text(
                        text = "${pageIndex + 1}",
                        color = Color.White,
                        fontSize = 11.sp,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun ClassicTextSelectionOverlay(
    pageIndex: Int,
    words: List<PositionedWord>,
    accentColor: Color,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onAskGemini: (String) -> Unit,
    onFallbackLongPress: () -> Unit
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val selectionController = rememberClassicSelectionController()

    var selectionStart by remember(pageIndex) { mutableStateOf<Int?>(null) }
    var selectionEnd by remember(pageIndex) { mutableStateOf<Int?>(null) }
    var layoutCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val handleRadiusPx = with(density) { 9.dp.toPx() }
    val handleTouchRadiusPx = with(density) { 36.dp.toPx() }

    fun clearSelection() {
        selectionStart = null
        selectionEnd = null
        selectionController.hide()
    }

    LaunchedEffect(pageIndex, words) {
        if (words.isEmpty()) {
            clearSelection()
        }
    }

    LaunchedEffect(selectionStart, selectionEnd, words, layoutCoords) {
        val start = selectionStart
        val end = selectionEnd
        val coords = layoutCoords
        if (start == null || end == null || words.isEmpty() || coords == null || !coords.isAttached) {
            selectionController.hide()
            return@LaunchedEffect
        }
        val lo = min(start, end).coerceIn(0, words.lastIndex)
        val hi = max(start, end).coerceIn(0, words.lastIndex)
        val selectedWords = words.subList(lo, hi + 1)
        val selectedText = buildSelectedWordsText(selectedWords)
        if (selectedText.isBlank()) {
            selectionController.hide()
            return@LaunchedEffect
        }

        val pageW = coords.size.width.toFloat().coerceAtLeast(1f)
        val pageH = coords.size.height.toFloat().coerceAtLeast(1f)
        val minX = selectedWords.minOf { it.left } * pageW
        val minY = selectedWords.minOf { it.top } * pageH
        val maxX = selectedWords.maxOf { it.right } * pageW
        val maxY = selectedWords.maxOf { it.bottom } * pageH

        val topLeftWindow = coords.localToWindow(Offset(minX, minY))
        val bottomRightWindow = coords.localToWindow(Offset(maxX, maxY))
        val anchorRect = Rect(
            left = min(topLeftWindow.x, bottomRightWindow.x),
            top = min(topLeftWindow.y, bottomRightWindow.y),
            right = max(topLeftWindow.x, bottomRightWindow.x),
            bottom = max(topLeftWindow.y, bottomRightWindow.y)
        )

        selectionController.show(
            rect = anchorRect,
            onCopy = {
                onCopyText(selectedText)
                clearSelection()
            },
            onShare = {
                onShareText(selectedText)
                clearSelection()
            },
            onGemini = {
                clearSelection()
                onAskGemini(selectedText)
            },
            onSelectAll = {
                selectionStart = 0
                selectionEnd = words.lastIndex
            }
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onGloballyPositioned { layoutCoords = it }
            // 1. Handle dragging and tap-to-clear when selection is active
            .pointerInput(words, selectionStart, selectionEnd) {
                val start = selectionStart
                val end = selectionEnd
                if (start == null || end == null || words.isEmpty()) return@pointerInput

                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    val lo = min(start, end).coerceIn(0, words.lastIndex)
                    val hi = max(start, end).coerceIn(0, words.lastIndex)
                    val w = size.width.toFloat().coerceAtLeast(1f)
                    val h = size.height.toFloat().coerceAtLeast(1f)

                    val startHandleCenter = Offset(
                        x = words[lo].left * w - handleRadiusPx * 0.6f,
                        y = words[lo].bottom * h + handleRadiusPx * 1.15f
                    )
                    val endHandleCenter = Offset(
                        x = words[hi].right * w + handleRadiusPx * 0.6f,
                        y = words[hi].bottom * h + handleRadiusPx * 1.15f
                    )

                    val distStart = hypot(down.position.x - startHandleCenter.x, down.position.y - startHandleCenter.y)
                    val distEnd = hypot(down.position.x - endHandleCenter.x, down.position.y - endHandleCenter.y)

                    val draggingStart = distStart <= handleTouchRadiusPx && distStart <= distEnd
                    val draggingEnd = !draggingStart && distEnd <= handleTouchRadiusPx

                    if (draggingStart || draggingEnd) {
                        down.consume()
                        var anchorStart = lo
                        var anchorEnd = hi
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (change.pressed) {
                                change.consume()
                                // Bias Y slightly above finger so handle doesn't obscure the line being selected
                                val targetPos = Offset(change.position.x, change.position.y - handleRadiusPx * 1.4f)
                                val nearest = findNearestWordIndex(words, targetPos, size)
                                if (draggingStart) {
                                    anchorStart = nearest
                                } else {
                                    anchorEnd = nearest
                                }
                                selectionStart = anchorStart
                                selectionEnd = anchorEnd
                            }
                        } while (event.changes.any { it.pressed })
                    } else {
                        // Track if it's a clean tap outside handles -> dismiss selection
                        var moved = false
                        do {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull() ?: break
                            if (hypot(change.position.x - down.position.x, change.position.y - down.position.y) > 18f) {
                                moved = true
                            }
                        } while (event.changes.any { it.pressed })
                        if (!moved) {
                            clearSelection()
                        }
                    }
                }
            }
            // 2. Long-press directly on any word on the Classic PDF page (+ optional immediate drag)
            .pointerInput(words) {
                detectDragGesturesAfterLongPress(
                    onDragStart = { startOffset ->
                        if (words.isEmpty()) {
                            onFallbackLongPress()
                        } else {
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                            val idx = findNearestWordIndex(words, startOffset, size)
                            selectionStart = idx
                            selectionEnd = idx
                        }
                    },
                    onDrag = { change, _ ->
                        if (selectionStart != null && words.isNotEmpty()) {
                            change.consume()
                            selectionEnd = findNearestWordIndex(words, change.position, size)
                        }
                    }
                )
            }
    ) {
        val start = selectionStart
        val end = selectionEnd
        if (start != null && end != null && words.isNotEmpty()) {
            val lo = min(start, end).coerceIn(0, words.lastIndex)
            val hi = max(start, end).coerceIn(0, words.lastIndex)
            val selectedWords = words.subList(lo, hi + 1)

            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height

                // Draw smooth per-line highlight bars
                val byLine = selectedWords.groupBy { it.lineIndex }
                val highlightColor = accentColor.copy(alpha = 0.28f)
                byLine.values.forEach { lineWords ->
                    val left = lineWords.minOf { it.left } * w
                    val right = lineWords.maxOf { it.right } * w
                    val top = lineWords.minOf { it.top } * h
                    val bottom = lineWords.maxOf { it.bottom } * h
                    drawRoundRect(
                        color = highlightColor,
                        topLeft = Offset(left, top),
                        size = Size((right - left).coerceAtLeast(4f), (bottom - top).coerceAtLeast(8f)),
                        cornerRadius = CornerRadius(4f, 4f)
                    )
                }

                // Draw native-style left teardrop handle at start of selection
                val firstWord = words[lo]
                drawTeardropHandle(
                    tip = Offset(firstWord.left * w, firstWord.bottom * h),
                    radius = handleRadiusPx,
                    pointRight = true,
                    color = accentColor
                )

                // Draw native-style right teardrop handle at end of selection
                val lastWord = words[hi]
                drawTeardropHandle(
                    tip = Offset(lastWord.right * w, lastWord.bottom * h),
                    radius = handleRadiusPx,
                    pointRight = false,
                    color = accentColor
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawTeardropHandle(
    tip: Offset,
    radius: Float,
    pointRight: Boolean,
    color: Color
) {
    val cx = if (pointRight) tip.x - radius * 0.72f else tip.x + radius * 0.72f
    val cy = tip.y + radius * 1.05f
    val path = Path().apply {
        moveTo(tip.x, tip.y)
        if (pointRight) {
            lineTo(cx + radius, cy)
            lineTo(cx, cy - radius)
        } else {
            lineTo(cx - radius, cy)
            lineTo(cx, cy - radius)
        }
        close()
    }
    drawPath(path = path, color = color)
    drawCircle(color = color, radius = radius, center = Offset(cx, cy))
}

private fun findNearestWordIndex(
    words: List<PositionedWord>,
    offset: Offset,
    size: IntSize
): Int {
    val nx = (offset.x / size.width.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)
    val ny = (offset.y / size.height.toFloat().coerceAtLeast(1f)).coerceIn(0f, 1f)

    // First check exact containment
    words.forEachIndexed { idx, w ->
        if (nx in w.left..w.right && ny in w.top..w.bottom) return idx
    }

    // Otherwise nearest word weighted slightly more vertically so line selection feels accurate
    var bestIdx = 0
    var bestDist = Float.MAX_VALUE
    words.forEachIndexed { idx, w ->
        val cx = (w.left + w.right) * 0.5f
        val cy = (w.top + w.bottom) * 0.5f
        val dx = nx - cx
        val dy = (ny - cy) * 2.4f
        val dist = dx * dx + dy * dy
        if (dist < bestDist) {
            bestDist = dist
            bestIdx = idx
        }
    }
    return bestIdx
}

private fun buildSelectedWordsText(words: List<PositionedWord>): String {
    if (words.isEmpty()) return ""
    val sb = StringBuilder()
    var prevLine = words.first().lineIndex
    words.forEachIndexed { idx, w ->
        if (idx > 0) {
            sb.append(if (w.lineIndex == prevLine) " " else "\n")
        }
        sb.append(w.text)
        prevLine = w.lineIndex
    }
    return sb.toString().trim()
}

private fun classicBackdropColor(theme: ReadingTheme): Color = when (theme) {
    ReadingTheme.LIGHT -> Color(0xFFE6E3DC)
    ReadingTheme.SEPIA -> Color(0xFFE4D6BC)
    ReadingTheme.DARK -> Color(0xFF0A0A0D)
}

internal fun buildPageColorFilter(theme: ReadingTheme): ColorFilter? {
    return when (theme) {
        ReadingTheme.LIGHT -> null
        ReadingTheme.SEPIA -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.886f, 0f, 0f, 0f, 18f,
                    0f, 0.878f, 0f, 0f, 12f,
                    0f, 0f, 0.831f, 0f, 4f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ReadingTheme.DARK -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.839f, 0f, 0f, 0f, 232f,
                    0f, -0.820f, 0f, 0f, 227f,
                    0f, 0f, -0.773f, 0f, 218f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
}
