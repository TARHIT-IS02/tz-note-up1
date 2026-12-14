package com.tzerone.tznotes

import com.tzerone.tznotes.domain.SearchReplaceEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SearchReplaceEngineTest {

    @Test
    fun buildSuggestions_countsWordsAndFiltersPrefix() {
        val body = "Notes app notes vault note taking"
        val suggestions = SearchReplaceEngine.buildSuggestions(body, "not", caseSensitive = false)
        assertEquals(2, suggestions.size)
        assertEquals("note", suggestions[0].word)
        assertEquals(1, suggestions[0].count)
        assertEquals("Notes", suggestions[1].word)
        assertEquals(2, suggestions[1].count)
    }

    @Test
    fun findNextMatch_wrapsAroundWhenEnabled() {
        val regex = SearchReplaceEngine.buildRegex("alpha", caseSensitive = false, useRegex = false).getOrThrow()!!
        val match = SearchReplaceEngine.findNextMatch("alpha beta gamma", regex, fromIndex = 8, wrapAround = true)
        assertNotNull(match)
        assertEquals(0, match!!.start)
        assertEquals(5, match.end)
    }

    @Test
    fun replaceAll_handlesLiteralDollarSignSafely() {
        val regex = SearchReplaceEngine.buildRegex("price", caseSensitive = false, useRegex = false).getOrThrow()!!
        val res = SearchReplaceEngine.replaceAll("price is price", regex, "$10", isRegexMode = false)
        assertNotNull(res)
        assertEquals("$10 is $10", res!!.newText)
        assertEquals(2, res.replacedCount)
    }

    @Test
    fun invalidRegex_returnsFailure() {
        val res = SearchReplaceEngine.buildRegex("[unclosed", caseSensitive = false, useRegex = true)
        assertTrue(res.isFailure)
    }
}
