package com.dulos.pdf.ui.reader

import android.app.Activity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/**
 * Applies a local, reader-only screen brightness override without modifying global system settings.
 * Pass null to follow the Android system brightness.
 */
@Composable
fun ReaderBrightnessEffect(brightnessOverride: Float?) {
    val context = LocalContext.current
    DisposableEffect(brightnessOverride) {
        val window = (context as? Activity)?.window
        if (window != null) {
            val params = window.attributes
            params.screenBrightness = brightnessOverride?.coerceIn(0.05f, 1.0f)
                ?: WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
            window.attributes = params
        }
        onDispose {
            val disposeWindow = (context as? Activity)?.window
            if (disposeWindow != null) {
                val params = disposeWindow.attributes
                params.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                disposeWindow.attributes = params
            }
        }
    }
}

/**
 * Toggles true Android immersive full-screen mode (hiding status bar and navigation bar)
 * when the user activates "Pantalla completa / Solo texto", and always restores system bars on exit.
 */
@Composable
fun ImmersiveFullscreenEffect(isFullscreen: Boolean) {
    val view = LocalView.current
    DisposableEffect(isFullscreen, view) {
        val window = (view.context as? Activity)?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, view)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            if (isFullscreen) {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.show(WindowInsetsCompat.Type.systemBars())
            }
        }
        onDispose {
            val disposeWindow = (view.context as? Activity)?.window
            if (disposeWindow != null) {
                WindowCompat.getInsetsController(disposeWindow, view)
                    .show(WindowInsetsCompat.Type.systemBars())
            }
        }
    }
}
