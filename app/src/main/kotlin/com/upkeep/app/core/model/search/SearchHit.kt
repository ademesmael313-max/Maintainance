package com.upkeep.app.core.model.search

/** Which table a search result came from, and therefore where tapping it goes. */
enum class SearchKind {
    ITEM,
    TASK,
    DOCUMENT,
}

/** One search result: enough to draw a row and to open it. */
data class SearchHit(
    val kind: SearchKind,
    val refId: Long,
    val title: String,
    val context: String?,
    val snippet: String?,
)

/** A run of snippet text, highlighted when it is one of the words that matched. */
data class SnippetPart(val text: String, val highlighted: Boolean)

/**
 * Turns FTS4's bracketed snippet into styled runs.
 *
 * `snippet()` marks matches with `[…]`, which is perfect for `AnnotatedString` and useless
 * directly in a `Text`. Unbalanced brackets (a snippet that begins or ends mid-match) are
 * tolerated: the stray marker is dropped, the words are kept.
 */
object SnippetFormatter {

    const val OPEN = '['
    const val CLOSE = ']'

    fun parse(snippet: String?): List<SnippetPart> {
        if (snippet.isNullOrEmpty()) return emptyList()
        val parts = mutableListOf<SnippetPart>()
        val buffer = StringBuilder()
        var highlighted = false

        fun flush() {
            if (buffer.isNotEmpty()) {
                parts += SnippetPart(buffer.toString(), highlighted)
                buffer.clear()
            }
        }

        snippet.forEach { character ->
            when (character) {
                OPEN -> {
                    flush()
                    highlighted = true
                }

                CLOSE -> {
                    flush()
                    highlighted = false
                }

                else -> buffer.append(character)
            }
        }
        flush()
        return parts
    }

    /** The snippet with the markers stripped, for anywhere styling is not available. */
    fun plain(snippet: String?): String =
        snippet?.replace(OPEN.toString(), "")?.replace(CLOSE.toString(), "")?.trim().orEmpty()
}
