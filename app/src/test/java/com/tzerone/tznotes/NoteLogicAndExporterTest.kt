package com.tzerone.tznotes

import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.data.model.FooterTabItem
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.data.model.NoteLabel
import com.tzerone.tznotes.data.model.SortMode
import com.tzerone.tznotes.domain.SearchReplaceEngine
import com.tzerone.tznotes.export.NoteExporter
import com.tzerone.tznotes.ui.state.NoteListLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NoteLogicAndExporterTest {

    @Test
    fun noteListLogic_filtersAndSortsViewsCorrectly() {
        val sample = listOf(
            Note(id = "1", title = "Bravo", body = "home note", createdAt = 100L),
            Note(id = "2", title = "Alpha", body = "pinned alpha", pinned = true, createdAt = 300L),
            Note(id = "3", title = "Snippet", isCode = true, codeMiddle = "println(1)", createdAt = 200L),
            Note(id = "4", title = "Old Archived", body = "archived", archived = true, createdAt = 50L),
            Note(id = "5", title = "Deleted", body = "trash", trashed = true, createdAt = 400L),
            Note(id = "6", title = "Custom", body = "sec", sectionId = "sec_1", createdAt = 250L)
        )

        val homeNewest = NoteListLogic.getVisibleNotes(sample, AppView.HOME, "", SortMode.NEWEST)
        assertEquals(listOf("2", "1"), homeNewest.map { it.id })

        val homeAZ = NoteListLogic.getVisibleNotes(sample, AppView.HOME, "", SortMode.AZ)
        assertEquals(listOf("2", "1"), homeAZ.map { it.id })

        val homeZA = NoteListLogic.getVisibleNotes(sample, AppView.HOME, "", SortMode.ZA)
        assertEquals(listOf("1", "2"), homeZA.map { it.id })

        val pinned = NoteListLogic.getVisibleNotes(sample, AppView.PINNED, "", SortMode.NEWEST)
        assertEquals(listOf("2"), pinned.map { it.id })

        val code = NoteListLogic.getVisibleNotes(sample, AppView.CODE, "", SortMode.NEWEST)
        assertEquals(listOf("3"), code.map { it.id })

        val archive = NoteListLogic.getVisibleNotes(sample, AppView.ARCHIVE, "", SortMode.NEWEST)
        assertEquals(listOf("4"), archive.map { it.id })

        val trash = NoteListLogic.getVisibleNotes(sample, AppView.TRASH, "", SortMode.NEWEST)
        assertEquals(listOf("5"), trash.map { it.id })

        val customTab = FooterTabItem(id = "sec_1", title = "Ideas", iconKey = "bulb", builtInType = null)
        val customVisible = NoteListLogic.getVisibleNotesForTab(sample, customTab, AppView.HOME, "", SortMode.NEWEST)
        assertEquals(listOf("6"), customVisible.map { it.id })

        val filtered = NoteListLogic.getVisibleNotes(sample, AppView.HOME, "alpha", SortMode.NEWEST)
        assertEquals(listOf("2"), filtered.map { it.id })
    }

    @Test
    fun noteExporter_sanitizesFilenamesAndFormatsText() {
        assertEquals("Untitled", NoteExporter.sanitizeFilename(null))
        assertEquals("Untitled", NoteExporter.sanitizeFilename(".."))
        assertEquals("My Note v1", NoteExporter.sanitizeFilename("  My:Note/v1*  "))

        assertEquals("Title\n\nBody", NoteExporter.buildShareText(" Title ", "Body  "))
        assertEquals("Only Body", NoteExporter.buildShareText("  ", "Only Body"))

        val labeledNote = Note(
            id = "n1",
            title = "Deploy Checklist",
            body = "Run tests\nBuild APK",
            label = NoteLabel(type = "work", text = "Work", color = "#fff", background = "#111", border = "#222")
        )
        val txt = NoteExporter.buildTxtContent(labeledNote)
        assertTrue(txt.startsWith("Deploy Checklist\n[Work]\n\nRun tests\nBuild APK"))
        assertTrue(txt.endsWith("© TZ Notes"))
    }

    @Test
    fun searchReplaceEngine_indexedFilterMatchesBuildSuggestionsAndHandlesZeroLengthRegex() {
        val text = "Hello hello world HELP"
        val indexed = SearchReplaceEngine.buildWordFrequency(text, caseSensitive = false)
        val filtered = SearchReplaceEngine.filterSuggestions(indexed, "hel", caseSensitive = false)
        val direct = SearchReplaceEngine.buildSuggestions(text, "hel", caseSensitive = false)
        assertEquals(direct, filtered)

        val emptyMatchRegex = Regex("^|$")
        val matches = SearchReplaceEngine.findAllMatches("abc", emptyMatchRegex)
        assertTrue(matches.isEmpty())
    }
}
