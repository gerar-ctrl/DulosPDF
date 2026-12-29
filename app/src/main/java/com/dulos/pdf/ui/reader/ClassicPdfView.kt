package com.dulos.pdf.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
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
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dulos.pdf.engine.PdfPageRenderer
import com.dulos.pdf.model.ClassicScrollMode
import com.dulos.pdf.model.PageFitMode
import com.dulos.pdf.model.ReadingTheme
import com.dulos.pdf.ui.theme.LocalDulosColors
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

/**
 * Classic faithful PDF viewer powered by Android's native [PdfRenderer].
 * - Zero overlap with top/bottom toolbars.
 * - Supports CONTINUOUS ("Deslizar hacia abajo") and BOOK_FLIP ("Hojear como libro" with 3D page-turn + tap zones).
 * - Supports FIT_SCREEN (fits cleanly inside phone width) and SHOW_EDGES
 *   (expanded canvas with visible borders and horizontal scroll to inspect edges/margins outside screen).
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
    onVisiblePageChanged: (Int) -> Unit,
    onToggleFullscreen: () -> Unit,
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
                    onLongPress = {
                        onLongPressPage()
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
                            showPageBadge = !isFullscreen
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
                                fitWithinBounds = false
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
                            fitWithinBounds = true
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
    fitWithinBounds: Boolean = false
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
