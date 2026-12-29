package com.dulos.pdf.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoStories
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PictureAsPdf
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dulos.pdf.engine.ThumbnailCache
import com.dulos.pdf.model.PdfDocumentItem
import com.dulos.pdf.model.ReadingTheme
import com.dulos.pdf.ui.theme.LocalDulosColors
import com.dulos.pdf.ui.util.Formatters

@Composable
fun LibraryScreen(
    state: LibraryUiState,
    thumbnailCache: ThumbnailCache,
    hasStoragePermission: Boolean,
    onRequestStoragePermission: () -> Unit,
    onTabSelected: (LibraryTab) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onRefresh: () -> Unit,
    onOpenDocument: (PdfDocumentItem) -> Unit,
    onPickPdfFromDevice: () -> Unit,
    onToggleFavorite: (PdfDocumentItem) -> Unit,
    onRemoveFromRecents: (PdfDocumentItem) -> Unit,
    onPageCountResolved: (String, Int) -> Unit,
    onCycleTheme: () -> Unit,
    onShowAbout: () -> Unit,
    onRequestExit: () -> Unit
) {
    val extra = LocalDulosColors.current

    Scaffold(
        containerColor = extra.paperBackground,
        topBar = {
            LibraryTopBar(
                theme = state.theme,
                isScanning = state.isScanning,
                onRefresh = onRefresh,
                onCycleTheme = onCycleTheme,
                onShowAbout = onShowAbout,
                onRequestExit = onRequestExit
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onPickPdfFromDevice,
                containerColor = extra.accent,
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(
                    imageVector = Icons.Rounded.Add,
                    contentDescription = "Abrir PDF del dispositivo",
                    modifier = Modifier.size(28.dp)
                )
            }
        },
        bottomBar = {
            LibraryFooter(onClick = onShowAbout)
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Instant filename search bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchQueryChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                placeholder = { Text("Buscar por nombre de archivo…") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = extra.readerSecondaryText
                    )
                },
                trailingIcon = {
                    if (state.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchQueryChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Limpiar búsqueda"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = extra.cardSurface,
                    unfocusedContainerColor = extra.cardSurface,
                    focusedBorderColor = extra.accent,
                    unfocusedBorderColor = extra.subtleBorder
                )
            )

            // Quick Filter Tabs: Recientes / Todos los PDFs / Favoritos
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                LibraryTab.entries.forEach { tab ->
                    val count = when (tab) {
                        LibraryTab.RECENTS -> state.recentCount
                        LibraryTab.ALL -> state.allCount
                        LibraryTab.FAVORITES -> state.favoriteCount
                    }
                    val selected = state.selectedTab == tab
                    FilterChip(
                        selected = selected,
                        onClick = { onTabSelected(tab) },
                        label = {
                            Text(
                                text = if (count > 0) "${tab.label} ($count)" else tab.label,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = extra.accentContainer,
                            selectedLabelColor = extra.onAccentContainer
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = extra.subtleBorder,
                            selectedBorderColor = extra.accent.copy(alpha = 0.5f)
                        )
                    )
                }
            }

            // Optional permission helper banner for scanning all device PDFs
            if (!hasStoragePermission && state.selectedTab == LibraryTab.ALL) {
                StoragePermissionCard(
                    onRequestPermission = onRequestStoragePermission,
                    onPickManually = onPickPdfFromDevice
                )
            }

            if (state.isScanning && state.documents.isEmpty()) {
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
                            text = "Escaneando PDFs locales…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extra.readerSecondaryText
                        )
                    }
                }
            } else if (state.documents.isEmpty()) {
                EmptyLibraryView(
                    tab = state.selectedTab,
                    hasSearchQuery = state.searchQuery.isNotBlank(),
                    onPickPdf = onPickPdfFromDevice,
                    onClearSearch = { onSearchQueryChange("") }
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 6.dp,
                        bottom = 88.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(
                        items = state.documents,
                        key = { it.uriString }
                    ) { doc ->
                        PdfDocumentCard(
                            document = doc,
                            thumbnailCache = thumbnailCache,
                            showRemoveRecent = state.selectedTab == LibraryTab.RECENTS,
                            onClick = { onOpenDocument(doc) },
                            onToggleFavorite = { onToggleFavorite(doc) },
                            onRemoveRecent = { onRemoveFromRecents(doc) },
                            onPageCountResolved = { count ->
                                onPageCountResolved(doc.uriString, count)
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryTopBar(
    theme: ReadingTheme,
    isScanning: Boolean,
    onRefresh: () -> Unit,
    onCycleTheme: () -> Unit,
    onShowAbout: () -> Unit,
    onRequestExit: () -> Unit
) {
    val extra = LocalDulosColors.current
    Surface(
        color = extra.toolbarSurface,
        shadowElevation = 2.dp
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = extra.accent,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.size(36.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.AutoStories,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Dulos PDF",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = extra.readerText
                    )
                    Text(
                        text = "Lector offline · Modo Reflujo",
                        style = MaterialTheme.typography.labelSmall,
                        color = extra.readerSecondaryText
                    )
                }

                // Theme quick switcher (Claro / Sepia / Oscuro)
                IconButton(onClick = onCycleTheme) {
                    val icon = when (theme) {
                        ReadingTheme.LIGHT -> Icons.Rounded.LightMode
                        ReadingTheme.SEPIA -> Icons.Rounded.WbSunny
                        ReadingTheme.DARK -> Icons.Rounded.DarkMode
                    }
                    Icon(
                        imageVector = icon,
                        contentDescription = "Cambiar tema (${theme.label})",
                        tint = extra.readerText
                    )
                }

                IconButton(onClick = onRefresh, enabled = !isScanning) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Actualizar biblioteca",
                        tint = extra.readerText
                    )
                }

                IconButton(onClick = onShowAbout) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = "Acerca de Dulos PDF",
                        tint = extra.readerText
                    )
                }

                // Mandatory top-right "X" exit button with confirmation dialog
                IconButton(onClick = onRequestExit) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Salir de Dulos PDF",
                        tint = extra.accent
                    )
                }
            }
            HorizontalDivider(color = extra.subtleBorder)
        }
    }
}

