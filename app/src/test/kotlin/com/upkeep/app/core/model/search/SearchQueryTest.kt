package com.upkeep.app.core.model.search

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchQueryTest {

    @Test
    fun `punctuation is dropped and case is folded`() {
        assertEquals(listOf("coffee", "maker", "3000"), SearchQuery.tokenize("Coffee-Maker 3000!"))
    }

    @Test
    fun `repeated words are searched once`() {
        assertEquals(listOf("filter", "clean"), SearchQuery.tokenize("filter clean filter"))
    }

    @Test
    fun `the last word is a prefix so search works while typing`() {
        assertEquals("coffee maker*", SearchQuery.toMatchExpression("coffee maker"))
    }

    @Test
    fun `a single letter is not a search`() {
        assertNull(SearchQuery.toMatchExpression("c"))
        assertNull(SearchQuery.toMatchExpression("   "))
        assertFalse(SearchQuery.canSearch("c"))
    }

    @Test
    fun `FTS syntax in the query cannot reach SQLite`() {
        // Quotes, asterisks, hyphens and the NEAR operator are reduced to words.
        val expression = SearchQuery.toMatchExpression("\"battery\" OR * -filter NEAR(")
        assertEquals("battery or filter near*", expression)
        assertTrue(expression!!.none { character -> character in "\"*-()" })
    }

    @Test
    fun `only the last token gets the prefix marker`() {
        val expression = SearchQuery.toMatchExpression("boiler service")
        assertEquals("boiler service*", expression)
    }

    @Test
    fun `an absurdly long query is bounded`() {
        val many = (1..20).joinToString(" ") { index -> "word$index" }
        val tokens = SearchQuery.tokenize(many)
        assertEquals(8, tokens.size)
    }

    @Test
    fun `canSearch agrees with toMatchExpression`() {
        assertTrue(SearchQuery.canSearch("gas"))
        assertEquals(null, SearchQuery.toMatchExpression("!"))
        assertFalse(SearchQuery.canSearch("!"))
    }
}

class SnippetFormatterTest {

    @Test
    fun `bracketed words become highlighted runs`() {
        val parts = SnippetFormatter.parse("Total [battery] 12.50")

        assertEquals(3, parts.size)
        assertEquals(SnippetPart("Total ", false), parts[0])
        assertEquals(SnippetPart("battery", true), parts[1])
        assertEquals(SnippetPart(" 12.50", false), parts[2])
    }

    @Test
    fun `an unbalanced bracket still shows the word`() {
        val parts = SnippetFormatter.parse("…battery [12.50")
        assertEquals("…battery ", parts[0].text)
        assertEquals(SnippetPart("12.50", true), parts[1])
    }

    @Test
    fun `plain text drops the markers`() {
        assertEquals("Total battery 12.50", SnippetFormatter.plain("Total [battery] 12.50"))
        assertEquals("", SnippetFormatter.plain(null))
    }

    @Test
    fun `nothing parses to nothing`() {
        assertTrue(SnippetFormatter.parse(null).isEmpty())
        assertTrue(SnippetFormatter.parse("").isEmpty())
    }
}
