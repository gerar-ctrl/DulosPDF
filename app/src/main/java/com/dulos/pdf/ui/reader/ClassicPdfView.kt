package com.dulos.pdf.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import com.dulos.pdf.model.ReadingTheme
import com.dulos.pdf.ui.theme.LocalDulosColors
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Classic faithful PDF viewer powered by Android's native [PdfRenderer].
 * Supports continuous vertical scroll or single-page horizontal swipe,
 * plus smooth pinch-to-zoom and double-tap zoom.
 */
@Composable
fun ClassicPdfView(
    renderer: PdfPageRenderer,
    pageCount: Int,
    currentPage: Int,
    pageJumpToken: Long,
    scrollMode: ClassicScrollMode,
    readingTheme: ReadingTheme,
    onVisiblePageChanged: (Int) -> Unit,
    onToggleBars: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalDulosColors.current
    val pageColorFilter = remember(readingTheme) { buildPageColorFilter(readingTheme) }

    var zoomScale by remember { mutableFloatStateOf(1f) }
    var panOffset by remember { mutableStateOf(Offset.Zero) }

    // Reset zoom when switching scroll mode or jumping pages
    LaunchedEffect(scrollMode, pageJumpToken) {
        zoomScale = 1f
        panOffset = Offset.Zero
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                if (extra.isDark) Color(0xFF0E0E11) else Color(0xFFE6E3DC)
            )
            .pointerInput(Unit) {
                detectTapGestures(
                    onTap = { onToggleBars() },
                    onDoubleTap = { tapOffset ->
                        if (zoomScale > 1.05f) {
                            zoomScale = 1f
                            panOffset = Offset.Zero
                        } else {
                            zoomScale = 2.2f
                            val centerX = size.width / 2f
                            val centerY = size.height / 2f
                            panOffset = Offset(
                                x = ((centerX - tapOffset.x) * 0.9f).coerceIn(
                                    -size.width * 0.6f,
                                    size.width * 0.6f
                                ),
                                y = ((centerY - tapOffset.y) * 0.6f).coerceIn(
                                    -size.height * 0.5f,
                                    size.height * 0.5f
                                )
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
                                val maxX = (size.width * (nextScale - 1f)) / 2f
                                val maxY = (size.height * (nextScale - 1f)) / 2f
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
        val viewportWidthPx = with(density) { maxWidth.toPx().toInt() }.coerceAtLeast(480)
        val renderWidthPx = if (zoomScale > 1.6f) {
            (viewportWidthPx * 1.45f).toInt().coerceAtMost(1600)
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
            val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)))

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

            LazyColumn(
                state = listState,
                modifier = transformModifier,
                contentPadding = PaddingValues(
                    top = 72.dp,
                    bottom = 96.dp,
                    start = 10.dp,
                    end = 10.dp
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(count = pageCount, key = { it }) { pageIndex ->
                    PdfPageCard(
                        renderer = renderer,
                        pageIndex = pageIndex,
                        totalPages = pageCount,
                        renderWidthPx = renderWidthPx,
                        colorFilter = pageColorFilter
                    )
                }
            }
        } else {
            val pagerState = rememberPagerState(
                initialPage = currentPage.coerceIn(0, (pageCount - 1).coerceAtLeast(0)),
                pageCount = { pageCount }
            )

            LaunchedEffect(pageJumpToken) {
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
                modifier = transformModifier,
                userScrollEnabled = zoomScale <= 1.05f,
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 72.dp),
                pageSpacing = 12.dp
            ) { pageIndex ->
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center
                ) {
                    PdfPageCard(
                        renderer = renderer,
                        pageIndex = pageIndex,
                        totalPages = pageCount,
                        renderWidthPx = renderWidthPx,
                        colorFilter = pageColorFilter
                    )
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
    colorFilter: ColorFilter?
) {
    val extra = LocalDulosColors.current
    var aspectRatio by remember(pageIndex) { mutableFloatStateOf(0.707f) }
    var bitmap by remember(pageIndex, renderWidthPx) { mutableStateOf<Bitmap?>(null) }

    LaunchedEffect(renderer, pageIndex, renderWidthPx) {
        aspectRatio = renderer.getPageAspectRatio(pageIndex)
        bitmap = renderer.renderPage(pageIndex, renderWidthPx)
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(aspectRatio.coerceIn(0.45f, 1.85f)),
        shape = RoundedCornerShape(6.dp),
        color = Color.White,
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

            // Subtle page badge in corner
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

internal fun buildPageColorFilter(theme: ReadingTheme): ColorFilter? {
    return when (theme) {
        ReadingTheme.LIGHT -> null
        ReadingTheme.SEPIA -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    0.96f, 0f, 0f, 0f, 0f,
                    0f, 0.91f, 0f, 0f, 0f,
                    0f, 0f, 0.80f, 0f, 0f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
        ReadingTheme.DARK -> ColorFilter.colorMatrix(
            ColorMatrix(
                floatArrayOf(
                    -0.88f, 0f, 0f, 0f, 232f,
                    0f, -0.88f, 0f, 0f, 228f,
                    0f, 0f, -0.88f, 0f, 220f,
                    0f, 0f, 0f, 1f, 0f
                )
            )
        )
    }
}
