package com.tzerone.tznotes.ui.state

import com.tzerone.tznotes.data.NotesRepository
import com.tzerone.tznotes.data.model.AppView
import com.tzerone.tznotes.data.model.EditorSnapshot
import com.tzerone.tznotes.data.model.HistorySnapshot
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.domain.AiTextFormatter
import com.tzerone.tznotes.domain.SearchReplaceEngine
import com.tzerone.tznotes.domain.TextMatchRange
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

internal class EditorSessionController(
    private val repository: NotesRepository,
    private val scope: CoroutineScope,
    private val _editorState: MutableStateFlow<EditorUiState>,
    private val getCurrentView: () -> AppView,
    private val getActiveSectionId: () -> String,
    private val showToast: (String) -> Unit
) {
    private val undoStack = ArrayList<EditorSnapshot>()
    private val redoStack = ArrayList<EditorSnapshot>()
    private var undoDebounceJob: Job? = null
    private var autoSaveDebounceJob: Job? = null
    private var activeHistorySessionId: String = ""
    private var baselineCapturedForSession: Boolean = false
    private var clearedInCurrentSession: Boolean = false
    private var usedClearActionInSession: Boolean = false

    fun cancelJobs() {
        undoDebounceJob?.cancel()
        autoSaveDebounceJob?.cancel()
    }

    fun openEditor(id: String?) {
        val isNew = id == null
        val note = id?.let { nid -> repository.notes.value.firstOrNull { it.id == nid } }
        if (!isNew && note == null) {
            showToast("Note not found")
            return
        }
        val activeSection = if (isNew) getActiveSectionId() else note?.sectionId.orEmpty()
        val isCode = if (isNew) {
            getCurrentView() == AppView.CODE && activeSection.isEmpty()
        } else {
            note?.isCode == true
        }

        val initTitle = note?.title.orEmpty().take(Note.MAX_TITLE_LENGTH)
        val initBody: String
        val initTop: String
        val initMiddle: String
        val initBottom: String

        if (isCode) {
            initTop = note?.codeTop.orEmpty()
            val rawMid = note?.codeMiddle.orEmpty()
            initBottom = note?.codeBottom.orEmpty()
            initMiddle = if (note != null && initTop.isEmpty() && rawMid.isEmpty() && initBottom.isEmpty() && note.body.isNotEmpty()) {
                note.body
            } else {
                rawMid
            }
            initBody = ""
        } else {
            initBody = note?.body.orEmpty()
            initTop = ""
            initMiddle = ""
            initBottom = ""
        }

        val initialState = EditorUiState(
            isOpen = true,
            sessionKey = id ?: UUID.randomUUID().toString(),
            editingId = id,
            isNew = isNew,
            isCode = isCode,
            isEditing = isNew,
            sectionId = activeSection,
            title = initTitle,
            body = initBody,
            codeTop = initTop,
            codeMiddle = initMiddle,
            codeBottom = initBottom,
            originalTitle = initTitle,
            originalBody = if (isCode) note?.body.orEmpty() else initBody,
            originalCodeTop = initTop,
            originalCodeMiddle = initMiddle,
            originalCodeBottom = initBottom,
            pinned = note?.pinned == true,
            archived = note?.archived == true,
            trashed = note?.trashed == true
        ).withComputedMeta()

        undoStack.clear()
        redoStack.clear()
        undoDebounceJob?.cancel()
        autoSaveDebounceJob?.cancel()
        activeHistorySessionId = UUID.randomUUID().toString()
        baselineCapturedForSession = false
        clearedInCurrentSession = false
        usedClearActionInSession = false
        undoStack.add(initialState.toSnapshot())

        _editorState.value = initialState.copy(canUndo = false, canRedo = false)
    }

    fun enterEditMode() {
        val ed = _editorState.value
        if (!ed.isOpen || ed.isEditing) return
        _editorState.update {
            it.copy(
                isEditing = true,
                searchHighlights = emptyList(),
                activeSelection = null
            )
        }
    }

    fun onTitleChanged(value: String) {
        val clamped = value.take(Note.MAX_TITLE_LENGTH)
        if (clamped.isNotBlank()) clearedInCurrentSession = false
        _editorState.update { it.copy(title = clamped).withComputedMeta() }
        scheduleUndoSnapshot()
        scheduleAutoSave()
    }

    fun onBodyChanged(value: String) {
        if (value.isNotBlank()) clearedInCurrentSession = false
        _editorState.update {
            it.copy(
                body = value,
                searchHighlights = emptyList(),
                activeSelection = null
            ).withComputedMeta()
        }
        scheduleUndoSnapshot()
        scheduleAutoSave()
    }

    fun onCodeTopChanged(value: String) {
        if (value.isNotBlank()) clearedInCurrentSession = false
        _editorState.update { it.copy(codeTop = value).withComputedMeta() }
        scheduleUndoSnapshot()
        scheduleAutoSave()
    }

    fun onCodeMiddleChanged(value: String) {
        if (value.isNotBlank()) clearedInCurrentSession = false
        _editorState.update {
            it.copy(
                codeMiddle = value,
                searchHighlights = emptyList(),
                activeSelection = null
            ).withComputedMeta()
        }
        scheduleUndoSnapshot()
        scheduleAutoSave()
    }

    fun onCodeBottomChanged(value: String) {
        if (value.isNotBlank()) clearedInCurrentSession = false
        _editorState.update { it.copy(codeBottom = value).withComputedMeta() }
        scheduleUndoSnapshot()
        scheduleAutoSave()
    }

    fun clearCodeMiddle() {
        pushUndoSnapshot()
        _editorState.update {
            it.copy(
                codeMiddle = "",
                searchHighlights = emptyList(),
                activeSelection = null
            ).withComputedMeta()
        }
        pushUndoSnapshot()
        scheduleAutoSave()
    }

    fun clearCurrentNoteContent() {
        val ed = _editorState.value
        if (!ed.isOpen) return
        autoSaveDebounceJob?.cancel()
        undoDebounceJob?.cancel()

        val hasAnyContent = ed.title.isNotEmpty() || ed.body.isNotEmpty() ||
            ed.codeTop.isNotEmpty() || ed.codeMiddle.isNotEmpty() || ed.codeBottom.isNotEmpty()

        val noteId = ed.editingId
        if (!ed.isNew && noteId != null && hasAnyContent) {
            saveSessionHistory(
                noteId = noteId,
                ed = ed,
                milestone = "Before clear",
                startNewSessionAfter = true
            )
        }

        pushUndoSnapshot()
        usedClearActionInSession = true
        clearedInCurrentSession = true

        val clearedState = if (ed.isCode) {
            ed.copy(
                title = "",
                body = "",
                codeTop = "",
                codeMiddle = "",
                codeBottom = "",
                isEditing = true,
                searchHighlights = emptyList(),
                activeSelection = null
            )
        } else {
            ed.copy(
                title = "",
                body = "",
                isEditing = true,
                searchHighlights = emptyList(),
                activeSelection = null
            )
        }.withComputedMeta()

        _editorState.value = clearedState
        pushUndoSnapshot()

        if (!clearedState.isNew && noteId != null) {
            val now = System.currentTimeMillis()
            if (clearedState.isCode) {
                repository.patchNote(
                    id = noteId,
                    transform = {
                        it.copy(
                            title = "",
                            body = "",
                            codeTop = "",
                            codeMiddle = "",
                            codeBottom = "",
                            trashed = false,
                            updatedAt = now
                        )
                    },
                    firestorePatch = mapOf(
                        "title" to "",
                        "body" to "",
                        "codeTop" to "",
                        "codeMiddle" to "",
                        "codeBottom" to "",
                        "trashed" to false,
                        "updatedAt" to now
                    )
                )
            } else {
                repository.patchNote(
                    id = noteId,
                    transform = {
                        it.copy(
                            title = "",
                            body = "",
                            trashed = false,
                            updatedAt = now
                        )
                    },
                    firestorePatch = mapOf(
                        "title" to "",
                        "body" to "",
                        "trashed" to false,
                        "updatedAt" to now
                    )
                )
            }
            _editorState.update {
                it.copy(
                    originalTitle = "",
                    originalBody = "",
                    originalCodeTop = "",
                    originalCodeMiddle = "",
                    originalCodeBottom = ""
                )
            }
        }

        showToast("Note cleared")
    }

    private fun scheduleUndoSnapshot() {
        undoDebounceJob?.cancel()
        undoDebounceJob = scope.launch {
            delay(320L)
            pushUndoSnapshot()
        }
    }

    private fun scheduleAutoSave() {
        autoSaveDebounceJob?.cancel()
        autoSaveDebounceJob = scope.launch {
            delay(AUTO_SAVE_DELAY_MS)
            persistDraftSilently()
        }
    }

    private fun persistDraftSilently() {
        val ed = _editorState.value
        if (!ed.isOpen) return
        val title = ed.title.trim().take(Note.MAX_TITLE_LENGTH)

        if (ed.isCode) {
            val cTop = ed.codeTop
            val cMid = ed.codeMiddle
            val cBot = ed.codeBottom
            val combined = Note.combineCodeParts(cTop, cMid, cBot)

            if (ed.isNew) {
                if (title.isEmpty() && combined.isEmpty()) return
                val now = System.currentTimeMillis()
                val note = Note(
                    id = ed.sessionKey.ifBlank { UUID.randomUUID().toString() },
                    title = title,
                    body = combined,
                    isCode = true,
                    codeTop = cTop,
                    codeMiddle = cMid,
                    codeBottom = cBot,
                    pinned = ed.pinned,
                    archived = false,
                    trashed = false,
                    label = null,
                    createdAt = now,
                    updatedAt = now,
                    uid = repository.currentUid.value,
                    sectionId = ed.sectionId
                )
                saveSessionHistory(note.id, ed.copy(title = title, body = combined), milestone = "Edit session")
                repository.createNote(note)
                _editorState.update {
                    it.copy(
                        editingId = note.id,
                        isNew = false,
                        originalTitle = title,
                        originalBody = combined,
                        originalCodeTop = cTop,
                        originalCodeMiddle = cMid,
                        originalCodeBottom = cBot
                    )
                }
                return
            }

            val noteId = ed.editingId ?: return
            if (title.isEmpty() && combined.isEmpty() && !clearedInCurrentSession) return
            val changed = title != ed.originalTitle ||
                cTop != ed.originalCodeTop ||
                cMid != ed.originalCodeMiddle ||
                cBot != ed.originalCodeBottom
            if (!changed) return

            val now = System.currentTimeMillis()
            if (title.isNotEmpty() || combined.isNotEmpty()) {
                saveSessionHistory(noteId, ed.copy(title = title, body = combined), milestone = "Edit session")
            }
            repository.patchNote(
                id = noteId,
                transform = {
                    it.copy(
                        title = title,
                        body = combined,
                        isCode = true,
                        codeTop = cTop,
                        codeMiddle = cMid,
                        codeBottom = cBot,
                        pinned = ed.pinned,
                        updatedAt = now
                    )
                },
                firestorePatch = mapOf(
                    "title" to title,
                    "body" to combined,
                    "isCode" to true,
                    "codeTop" to cTop,
                    "codeMiddle" to cMid,
                    "codeBottom" to cBot,
                    "pinned" to ed.pinned,
                    "updatedAt" to now
                )
            )
            _editorState.update {
                it.copy(
                    originalTitle = title,
                    originalBody = combined,
                    originalCodeTop = cTop,
                    originalCodeMiddle = cMid,
                    originalCodeBottom = cBot
                )
            }
            return
        }

        val body = ed.body.trim()
        if (ed.isNew) {
            if (title.isEmpty() && body.isEmpty()) return
            val now = System.currentTimeMillis()
            val note = Note(
                id = ed.sessionKey.ifBlank { UUID.randomUUID().toString() },
                title = title,
                body = body,
                pinned = ed.pinned,
                archived = false,
                trashed = false,
                label = null,
                createdAt = now,
                updatedAt = now,
                uid = repository.currentUid.value,
                sectionId = ed.sectionId
            )
            saveSessionHistory(note.id, ed.copy(title = title, body = body), milestone = "Edit session")
            repository.createNote(note)
            _editorState.update {
                it.copy(
                    editingId = note.id,
                    isNew = false,
                    originalTitle = title,
                    originalBody = body
                )
            }
            return
        }

        if (!ed.isEditing) return
        val noteId = ed.editingId ?: return
        if (title.isEmpty() && body.isEmpty() && !clearedInCurrentSession) return
        if (title == ed.originalTitle && body == ed.originalBody) return

        val now = System.currentTimeMillis()
        if (title.isNotEmpty() || body.isNotEmpty()) {
            saveSessionHistory(noteId, ed.copy(title = title, body = body), milestone = "Edit session")
        }
        repository.patchNote(
            id = noteId,
            transform = {
                it.copy(
                    title = title,
                    body = body,
                    pinned = ed.pinned,
                    updatedAt = now
                )
            },
            firestorePatch = mapOf(
                "title" to title,
                "body" to body,
                "pinned" to ed.pinned,
                "updatedAt" to now
            )
        )
        _editorState.update {
            it.copy(
                originalTitle = title,
                originalBody = body
            )
        }
    }

    fun pushUndoSnapshot() {
        undoDebounceJob?.cancel()
        val snap = _editorState.value.toSnapshot()
        val top = undoStack.lastOrNull()
        if (top == snap) return
        undoStack.add(snap)
        if (undoStack.size > 60) undoStack.removeAt(0)
        redoStack.clear()
        syncUndoRedoFlags()
    }

    fun undo() {
        undoDebounceJob?.cancel()
        if (undoStack.size <= 1) return
        val current = undoStack.removeAt(undoStack.lastIndex)
        redoStack.add(current)
        val prev = undoStack.last()
        applySnapshot(prev)
        syncUndoRedoFlags()
        val ed = _editorState.value
        if (!ed.isEditing && !ed.isCode) enterEditMode()
        scheduleAutoSave()
    }

    fun redo() {
        undoDebounceJob?.cancel()
        if (redoStack.isEmpty()) return
        val next = redoStack.removeAt(redoStack.lastIndex)
        undoStack.add(next)
        applySnapshot(next)
        syncUndoRedoFlags()
        val ed = _editorState.value
        if (!ed.isEditing && !ed.isCode) enterEditMode()
        scheduleAutoSave()
    }

    private fun applySnapshot(snap: EditorSnapshot) {
        _editorState.update { ed ->
            ed.copy(
                title = snap.title,
                body = if (ed.isCode) ed.body else snap.body,
                codeTop = if (ed.isCode) snap.codeTop else ed.codeTop,
                codeMiddle = if (ed.isCode) snap.codeMiddle else ed.codeMiddle,
                codeBottom = if (ed.isCode) snap.codeBottom else ed.codeBottom,
                searchHighlights = emptyList(),
                activeSelection = null
            ).withComputedMeta()
        }
        val restoredHasContent = snap.title.isNotBlank() || snap.body.isNotBlank() ||
            snap.codeTop.isNotBlank() || snap.codeMiddle.isNotBlank() || snap.codeBottom.isNotBlank()
        clearedInCurrentSession = !restoredHasContent && usedClearActionInSession
    }

    private fun syncUndoRedoFlags() {
        _editorState.update {
            it.copy(
                canUndo = undoStack.size > 1,
                canRedo = redoStack.isNotEmpty()
            )
        }
    }

    fun toggleEditorPin() {
        val ed = _editorState.value
        val nextPin = !ed.pinned
        _editorState.update { it.copy(pinned = nextPin) }
        val noteId = ed.editingId
        if (!ed.isNew && noteId != null) {
            val now = System.currentTimeMillis()
            repository.patchNote(
                id = noteId,
                transform = { it.copy(pinned = nextPin, updatedAt = now) },
                firestorePatch = mapOf("pinned" to nextPin, "updatedAt" to now)
            )
        }
    }

    fun pasteIntoEditor(clipText: String, activeField: Int = 1, selectionStart: Int = 0, selectionEnd: Int = 0) {
        if (clipText.isEmpty()) return
        pushUndoSnapshot()
        if (clipText.isNotBlank()) clearedInCurrentSession = false
        val ed = _editorState.value
        if (ed.isCode) {
            val updated = when {
                activeField == 0 && ed.isEditing -> {
                    val s = selectionStart.coerceIn(0, ed.codeTop.length)
                    val e = selectionEnd.coerceIn(s, ed.codeTop.length)
                    ed.copy(codeTop = ed.codeTop.substring(0, s) + clipText + ed.codeTop.substring(e))
                }
                activeField == 2 && ed.isEditing -> {
                    val s = selectionStart.coerceIn(0, ed.codeBottom.length)
                    val e = selectionEnd.coerceIn(s, ed.codeBottom.length)
                    ed.copy(codeBottom = ed.codeBottom.substring(0, s) + clipText + ed.codeBottom.substring(e))
                }
                else -> {
                    val s = selectionStart.coerceIn(0, ed.codeMiddle.length)
                    val e = selectionEnd.coerceIn(s, ed.codeMiddle.length)
                    val insertAtCursor = activeField == 1 && (selectionStart > 0 || selectionEnd > 0 || ed.codeMiddle.isEmpty())
                    val nextMid = if (insertAtCursor) {
                        ed.codeMiddle.substring(0, s) + clipText + ed.codeMiddle.substring(e)
                    } else if (ed.codeMiddle.isNotEmpty()) {
                        ed.codeMiddle.trimEnd() + "\n" + clipText
                    } else {
                        clipText
                    }
                    val nextCursor = if (insertAtCursor) s + clipText.length else nextMid.length
                    ed.copy(
                        codeMiddle = nextMid,
                        searchHighlights = emptyList(),
                        activeSelection = TextMatchRange(nextCursor, nextCursor)
                    )
                }
            }.withComputedMeta()
            _editorState.value = updated
            pushUndoSnapshot()
            persistCodeChangeIfExisting(updated)
        } else {
            val s = selectionStart.coerceIn(0, ed.body.length)
            val e = selectionEnd.coerceIn(s, ed.body.length)
            val nextBody = if (ed.isEditing && selectionStart >= 0 && selectionEnd >= selectionStart && selectionEnd <= ed.body.length) {
                ed.body.substring(0, s) + clipText + ed.body.substring(e)
            } else {
                val existing = ed.body
                if (existing.isNotEmpty()) existing.trimEnd() + "\n\n" + clipText else clipText
            }
            val nextCursor = if (ed.isEditing) s + clipText.length else nextBody.length
            val updated = ed.copy(
                body = nextBody,
                searchHighlights = emptyList(),
                activeSelection = TextMatchRange(nextCursor, nextCursor)
            ).withComputedMeta()
            _editorState.value = updated
            pushUndoSnapshot()
            persistBodyChangeIfExisting(updated, nextBody.trim())
        }
    }

    fun formatEditorWithAi(focusedCodeField: Int = 1) {
        val ed = _editorState.value
        if (!ed.isOpen) return
        pushUndoSnapshot()

        val noteId = ed.editingId
        if (ed.isCode) {
            val updated = when (focusedCodeField) {
                0 -> {
                    val formatted = AiTextFormatter.cleanAIText(ed.codeTop)
                    if (formatted == ed.codeTop) return
                    ed.copy(codeTop = formatted)
                }
                2 -> {
                    val formatted = AiTextFormatter.cleanAIText(ed.codeBottom)
                    if (formatted == ed.codeBottom) return
                    ed.copy(codeBottom = formatted)
                }
                else -> {
                    val formatted = AiTextFormatter.cleanAIText(ed.codeMiddle)
                    if (formatted == ed.codeMiddle) return
                    ed.copy(codeMiddle = formatted)
                }
            }.withComputedMeta()

            if (!ed.isNew && noteId != null) {
                saveSessionHistory(noteId, ed, milestone = "Before format", startNewSessionAfter = true)
            }
            clearedInCurrentSession = false
            _editorState.value = updated
            pushUndoSnapshot()
            persistCodeChangeIfExisting(updated, milestone = "Formatted", rotateSession = true)
            showToast("Text formatted")
        } else {
            val formatted = AiTextFormatter.cleanAIText(ed.body)
            if (formatted == ed.body) return
            if (!ed.isNew && noteId != null) {
                saveSessionHistory(noteId, ed, milestone = "Before format", startNewSessionAfter = true)
            }
            clearedInCurrentSession = false
            val updated = ed.copy(
                body = formatted,
                searchHighlights = emptyList(),
                activeSelection = null
            ).withComputedMeta()
            _editorState.value = updated
            pushUndoSnapshot()
            persistBodyChangeIfExisting(updated, formatted, milestone = "Formatted", rotateSession = true)
            showToast("Text formatted")
        }
    }

    private fun persistCodeChangeIfExisting(
        updated: EditorUiState,
        milestone: String = "Edit session",
        rotateSession: Boolean = false
    ) {
        if (updated.isNew || updated.editingId == null) return
        saveSessionHistory(updated.editingId, updated, milestone = milestone, startNewSessionAfter = rotateSession)
        val combined = Note.combineCodeParts(updated.codeTop, updated.codeMiddle, updated.codeBottom)
        val now = System.currentTimeMillis()
        repository.patchNote(
            id = updated.editingId,
            transform = {
                it.copy(
                    codeTop = updated.codeTop,
                    codeMiddle = updated.codeMiddle,
                    codeBottom = updated.codeBottom,
                    body = combined,
                    updatedAt = now
                )
            },
            firestorePatch = mapOf(
                "codeTop" to updated.codeTop,
                "codeMiddle" to updated.codeMiddle,
                "codeBottom" to updated.codeBottom,
                "body" to combined,
                "updatedAt" to now
            )
        )
        _editorState.update {
            it.copy(
                originalCodeTop = updated.codeTop,
                originalCodeMiddle = updated.codeMiddle,
                originalCodeBottom = updated.codeBottom,
                originalBody = combined
            )
        }
    }

    private fun persistBodyChangeIfExisting(
        updated: EditorUiState,
        bodyValue: String,
        milestone: String = "Edit session",
        rotateSession: Boolean = false
    ) {
        if (updated.isNew || updated.editingId == null) return
        saveSessionHistory(updated.editingId, updated, milestone = milestone, startNewSessionAfter = rotateSession)
        val now = System.currentTimeMillis()
        repository.patchNote(
            id = updated.editingId,
            transform = { it.copy(body = bodyValue, updatedAt = now) },
            firestorePatch = mapOf("body" to bodyValue, "updatedAt" to now)
        )
        _editorState.update { it.copy(originalBody = bodyValue) }
    }

    fun closeEditor(save: Boolean = true) {
        autoSaveDebounceJob?.cancel()
        if (save) commitEditor()
        undoDebounceJob?.cancel()
        _editorState.value = EditorUiState()
    }

    fun commitEditor() {
        val ed = _editorState.value
        if (!ed.isOpen) return
        val title = ed.title.trim().take(Note.MAX_TITLE_LENGTH)

        if (ed.isCode) {
            val cTop = ed.codeTop
            val cMid = ed.codeMiddle
            val cBot = ed.codeBottom
            val combined = Note.combineCodeParts(cTop, cMid, cBot)

            if (ed.isNew) {
                if (title.isEmpty() && combined.isEmpty()) return
                val now = System.currentTimeMillis()
                val note = Note(
                    id = ed.sessionKey.ifBlank { UUID.randomUUID().toString() },
                    title = title,
                    body = combined,
                    isCode = true,
                    codeTop = cTop,
                    codeMiddle = cMid,
                    codeBottom = cBot,
                    pinned = ed.pinned,
                    archived = false,
                    trashed = false,
                    label = null,
                    createdAt = now,
                    updatedAt = now,
                    uid = repository.currentUid.value,
                    sectionId = ed.sectionId
                )
                saveSessionHistory(note.id, ed.copy(title = title, body = combined), milestone = "Edit session")
                repository.createNote(note)
                return
            }

            val noteId = ed.editingId ?: return
            val changed = title != ed.originalTitle ||
                cTop != ed.originalCodeTop ||
                cMid != ed.originalCodeMiddle ||
                cBot != ed.originalCodeBottom
            if (!changed) return

            val now = System.currentTimeMillis()
            if (title.isEmpty() && combined.isEmpty()) {
                if (clearedInCurrentSession) {
                    repository.patchNote(
                        id = noteId,
                        transform = {
                            it.copy(
                                title = "",
                                body = "",
                                codeTop = "",
                                codeMiddle = "",
                                codeBottom = "",
                                trashed = false,
                                updatedAt = now
                            )
                        },
                        firestorePatch = mapOf(
                            "title" to "",
                            "body" to "",
                            "codeTop" to "",
                            "codeMiddle" to "",
                            "codeBottom" to "",
                            "trashed" to false,
                            "updatedAt" to now
                        )
                    )
                } else {
                    repository.patchNote(
                        id = noteId,
                        transform = { it.copy(trashed = true, updatedAt = now) },
                        firestorePatch = mapOf("trashed" to true, "updatedAt" to now)
                    )
                }
                return
            }
            saveSessionHistory(noteId, ed.copy(title = title, body = combined), milestone = "Edit session")
            repository.patchNote(
                id = noteId,
                transform = {
                    it.copy(
                        title = title,
                        body = combined,
                        isCode = true,
                        codeTop = cTop,
                        codeMiddle = cMid,
                        codeBottom = cBot,
                        pinned = ed.pinned,
                        updatedAt = now
                    )
                },
                firestorePatch = mapOf(
                    "title" to title,
                    "body" to combined,
                    "isCode" to true,
                    "codeTop" to cTop,
                    "codeMiddle" to cMid,
                    "codeBottom" to cBot,
                    "pinned" to ed.pinned,
                    "updatedAt" to now
                )
            )
            return
        }

        val body = ed.body.trim()
        if (ed.isNew) {
            if (title.isEmpty() && body.isEmpty()) return
            val now = System.currentTimeMillis()
            val note = Note(
                id = ed.sessionKey.ifBlank { UUID.randomUUID().toString() },
                title = title,
                body = body,
                pinned = ed.pinned,
                archived = false,
                trashed = false,
                label = null,
                createdAt = now,
                updatedAt = now,
                uid = repository.currentUid.value,
                sectionId = ed.sectionId
            )
            saveSessionHistory(note.id, ed.copy(title = title, body = body), milestone = "Edit session")
            repository.createNote(note)
        } else {
            if (!ed.isEditing) return
            val noteId = ed.editingId ?: return
            if (title == ed.originalTitle && body == ed.originalBody) return
            val now = System.currentTimeMillis()
            if (title.isEmpty() && body.isEmpty()) {
                if (clearedInCurrentSession) {
                    repository.patchNote(
                        id = noteId,
                        transform = { it.copy(title = "", body = "", trashed = false, updatedAt = now) },
                        firestorePatch = mapOf("title" to "", "body" to "", "trashed" to false, "updatedAt" to now)
                    )
                } else {
                    repository.patchNote(
                        id = noteId,
                        transform = { it.copy(trashed = true, updatedAt = now) },
                        firestorePatch = mapOf("trashed" to true, "updatedAt" to now)
                    )
                }
                return
            }
            saveSessionHistory(noteId, ed.copy(title = title, body = body), milestone = "Edit session")
            repository.patchNote(
                id = noteId,
                transform = {
                    it.copy(
                        title = title,
                        body = body,
                        pinned = ed.pinned,
                        updatedAt = now
                    )
                },
                firestorePatch = mapOf(
                    "title" to title,
                    "body" to body,
                    "pinned" to ed.pinned,
                    "updatedAt" to now
                )
            )
        }
    }

    fun persistNewNoteIfNeeded(): Note? {
        val ed = _editorState.value
        if (!ed.isNew) {
            return ed.editingId?.let { id -> repository.notes.value.firstOrNull { it.id == id } }
        }
        val title = ed.title.trim().take(Note.MAX_TITLE_LENGTH)
        val combined = if (ed.isCode) {
            Note.combineCodeParts(ed.codeTop, ed.codeMiddle, ed.codeBottom)
        } else {
            ed.body.trim()
        }
        if (title.isEmpty() && combined.isEmpty()) {
            showToast("Add a title or note first")
            return null
        }
        autoSaveDebounceJob?.cancel()
        val now = System.currentTimeMillis()
        val note = Note(
            id = ed.sessionKey.ifBlank { UUID.randomUUID().toString() },
            title = title,
            body = combined,
            isCode = ed.isCode,
            codeTop = if (ed.isCode) ed.codeTop else "",
            codeMiddle = if (ed.isCode) ed.codeMiddle else "",
            codeBottom = if (ed.isCode) ed.codeBottom else "",
            pinned = ed.pinned,
            archived = false,
            trashed = false,
            label = null,
            createdAt = now,
            updatedAt = now,
            uid = repository.currentUid.value,
            sectionId = ed.sectionId
        )
        repository.createNote(note)
        saveSessionHistory(note.id, ed.copy(title = title, body = combined), milestone = "Edit session")
        _editorState.update {
            it.copy(
                editingId = note.id,
                isNew = false,
                originalTitle = title,
                originalBody = combined,
                originalCodeTop = note.codeTop,
                originalCodeMiddle = note.codeMiddle,
                originalCodeBottom = note.codeBottom
            )
        }
        return note
    }

    private fun ensureBaselineHistoryCaptured(noteId: String, ed: EditorUiState) {
        if (baselineCapturedForSession || ed.isNew) return
        baselineCapturedForSession = true
        val baseline = HistorySnapshot(
            ts = System.currentTimeMillis() - 1L,
            isCode = ed.isCode,
            title = ed.originalTitle,
            body = ed.originalBody,
            codeTop = ed.originalCodeTop,
            codeMiddle = ed.originalCodeMiddle,
            codeBottom = ed.originalCodeBottom,
            sessionId = "",
            milestone = "Previous session"
        )
        if (baseline.hasContent()) {
            repository.saveRecoverySnapshot(noteId, baseline)
        }
    }

    private fun saveSessionHistory(
        noteId: String,
        ed: EditorUiState,
        milestone: String,
        startNewSessionAfter: Boolean = false
    ) {
        if (activeHistorySessionId.isBlank()) {
            activeHistorySessionId = UUID.randomUUID().toString()
        }
        ensureBaselineHistoryCaptured(noteId, ed)
        repository.saveRecoverySnapshot(
            noteId,
            HistorySnapshot(
                ts = System.currentTimeMillis(),
                isCode = ed.isCode,
                title = ed.title,
                body = ed.body,
                codeTop = ed.codeTop,
                codeMiddle = ed.codeMiddle,
                codeBottom = ed.codeBottom,
                sessionId = activeHistorySessionId,
                milestone = milestone
            )
        )
        if (startNewSessionAfter) {
            activeHistorySessionId = UUID.randomUUID().toString()
        }
    }

    fun restoreHistoryEntry(entry: HistorySnapshot) {
        val ed = _editorState.value
        val noteId = ed.editingId
        if (noteId != null) {
            saveSessionHistory(noteId, ed, milestone = "Before restore", startNewSessionAfter = true)
        }
        pushUndoSnapshot()
        clearedInCurrentSession = false
        val restoredTitle = entry.title.take(Note.MAX_TITLE_LENGTH)
        _editorState.update { cur ->
            val next = if (cur.isCode) {
                cur.copy(
                    title = restoredTitle,
                    codeTop = entry.codeTop,
                    codeMiddle = entry.codeMiddle,
                    codeBottom = entry.codeBottom,
                    isEditing = true
                )
            } else {
                cur.copy(
                    title = restoredTitle,
                    body = entry.body,
                    searchHighlights = emptyList(),
                    activeSelection = null,
                    isEditing = true
                )
            }
            next.withComputedMeta()
        }
        pushUndoSnapshot()
        scheduleAutoSave()
        showToast("Snapshot restored")
    }

    fun clearSearchHighlights() {
        if (_editorState.value.searchHighlights.isNotEmpty() || _editorState.value.activeSelection != null) {
            _editorState.update { it.copy(searchHighlights = emptyList(), activeSelection = null) }
        }
    }

    fun executeFindNext(
        rawQuery: String,
        caseSensitive: Boolean,
        useRegex: Boolean,
        wrapAround: Boolean,
        fromIndex: Int
    ): Boolean {
        val regexResult = SearchReplaceEngine.buildRegex(rawQuery, caseSensitive, useRegex)
        if (regexResult.isFailure) {
            showToast("Invalid regular expression")
            return false
        }
        val regex = regexResult.getOrNull()
        if (regex == null) {
            showToast("Enter a word to search")
            return false
        }
        val ed = _editorState.value
        val text = if (ed.isCode) ed.codeMiddle else ed.body
        val nextMatch = SearchReplaceEngine.findNextMatch(text, regex, fromIndex, wrapAround)
        if (nextMatch == null) {
            showToast("No matching word found")
            return false
        }
        val allMatches = SearchReplaceEngine.findAllMatches(text, regex)
        _editorState.update {
            it.copy(
                searchHighlights = allMatches,
                activeSelection = nextMatch
            )
        }
        return true
    }

    fun executeReplaceSingle(
        rawQuery: String,
        replacement: String,
        caseSensitive: Boolean,
        useRegex: Boolean,
        wrapAround: Boolean,
        selStart: Int,
        selEnd: Int
    ) {
        val regexResult = SearchReplaceEngine.buildRegex(rawQuery, caseSensitive, useRegex)
        if (regexResult.isFailure) {
            showToast("Invalid regular expression")
            return
        }
        val regex = regexResult.getOrNull()
        if (regex == null) {
            showToast("Enter a word to search")
            return
        }
        val ed = _editorState.value
        val sourceText = if (ed.isCode) ed.codeMiddle else ed.body
        val result = SearchReplaceEngine.replaceSingle(
            text = sourceText,
            regex = regex,
            replacement = replacement,
            selectionStart = selStart,
            selectionEnd = selEnd,
            wrapAround = wrapAround
        )
        if (result == null) {
            showToast("No matching word found")
            return
        }
        pushUndoSnapshot()
        _editorState.update {
            val next = if (it.isCode) {
                it.copy(
                    codeMiddle = result.newText,
                    searchHighlights = emptyList(),
                    activeSelection = TextMatchRange(result.cursorIndex, result.cursorIndex)
                )
            } else {
                it.copy(
                    isEditing = true,
                    body = result.newText,
                    searchHighlights = emptyList(),
                    activeSelection = TextMatchRange(result.cursorIndex, result.cursorIndex)
                )
            }
            next.withComputedMeta()
        }
        pushUndoSnapshot()
        scheduleAutoSave()
        showToast("Replaced")
    }

    fun executeReplaceAll(
        rawQuery: String,
        replacement: String,
        caseSensitive: Boolean,
        useRegex: Boolean
    ) {
        val regexResult = SearchReplaceEngine.buildRegex(rawQuery, caseSensitive, useRegex)
        if (regexResult.isFailure) {
            showToast("Invalid regular expression")
            return
        }
        val regex = regexResult.getOrNull()
        if (regex == null) {
            showToast("Enter a word to search")
            return
        }
        val ed = _editorState.value
        val sourceText = if (ed.isCode) ed.codeMiddle else ed.body
        val result = SearchReplaceEngine.replaceAll(
            text = sourceText,
            regex = regex,
            replacement = replacement,
            isRegexMode = useRegex
        )
        if (result == null) {
            showToast("No matching word found")
            return
        }
        pushUndoSnapshot()
        _editorState.update {
            val next = if (it.isCode) {
                it.copy(
                    codeMiddle = result.newText,
                    searchHighlights = emptyList(),
                    activeSelection = null
                )
            } else {
                it.copy(
                    isEditing = true,
                    body = result.newText,
                    searchHighlights = emptyList(),
                    activeSelection = null
                )
            }
            next.withComputedMeta()
        }
        pushUndoSnapshot()
        scheduleAutoSave()
        showToast(if (result.replacedCount > 1) "${result.replacedCount} matches replaced" else "1 match replaced")
    }

    companion object {
        private const val AUTO_SAVE_DELAY_MS = 1500L
    }
}
