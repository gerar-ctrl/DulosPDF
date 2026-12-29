package com.dulos.pdf

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dulos.pdf.model.DocumentSource
import com.dulos.pdf.model.PdfDocumentItem
import com.dulos.pdf.ui.components.AboutDulosDialog
import com.dulos.pdf.ui.components.ExitConfirmationDialog
import com.dulos.pdf.ui.library.LibraryScreen
import com.dulos.pdf.ui.library.LibraryViewModel
import com.dulos.pdf.ui.reader.ReaderScreen
import com.dulos.pdf.ui.reader.ReaderViewModel
import com.dulos.pdf.ui.theme.DulosTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow

class MainActivity : ComponentActivity() {

    private val externalPdfUri = MutableStateFlow<Uri?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        handleIncomingIntent(intent)

        setContent {
            DulosPdfRoot(
                incomingPdfUriFlow = externalPdfUri.asStateFlow(),
                onConsumeIncomingUri = { externalPdfUri.value = null },
                hasStoragePermission = { checkHasStoragePermission() },
                onOpenAllFilesPermissionSettings = { openManageAllFilesSettings() },
                onExitApp = { finish() }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent == null) return
        if (intent.action == Intent.ACTION_VIEW) {
            val uri = intent.data ?: return
            try {
                contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Temporary read URI grant from external app is still valid for the session.
            }
            externalPdfUri.value = uri
        }
    }

    private fun checkHasStoragePermission(): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            Environment.isExternalStorageManager()
        } else {
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.READ_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
        }
    }

    private fun openManageAllFilesSettings() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:$packageName")
            )
            runCatching { startActivity(intent) }.onFailure {
                startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        }
    }
}

