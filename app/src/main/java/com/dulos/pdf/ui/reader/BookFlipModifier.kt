package com.dulos.pdf.ui.reader

import androidx.compose.foundation.pager.PagerState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.zIndex
import kotlin.math.abs

/**
 * Applies a realistic 3D book page-turn ("hojear como un libro") visual effect
 * to a [HorizontalPager] page:
 * - The turning page lifts and rotates around the left book spine (TransformOrigin(0f, 0.5f))
 *   with realistic perspective cameraDistance.
 * - The upcoming page sits flat underneath with a subtle dynamic spine shadow that fades out
 *   as the page opens flat.
 */
fun Modifier.bookPageFlipTransition(
    pagerState: PagerState,
    page: Int
): Modifier {
    val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
        .coerceIn(-1.2f, 1.2f)

    return this
        // Keep the turning page (offset >= 0) layered ABOVE the page being revealed underneath
        .zIndex(if (pageOffset >= 0f) 1f - abs(pageOffset) else -abs(pageOffset))
        .graphicsLayer {
            cameraDistance = 24f * density

            when {
                // Current page turning away to the left (0 -> +1)
                pageOffset >= 0f && pageOffset <= 1f -> {
                    // Counteract HorizontalPager's default horizontal slide so page pivots on spine
                    translationX = size.width * pageOffset
                    transformOrigin = TransformOrigin(0f, 0.5f)
                    rotationY = -105f * pageOffset
                    alpha = (1f - (pageOffset - 0.72f).coerceAtLeast(0f) / 0.28f).coerceIn(0f, 1f)
                }

                // Next page waiting flat underneath (-1 -> 0) and gently settling into place
                pageOffset < 0f && pageOffset >= -1f -> {
                    translationX = size.width * pageOffset
                    val scale = 0.97f + (0.03f * (1f - abs(pageOffset)))
                    scaleX = scale
                    scaleY = scale
                    alpha = 1f
                }

                else -> {
                    alpha = 0f
                }
            }
        }
        .drawWithContent {
            drawContent()

            val absOffset = abs(pageOffset)
            if (pageOffset > 0.01f && pageOffset < 0.99f) {
                // Subtle page curl highlight & cast shadow on the turning leaf
                val curlShadowAlpha = (absOffset * 0.28f).coerceIn(0f, 0.28f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = curlShadowAlpha * 0.45f),
                            Color.Transparent,
                            Color.Black.copy(alpha = curlShadowAlpha)
                        )
                    )
                )
            } else if (pageOffset < -0.01f && pageOffset > -0.99f) {
                // Dynamic shadow cast by the turning page onto the next page underneath
                val underShadowAlpha = (absOffset * 0.34f).coerceIn(0f, 0.34f)
                drawRect(
                    brush = Brush.horizontalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = underShadowAlpha),
                            Color.Black.copy(alpha = underShadowAlpha * 0.35f),
                            Color.Transparent
                        ),
                        startX = 0f,
                        endX = size.width * 0.65f
                    )
                )
            }

            // Subtle book spine crease on the left edge for book feel
            drawRect(
                brush = Brush.horizontalGradient(
                    colors = listOf(
                        Color.Black.copy(alpha = 0.09f),
                        Color.Transparent
                    ),
                    startX = 0f,
                    endX = 14f * density
                )
            )
        }
}
