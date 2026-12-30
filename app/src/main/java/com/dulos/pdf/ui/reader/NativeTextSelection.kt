package com.dulos.pdf.ui.reader

import android.graphics.Rect as AndroidRect
import android.view.ActionMode
import android.view.Menu
import android.view.MenuItem
import android.view.View
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.AnnotatedString
import com.dulos.pdf.ui.theme.LocalDulosColors
import kotlin.math.roundToInt

private enum class PendingSelectionAction {
    COPY,
    SHARE,
    GEMINI
}

private const val MENU_ID_COPY = 1
private const val MENU_ID_SHARE = 2
private const val MENU_ID_GEMINI = 3
private const val MENU_ID_SELECT_ALL = 4

/**
 * Provides native Android text selection (teardrop handles + floating ActionMode pill)
 * with Copiar, Compartir, Gemini, and Seleccionar todo directly over the selected text.
 */
@Composable
fun DulosSelectableTextScope(
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onAskGemini: (String) -> Unit,
    content: @Composable () -> Unit
) {
    val extra = LocalDulosColors.current
    val view = LocalView.current
    val baseClipboard = LocalClipboardManager.current

    val currentOnCopy by rememberUpdatedState(onCopyText)
    val currentOnShare by rememberUpdatedState(onShareText)
    val currentOnGemini by rememberUpdatedState(onAskGemini)

    val selectionColors = remember(extra.accent) {
        TextSelectionColors(
            handleColor = extra.accent,
            backgroundColor = extra.accent.copy(alpha = 0.28f)
        )
    }

    val pendingActionRef = remember { arrayOf(PendingSelectionAction.COPY) }

    val interceptingClipboard = remember(baseClipboard) {
        object : ClipboardManager {
            override fun setText(annotatedString: AnnotatedString) {
                val selected = annotatedString.text.trim()
                val action = pendingActionRef[0]
                pendingActionRef[0] = PendingSelectionAction.COPY
                when (action) {
                    PendingSelectionAction.COPY -> {
                        if (selected.isNotEmpty()) {
                            currentOnCopy(selected)
                        } else {
                            baseClipboard.setText(annotatedString)
                        }
                    }
                    PendingSelectionAction.SHARE -> {
                        if (selected.isNotEmpty()) {
                            currentOnShare(selected)
                        }
                    }
                    PendingSelectionAction.GEMINI -> {
                        if (selected.isNotEmpty()) {
                            currentOnGemini(selected)
                        }
                    }
                }
            }

            override fun getText(): AnnotatedString? = baseClipboard.getText()

            override fun hasText(): Boolean = baseClipboard.hasText()
        }
    }

    val floatingToolbar = remember(view) {
        DulosFloatingTextToolbar(
            view = view,
            setPendingAction = { action -> pendingActionRef[0] = action }
        )
    }

    DisposableEffect(floatingToolbar) {
        onDispose {
            floatingToolbar.hide()
        }
    }

    CompositionLocalProvider(
        LocalTextSelectionColors provides selectionColors,
        LocalClipboardManager provides interceptingClipboard,
        LocalTextToolbar provides floatingToolbar
    ) {
        content()
    }
}

/**
 * Custom Compose [TextToolbar] backed by Android's native [ActionMode.TYPE_FLOATING] pill.
 * Renders the standard floating bubble directly above the selected text with:
 * Copiar · Compartir · Gemini · Seleccionar todo.
 */
