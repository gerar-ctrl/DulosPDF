package com.dulos.pdf.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.dulos.pdf.model.ReadingTheme

data class DulosExtraColors(
    val paperBackground: Color,
    val cardSurface: Color,
    val readerText: Color,
    val readerSecondaryText: Color,
    val accent: Color,
    val accentContainer: Color,
    val onAccentContainer: Color,
    val subtleBorder: Color,
    val toolbarSurface: Color,
    val isDark: Boolean
)

private val LightExtra = DulosExtraColors(
    paperBackground = Color(0xFFFAF9F6),
    cardSurface = Color(0xFFFFFFFF),
    readerText = Color(0xFF1C1B1F),
    readerSecondaryText = Color(0xFF5D5955),
    accent = Color(0xFFB8292F),
    accentContainer = Color(0xFFFBE6E7),
    onAccentContainer = Color(0xFF7A1519),
    subtleBorder = Color(0xFFE5E0D8),
    toolbarSurface = Color(0xFFFFFFFF),
    isDark = false
)

private val SepiaExtra = DulosExtraColors(
    paperBackground = Color(0xFFF4ECD8),
    cardSurface = Color(0xFFEDE2C7),
    readerText = Color(0xFF3A2A18),
    readerSecondaryText = Color(0xFF6B563E),
    accent = Color(0xFF9E3A2B),
    accentContainer = Color(0xFFE8D3BA),
    onAccentContainer = Color(0xFF5E1E14),
    subtleBorder = Color(0xFFD9CAAE),
    toolbarSurface = Color(0xFFECE0C4),
    isDark = false
)

private val DarkExtra = DulosExtraColors(
    paperBackground = Color(0xFF121215),
    cardSurface = Color(0xFF1C1C22),
    readerText = Color(0xFFE8E3DA),
    readerSecondaryText = Color(0xFFA5A099),
    accent = Color(0xFFE25A5F),
    accentContainer = Color(0xFF421B1D),
    onAccentContainer = Color(0xFFFFD5D6),
    subtleBorder = Color(0xFF2E2E36),
    toolbarSurface = Color(0xFF19191F),
    isDark = true
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFFB8292F),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFFBE6E7),
    onPrimaryContainer = Color(0xFF7A1519),
    secondary = Color(0xFF4A5568),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFECEFF3),
    onSecondaryContainer = Color(0xFF1F2937),
    background = Color(0xFFFAF9F6),
    onBackground = Color(0xFF1C1B1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B1F),
    surfaceVariant = Color(0xFFF1EDE6),
    onSurfaceVariant = Color(0xFF5D5955),
    outline = Color(0xFFD5CFC5),
    outlineVariant = Color(0xFFE8E3DB)
)

private val SepiaScheme = lightColorScheme(
    primary = Color(0xFF9E3A2B),
    onPrimary = Color(0xFFFFFBF4),
    primaryContainer = Color(0xFFE8D3BA),
    onPrimaryContainer = Color(0xFF5E1E14),
    secondary = Color(0xFF6B563E),
    onSecondary = Color(0xFFFFFBF4),
    secondaryContainer = Color(0xFFE4D6BC),
    onSecondaryContainer = Color(0xFF3A2A18),
    background = Color(0xFFF4ECD8),
    onBackground = Color(0xFF3A2A18),
    surface = Color(0xFFEDE2C7),
    onSurface = Color(0xFF3A2A18),
    surfaceVariant = Color(0xFFE5D7B8),
    onSurfaceVariant = Color(0xFF6B563E),
    outline = Color(0xFFCBB99A),
    outlineVariant = Color(0xFFDCCCAE)
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFE25A5F),
    onPrimary = Color(0xFF2B0608),
    primaryContainer = Color(0xFF421B1D),
    onPrimaryContainer = Color(0xFFFFD5D6),
    secondary = Color(0xFFB5BDCB),
    onSecondary = Color(0xFF1E2430),
    secondaryContainer = Color(0xFF272B35),
    onSecondaryContainer = Color(0xFFE2E7F0),
    background = Color(0xFF121215),
    onBackground = Color(0xFFE8E3DA),
    surface = Color(0xFF1C1C22),
    onSurface = Color(0xFFE8E3DA),
    surfaceVariant = Color(0xFF25252D),
    onSurfaceVariant = Color(0xFFA5A099),
    outline = Color(0xFF43434E),
    outlineVariant = Color(0xFF2E2E36)
)

val LocalDulosColors = staticCompositionLocalOf { LightExtra }

@Composable
fun DulosTheme(
    readingTheme: ReadingTheme = ReadingTheme.LIGHT,
    content: @Composable () -> Unit
) {
    val colorScheme = when (readingTheme) {
        ReadingTheme.LIGHT -> LightScheme
        ReadingTheme.SEPIA -> SepiaScheme
        ReadingTheme.DARK -> DarkScheme
    }
    val extraColors = when (readingTheme) {
        ReadingTheme.LIGHT -> LightExtra
        ReadingTheme.SEPIA -> SepiaExtra
        ReadingTheme.DARK -> DarkExtra
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !extraColors.isDark
                controller.isAppearanceLightNavigationBars = !extraColors.isDark
            }
        }
    }

    CompositionLocalProvider(LocalDulosColors provides extraColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            content = content
        )
    }
}
