package com.dulos.pdf.model

enum class ReadingTheme(val id: String, val label: String) {
    LIGHT("light", "Claro"),
    SEPIA("sepia", "Sepia"),
    DARK("dark", "Oscuro");

    companion object {
        fun fromId(id: String?): ReadingTheme =
            entries.firstOrNull { it.id == id } ?: LIGHT
    }
}

enum class ReaderViewMode(val id: String) {
    CLASSIC("classic"),
    REFLOW("reflow"),
    SCANNED_ZOOM("scanned_zoom");

    companion object {
        fun fromId(id: String?): ReaderViewMode =
            entries.firstOrNull { it.id == id } ?: CLASSIC
    }
}

enum class ClassicScrollMode(val id: String, val label: String) {
    CONTINUOUS("continuous", "Deslizar hacia abajo"),
    BOOK_FLIP("book_flip", "Hojear como libro");

    companion object {
        fun fromId(id: String?): ClassicScrollMode = when (id) {
            "book_flip", "single_page" -> BOOK_FLIP
            else -> CONTINUOUS
        }
    }
}

enum class TextAlignmentMode(val id: String, val label: String) {
    START("start", "Izquierda"),
    JUSTIFY("justify", "Justificado");

    companion object {
        fun fromId(id: String?): TextAlignmentMode =
            entries.firstOrNull { it.id == id } ?: START
    }
}

/**
 * Controls how content fits the screen width:
 * - FIT_SCREEN: Reflows/fits cleanly inside the mobile viewport with no horizontal overflow.
 * - SHOW_EDGES: Preserves full width/margins/wide tables with horizontal panning & visible edges
 *               so content wider than the screen is never clipped.
 */
enum class PageFitMode(val id: String, val label: String) {
    FIT_SCREEN("fit_screen", "Ajustar a pantalla"),
    SHOW_EDGES("show_edges", "Mostrar bordes");

    companion object {
        fun fromId(id: String?): PageFitMode =
            entries.firstOrNull { it.id == id } ?: FIT_SCREEN
    }
}

data class DocumentReadingState(
    val uriString: String,
    val displayName: String = "",
    val sizeBytes: Long = 0L,
    val pageCount: Int = 0,
    val lastPage: Int = 0,
    val viewMode: ReaderViewMode = ReaderViewMode.CLASSIC,
    val classicScrollMode: ClassicScrollMode = ClassicScrollMode.CONTINUOUS,
    val pageFitMode: PageFitMode = PageFitMode.FIT_SCREEN,
    val fontSizeSp: Float = DEFAULT_FONT_SIZE_SP,
    val fontId: String = DEFAULT_FONT_ID,
    val lineHeightMultiplier: Float = DEFAULT_LINE_HEIGHT,
    val marginDp: Int = DEFAULT_MARGIN_DP,
    val textAlignment: TextAlignmentMode = TextAlignmentMode.START,
    val themeMode: ReadingTheme = ReadingTheme.LIGHT,
    val isFavorite: Boolean = false,
    val bookmarks: Set<Int> = emptySet(),
    val lastOpenedAt: Long = 0L
) {
    companion object {
        const val MIN_FONT_SIZE_SP = 12f
        const val MAX_FONT_SIZE_SP = 36f
        const val DEFAULT_FONT_SIZE_SP = 18f
        const val DEFAULT_FONT_ID = "lora"
        const val MIN_LINE_HEIGHT = 1.2f
        const val MAX_LINE_HEIGHT = 2.2f
        const val DEFAULT_LINE_HEIGHT = 1.55f
        const val MIN_MARGIN_DP = 12
        const val MAX_MARGIN_DP = 44
        const val DEFAULT_MARGIN_DP = 20
    }
}
