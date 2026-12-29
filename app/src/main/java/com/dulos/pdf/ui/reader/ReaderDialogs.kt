package com.dulos.pdf.ui.reader

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.dulos.pdf.model.SearchMatch
import com.dulos.pdf.model.TocEntry
import com.dulos.pdf.ui.theme.LocalDulosColors

@Composable
fun JumpToPageDialog(
    currentPage: Int,
    pageCount: Int,
    onDismiss: () -> Unit,
    onJumpToPage: (Int) -> Unit
) {
    val extra = LocalDulosColors.current
    var input by remember { mutableStateOf((currentPage + 1).toString()) }
    val parsed = input.trim().toIntOrNull()
    val isValid = parsed != null && parsed in 1..pageCount

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ir a una página", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ingresa un número de página entre 1 y $pageCount:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = extra.readerSecondaryText
                )
                OutlinedTextField(
                    value = input,
                    onValueChange = { value ->
                        if (value.all { it.isDigit() } && value.length <= 6) {
                            input = value
                        }
                    },
                    singleLine = true,
                    isError = input.isNotEmpty() && !isValid,
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Number,
                        imeAction = ImeAction.Go
                    ),
                    keyboardActions = KeyboardActions(
                        onGo = {
                            if (parsed != null && parsed in 1..pageCount) {
                                onJumpToPage(parsed - 1)
                                onDismiss()
                            }
                        }
                    ),
                    label = { Text("Página (1 – $pageCount)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (parsed != null && parsed in 1..pageCount) {
                        onJumpToPage(parsed - 1)
                        onDismiss()
                    }
                },
                enabled = isValid,
                colors = ButtonDefaults.buttonColors(containerColor = extra.accent)
            ) {
                Text("Ir")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InDocumentSearchSheet(
    query: String,
    isSearching: Boolean,
    matches: List<SearchMatch>,
    onQueryChange: (String) -> Unit,
    onSelectMatch: (Int) -> Unit,
    onClearSearch: () -> Unit,
    onDismiss: () -> Unit
) {
    val extra = LocalDulosColors.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = extra.cardSurface,
        contentColor = extra.readerText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Buscar dentro del PDF",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )

            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.fillMaxWidth(),
                placeholder = { Text("Escribe una palabra o frase…") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                trailingIcon = {
                    if (query.isNotEmpty()) {
                        IconButton(onClick = onClearSearch) {
                            Icon(Icons.Rounded.Close, contentDescription = "Limpiar")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp)
            )

            when {
                isSearching -> {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(140.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            CircularProgressIndicator(color = extra.accent)
                            Text(
                                text = "Buscando en el documento…",
                                style = MaterialTheme.typography.bodySmall,
                                color = extra.readerSecondaryText
                            )
                        }
                    }
                }

                query.trim().length < 2 -> {
                    Text(
                        text = "Ingresa al menos 2 caracteres para buscar en todas las páginas offline.",
                        style = MaterialTheme.typography.bodySmall,
                        color = extra.readerSecondaryText,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                }

                matches.isEmpty() -> {
                    Text(
                        text = "No se encontraron coincidencias para \"$query\".",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extra.readerSecondaryText,
                        modifier = Modifier.padding(vertical = 16.dp)
                    )
                }

                else -> {
                    Text(
                        text = "${matches.size} página(s) con coincidencias",
                        style = MaterialTheme.typography.labelMedium,
                        color = extra.accent,
                        fontWeight = FontWeight.SemiBold
                    )
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        itemsIndexed(matches) { index, match ->
                            Surface(
                                color = extra.paperBackground,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onSelectMatch(index)
                                        onDismiss()
                                    }
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "Página ${match.pageIndex + 1}",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = extra.accent
                                        )
                                        Text(
                                            text = "${match.matchCountOnPage} coincidencia(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = extra.readerSecondaryText
                                        )
                                    }
                                    Text(
                                        text = match.snippet,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extra.readerText,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TocAndBookmarksSheet(
    currentPage: Int,
    tocEntries: List<TocEntry>,
    isTocLoading: Boolean,
    bookmarks: Set<Int>,
    onToggleCurrentBookmark: () -> Unit,
    onJumpToPage: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val extra = LocalDulosColors.current
    var selectedTab by remember { mutableIntStateOf(0) }
    val isCurrentBookmarked = bookmarks.contains(currentPage)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = extra.cardSurface,
        contentColor = extra.readerText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Índice y Marcadores",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                OutlinedButton(
                    onClick = onToggleCurrentBookmark,
                    shape = RoundedCornerShape(10.dp)
                ) {
                    Icon(
                        imageVector = if (isCurrentBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkAdd,
                        contentDescription = null,
                        tint = extra.accent,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isCurrentBookmarked) "Quitar pág. ${currentPage + 1}" else "Marcar pág. ${currentPage + 1}")
                }
            }

            TabRow(
                selectedTabIndex = selectedTab,
                containerColor = extra.cardSurface
            ) {
                Tab(
                    selected = selectedTab == 0,
                    onClick = { selectedTab = 0 },
                    text = { Text("Índice (${tocEntries.size})") },
                    icon = { Icon(Icons.AutoMirrored.Rounded.FormatListBulleted, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
                Tab(
                    selected = selectedTab == 1,
                    onClick = { selectedTab = 1 },
                    text = { Text("Marcadores (${bookmarks.size})") },
                    icon = { Icon(Icons.Rounded.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp)) }
                )
            }

            if (selectedTab == 0) {
                when {
                    isTocLoading -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(160.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = extra.accent)
                        }
                    }

                    tocEntries.isEmpty() -> {
                        Text(
                            text = "Este PDF no incluye una tabla de contenidos (índice) embebida. Puedes guardar tus propios marcadores en la pestaña Marcadores.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = extra.readerSecondaryText,
                            modifier = Modifier.padding(vertical = 20.dp)
                        )
                    }

                    else -> {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(max = 360.dp)
                        ) {
                            itemsIndexed(tocEntries) { _, entry ->
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            onJumpToPage(entry.pageIndex)
                                            onDismiss()
                                        }
                                        .padding(
                                            start = (8 + entry.depth * 14).dp,
                                            end = 8.dp,
                                            top = 12.dp,
                                            bottom = 12.dp
                                        ),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (entry.depth == 0) FontWeight.SemiBold else FontWeight.Normal,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Pág. ${entry.pageIndex + 1}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = extra.accent
                                    )
                                }
                                HorizontalDivider(color = extra.subtleBorder)
                            }
                        }
                    }
                }
            } else {
                val sortedBookmarks = remember(bookmarks) { bookmarks.sorted() }
                if (sortedBookmarks.isEmpty()) {
                    Text(
                        text = "Aún no guardaste marcadores en este documento. Toca \"Marcar pág.\" para guardar tu posición.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = extra.readerSecondaryText,
                        modifier = Modifier.padding(vertical = 20.dp)
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp)
                    ) {
                        itemsIndexed(sortedBookmarks) { _, page ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        onJumpToPage(page)
                                        onDismiss()
                                    }
                                    .padding(horizontal = 8.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Rounded.Bookmark,
                                        contentDescription = null,
                                        tint = extra.accent,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = "Página ${page + 1}",
                                        style = MaterialTheme.typography.bodyLarge,
                                        fontWeight = FontWeight.Medium
                                    )
                                }
                                Text(
                                    text = "Ir →",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = extra.accent
                                )
                            }
                            HorizontalDivider(color = extra.subtleBorder)
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

private data class GeminiInstructionPreset(
    val label: String,
    val prompt: String
)

private val GEMINI_PRESETS = listOf(
    GeminiInstructionPreset(
        label = "Explicar",
        prompt = "Explica claramente el siguiente párrafo:"
    ),
    GeminiInstructionPreset(
        label = "Desarrollar",
        prompt = "Desarrolla y profundiza las ideas del siguiente párrafo:"
    ),
    GeminiInstructionPreset(
        label = "Resumir",
        prompt = "Resume en puntos clave el siguiente párrafo:"
    ),
    GeminiInstructionPreset(
        label = "Ejemplos",
        prompt = "Explica el siguiente párrafo con ejemplos prácticos:"
    ),
    GeminiInstructionPreset(
        label = "Traducir",
        prompt = "Traduce al español y explica brevemente el siguiente párrafo:"
    )
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun AskGeminiSheet(
    paragraph: String,
    onDismiss: () -> Unit,
    onSendToGemini: (instruction: String) -> Unit
) {
    val extra = LocalDulosColors.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedPresetIndex by remember { mutableIntStateOf(0) }
    var instruction by remember { mutableStateOf(GEMINI_PRESETS[0].prompt) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = extra.cardSurface,
        contentColor = extra.readerText
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 4.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = extra.accent,
                    modifier = Modifier.size(26.dp)
                )
                Text(
                    text = "Consultar con Gemini",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = extra.readerText
                )
            }

            Surface(
                color = extra.paperBackground,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, extra.subtleBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = paragraph.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = extra.readerSecondaryText,
                    maxLines = 4,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Text(
                text = "Elige una instrucción rápida o escribe la tuya:",
                style = MaterialTheme.typography.labelLarge,
                color = extra.readerSecondaryText
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                GEMINI_PRESETS.forEachIndexed { index, preset ->
                    FilterChip(
                        selected = selectedPresetIndex == index,
                        onClick = {
                            selectedPresetIndex = index
                            instruction = preset.prompt
                        },
                        label = { Text(preset.label) }
                    )
                }
            }

            OutlinedTextField(
                value = instruction,
                onValueChange = { value ->
                    instruction = value
                    selectedPresetIndex = GEMINI_PRESETS.indexOfFirst { it.prompt == value }
                },
                label = { Text("Instrucción para Gemini") },
                placeholder = { Text("Ej: Explica este párrafo con palabras sencillas…") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Se enviará la instrucción junto con el párrafo a Gemini. Al presionar Atrás volverás directamente a tu lectura en Dulos PDF.",
                style = MaterialTheme.typography.bodySmall,
                color = extra.readerSecondaryText
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }
                Button(
                    onClick = {
                        val finalInstruction = instruction.trim().ifBlank { GEMINI_PRESETS[0].prompt }
                        onSendToGemini(finalInstruction)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = extra.accent),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.weight(1.4f)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir en Gemini")
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