@Composable
private fun StoragePermissionCard(
    onRequestPermission: () -> Unit,
    onPickManually: () -> Unit
) {
    val extra = LocalDulosColors.current
    Surface(
        color = extra.accentContainer.copy(alpha = 0.55f),
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, extra.accent.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp)
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Escaneo local de documentos",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = extra.onAccentContainer
            )
            Text(
                text = "Concede acceso al almacenamiento para listar automáticamente todos tus PDFs, o ábrelos manualmente con el botón (+).",
                style = MaterialTheme.typography.bodySmall,
                color = extra.onAccentContainer
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onRequestPermission,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Text("Permitir escaneo", style = MaterialTheme.typography.labelMedium)
                }
                OutlinedButton(
                    onClick = onPickManually,
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Elegir archivo", style = MaterialTheme.typography.labelMedium)
                }
            }
        }
    }
}

@Composable
private fun PdfDocumentCard(
    document: PdfDocumentItem,
    thumbnailCache: ThumbnailCache,
    showRemoveRecent: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    onRemoveRecent: () -> Unit,
    onPageCountResolved: (Int) -> Unit
) {
    val extra = LocalDulosColors.current
    var thumbnail by remember(document.uriString) { mutableStateOf<Bitmap?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }

    LaunchedEffect(document.uriString) {
        val result = thumbnailCache.getOrGenerateThumbnail(document.uriString)
        thumbnail = result.bitmap
        if (result.pageCount > 0 && document.pageCount == 0) {
            onPageCountResolved(result.pageCount)
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = extra.cardSurface),
        border = BorderStroke(1.dp, extra.subtleBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Cover thumbnail
            Surface(
                modifier = Modifier
                    .width(56.dp)
                    .height(74.dp)
                    .clip(RoundedCornerShape(8.dp)),
                color = extra.accentContainer.copy(alpha = 0.5f),
                border = BorderStroke(1.dp, extra.subtleBorder)
            ) {
                val bmp = thumbnail
                if (bmp != null && !bmp.isRecycled) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.PictureAsPdf,
                            contentDescription = null,
                            tint = extra.accent,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = Formatters.cleanPdfTitle(document.displayName),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = extra.readerText,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val metaParts = buildList {
                    if (document.pageCount > 0) add(Formatters.formatPagesLabel(document.pageCount))
                    add(Formatters.formatFileSize(document.sizeBytes))
                    val date = Formatters.formatShortDate(
                        if (document.lastOpenedAt > 0L) document.lastOpenedAt else document.lastModifiedMs
                    )
                    if (date.isNotEmpty()) add(date)
                }

                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.readerSecondaryText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                // Reading progress indicator
                if (document.lastOpenedAt > 0L && document.pageCount > 0) {
                    Spacer(modifier = Modifier.height(2.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LinearProgressIndicator(
                            progress = { document.readingProgress },
                            modifier = Modifier
                                .weight(1f)
                                .height(5.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = extra.accent,
                            trackColor = extra.subtleBorder
                        )
                        Text(
                            text = "${document.progressPercent}%",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = extra.accent
                        )
                    }
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        imageVector = if (document.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarBorder,
                        contentDescription = if (document.isFavorite) "Quitar de favoritos" else "Agregar a favoritos",
                        tint = if (document.isFavorite) Color(0xFFD99A00) else extra.readerSecondaryText
                    )
                }

                if (showRemoveRecent) {
                    Box {
                        IconButton(onClick = { menuExpanded = true }) {
                            Icon(
                                imageVector = Icons.Rounded.MoreVert,
                                contentDescription = "Más opciones",
                                tint = extra.readerSecondaryText,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        DropdownMenu(
                            expanded = menuExpanded,
                            onDismissRequest = { menuExpanded = false }
                        ) {
                            DropdownMenuItem(
                                text = { Text("Quitar de recientes") },
                                onClick = {
                                    menuExpanded = false
                                    onRemoveRecent()
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyLibraryView(
    tab: LibraryTab,
    hasSearchQuery: Boolean,
    onPickPdf: () -> Unit,
    onClearSearch: () -> Unit
) {
    val extra = LocalDulosColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Description,
                contentDescription = null,
                tint = extra.accent.copy(alpha = 0.7f),
                modifier = Modifier.size(56.dp)
            )
            Text(
                text = when {
                    hasSearchQuery -> "Sin resultados para tu búsqueda"
                    tab == LibraryTab.RECENTS -> "Aún no abriste documentos recientes"
                    tab == LibraryTab.FAVORITES -> "Todavía no marcaste favoritos"
                    else -> "Tu biblioteca local está vacía"
                },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = extra.readerText
            )
            Text(
                text = when {
                    hasSearchQuery -> "Prueba con otro término o limpia el filtro."
                    tab == LibraryTab.FAVORITES -> "Toca la estrella en cualquier PDF para tenerlo siempre a mano."
                    else -> "Pulsa el botón (+) para abrir cualquier archivo PDF desde tu celular."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = extra.readerSecondaryText
            )
            if (hasSearchQuery) {
                OutlinedButton(onClick = onClearSearch) {
                    Text("Limpiar búsqueda")
                }
            } else {
                OutlinedButton(onClick = onPickPdf) {
                    Icon(Icons.Rounded.FolderOpen, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Abrir PDF desde el dispositivo")
                }
            }
        }
    }
}

@Composable
private fun LibraryFooter(onClick: () -> Unit) {
    val extra = LocalDulosColors.current
    Surface(
        color = extra.toolbarSurface,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
    ) {
        Column {
            HorizontalDivider(color = extra.subtleBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Diseñado por Gerardo Velázquez 2026",
                    style = MaterialTheme.typography.labelMedium,
                    color = extra.readerSecondaryText
                )
            }
        }
    }
}
