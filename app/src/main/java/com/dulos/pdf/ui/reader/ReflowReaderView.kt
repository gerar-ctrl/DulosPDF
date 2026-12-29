package com.dulos.pdf.ui.reader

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.TextFields
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dulos.pdf.model.ReflowBlock
import com.dulos.pdf.model.ReflowBlockType
import com.dulos.pdf.model.ReflowPageContent
import com.dulos.pdf.model.TextAlignmentMode
import com.dulos.pdf.ui.theme.LocalDulosColors
import com.dulos.pdf.ui.theme.ReadingFonts

/**
 * Star feature of Dulos PDF: true offline Reflow Reading Mode.
 * Adapts extracted PDF text to the exact phone screen width (zero horizontal scroll),
 * with dynamic A-/A+ font sizing (12-36sp), 9 offline fonts, line spacing, margins,
 * paragraph copy/share actions, and scanned-page fallback.
 */
@Composable
fun ReflowReaderView(
    pageIndex: Int,
    pageCount: Int,
    content: ReflowPageContent?,
    isLoading: Boolean,
    fontSizeSp: Float,
    fontId: String,
    lineHeightMultiplier: Float,
    marginDp: Int,
    textAlignment: TextAlignmentMode,
    searchQuery: String,
    ocrEngineName: String,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onOpenTypographySheet: () -> Unit,
    onPreviousPage: () -> Unit,
    onNextPage: () -> Unit,
    onOpenScannedZoom: () -> Unit,
    onReturnToClassic: () -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val extra = LocalDulosColors.current
    val fontOption = remember(fontId) { ReadingFonts.findById(fontId) }
    val listState = rememberLazyListState()
    var focusedBlockId by remember(pageIndex) { mutableStateOf<Int?>(null) }

    LaunchedEffect(pageIndex) {
        listState.scrollToItem(0)
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(extra.paperBackground)
    ) {
        when {
            isLoading -> {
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
                            text = "Adaptando página ${pageIndex + 1} al Modo Lectura…",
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
                SelectionContainer {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(
                            top = 74.dp,
                            bottom = 104.dp,
                            start = marginDp.dp,
                            end = marginDp.dp
                        ),
                        verticalArrangement = Arrangement.spacedBy((fontSizeSp * 0.65f).dp)
                    ) {
                        // Quick A- / A+ / Typography inline header for effortless adjustment
                        item(key = "reflow_quick_bar") {
                            ReflowQuickToolbar(
                                pageNumber = pageIndex + 1,
                                totalPages = pageCount,
                                fontSizeSp = fontSizeSp,
                                fontName = fontOption.displayName,
                                onDecreaseFont = onDecreaseFont,
                                onIncreaseFont = onIncreaseFont,
                                onOpenTypographySheet = onOpenTypographySheet,
                                onCopyFullPage = { onCopyText(content.rawText) },
                                onShareFullPage = { onShareText(content.rawText) }
                            )
                        }

                        items(
                            items = content.blocks,
                            key = { "p${pageIndex}_b${it.id}" }
                        ) { block ->
                            val isSelected = focusedBlockId == block.id
                            ReflowTextBlockItem(
                                block = block,
                                fontFamily = fontOption.fontFamily,
                                fontSizeSp = fontSizeSp,
                                lineHeightMultiplier = lineHeightMultiplier,
                                textAlignment = textAlignment,
                                searchQuery = searchQuery,
                                showQuickActions = isSelected,
                                onToggleActions = {
                                    focusedBlockId = if (isSelected) null else block.id
                                },
                                onCopyParagraph = {
                                    onCopyText(block.text)
                                    focusedBlockId = null
                                },
                                onShareParagraph = {
                                    onShareText(block.text)
                                    focusedBlockId = null
                                }
                            )
                        }

                        // End-of-page navigation footer
                        item(key = "page_nav_footer") {
                            Spacer(modifier = Modifier.height(12.dp))
                            HorizontalDivider(color = extra.subtleBorder)
                            Spacer(modifier = Modifier.height(12.dp))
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
            }
        }
    }
}

@Composable
private fun ReflowQuickToolbar(
    pageNumber: Int,
    totalPages: Int,
    fontSizeSp: Float,
    fontName: String,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onOpenTypographySheet: () -> Unit,
    onCopyFullPage: () -> Unit,
    onShareFullPage: () -> Unit
) {
    val extra = LocalDulosColors.current
    Surface(
        color = extra.cardSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, extra.subtleBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Surface(
                        color = extra.accentContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable(onClick = onDecreaseFont)
                    ) {
                        Text(
                            text = "A-",
                            fontWeight = FontWeight.Bold,
                            color = extra.onAccentContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                    Text(
                        text = "${fontSizeSp.toInt()}sp",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = extra.readerText,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    Surface(
                        color = extra.accentContainer,
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.clickable(onClick = onIncreaseFont)
                    ) {
                        Text(
                            text = "A+",
                            fontWeight = FontWeight.Bold,
                            color = extra.onAccentContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }

                TextButton(
                    onClick = onOpenTypographySheet,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.TextFields,
                        contentDescription = null,
                        tint = extra.accent,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = fontName,
                        style = MaterialTheme.typography.labelMedium,
                        color = extra.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                }

                Row {
                    IconButton(
                        onClick = onCopyFullPage,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copiar página",
                            tint = extra.readerSecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onShareFullPage,
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Share,
                            contentDescription = "Compartir página",
                            tint = extra.readerSecondaryText,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
            Text(
                text = "Modo Lectura · Página $pageNumber de $totalPages · Toca cualquier párrafo para copiar o compartir",
                style = MaterialTheme.typography.labelSmall,
                color = extra.readerSecondaryText,
                modifier = Modifier.padding(top = 4.dp, start = 2.dp)
            )
        }
    }
}

@Composable
private fun ReflowTextBlockItem(
    block: ReflowBlock,
    fontFamily: FontFamily,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    textAlignment: TextAlignmentMode,
    searchQuery: String,
    showQuickActions: Boolean,
    onToggleActions: () -> Unit,
    onCopyParagraph: () -> Unit,
    onShareParagraph: () -> Unit
) {
    val extra = LocalDulosColors.current

    val effectiveSizeSp = when (block.type) {
        ReflowBlockType.HEADING_1 -> (fontSizeSp * 1.38f).coerceAtMost(42f)
        ReflowBlockType.HEADING_2 -> (fontSizeSp * 1.18f).coerceAtMost(38f)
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
        block.type == ReflowBlockType.HEADING_1 || block.type == ReflowBlockType.HEADING_2 -> TextAlign.Start
        textAlignment == TextAlignmentMode.JUSTIFY -> TextAlign.Justify
        else -> TextAlign.Start
    }

    val annotated = remember(block.text, searchQuery, extra.accentContainer) {
        buildHighlightedText(
            text = block.text,
            query = searchQuery,
            highlightBg = Color(0xFFFFE082),
            highlightText = Color(0xFF1C1B1F)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onToggleActions)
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

        if (showQuickActions) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(onClick = onCopyParagraph) {
                    Icon(
                        imageVector = Icons.Rounded.ContentCopy,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Copiar párrafo")
                }
                Spacer(modifier = Modifier.width(4.dp))
                TextButton(onClick = onShareParagraph) {
                    Icon(
                        imageVector = Icons.Rounded.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Compartir (Gemini / Notas)")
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
