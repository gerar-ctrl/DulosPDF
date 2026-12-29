package com.dulos.pdf.data

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import com.dulos.pdf.model.ClassicScrollMode
import com.dulos.pdf.model.DocumentReadingState
import com.dulos.pdf.model.PageFitMode
import com.dulos.pdf.model.ReaderViewMode
import com.dulos.pdf.model.ReadingTheme
import com.dulos.pdf.model.TextAlignmentMode

/**
 * Lightweight, zero-overhead SQLite database for offline per-document reading progress,
 * typography preferences, favorites, and bookmarks.
 */
class DulosDatabaseHelper(context: Context) : SQLiteOpenHelper(
    context.applicationContext,
    DATABASE_NAME,
    null,
    DATABASE_VERSION
) {

    override fun onConfigure(db: SQLiteDatabase) {
        super.onConfigure(db)
        db.enableWriteAheadLogging()
    }

    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLE_DOCUMENTS (
                $COL_URI TEXT PRIMARY KEY,
                $COL_DISPLAY_NAME TEXT NOT NULL,
                $COL_SIZE_BYTES INTEGER NOT NULL DEFAULT 0,
                $COL_PAGE_COUNT INTEGER NOT NULL DEFAULT 0,
                $COL_LAST_PAGE INTEGER NOT NULL DEFAULT 0,
                $COL_VIEW_MODE TEXT NOT NULL DEFAULT 'classic',
                $COL_SCROLL_MODE TEXT NOT NULL DEFAULT 'continuous',
                $COL_PAGE_FIT_MODE TEXT NOT NULL DEFAULT 'fit_screen',
                $COL_FONT_SIZE REAL NOT NULL DEFAULT 18.0,
                $COL_FONT_ID TEXT NOT NULL DEFAULT 'lora',
                $COL_LINE_HEIGHT REAL NOT NULL DEFAULT 1.55,
                $COL_MARGIN_DP INTEGER NOT NULL DEFAULT 20,
                $COL_TEXT_ALIGN TEXT NOT NULL DEFAULT 'start',
                $COL_THEME TEXT NOT NULL DEFAULT 'light',
                $COL_IS_FAVORITE INTEGER NOT NULL DEFAULT 0,
                $COL_BOOKMARKS TEXT NOT NULL DEFAULT '',
                $COL_LAST_OPENED INTEGER NOT NULL DEFAULT 0
            )
            """.trimIndent()
        )
        db.execSQL("CREATE INDEX idx_docs_last_opened ON $TABLE_DOCUMENTS($COL_LAST_OPENED DESC)")
        db.execSQL("CREATE INDEX idx_docs_favorite ON $TABLE_DOCUMENTS($COL_IS_FAVORITE)")
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        if (oldVersion < 2) {
            runCatching {
                db.execSQL(
                    "ALTER TABLE $TABLE_DOCUMENTS ADD COLUMN $COL_PAGE_FIT_MODE TEXT NOT NULL DEFAULT 'fit_screen'"
                )
            }
        }
    }

    @Synchronized
    fun getDocumentState(uriString: String): DocumentReadingState? {
        readableDatabase.query(
            TABLE_DOCUMENTS,
            null,
            "$COL_URI = ?",
            arrayOf(uriString),
            null,
            null,
            null,
            "1"
        ).use { cursor ->
            return if (cursor.moveToFirst()) cursor.toDocumentState() else null
        }
    }

    @Synchronized
    fun getAllDocumentStates(): List<DocumentReadingState> {
        val result = mutableListOf<DocumentReadingState>()
        readableDatabase.query(
            TABLE_DOCUMENTS,
            null,
            null,
            null,
            null,
            null,
            "$COL_LAST_OPENED DESC"
        ).use { cursor ->
            while (cursor.moveToNext()) {
                result.add(cursor.toDocumentState())
            }
        }
        return result
    }

    @Synchronized
    fun upsertDocumentState(state: DocumentReadingState) {
        val values = ContentValues().apply {
            put(COL_URI, state.uriString)
            put(COL_DISPLAY_NAME, state.displayName)
            put(COL_SIZE_BYTES, state.sizeBytes)
            put(COL_PAGE_COUNT, state.pageCount)
            put(COL_LAST_PAGE, state.lastPage)
            put(COL_VIEW_MODE, state.viewMode.id)
            put(COL_SCROLL_MODE, state.classicScrollMode.id)
            put(COL_PAGE_FIT_MODE, state.pageFitMode.id)
            put(COL_FONT_SIZE, state.fontSizeSp)
            put(COL_FONT_ID, state.fontId)
            put(COL_LINE_HEIGHT, state.lineHeightMultiplier)
            put(COL_MARGIN_DP, state.marginDp)
            put(COL_TEXT_ALIGN, state.textAlignment.id)
            put(COL_THEME, state.themeMode.id)
            put(COL_IS_FAVORITE, if (state.isFavorite) 1 else 0)
            put(COL_BOOKMARKS, state.bookmarks.sorted().joinToString(","))
            put(COL_LAST_OPENED, state.lastOpenedAt)
        }
        writableDatabase.insertWithOnConflict(
            TABLE_DOCUMENTS,
            null,
            values,
            SQLiteDatabase.CONFLICT_REPLACE
        )
    }

    @Synchronized
    fun updateFavorite(uriString: String, isFavorite: Boolean) {
        val values = ContentValues().apply {
            put(COL_IS_FAVORITE, if (isFavorite) 1 else 0)
        }
        writableDatabase.update(
            TABLE_DOCUMENTS,
            values,
            "$COL_URI = ?",
            arrayOf(uriString)
        )
    }

    @Synchronized
    fun clearRecentTimestamp(uriString: String) {
        val values = ContentValues().apply {
            put(COL_LAST_OPENED, 0L)
        }
        writableDatabase.update(
            TABLE_DOCUMENTS,
            values,
            "$COL_URI = ?",
            arrayOf(uriString)
        )
    }

    @Synchronized
    fun updatePageCount(uriString: String, pageCount: Int) {
        if (pageCount <= 0) return
        val values = ContentValues().apply {
            put(COL_PAGE_COUNT, pageCount)
        }
        writableDatabase.update(
            TABLE_DOCUMENTS,
            values,
            "$COL_URI = ?",
            arrayOf(uriString)
        )
    }

    private fun Cursor.toDocumentState(): DocumentReadingState {
        val bookmarksRaw = getString(getColumnIndexOrThrow(COL_BOOKMARKS)).orEmpty()
        val bookmarks = bookmarksRaw
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .toSet()
        val fitIdx = getColumnIndex(COL_PAGE_FIT_MODE)
        val fitMode = if (fitIdx >= 0) PageFitMode.fromId(getString(fitIdx)) else PageFitMode.FIT_SCREEN

        return DocumentReadingState(
            uriString = getString(getColumnIndexOrThrow(COL_URI)),
            displayName = getString(getColumnIndexOrThrow(COL_DISPLAY_NAME)),
            sizeBytes = getLong(getColumnIndexOrThrow(COL_SIZE_BYTES)),
            pageCount = getInt(getColumnIndexOrThrow(COL_PAGE_COUNT)),
            lastPage = getInt(getColumnIndexOrThrow(COL_LAST_PAGE)),
            viewMode = ReaderViewMode.fromId(getString(getColumnIndexOrThrow(COL_VIEW_MODE))),
            classicScrollMode = ClassicScrollMode.fromId(getString(getColumnIndexOrThrow(COL_SCROLL_MODE))),
            pageFitMode = fitMode,
            fontSizeSp = getFloat(getColumnIndexOrThrow(COL_FONT_SIZE))
                .coerceIn(DocumentReadingState.MIN_FONT_SIZE_SP, DocumentReadingState.MAX_FONT_SIZE_SP),
            fontId = getString(getColumnIndexOrThrow(COL_FONT_ID)).ifBlank { DocumentReadingState.DEFAULT_FONT_ID },
            lineHeightMultiplier = getFloat(getColumnIndexOrThrow(COL_LINE_HEIGHT))
                .coerceIn(DocumentReadingState.MIN_LINE_HEIGHT, DocumentReadingState.MAX_LINE_HEIGHT),
            marginDp = getInt(getColumnIndexOrThrow(COL_MARGIN_DP))
                .coerceIn(DocumentReadingState.MIN_MARGIN_DP, DocumentReadingState.MAX_MARGIN_DP),
            textAlignment = TextAlignmentMode.fromId(getString(getColumnIndexOrThrow(COL_TEXT_ALIGN))),
            themeMode = ReadingTheme.fromId(getString(getColumnIndexOrThrow(COL_THEME))),
            isFavorite = getInt(getColumnIndexOrThrow(COL_IS_FAVORITE)) == 1,
            bookmarks = bookmarks,
            lastOpenedAt = getLong(getColumnIndexOrThrow(COL_LAST_OPENED))
        )
    }

    companion object {
        private const val DATABASE_NAME = "dulos_pdf.db"
        private const val DATABASE_VERSION = 2

        private const val TABLE_DOCUMENTS = "documents"
        private const val COL_URI = "uri"
        private const val COL_DISPLAY_NAME = "display_name"
        private const val COL_SIZE_BYTES = "size_bytes"
        private const val COL_PAGE_COUNT = "page_count"
        private const val COL_LAST_PAGE = "last_page"
        private const val COL_VIEW_MODE = "view_mode"
        private const val COL_SCROLL_MODE = "scroll_mode"
        private const val COL_PAGE_FIT_MODE = "page_fit_mode"
        private const val COL_FONT_SIZE = "font_size"
        private const val COL_FONT_ID = "font_id"
        private const val COL_LINE_HEIGHT = "line_height"
        private const val COL_MARGIN_DP = "margin_dp"
        private const val COL_TEXT_ALIGN = "text_align"
        private const val COL_THEME = "theme"
        private const val COL_IS_FAVORITE = "is_favorite"
        private const val COL_BOOKMARKS = "bookmarks"
        private const val COL_LAST_OPENED = "last_opened"
    }
}
