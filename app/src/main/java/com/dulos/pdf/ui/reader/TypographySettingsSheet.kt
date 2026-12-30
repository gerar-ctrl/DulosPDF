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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatAlignLeft
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FitScreen
import androidx.compose.material.icons.rounded.FormatAlignJustify
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.dulos.pdf.model.ClassicScrollMode
import com.dulos.pdf.model.DocumentReadingState
import com.dulos.pdf.model.PageFitMode
import com.dulos.pdf.model.ReadingTheme
import com.dulos.pdf.model.TextAlignmentMode
import com.dulos.pdf.ui.theme.LocalDulosColors
import com.dulos.pdf.ui.theme.ReadingFonts
import kotlin.math.roundToInt

/**
 * Rich bottom sheet for configuring presentation (Fullscreen text-only, Show Edges vs Fit Screen),
 * typography (A-/A+ 12-36sp, 9 offline fonts, line spacing, margins, alignment),
 * Light/Sepia/Dark theme, independent local brightness, and Classic scroll mode.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TypographySettingsSheet(
    state: ReaderUiState,
    onDismiss: () -> Unit,
    onEnterFullscreen: () -> Unit,
    onPageFitModeChange: (PageFitMode) -> Unit,
    onDecreaseFont: () -> Unit,
    onIncreaseFont: () -> Unit,
    onFontSizeChange: (Float) -> Unit,
    onFontSelected: (String) -> Unit,
    onLineHeightChange: (Float) -> Unit,
    onMarginChange: (Int) -> Unit,
    onAlignmentChange: (TextAlignmentMode) -> Unit,
    onThemeSelected: (ReadingTheme) -> Unit,
    onBrightnessChange: (Float?) -> Unit,
    onClassicScrollModeChange: (ClassicScrollMode) -> Unit
) {
    val extra = LocalDulosColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extra.cardSurface,
        contentColor = extra.readerText
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Pinned header with explicit Back Arrow to return to the main reading interface
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver a la lectura",
                        tint = extra.readerText
                    )
                }
                Text(
                    text = "Configuración de lectura",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = extra.readerText,
                    modifier = Modifier.weight(1f)
                )
            }
            HorizontalDivider(color = extra.subtleBorder)

            // Pinned live text preview so the user sees font, size, spacing, margins, alignment, and theme changes in real time
            LiveTextPreviewCard(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            )
            HorizontalDivider(color = extra.subtleBorder)

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // 0. Presentation mode: Fullscreen (Text-Only) & Fit vs Show Edges
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Presentación de lectura",
                    style = MaterialTheme.typography.labelLarge,
                    color = extra.readerSecondaryText
                )

                Button(
                    onClick = {
                        onDismiss()
                        onEnterFullscreen()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extra.accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Rounded.Fullscreen, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pantalla completa (solo texto, sin barras)")
                }

                Text(
                    text = "Forma de pasar páginas",
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.readerSecondaryText
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.classicScrollMode == ClassicScrollMode.CONTINUOUS,
                        onClick = { onClassicScrollModeChange(ClassicScrollMode.CONTINUOUS) },
                        label = { Text("Deslizar abajo") },
                        leadingIcon = {
                            Icon(Icons.Rounded.SwapVert, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = state.classicScrollMode == ClassicScrollMode.BOOK_FLIP,
                        onClick = { onClassicScrollModeChange(ClassicScrollMode.BOOK_FLIP) },
                        label = { Text("Hojear libro") },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Rounded.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = if (state.classicScrollMode == ClassicScrollMode.BOOK_FLIP) {
                        "Desliza de lado a lado (o toca los bordes) para pasar las hojas con efecto de libro."
                    } else {
                        "Desliza hacia abajo de forma continua para leer."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.readerSecondaryText
                )

                Text(
                    text = "Bordes y contenido ancho",
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.readerSecondaryText
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = state.pageFitMode == PageFitMode.FIT_SCREEN,
                        onClick = { onPageFitModeChange(PageFitMode.FIT_SCREEN) },
                        label = { Text("Ajustar a pantalla") },
                        leadingIcon = {
                            Icon(Icons.Rounded.FitScreen, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = state.pageFitMode == PageFitMode.SHOW_EDGES,
                        onClick = { onPageFitModeChange(PageFitMode.SHOW_EDGES) },
                        label = { Text("Mostrar bordes") },
                        leadingIcon = {
                            Icon(Icons.Rounded.AspectRatio, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = if (state.pageFitMode == PageFitMode.SHOW_EDGES) {
                        "Desliza horizontalmente para ver los bordes, tablas y márgenes que exceden el ancho de la pantalla."
                    } else {
                        "Todo el texto se adapta exactamente al ancho de tu pantalla sin desplazamiento horizontal."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.readerSecondaryText
                )
            }

            HorizontalDivider(color = extra.subtleBorder)

            // 1. Theme selector: Claro / Sepia / Oscuro
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tema de lectura",
                    style = MaterialTheme.typography.labelLarge,
                    color = extra.readerSecondaryText
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ThemeSwatchCard(
                        label = "Claro",
                        bgColor = Color(0xFFFAF9F6),
                        fgColor = Color(0xFF1C1B1F),
                        selected = state.themeMode == ReadingTheme.LIGHT,
                        accent = extra.accent,
                        onClick = { onThemeSelected(ReadingTheme.LIGHT) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeSwatchCard(
                        label = "Sepia",
                        bgColor = Color(0xFFF4ECD8),
                        fgColor = Color(0xFF3A2A18),
                        selected = state.themeMode == ReadingTheme.SEPIA,
                        accent = extra.accent,
                        onClick = { onThemeSelected(ReadingTheme.SEPIA) },
                        modifier = Modifier.weight(1f)
                    )
                    ThemeSwatchCard(
                        label = "Oscuro",
                        bgColor = Color(0xFF141418),
                        fgColor = Color(0xFFE8E3DA),
                        selected = state.themeMode == ReadingTheme.DARK,
                        accent = extra.accent,
                        onClick = { onThemeSelected(ReadingTheme.DARK) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }

            HorizontalDivider(color = extra.subtleBorder)

            // 2. Font size controls (A- / A+ + 12sp..36sp slider)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Tamaño de fuente (Modo Lectura)",
                        style = MaterialTheme.typography.labelLarge,
                        color = extra.readerSecondaryText
                    )
                    Text(
                        text = "${state.fontSizeSp.roundToInt()} sp",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = extra.accent
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDecreaseFont,
                        enabled = state.fontSizeSp > DocumentReadingState.MIN_FONT_SIZE_SP,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("A-", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    }

                    Slider(
                        value = state.fontSizeSp,
                        onValueChange = { onFontSizeChange(it.roundToInt().toFloat()) },
                        valueRange = DocumentReadingState.MIN_FONT_SIZE_SP..DocumentReadingState.MAX_FONT_SIZE_SP,
                        steps = 23,
                        colors = SliderDefaults.colors(
                            thumbColor = extra.accent,
                            activeTrackColor = extra.accent
                        ),
                        modifier = Modifier.weight(1f)
                    )

                    OutlinedButton(
                        onClick = onIncreaseFont,
                        enabled = state.fontSizeSp < DocumentReadingState.MAX_FONT_SIZE_SP,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        Text("A+", fontWeight = FontWeight.Bold, fontSize = 18.sp)
                    }
                }
            }

            // 3. Offline Font Selector (9 fonts)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Tipografía offline (${ReadingFonts.all.size} fuentes integradas)",
                    style = MaterialTheme.typography.labelLarge,
                    color = extra.readerSecondaryText
                )
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(ReadingFonts.all, key = { it.id }) { font ->
                        val selected = state.fontId == font.id
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) extra.accentContainer else extra.paperBackground,
                            border = BorderStroke(
                                width = if (selected) 2.dp else 1.dp,
                                color = if (selected) extra.accent else extra.subtleBorder
                            ),
                            modifier = Modifier
                                .width(138.dp)
                                .clickable { onFontSelected(font.id) }
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "Aa Bb",
                                    fontFamily = font.fontFamily,
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (selected) extra.onAccentContainer else extra.readerText
                                )
                                Text(
                                    text = font.displayName,
                                    fontFamily = font.fontFamily,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (selected) extra.onAccentContainer else extra.readerText,
                                    maxLines = 1
                                )
                                Text(
                                    text = font.category,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) extra.onAccentContainer.copy(alpha = 0.85f) else extra.readerSecondaryText,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            // 4. Line spacing & Margins & Alignment
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Interlineado",
                        style = MaterialTheme.typography.labelLarge,
                        color = extra.readerSecondaryText
                    )
                    Text(
                        text = String.format("%.2fx", state.lineHeightMultiplier),
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = extra.accent
                    )
                }
                Slider(
                    value = state.lineHeightMultiplier,
                    onValueChange = onLineHeightChange,
                    valueRange = DocumentReadingState.MIN_LINE_HEIGHT..DocumentReadingState.MAX_LINE_HEIGHT,
                    colors = SliderDefaults.colors(
                        thumbColor = extra.accent,
                        activeTrackColor = extra.accent
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Márgenes laterales",
                        style = MaterialTheme.typography.labelLarge,
                        color = extra.readerSecondaryText
                    )
                    Text(
                        text = "${state.marginDp} dp",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = extra.accent
                    )
                }
                Slider(
                    value = state.marginDp.toFloat(),
                    onValueChange = { onMarginChange(it.roundToInt()) },
                    valueRange = DocumentReadingState.MIN_MARGIN_DP.toFloat()..DocumentReadingState.MAX_MARGIN_DP.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = extra.accent,
                        activeTrackColor = extra.accent
                    )
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Alineación:",
                        style = MaterialTheme.typography.labelLarge,
                        color = extra.readerSecondaryText
                    )
                    FilterChip(
                        selected = state.textAlignment == TextAlignmentMode.START,
                        onClick = { onAlignmentChange(TextAlignmentMode.START) },
                        label = { Text("Izquierda") },
                        leadingIcon = {
                            Icon(Icons.AutoMirrored.Rounded.FormatAlignLeft, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                    FilterChip(
                        selected = state.textAlignment == TextAlignmentMode.JUSTIFY,
                        onClick = { onAlignmentChange(TextAlignmentMode.JUSTIFY) },
                        label = { Text("Justificado") },
                        leadingIcon = {
                            Icon(Icons.Rounded.FormatAlignJustify, contentDescription = null, modifier = Modifier.size(16.dp))
                        }
                    )
                }
            }

            HorizontalDivider(color = extra.subtleBorder)

            // 5. Independent local reader brightness
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (state.localBrightness == null) Icons.Rounded.BrightnessAuto else Icons.Rounded.Brightness6,
                            contentDescription = null,
                            tint = extra.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Brillo local del lector",
                            style = MaterialTheme.typography.labelLarge,
                            color = extra.readerSecondaryText
                        )
                    }
                    TextButton(onClick = { onBrightnessChange(null) }) {
                        Text(
                            text = if (state.localBrightness == null) "Sistema (Auto)" else "Restaurar sistema",
                            color = extra.accent
                        )
                    }
                }
                Slider(
                    value = state.localBrightness ?: 0.5f,
                    onValueChange = { onBrightnessChange(it) },
                    valueRange = 0.05f..1.0f,
                    colors = SliderDefaults.colors(
                        thumbColor = extra.accent,
                        activeTrackColor = extra.accent
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            }
        }
    }
}

@Composable
private fun ThemeSwatchCard(
    label: String,
    bgColor: Color,
    fgColor: Color,
    selected: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = bgColor,
        border = BorderStroke(
            width = if (selected) 2.5.dp else 1.dp,
            color = if (selected) accent else Color.Gray.copy(alpha = 0.35f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            if (selected) {
                Box(
                    modifier = Modifier
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(12.dp)
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
            }
            Text(
                text = label,
                color = fgColor,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

@Composable
private fun LiveTextPreviewCard(
    state: ReaderUiState,
    modifier: Modifier = Modifier
) {
    val extra = LocalDulosColors.current
    val fontOption = remember(state.fontId) { ReadingFonts.findById(state.fontId) }
    val previewSample = remember(state.currentPage, state.reflowPages, state.reflowContent) {
        val pageContent = state.reflowPages[state.currentPage]
            ?: state.reflowContent?.takeIf { it.pageIndex == state.currentPage }
        val extracted = pageContent?.blocks
            ?.asSequence()
            ?.map { it.text.trim() }
            ?.filter { it.length >= 24 }
            ?.take(2)
            ?.joinToString(" ")
            ?.take(240)
            ?.trim()
        if (!extracted.isNullOrBlank()) {
            extracted
        } else {
            "La lectura clara y cómoda transforma cada página en una experiencia agradable. Ajusta el tamaño, la tipografía, el interlineado y los márgenes a tu gusto."
        }
    }

    val textAlign = if (state.textAlignment == TextAlignmentMode.JUSTIFY) {
        TextAlign.Justify
    } else {
        TextAlign.Start
    }

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Vista previa en vivo",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = extra.accent
            )
            Text(
                text = "${fontOption.displayName} · ${state.fontSizeSp.roundToInt()}sp · ${String.format("%.2fx", state.lineHeightMultiplier)}",
                style = MaterialTheme.typography.labelSmall,
                color = extra.readerSecondaryText
            )
        }

        Surface(
            color = extra.paperBackground,
            shape = RoundedCornerShape(12.dp),
            border = BorderStroke(1.dp, extra.subtleBorder),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 76.dp, max = 140.dp)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = state.marginDp.dp, vertical = 10.dp)
            ) {
                Text(
                    text = previewSample,
                    fontFamily = fontOption.fontFamily,
                    fontSize = state.fontSizeSp.sp,
                    lineHeight = (state.fontSizeSp * state.lineHeightMultiplier).sp,
                    color = extra.readerText,
                    textAlign = textAlign,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}
