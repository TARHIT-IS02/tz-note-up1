package com.tzerone.tznotes.ui.state

import androidx.compose.runtime.Immutable
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.data.model.EditorSnapshot
import com.tzerone.tznotes.data.model.FooterTabItem
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.data.model.SavedAccount
import com.tzerone.tznotes.data.model.SortMode
import com.tzerone.tznotes.domain.TextMatchRange

@Immutable
data class ToastState(
    val id: Long = 0L,
    val message: String = "",
    val actionLabel: String? = null,
    val onAction: (() -> Unit)? = null
)

@Immutable
data class AuthUiState(
    val isSignedIn: Boolean = false,
    val isSigningIn: Boolean = false,
    val uid: String? = null,
    val displayName: String? = null,
    val email: String? = null,
    val photoUrl: String? = null,
    val isOfflineSession: Boolean = false,
    val savedAccounts: List<SavedAccount> = emptyList(),
    val errorMessage: String? = null
)

@Immutable
data class ConfirmDialogState(
    val message: String,
    val confirmLabel: String,
    val isDanger: Boolean = true,
    val onConfirm: () -> Unit
)

@Immutable
data class EditorUiState(
    val isOpen: Boolean = false,
    val sessionKey: String = "",
    val editingId: String? = null,
    val isNew: Boolean = false,
    val isCode: Boolean = false,
    val isEditing: Boolean = false,
    val sectionId: String = "",
    val title: String = "",
    val body: String = "",
    val codeTop: String = "",
    val codeMiddle: String = "",
    val codeBottom: String = "",
    val originalTitle: String = "",
    val originalBody: String = "",
    val originalCodeTop: String = "",
    val originalCodeMiddle: String = "",
    val originalCodeBottom: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val trashed: Boolean = false,
    val canUndo: Boolean = false,
    val canRedo: Boolean = false,
    val searchHighlights: List<TextMatchRange> = emptyList(),
    val activeSelection: TextMatchRange? = null,
    val wordCount: Int = 0,
    val charCount: Int = 0
)

internal fun EditorUiState.toSnapshot(): EditorSnapshot = EditorSnapshot(
    isCode = isCode,
    title = title,
    body = body,
    codeTop = codeTop,
    codeMiddle = codeMiddle,
    codeBottom = codeBottom
)

internal fun EditorUiState.withComputedMeta(): EditorUiState {
    val words: Int
    val chars: Int
    if (isCode) {
        words = countWordsFast(title) + countWordsFast(codeTop) + countWordsFast(codeMiddle) + countWordsFast(codeBottom)
        chars = title.length + codeTop.length + codeMiddle.length + codeBottom.length
    } else {
        words = countWordsFast(title) + countWordsFast(body)
        chars = title.length + body.length
    }
    return copy(wordCount = words, charCount = chars)
}

private fun countWordsFast(text: String): Int {
    var count = 0
    var inWord = false
    for (i in 0 until text.length) {
        if (text[i].isWhitespace()) {
            inWord = false
        } else if (!inWord) {
            inWord = true
            count++
        }
    }
    return count
}

internal object NoteListLogic {
    fun getVisibleNotes(
        allNotes: List<Note>,
        forView: AppView,
        query: String,
        sort: SortMode
    ): List<Note> {
        val active = allNotes.filter { !it.trashed && !it.archived }
        var list = when (forView) {
            AppView.HOME -> active.filter { !it.isCode && it.sectionId.isBlank() }
            AppView.PINNED -> active.filter { it.pinned }
            AppView.CODE -> active.filter { it.isCode && it.sectionId.isBlank() }
            AppView.ARCHIVE -> allNotes.filter { it.archived && !it.trashed }
            AppView.TRASH -> allNotes.filter { it.trashed }
        }
        if (query.isNotBlank()) {
            list = list.filter { it.matchesQuery(query) }
        }
        return sortNotes(list, sort)
    }

    fun getVisibleNotesForTab(
        allNotes: List<Note>,
        tab: FooterTabItem?,
        currentView: AppView,
        query: String,
        sort: SortMode
    ): List<Note> {
        if (currentView.isFolder) {
            return getVisibleNotes(allNotes, currentView, query, sort)
        }
        if (tab == null || tab.builtInType != null) {
            val view = tab?.builtInType?.toAppView() ?: currentView
            return getVisibleNotes(allNotes, view, query, sort)
        }
        val active = allNotes.filter { !it.trashed && !it.archived }
        var list = active.filter { it.sectionId == tab.id }
        if (query.isNotBlank()) {
            list = list.filter { it.matchesQuery(query) }
        }
        return sortNotes(list, sort)
    }

    private fun sortNotes(list: List<Note>, sort: SortMode): List<Note> = when (sort) {
        SortMode.NEWEST -> list.sortedByDescending { it.createdAt }
        SortMode.OLDEST -> list.sortedBy { it.createdAt }
        SortMode.AZ -> list.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.alphaKey() })
        SortMode.ZA -> list.sortedWith(compareByDescending(String.CASE_INSENSITIVE_ORDER) { it.alphaKey() })
    }

    fun getEmptyMessage(forView: AppView, query: String): String {
        if (query.isNotBlank()) return "No notes match your search."
        return when (forView) {
            AppView.HOME -> "No notes yet — tap + Create a note to start."
            AppView.PINNED -> "Pin a note to see it here."
            AppView.CODE -> "No code or prompt notes yet — tap + Create a note to start."
            AppView.ARCHIVE -> "Archived notes will appear here."
            AppView.TRASH -> "Trash is empty."
        }
    }

    fun getEmptyMessageForTab(tab: FooterTabItem?, currentView: AppView, query: String): String {
        if (query.isNotBlank()) return "No notes match your search."
        if (currentView.isFolder || tab == null || tab.builtInType != null) {
            val view = if (currentView.isFolder) currentView else (tab?.builtInType?.toAppView() ?: currentView)
            return getEmptyMessage(view, query)
        }
        return "No notes in ${tab.title} yet — tap + Create a note to start."
    }
}

