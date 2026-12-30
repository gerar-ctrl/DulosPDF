package com.dulos.pdf.ui.reader

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.selection.LocalTextSelectionColors
import androidx.compose.foundation.text.selection.TextSelectionColors
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Share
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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalTextToolbar
import androidx.compose.ui.platform.TextToolbar
import androidx.compose.ui.platform.TextToolbarStatus
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.dulos.pdf.model.ReflowPageContent
import com.dulos.pdf.model.SearchMatch
import com.dulos.pdf.model.TextAlignmentMode
import com.dulos.pdf.model.TocEntry
import com.dulos.pdf.ui.theme.LocalDulosColors
import com.dulos.pdf.ui.theme.ReadingFonts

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

internal const val DEFAULT_GEMINI_TEN_EXAMPLES_PROMPT =
    "Explica detalladamente y de forma clara el contenido del siguiente texto, dando como mínimo diez (10) ejemplos bien explicados para facilitar su comprensión:"

private data class GeminiInstructionPreset(
    val label: String,
    val prompt: String
)

private val GEMINI_PRESETS = listOf(
    GeminiInstructionPreset(
        label = "Explicar (10+ ejemplos)",
        prompt = DEFAULT_GEMINI_TEN_EXAMPLES_PROMPT
    ),
    GeminiInstructionPreset(
        label = "Explicar breve",
        prompt = "Explica claramente y con palabras sencillas el siguiente texto:"
    ),
    GeminiInstructionPreset(
        label = "Desarrollar",
        prompt = "Desarrolla y profundiza las ideas del siguiente texto:"
    ),
    GeminiInstructionPreset(
        label = "Resumir",
        prompt = "Resume en puntos clave el siguiente texto:"
    ),
    GeminiInstructionPreset(
        label = "Traducir",
        prompt = "Traduce al español y explica brevemente el siguiente texto:"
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
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = "Volver a la lectura",
                        tint = extra.readerText
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = extra.accent,
                    modifier = Modifier.size(24.dp)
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
                    maxLines = 5,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(12.dp)
                )
            }

            Text(
                text = "Elige una instrucción rápida o edita el prompt:",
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
                label = { Text("Prompt para Gemini") },
                placeholder = { Text("Ej: Explica el texto con al menos 10 ejemplos…") },
                minLines = 3,
                maxLines = 5,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            )

            Text(
                text = "Ida y vuelta: se abrirá Gemini con el prompt y el texto seleccionados. Al presionar Atrás volverás directamente a tu página en Dulos PDF.",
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
                        val finalInstruction = instruction.trim().ifBlank { DEFAULT_GEMINI_TEN_EXAMPLES_PROMPT }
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


@Composable
fun ShareAndSelectTextSheet(
    pageNumber: Int,
    content: ReflowPageContent?,
    isLoading: Boolean,
    fontId: String,
    fontSizeSp: Float,
    lineHeightMultiplier: Float,
    marginDp: Int,
    textAlignment: TextAlignmentMode,
    onDismiss: () -> Unit,
    onCopyText: (String) -> Unit,
    onShareText: (String) -> Unit,
    onAskGemini: (String) -> Unit
) {
    val extra = LocalDulosColors.current
    val fontOption = remember(fontId) { ReadingFonts.findById(fontId) }

    val fullPageText = remember(content) {
        val fromBlocks = content?.blocks
            ?.map { it.text.trim() }
            ?.filter { it.isNotEmpty() }
            ?.joinToString("\n\n")
            .orEmpty()
        fromBlocks.ifBlank { content?.rawText?.trim().orEmpty() }
    }

    var textFieldValue by remember(pageNumber) {
        mutableStateOf(
            TextFieldValue(
                text = fullPageText,
                selection = TextRange.Zero
            )
        )
    }

    LaunchedEffect(fullPageText) {
        if (textFieldValue.text != fullPageText) {
            textFieldValue = TextFieldValue(
                text = fullPageText,
                selection = TextRange.Zero
            )
        }
    }

    val selectedText = remember(textFieldValue) {
        val sel = textFieldValue.selection
        if (!sel.collapsed && textFieldValue.text.isNotEmpty()) {
            val start = sel.min.coerceIn(0, textFieldValue.text.length)
            val end = sel.max.coerceIn(start, textFieldValue.text.length)
            textFieldValue.text.substring(start, end).trim()
        } else {
            ""
        }
    }

    val hasSelection = selectedText.isNotBlank()

    val selectionColors = remember(extra.accent) {
        TextSelectionColors(
            handleColor = extra.accent,
            backgroundColor = extra.accent.copy(alpha = 0.28f)
        )
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = extra.paperBackground,
            contentColor = extra.readerText,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Pinned top bar with Back Arrow and quick Select All / Clear controls
                Surface(
                    color = extra.toolbarSurface,
                    shadowElevation = 2.dp
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .statusBarsPadding()
                                .padding(horizontal = 6.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(onClick = onDismiss) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Volver a la lectura",
                                    tint = extra.readerText
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Seleccionar texto",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = extra.readerText
                                )
                                Text(
                                    text = "Página $pageNumber · Mantén presionado y arrastra",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = extra.readerSecondaryText
                                )
                            }
                            if (fullPageText.isNotEmpty()) {
                                if (hasSelection) {
                                    TextButton(
                                        onClick = {
                                            textFieldValue = textFieldValue.copy(selection = TextRange.Zero)
                                        }
                                    ) {
                                        Text("Deseleccionar", color = extra.readerSecondaryText)
                                    }
                                } else {
                                    TextButton(
                                        onClick = {
                                            textFieldValue = TextFieldValue(
                                                text = fullPageText,
                                                selection = TextRange(0, fullPageText.length)
                                            )
                                        }
                                    ) {
                                        Text("Todo", color = extra.accent)
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = extra.subtleBorder)
                    }
                }

                when {
                    isLoading && content == null -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .navigationBarsPadding(),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(color = extra.accent)
                                Text(
                                    text = "Extrayendo texto de la página $pageNumber…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extra.readerSecondaryText
                                )
                            }
                        }
                    }

                    content == null || content.isLikelyScanned || fullPageText.isBlank() -> {
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .navigationBarsPadding()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                Text(
                                    text = "Esta página es una imagen escaneada sin texto seleccionable embebido.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = extra.readerSecondaryText,
                                    textAlign = TextAlign.Center
                                )
                                OutlinedButton(
                                    onClick = onDismiss,
                                    shape = RoundedCornerShape(12.dp)
                                ) {
                                    Text("Volver a la lectura")
                                }
                            }
                        }
                    }

                    else -> {
                        // Conventional finger text selection surface with native teardrop handles + floating pill
                        DulosSelectableTextScope(
                            onCopyText = { text ->
                                onCopyText(text)
                                onDismiss()
                            },
                            onShareText = { text ->
                                onShareText(text)
                                onDismiss()
                            },
                            onAskGemini = { text ->
                                onDismiss()
                                onAskGemini(text)
                            }
                        ) {
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .background(extra.paperBackground)
                                    .verticalScroll(rememberScrollState())
                                    .padding(
                                        horizontal = marginDp.coerceIn(14, 32).dp,
                                        vertical = 18.dp
                                    )
                            ) {
                                BasicTextField(
                                    value = textFieldValue,
                                    onValueChange = { updated ->
                                        textFieldValue = updated.copy(text = fullPageText)
                                    },
                                    readOnly = true,
                                    cursorBrush = SolidColor(Color.Transparent),
                                    textStyle = TextStyle(
                                        fontFamily = fontOption.fontFamily,
                                        fontSize = fontSizeSp.coerceIn(14f, 30f).sp,
                                        lineHeight = (fontSizeSp.coerceIn(14f, 30f) * lineHeightMultiplier).sp,
                                        color = extra.readerText,
                                        textAlign = if (textAlignment == TextAlignmentMode.JUSTIFY) {
                                            TextAlign.Justify
                                        } else {
                                            TextAlign.Start
                                        }
                                    ),
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Spacer(modifier = Modifier.height(32.dp))
                            }
                        }

                        // Pinned bottom bar: hint when nothing selected, Copiar / Compartir / Gemini once selected
                        Surface(
                            color = extra.toolbarSurface,
                            shadowElevation = 4.dp
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .navigationBarsPadding()
                            ) {
                                HorizontalDivider(color = extra.subtleBorder)

                                AnimatedVisibility(
                                    visible = hasSelection,
                                    enter = fadeIn() + expandVertically(),
                                    exit = fadeOut() + shrinkVertically()
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${selectedText.length} caracteres seleccionados",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.SemiBold,
                                                color = extra.accent
                                            )
                                            Text(
                                                text = "Arrastra los bordes para ajustar",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = extra.readerSecondaryText
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    if (selectedText.isNotBlank()) {
                                                        onCopyText(selectedText)
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentCopy,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Copiar", maxLines = 1)
                                            }

                                            OutlinedButton(
                                                onClick = {
                                                    if (selectedText.isNotBlank()) {
                                                        onDismiss()
                                                        onShareText(selectedText)
                                                    }
                                                },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1.1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Share,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Compartir", maxLines = 1)
                                            }

                                            Button(
                                                onClick = {
                                                    if (selectedText.isNotBlank()) {
                                                        onDismiss()
                                                        onAskGemini(selectedText)
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = extra.accent),
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.AutoAwesome,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(4.dp))
                                                Text("Gemini", maxLines = 1)
                                            }
                                        }
                                    }
                                }

                                if (!hasSelection) {
                                    Text(
                                        text = "Mantén presionada una palabra con el dedo y arrastra los bordes para seleccionar la porción de texto que deseas copiar, compartir o enviar a Gemini.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = extra.readerSecondaryText,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 16.dp, vertical = 12.dp)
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
