package com.dulos.pdf.ui.reader

import android.app.Activity
import android.view.WindowManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext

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
