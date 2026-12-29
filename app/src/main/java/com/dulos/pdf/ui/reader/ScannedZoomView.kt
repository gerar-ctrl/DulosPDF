package com.dulos.pdf.ui.reader

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material.icons.rounded.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.dulos.pdf.engine.PdfPageRenderer
import com.dulos.pdf.model.ReadingTheme
import com.dulos.pdf.ui.theme.LocalDulosColors

/**
 * Fallback reading mode for scanned (image-only) PDF pages.
 * Renders at crisp high-contrast resolution with default comfortable zoom (1.35x)
 * and easy one-hand zoom/pan controls.
 */
@Composable
fun ScannedZoomView(
    renderer: PdfPageRenderer,
    pageIndex: Int,
    pageCount: Int,
    readingTheme: ReadingTheme,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onToggleBars: () -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalDulosColors.current
    val colorFilter = remember(readingTheme) { buildPageColorFilter(readingTheme) }
    var bitmap by remember(pageIndex) { mutableStateOf<Bitmap?>(null) }
    var scale by remember(pageIndex) { mutableFloatStateOf(1.35f) }
    var offset by remember(pageIndex) { mutableStateOf(Offset.Zero) }

    LaunchedEffect(renderer, pageIndex) {
        bitmap = renderer.renderPage(pageIndex, targetWidthPx = 1536)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extra.paperBackground)
            .pointerInput(pageIndex) {
                detectTapGestures(
                    onTap = { onToggleBars() },
                    onDoubleTap = {
                        if (scale > 1.8f) {
                            scale = 1.25f
                            offset = Offset.Zero
                        } else {
                            scale = 2.6f
                        }
                    }
                )
            }
            .pointerInput(pageIndex) {
                detectTransformGestures { _, pan, zoom, _ ->
                    val nextScale = (scale * zoom).coerceIn(1f, 4.5f)
                    scale = nextScale
                    val maxPanX = (size.width * (nextScale - 1f)) / 1.4f
                    val maxPanY = (size.height * (nextScale - 1f)) / 1.2f
                    offset = Offset(
                        x = (offset.x + pan.x).coerceIn(-maxPanX, maxPanX),
                        y = (offset.y + pan.y).coerceIn(-maxPanY, maxPanY)
                    )
                }
            }
    ) {
        val bmp = bitmap
        if (bmp != null && !bmp.isRecycled) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = "Zoom optimizado de página ${pageIndex + 1}",
                contentScale = ContentScale.Fit,
                colorFilter = colorFilter,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        translationX = offset.x
                        translationY = offset.y
                    }
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CircularProgressIndicator(color = extra.accent)
            }
        }

        // Floating optimized-zoom badge + quick zoom controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 86.dp, start = 16.dp, end = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                color = extra.toolbarSurface.copy(alpha = 0.94f),
                shape = RoundedCornerShape(20.dp),
                shadowElevation = 4.dp
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(
                        onClick = onPreviousPage,
                        enabled = pageIndex > 0
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Página anterior"
                        )
                    }
                    IconButton(onClick = { scale = (scale - 0.3f).coerceAtLeast(1f) }) {
                        Icon(Icons.Rounded.ZoomOut, contentDescription = "Reducir zoom")
                    }
                    Text(
                        text = "Zoom ${(scale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = extra.readerText,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                    IconButton(onClick = { scale = (scale + 0.3f).coerceAtMost(4.5f) }) {
                        Icon(Icons.Rounded.ZoomIn, contentDescription = "Aumentar zoom")
                    }
                    IconButton(
                        onClick = onNextPage,
                        enabled = pageIndex < pageCount - 1
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = "Página siguiente"
                        )
                    }
                }
            }
        }
    }
}
