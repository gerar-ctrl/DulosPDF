package com.dulos.pdf.model

enum class ReflowBlockType {
    HEADING_1,
    HEADING_2,
    PARAGRAPH,
    BULLET_ITEM,
    TABLE_ROW,
    CODE_OR_QUOTE
}

data class ReflowBlock(
    val id: Int,
    val type: ReflowBlockType,
    val text: String
)

data class ReflowPageContent(
    val pageIndex: Int,
    val blocks: List<ReflowBlock>,
    val rawText: String,
    val isLikelyScanned: Boolean,
    val hasEmbeddedImages: Boolean = false
)

data class SearchMatch(
    val pageIndex: Int,
    val snippet: String,
    val matchCountOnPage: Int
)

data class TocEntry(
    val title: String,
    val pageIndex: Int,
    val depth: Int
)
