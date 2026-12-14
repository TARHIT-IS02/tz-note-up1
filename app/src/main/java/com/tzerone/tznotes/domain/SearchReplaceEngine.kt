package com.tzerone.tznotes.domain

data class WordSuggestion(
    val word: String,
    val key: String,
    val count: Int
)

data class TextMatchRange(
    val start: Int,
    val end: Int
)

data class ReplaceResult(
    val newText: String,
    val cursorIndex: Int,
    val replacedCount: Int
)

/**
 * Pure Kotlin search, word-suggestion, and regex find/replace engine
 * matching TZ Notes' in-note Find & Replace behavior.
 */
object SearchReplaceEngine {

    private val WORD_REGEX = Regex("[\\p{L}\\p{N}_']+")

    fun buildWordFrequency(
        text: String,
        caseSensitive: Boolean
    ): List<WordSuggestion> {
        if (text.isBlank()) return emptyList()
        val freq = LinkedHashMap<String, WordSuggestion>()
        for (match in WORD_REGEX.findAll(text)) {
            val w = match.value
            val key = if (caseSensitive) w else w.lowercase()
            val existing = freq[key]
            if (existing != null) {
                freq[key] = existing.copy(count = existing.count + 1)
            } else {
                freq[key] = WordSuggestion(word = w, key = key, count = 1)
            }
        }
        return freq.values.sortedWith(
            compareBy<WordSuggestion, String>(String.CASE_INSENSITIVE_ORDER) { it.word }
                .thenByDescending { it.word }
        )
    }

    fun filterSuggestions(
        indexedWords: List<WordSuggestion>,
        query: String,
        caseSensitive: Boolean
    ): List<WordSuggestion> {
        val trimmed = query.trim()
        if (trimmed.isEmpty() || indexedWords.isEmpty()) return emptyList()
        val q = if (caseSensitive) trimmed else trimmed.lowercase()
        return indexedWords.filter { it.key.startsWith(q) }
    }

    fun buildSuggestions(
        text: String,
        query: String,
        caseSensitive: Boolean
    ): List<WordSuggestion> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return emptyList()
        return filterSuggestions(buildWordFrequency(text, caseSensitive), trimmed, caseSensitive)
    }

    fun buildRegex(
        rawQuery: String,
        caseSensitive: Boolean,
        useRegex: Boolean
    ): Result<Regex?> {
        if (rawQuery.isEmpty()) return Result.success(null)
        return try {
            val pattern = if (useRegex) rawQuery else Regex.escape(rawQuery)
            val options = if (caseSensitive) emptySet() else setOf(RegexOption.IGNORE_CASE)
            Result.success(Regex(pattern, options))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun findAllMatches(text: String, regex: Regex): List<TextMatchRange> {
        val results = mutableListOf<TextMatchRange>()
        var index = 0
        while (index <= text.length) {
            val m = regex.find(text, index) ?: break
            val start = m.range.first
            val end = m.range.last + 1
            if (end == start) {
                index = start + 1
                continue
            }
            results.add(TextMatchRange(start, end))
            index = end
        }
        return results
    }

    fun findNextMatch(
        text: String,
        regex: Regex,
        fromIndex: Int,
        wrapAround: Boolean
    ): TextMatchRange? {
        val safeFrom = fromIndex.coerceIn(0, text.length)
        val first = regex.find(text, safeFrom)
        if (first != null && first.range.last + 1 > first.range.first) {
            return TextMatchRange(first.range.first, first.range.last + 1)
        }
        if (wrapAround && safeFrom > 0) {
            val wrapped = regex.find(text, 0)
            if (wrapped != null && wrapped.range.last + 1 > wrapped.range.first) {
                return TextMatchRange(wrapped.range.first, wrapped.range.last + 1)
            }
        }
        return null
    }

    fun replaceSingle(
        text: String,
        regex: Regex,
        replacement: String,
        selectionStart: Int,
        selectionEnd: Int,
        wrapAround: Boolean
    ): ReplaceResult? {
        val start: Int
        val end: Int
        if (selectionEnd > selectionStart && selectionStart >= 0 && selectionEnd <= text.length) {
            start = selectionStart
            end = selectionEnd
        } else {
            val next = findNextMatch(text, regex, selectionEnd.coerceAtLeast(0), wrapAround) ?: return null
            start = next.start
            end = next.end
        }
        val newText = text.substring(0, start) + replacement + text.substring(end)
        val newCursor = start + replacement.length
        return ReplaceResult(newText = newText, cursorIndex = newCursor, replacedCount = 1)
    }

    fun replaceAll(
        text: String,
        regex: Regex,
        replacement: String,
        isRegexMode: Boolean
    ): ReplaceResult? {
        val matches = findAllMatches(text, regex)
        if (matches.isEmpty()) return null
        val newText = if (isRegexMode) {
            try {
                regex.replace(text, replacement)
            } catch (_: Exception) {
                regex.replace(text) { replacement }
            }
        } else {
            regex.replace(text) { replacement }
        }
        return ReplaceResult(
            newText = newText,
            cursorIndex = 0,
            replacedCount = matches.size
        )
    }
}