private class DulosFloatingTextToolbar(
    private val view: View,
    private val setPendingAction: (PendingSelectionAction) -> Unit
) : TextToolbar {

    private var actionMode: ActionMode? = null
    private var contentRect: Rect = Rect.Zero
    private var onCopyRequested: (() -> Unit)? = null
    private var onSelectAllRequested: (() -> Unit)? = null

    override val status: TextToolbarStatus
        get() = if (actionMode != null) TextToolbarStatus.Shown else TextToolbarStatus.Hidden

    override fun showMenu(
        rect: Rect,
        onCopyRequested: (() -> Unit)?,
        onPasteRequested: (() -> Unit)?,
        onCutRequested: (() -> Unit)?,
        onSelectAllRequested: (() -> Unit)?
    ) {
        this.contentRect = rect
        this.onCopyRequested = onCopyRequested
        this.onSelectAllRequested = onSelectAllRequested

        val existing = actionMode
        if (existing == null) {
            actionMode = view.startActionMode(
                FloatingCallback(),
                ActionMode.TYPE_FLOATING
            )
        } else {
            existing.invalidate()
            existing.invalidateContentRect()
        }
    }

    override fun hide() {
        actionMode?.finish()
        actionMode = null
    }

    private inner class FloatingCallback : ActionMode.Callback2() {

        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            populateMenu(menu)
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            menu?.clear()
            populateMenu(menu)
            return true
        }

        private fun populateMenu(menu: Menu?) {
            if (menu == null) return
            if (onCopyRequested != null) {
                menu.add(0, MENU_ID_COPY, 0, "Copiar")
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
                menu.add(0, MENU_ID_SHARE, 1, "Compartir")
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
                menu.add(0, MENU_ID_GEMINI, 2, "Gemini")
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
            }
            if (onSelectAllRequested != null) {
                menu.add(0, MENU_ID_SELECT_ALL, 3, "Todo")
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
            }
        }

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            return when (item?.itemId) {
                MENU_ID_COPY -> {
                    setPendingAction(PendingSelectionAction.COPY)
                    onCopyRequested?.invoke()
                    mode?.finish()
                    true
                }
                MENU_ID_SHARE -> {
                    setPendingAction(PendingSelectionAction.SHARE)
                    onCopyRequested?.invoke()
                    mode?.finish()
                    true
                }
                MENU_ID_GEMINI -> {
                    setPendingAction(PendingSelectionAction.GEMINI)
                    onCopyRequested?.invoke()
                    mode?.finish()
                    true
                }
                MENU_ID_SELECT_ALL -> {
                    onSelectAllRequested?.invoke()
                    true
                }
                else -> false
            }
        }

        override fun onDestroyActionMode(mode: ActionMode?) {
            if (actionMode === mode) {
                actionMode = null
            }
        }

        override fun onGetContentRect(mode: ActionMode?, view: View?, outRect: AndroidRect?) {
            outRect?.set(
                contentRect.left.roundToInt(),
                contentRect.top.roundToInt(),
                contentRect.right.roundToInt(),
                contentRect.bottom.roundToInt()
            )
        }
    }
}

/**
 * Controller for showing Android's native [ActionMode.TYPE_FLOATING] pill
 * (Copiar · Compartir · Gemini · Todo) directly over a Classic PDF page selection.
 */
class ClassicFloatingSelectionController(
    private val view: View
) {
    private var actionMode: ActionMode? = null
    private var contentRect: Rect = Rect.Zero
    private var onCopy: (() -> Unit)? = null
    private var onShare: (() -> Unit)? = null
    private var onGemini: (() -> Unit)? = null
    private var onSelectAll: (() -> Unit)? = null

    fun show(
        rect: Rect,
        onCopy: () -> Unit,
        onShare: () -> Unit,
        onGemini: () -> Unit,
        onSelectAll: () -> Unit
    ) {
        this.contentRect = rect
        this.onCopy = onCopy
        this.onShare = onShare
        this.onGemini = onGemini
        this.onSelectAll = onSelectAll

        val existing = actionMode
        if (existing == null) {
            actionMode = view.startActionMode(
                ClassicFloatingCallback(),
                ActionMode.TYPE_FLOATING
            )
        } else {
            existing.invalidate()
            existing.invalidateContentRect()
        }
    }

    fun hide() {
        actionMode?.finish()
        actionMode = null
    }

    private inner class ClassicFloatingCallback : ActionMode.Callback2() {
        override fun onCreateActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            populate(menu)
            return true
        }

        override fun onPrepareActionMode(mode: ActionMode?, menu: Menu?): Boolean {
            menu?.clear()
            populate(menu)
            return true
        }

        private fun populate(menu: Menu?) {
            if (menu == null) return
            menu.add(0, MENU_ID_COPY, 0, "Copiar")
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
            menu.add(0, MENU_ID_SHARE, 1, "Compartir")
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
            menu.add(0, MENU_ID_GEMINI, 2, "Gemini")
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS)
            menu.add(0, MENU_ID_SELECT_ALL, 3, "Todo")
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM)
        }

        override fun onActionItemClicked(mode: ActionMode?, item: MenuItem?): Boolean {
            return when (item?.itemId) {
                MENU_ID_COPY -> {
                    onCopy?.invoke()
                    mode?.finish()
                    true
                }
                MENU_ID_SHARE -> {
                    onShare?.invoke()
                    mode?.finish()
                    true
                }
                MENU_ID_GEMINI -> {
                    onGemini?.invoke()
                    mode?.finish()
                    true
                }
                MENU_ID_SELECT_ALL -> {
                    onSelectAll?.invoke()
                    true
                }
                else -> false
            }
        }

        override fun onDestroyActionMode(mode: ActionMode?) {
            if (actionMode === mode) {
                actionMode = null
            }
        }

        override fun onGetContentRect(mode: ActionMode?, view: View?, outRect: AndroidRect?) {
            outRect?.set(
                contentRect.left.roundToInt(),
                contentRect.top.roundToInt(),
                contentRect.right.roundToInt(),
                contentRect.bottom.roundToInt()
            )
        }
    }
}

@Composable
fun rememberClassicSelectionController(): ClassicFloatingSelectionController {
    val view = LocalView.current
    val controller = remember(view) { ClassicFloatingSelectionController(view) }
    DisposableEffect(controller) {
        onDispose { controller.hide() }
    }
    return controller
}