@Composable
private fun DulosPdfRoot(
    incomingPdfUriFlow: kotlinx.coroutines.flow.StateFlow<Uri?>,
    onConsumeIncomingUri: () -> Unit,
    hasStoragePermission: () -> Boolean,
    onOpenAllFilesPermissionSettings: () -> Unit,
    onExitApp: () -> Unit
) {
    val libraryViewModel: LibraryViewModel = viewModel()
    val readerViewModel: ReaderViewModel = viewModel()

    val libraryState by libraryViewModel.uiState.collectAsStateWithLifecycle()
    val readerState by readerViewModel.uiState.collectAsStateWithLifecycle()
    val incomingUri by incomingPdfUriFlow.collectAsStateWithLifecycle()

    var activeDocument by remember { mutableStateOf<PdfDocumentItem?>(null) }
    var showExitDialog by remember { mutableStateOf(false) }
    var exitTriggeredFromReader by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var storagePermissionGranted by remember { mutableStateOf(hasStoragePermission()) }

    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current

    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
                val grantedNow = hasStoragePermission()
                if (grantedNow != storagePermissionGranted) {
                    storagePermissionGranted = grantedNow
                    libraryViewModel.refreshLibrary()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            } catch (_: SecurityException) {
                // Non-persistable URI still works for the active session
            }
            libraryViewModel.registerPickedUri(uri) { docItem ->
                activeDocument = docItem
                readerViewModel.openDocument(docItem.uriString, docItem.displayName)
            }
        }
    }

    val legacyPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        storagePermissionGranted = granted || hasStoragePermission()
        libraryViewModel.refreshLibrary()
    }

    // Handle external "Open with Dulos PDF" intents
    LaunchedEffect(incomingUri) {
        val uri = incomingUri ?: return@LaunchedEffect
        val app = context.applicationContext as DulosPdfApp
        val doc = app.repository.resolveAndRegisterDocument(uri, DocumentSource.INTENT)
        activeDocument = doc
        readerViewModel.openDocument(doc.uriString, doc.displayName)
        onConsumeIncomingUri()
    }

    val activeTheme = if (activeDocument != null) readerState.themeMode else libraryState.theme

    DulosTheme(readingTheme = activeTheme) {
        if (activeDocument == null) {
            // System Back button on Library: clear search first, then confirm before exiting
            BackHandler {
                when {
                    showAboutDialog -> showAboutDialog = false
                    showExitDialog -> showExitDialog = false
                    libraryState.searchQuery.isNotEmpty() -> libraryViewModel.updateSearchQuery("")
                    else -> {
                        exitTriggeredFromReader = false
                        showExitDialog = true
                    }
                }
            }

            LibraryScreen(
                state = libraryState,
                thumbnailCache = libraryViewModel.thumbnailCache,
                hasStoragePermission = storagePermissionGranted,
                onRequestStoragePermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        onOpenAllFilesPermissionSettings()
                    } else {
                        legacyPermissionLauncher.launch(Manifest.permission.READ_EXTERNAL_STORAGE)
                    }
                },
                onTabSelected = libraryViewModel::selectTab,
                onSearchQueryChange = libraryViewModel::updateSearchQuery,
                onRefresh = {
                    storagePermissionGranted = hasStoragePermission()
                    libraryViewModel.refreshLibrary()
                },
                onOpenDocument = { doc ->
                    activeDocument = doc
                    readerViewModel.openDocument(doc.uriString, doc.displayName)
                },
                onPickPdfFromDevice = {
                    openDocumentLauncher.launch(arrayOf("application/pdf"))
                },
                onToggleFavorite = libraryViewModel::toggleFavorite,
                onRemoveFromRecents = libraryViewModel::removeFromRecents,
                onPageCountResolved = libraryViewModel::updateCachedPageCount,
                onCycleTheme = libraryViewModel::cycleTheme,
                onShowAbout = { showAboutDialog = true },
                onRequestExit = {
                    exitTriggeredFromReader = false
                    showExitDialog = true
                }
            )
        } else {
            ReaderScreen(
                state = readerState,
                renderer = readerViewModel.pageRenderer,
                onBackToLibrary = {
                    readerViewModel.closeDocument()
                    activeDocument = null
                    libraryViewModel.refreshLibrary()
                },
                onRequestTopRightClose = {
                    exitTriggeredFromReader = true
                    showExitDialog = true
                },
                onVisiblePageChanged = readerViewModel::onVisiblePageChanged,
                onJumpToPage = readerViewModel::jumpToPage,
                onToggleReflowMode = readerViewModel::toggleReflowMode,
                onToggleFullscreen = readerViewModel::toggleFullscreen,
                onSetFullscreen = readerViewModel::setFullscreen,
                onPageFitModeChange = readerViewModel::setPageFitMode,
                onTogglePageFitMode = readerViewModel::togglePageFitMode,
                onOpenScannedZoom = readerViewModel::openScannedZoomMode,
                onReturnToClassic = readerViewModel::returnToClassicMode,
                onDecreaseFont = readerViewModel::decreaseFontSize,
                onIncreaseFont = readerViewModel::increaseFontSize,
                onFontSizeChange = readerViewModel::setFontSize,
                onFontSelected = readerViewModel::setFontId,
                onLineHeightChange = readerViewModel::setLineHeightMultiplier,
                onMarginChange = readerViewModel::setMarginDp,
                onAlignmentChange = readerViewModel::setTextAlignment,
                onThemeSelected = readerViewModel::setTheme,
                onBrightnessChange = readerViewModel::setLocalBrightness,
                onClassicScrollModeChange = readerViewModel::setClassicScrollMode,
                onToggleClassicScrollMode = readerViewModel::toggleClassicScrollMode,
                onToggleBookmark = readerViewModel::toggleBookmarkForCurrentPage,
                onLoadToc = readerViewModel::loadTocIfNeeded,
                onEnsurePageTextLoaded = { readerViewModel.ensurePageTextLoaded() },
                onSearchQueryChange = readerViewModel::searchInDocument,
                onSelectSearchMatch = readerViewModel::selectSearchMatch,
                onClearSearch = readerViewModel::clearSearch
            )
        }

        if (showExitDialog) {
            ExitConfirmationDialog(
                showReturnToLibraryOption = exitTriggeredFromReader && activeDocument != null,
                onDismiss = { showExitDialog = false },
                onReturnToLibrary = {
                    showExitDialog = false
                    readerViewModel.closeDocument()
                    activeDocument = null
                    libraryViewModel.refreshLibrary()
                },
                onConfirmExitApp = {
                    showExitDialog = false
                    readerViewModel.closeDocument()
                    onExitApp()
                }
            )
        }

        if (showAboutDialog) {
            AboutDulosDialog(
                onDismiss = { showAboutDialog = false }
            )
        }
    }
}
