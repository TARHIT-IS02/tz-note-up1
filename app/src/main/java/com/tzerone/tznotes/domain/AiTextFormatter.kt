package com.tzerone.tznotes.domain

/**
 * Advanced text cleanup, AI conversational wrapper removal, markdown normalization,
 * and sequential list re-indexing pipeline for TZ Notes.
 */
object AiTextFormatter {

    private val PREAMBLE_PATTERNS = listOf(
        Regex(
            """^(?:sure|certainly|of course|absolutely|definitely|got it|understood|no problem|great(?: question)?|happy to help|glad to help|i(?:'d| would) be happy to|i(?:'ve| have)? (?:created|prepared|written|put together|organized|summarized|updated|drafted|compiled|formatted)|below (?:is|are)|here(?:'s| is| are) (?:a|an|the|your|some)?|the following (?:is|are)|following (?:is|are)|this (?:is|guide outlines|document covers)|as requested|based on your (?:request|prompt|input|notes))\b.*""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """^(?:as an ai\b|i am an ai\b|note:\s*(?:as an ai|remember that)).*""",
            RegexOption.IGNORE_CASE
        )
    )

    private val OUTRO_PATTERNS = listOf(
        Regex(
            """^(?:let me know|please let me know|i? ?hope this helps|hope that helps|feel free to|don't hesitate to|do not hesitate to|if you(?:'d| would| ever)? (?:like|want|need|have)|should you (?:need|have|want)|would you like me to|do you want me to|shall i|should i|want me to|can i help(?: you)? with anything else|good luck|happy (?:coding|writing|building|planning)|best regards|cheers)[!.,:? ]*.*""",
            RegexOption.IGNORE_CASE
        ),
        Regex(
            """^(?:please note that|remember to customize|feel free to adapt|you can adjust these)\b.*""",
            RegexOption.IGNORE_CASE
        )
    )

    private val STRUCTURED_LINE_REGEX = Regex(
        """^\s*(?:#{1,6}\s+\S|[*+\-•◦▪‣⁃]\s+\S|\d+[.)]\s+\S|>+\s*\S|```).*"""
    )

    private val HR_REGEX = Regex("""^\s*([-*_])\1{2,}\s*$""")
    private val CODE_FENCE_REGEX = Regex("""^\s*```[a-zA-Z0-9_-]*\s*$""")
    private val MD_HEADING_REGEX = Regex("""^#{1,6}\s+(.+)$""")
    private val BOLD_HEADER_REGEX = Regex("""^\*\*([^*]{2,80})\*\*:?$""")
    private val CHECKBOX_BULLET_REGEX = Regex("""^(\s*)(?:[*+\-•◦▪‣⁃]\s+)?\[([ xX])]\s+(.+)$""")
    private val BULLET_REGEX = Regex("""^(\s*)[*+\-•◦▪‣⁃–—]\s+(.+)$""")
    private val NUM_LIST_REGEX = Regex("""^(\s*)(\d+)[.)]\s+(.+)$""")
    private val COLON_HEADING_REGEX = Regex("""^[A-Z0-9][^.!?\n]{1,56}:$""")

    private val INLINE_CODE_REGEX = Regex("`([^`\n]+)`")
    private val BOLD_ASTERISK_REGEX = Regex("""\*\*([^\n]*?)\*\*""")
    private val BOLD_UNDER_REGEX = Regex("""__([^\n]*?)__""")
    private val ITALIC_ASTERISK_REGEX = Regex("""(^|[\s(])\*([^\s*][^*\n]*?)\*(?=[\s).,;:!?]|$)""")
    private val ITALIC_UNDER_REGEX = Regex("""(^|[\s(])_([^\s_][^_\n]*?)_(?=[\s).,;:!?]|$)""")
    private val STRIKE_REGEX = Regex("""~~([^\n]*?)~~""")
    private val LINK_REGEX = Regex("""\[([^\]]+)]\(([^)]+)\)""")
    private val MULTI_SPACE_REGEX = Regex(""" {2,}""")
    private val MULTI_NEWLINE_REGEX = Regex("""\n{3,}""")

    fun stripInlineMarkdown(input: String): String {
        return input
            .replace(INLINE_CODE_REGEX, "$1")
            .replace(BOLD_ASTERISK_REGEX, "$1")
            .replace(BOLD_UNDER_REGEX, "$1")
            .replace(ITALIC_ASTERISK_REGEX, "$1$2")
            .replace(ITALIC_UNDER_REGEX, "$1$2")
            .replace(STRIKE_REGEX, "$1")
            .replace(LINK_REGEX, "$1 ($2)")
            .replace(MULTI_SPACE_REGEX, " ")
            .trim()
    }

    fun cleanAIText(raw: String?): String {
        if (raw.isNullOrEmpty()) return ""
        val text = raw.replace("\r\n", "\n").replace("\r", "\n").trim()
        if (text.isEmpty()) return ""

        val linesRaw = text.split("\n").toMutableList()
        stripOuterMarkdownWrapper(linesRaw)
        stripConversationalWrappers(linesRaw)

        if (linesRaw.isEmpty()) return ""

        val parsedBlocks = parseStructuredBlocks(linesRaw)
        val reindexed = reindexNumberedSequences(parsedBlocks)
        return renderBlocks(reindexed)
    }

    private fun stripOuterMarkdownWrapper(lines: MutableList<String>) {
        trimEdgeBlanksAndRules(lines)
        if (lines.size >= 2 &&
            CODE_FENCE_REGEX.matches(lines.first().trim()) &&
            CODE_FENCE_REGEX.matches(lines.last().trim())
        ) {
            lines.removeAt(lines.lastIndex)
            lines.removeAt(0)
            trimEdgeBlanksAndRules(lines)
        }
    }

    private fun trimEdgeBlanksAndRules(lines: MutableList<String>) {
        while (lines.isNotEmpty()) {
            val t = lines.first().trim()
            if (t.isEmpty() || HR_REGEX.matches(t)) lines.removeAt(0) else break
        }
        while (lines.isNotEmpty()) {
            val t = lines.last().trim()
            if (t.isEmpty() || HR_REGEX.matches(t)) lines.removeAt(lines.lastIndex) else break
        }
    }

    private fun stripConversationalWrappers(lines: MutableList<String>) {
        // Strip up to 5 conversational intro lines at the top, skipping intermediate blanks/rules
        var topRemoved = 0
        while (topRemoved < 5 && countNonEmptyContentLines(lines) > 1) {
            trimEdgeBlanksAndRules(lines)
            val first = lines.firstOrNull()?.trim().orEmpty()
            if (first.isEmpty()) break
            if (isConversationalPreamble(first) && hasSubstantiveContentAfter(lines, 1)) {
                lines.removeAt(0)
                topRemoved++
            } else {
                break
            }
        }

        // Strip up to 5 conversational closing lines/questions at the bottom
        var bottomRemoved = 0
        while (bottomRemoved < 5 && countNonEmptyContentLines(lines) > 1) {
            trimEdgeBlanksAndRules(lines)
            val last = lines.lastOrNull()?.trim().orEmpty()
            if (last.isEmpty()) break
            if (isConversationalOutro(last) && hasSubstantiveContentBefore(lines, lines.lastIndex - 1)) {
                lines.removeAt(lines.lastIndex)
                bottomRemoved++
            } else {
                break
            }
        }

        trimEdgeBlanksAndRules(lines)
    }

    private fun countNonEmptyContentLines(lines: List<String>): Int =
        lines.count { t -> t.trim().let { it.isNotEmpty() && !HR_REGEX.matches(it) && !CODE_FENCE_REGEX.matches(it) } }

    private fun hasSubstantiveContentAfter(lines: List<String>, startIdx: Int): Boolean {
        for (i in startIdx until lines.size) {
            val t = lines[i].trim()
            if (t.isNotEmpty() && !HR_REGEX.matches(t) && !CODE_FENCE_REGEX.matches(t)) {
                return true
            }
        }
        return false
    }

    private fun hasSubstantiveContentBefore(lines: List<String>, endIdx: Int): Boolean {
        for (i in endIdx downTo 0) {
            val t = lines[i].trim()
            if (t.isNotEmpty() && !HR_REGEX.matches(t) && !CODE_FENCE_REGEX.matches(t)) {
                return true
            }
        }
        return false
    }

    private fun isConversationalPreamble(line: String): Boolean {
        if (STRUCTURED_LINE_REGEX.matches(line)) return false
        val stripped = stripInlineMarkdown(line)
        if (stripped.length > 220) return false
        return PREAMBLE_PATTERNS.any { it.containsMatchIn(stripped) }
    }

    private fun isConversationalOutro(line: String): Boolean {
        if (STRUCTURED_LINE_REGEX.matches(line)) return false
        val stripped = stripInlineMarkdown(line)
        if (stripped.length > 220) return false
        return OUTRO_PATTERNS.any { it.containsMatchIn(stripped) }
    }

    private sealed interface FormattedLine {
        data object Blank : FormattedLine
        data class Heading(val text: String, val trailingBlank: Boolean) : FormattedLine
        data class Bullet(val indent: String, val text: String) : FormattedLine
        data class Numbered(val indent: String, val originalNumber: Int, val text: String) : FormattedLine
        data class Paragraph(val text: String) : FormattedLine
    }

    private fun parseStructuredBlocks(linesRaw: List<String>): List<FormattedLine> {
        val out = mutableListOf<FormattedLine>()
        var currentType: String? = null

        fun pushBlank() {
            if (out.isNotEmpty() && out.last() !== FormattedLine.Blank) {
                out.add(FormattedLine.Blank)
            }
        }

        for (rawLine in linesRaw) {
            val line = rawLine.replace("\t", "  ").trimEnd()
            val trimmed = line.trim()

            if (HR_REGEX.matches(trimmed) || CODE_FENCE_REGEX.matches(trimmed)) {
                continue
            }

            if (trimmed.isEmpty()) {
                pushBlank()
                currentType = null
                continue
            }

            val mdHeading = MD_HEADING_REGEX.matchEntire(trimmed)
            if (mdHeading != null) {
                val headingText = stripInlineMarkdown(mdHeading.groupValues[1]).trimEnd(':')
                if (headingText.isNotEmpty()) {
                    pushBlank()
                    out.add(FormattedLine.Heading(headingText, trailingBlank = true))
                    pushBlank()
                    currentType = "heading"
                }
                continue
            }

            val boldHeader = BOLD_HEADER_REGEX.matchEntire(trimmed)
            if (boldHeader != null) {
                val headerText = stripInlineMarkdown(boldHeader.groupValues[1]).trimEnd(':')
                if (headerText.isNotEmpty()) {
                    pushBlank()
                    out.add(FormattedLine.Heading("$headerText:", trailingBlank = false))
                    currentType = "heading"
                }
                continue
            }

            val checkboxMatch = CHECKBOX_BULLET_REGEX.matchEntire(line)
            if (checkboxMatch != null) {
                if (currentType != null && currentType != "list" && currentType != "heading") {
                    pushBlank()
                }
                val indent = if (checkboxMatch.groupValues[1].length >= 2) "  " else ""
                val mark = if (checkboxMatch.groupValues[2].equals("x", ignoreCase = true)) "[x]" else "[ ]"
                val item = stripInlineMarkdown(checkboxMatch.groupValues[3])
                if (item.isNotEmpty()) {
                    out.add(FormattedLine.Bullet(indent, "$mark $item"))
                    currentType = "list"
                }
                continue
            }

            val bulletMatch = BULLET_REGEX.matchEntire(line)
            if (bulletMatch != null) {
                if (currentType != null && currentType != "list" && currentType != "heading") {
                    pushBlank()
                }
                val indent = if (bulletMatch.groupValues[1].length >= 2) "  " else ""
                val item = stripInlineMarkdown(bulletMatch.groupValues[2])
                if (item.isNotEmpty()) {
                    out.add(FormattedLine.Bullet(indent, item))
                    currentType = "list"
                }
                continue
            }

            val numMatch = NUM_LIST_REGEX.matchEntire(line)
            if (numMatch != null) {
                val num = numMatch.groupValues[2].toIntOrNull()
                if (num != null) {
                    if (currentType != null && currentType != "list" && currentType != "heading") {
                        pushBlank()
                    }
                    val indent = if (numMatch.groupValues[1].length >= 2) "  " else ""
                    val item = stripInlineMarkdown(numMatch.groupValues[3])
                    if (item.isNotEmpty()) {
                        out.add(FormattedLine.Numbered(indent, num, item))
                        currentType = "list"
                    }
                    continue
                }
            }

            val cleanedLine = stripInlineMarkdown(trimmed.removePrefix("> ").removePrefix(">"))
            if (cleanedLine.isEmpty()) continue

            if (COLON_HEADING_REGEX.matches(cleanedLine)) {
                pushBlank()
                out.add(FormattedLine.Heading(cleanedLine, trailingBlank = false))
                currentType = "heading"
                continue
            }

            if (currentType == "list") {
                pushBlank()
            }
            out.add(FormattedLine.Paragraph(cleanedLine))
            currentType = "para"
        }

        return out
    }

    private fun reindexNumberedSequences(lines: List<FormattedLine>): List<FormattedLine> {
        var topCounter = 0
        var nestedCounter = 0
        var sawHeadingSinceLastNumber = false

        return lines.map { entry ->
            when (entry) {
                is FormattedLine.Heading -> {
                    sawHeadingSinceLastNumber = true
                    nestedCounter = 0
                    entry
                }
                is FormattedLine.Numbered -> {
                    val isYearLike = entry.originalNumber in 1900..2100 &&
                        topCounter == 0 &&
                        entry.indent.isEmpty()
                    if (isYearLike) {
                        entry
                    } else if (entry.indent.isNotEmpty()) {
                        nestedCounter++
                        entry.copy(originalNumber = nestedCounter)
                    } else {
                        // Start fresh at 1. only when a genuine new section heading precedes an explicit "1."
                        if (topCounter > 0 && sawHeadingSinceLastNumber && entry.originalNumber == 1) {
                            topCounter = 0
                        }
                        topCounter++
                        nestedCounter = 0
                        sawHeadingSinceLastNumber = false
                        entry.copy(originalNumber = topCounter)
                    }
                }
                is FormattedLine.Bullet -> entry
                is FormattedLine.Paragraph -> {
                    nestedCounter = 0
                    entry
                }
                FormattedLine.Blank -> entry
            }
        }
    }

    private fun renderBlocks(lines: List<FormattedLine>): String {
        val out = mutableListOf<String>()
        for (line in lines) {
            when (line) {
                FormattedLine.Blank -> {
                    if (out.isNotEmpty() && out.last() != "") {
                        out.add("")
                    }
                }
                is FormattedLine.Heading -> out.add(line.text)
                is FormattedLine.Bullet -> out.add("${line.indent}• ${line.text}")
                is FormattedLine.Numbered -> out.add("${line.indent}${line.originalNumber}. ${line.text}")
                is FormattedLine.Paragraph -> out.add(line.text)
            }
        }
        return out.joinToString("\n")
            .replace(MULTI_NEWLINE_REGEX, "\n\n")
            .trim()
    }
}
