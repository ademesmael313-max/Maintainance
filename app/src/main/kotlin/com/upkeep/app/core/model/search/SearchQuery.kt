package com.upkeep.app.core.model.search

/**
 * Turns whatever the user typed into an FTS4 MATCH expression — or refuses to.
 *
 * FTS query syntax has operators (`"`, `*`, `-`, `:`, `NEAR`, `OR` …) and a half-typed one throws
 * `SQLiteException: malformed MATCH expression`. Typing is exactly the case where a half-finished
 * expression shows up, so every token is reduced to letters and digits here, which cannot be
 * syntax, and the result is assembled from those tokens only.
 *
 * The last token gets a `*` so search works while the word is still being typed; earlier tokens
 * must match whole, which keeps results precise.
 */
object SearchQuery {

    /** Below this there is nothing worth searching for; the UI says so instead of scanning. */
    const val MIN_LENGTH = 2

    private const val MAX_TOKENS = 8
    private const val MAX_TOKEN_LENGTH = 32

    /** Lowercased, de-duplicated alphanumeric tokens. Empty when there is nothing to search. */
    fun tokenize(raw: String): List<String> {
        val tokens = mutableListOf<String>()
        val current = StringBuilder()

        fun flush() {
            if (current.isEmpty()) return
            val token = current.toString().take(MAX_TOKEN_LENGTH)
            if (token.isNotEmpty() && tokens.size < MAX_TOKENS && tokens.none { it == token }) {
                tokens += token
            }
            current.clear()
        }

        raw.forEach { character ->
            if (character.isLetterOrDigit()) {
                current.append(character.lowercaseChar())
            } else {
                flush()
            }
        }
        flush()
        return tokens
    }

    /** The MATCH expression, or null when the input is too short to search. */
    fun toMatchExpression(raw: String): String? {
        val tokens = tokenize(raw)
        if (tokens.isEmpty()) return null
        if (raw.trim().length < MIN_LENGTH && tokens.none { it.length >= MIN_LENGTH }) return null
        return tokens.mapIndexed { index, token ->
            if (index == tokens.lastIndex) "$token*" else token
        }.joinToString(" ")
    }

    fun canSearch(query: String): Boolean =
        query.trim().length >= MIN_LENGTH && tokenize(query).isNotEmpty()

    /** Terms as they appear to the user, for the "showing results for …" line. */
    fun displayTerms(raw: String): List<String> = tokenize(raw)
}
