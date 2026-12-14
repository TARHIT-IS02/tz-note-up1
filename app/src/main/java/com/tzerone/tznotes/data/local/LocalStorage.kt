package com.tzerone.tznotes.data.local

import android.content.Context
import android.content.SharedPreferences
import com.tzerone.tznotes.data.model.AppSettings
import com.tzerone.tznotes.data.model.BuiltInTabType
import com.tzerone.tznotes.data.model.FooterPresetIcon
import com.tzerone.tznotes.data.model.FooterTabItem
import com.tzerone.tznotes.data.model.HistorySnapshot
import com.tzerone.tznotes.data.model.Note
import com.tzerone.tznotes.data.model.NoteLabel
import com.tzerone.tznotes.data.model.SavedAccount
import com.tzerone.tznotes.data.model.SortMode
import com.tzerone.tznotes.data.model.ThemeMode
import com.tzerone.tznotes.domain.ColorUtils
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.Executors

class LocalStorage(context: Context) {

    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val ioExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "tz-notes-io").apply { isDaemon = true }
    }

    private val stateLock = Any()
    private var settingsCache: AppSettings? = null
    private var settingsWriteVersion: Long = 0L
    private var savedAccountsCache: List<SavedAccount>? = null
    private var accountsWriteVersion: Long = 0L
    private var activeUidLoaded: Boolean = false
    private var activeUidCache: String? = null
    private var sortModeCache: SortMode? = null

    private val historyLock = Any()
    private val historyCacheByUid = LinkedHashMap<String, MutableMap<String, List<HistorySnapshot>>>()
    private val historyWriteVersions = HashMap<String, Long>()

    private val notesLock = Any()
    private val notesCache = HashMap<String, List<Note>>()
    private val notesWriteVersions = HashMap<String, Long>()

    fun loadSettings(): AppSettings {
        synchronized(stateLock) {
            settingsCache?.let { return it }
        }
        val raw = prefs.getString(KEY_SETTINGS, null)
        val parsed = if (raw == null) {
            AppSettings()
        } else {
            try {
                val obj = JSONObject(raw)
                val footerTabs = parseFooterTabs(obj)
                val landingId = obj.optString("defaultLandingTabId", FooterTabItem.TAB_ID_HOME)
                    .ifBlank { FooterTabItem.TAB_ID_HOME }
                AppSettings(
                    themeMode = ThemeMode.fromKey(obj.optString("themeMode", ThemeMode.SYSTEM.key)),
                    accentColorHex = ColorUtils.normalizeHexOrDefault(
                        obj.optString("accentColorHex", AppSettings.DEFAULT_ACCENT_HEX),
                        AppSettings.DEFAULT_ACCENT_HEX
                    ),
                    footerTabs = footerTabs,
                    defaultLandingTabId = landingId,
                    showFooterLabels = obj.optBoolean("showFooterLabels", false),
                    fabEdit = obj.optBoolean("fabEdit", true),
                    fabPaste = obj.optBoolean("fabPaste", true),
                    fabCopy = obj.optBoolean("fabCopy", true),
                    aiFormat = obj.optBoolean("aiFormat", true),
                    wordCount = obj.optBoolean("wordCount", true),
                    swipeNav = obj.optBoolean("swipeNav", true),
                    pullToRefresh = obj.optBoolean("pullToRefresh", true),
                    screenPrivacy = obj.optBoolean("screenPrivacy", false)
                )
            } catch (_: Exception) {
                AppSettings()
            }
        }
        synchronized(stateLock) {
            return settingsCache ?: parsed.also { settingsCache = it }
        }
    }

    fun saveSettings(settings: AppSettings) {
        val safeAccent = ColorUtils.normalizeHexOrDefault(
            settings.accentColorHex,
            AppSettings.DEFAULT_ACCENT_HEX
        )
        val normalized = settings.copy(accentColorHex = safeAccent)
        val version: Long
        synchronized(stateLock) {
            settingsCache = normalized
            settingsWriteVersion += 1L
            version = settingsWriteVersion
        }
        ioExecutor.execute {
            val serialized = serializeSettingsJson(normalized)
            synchronized(stateLock) {
                if (settingsWriteVersion != version) return@execute
                prefs.edit().putString(KEY_SETTINGS, serialized).apply()
            }
        }
    }

    private fun serializeSettingsJson(settings: AppSettings): String {
        val tabsArr = JSONArray()
        for (tab in settings.footerTabs) {
            tabsArr.put(
                JSONObject().apply {
                    put("id", tab.id)
                    put("title", tab.title)
                    put("iconKey", tab.iconKey)
                    put("customSvg", tab.customSvg)
                    put("isEnabled", tab.isEnabled)
                    if (tab.builtInType != null) {
                        put("builtInType", tab.builtInType.key)
                    }
                }
            )
        }
        return JSONObject().apply {
            put("themeMode", settings.themeMode.key)
            put("accentColorHex", settings.accentColorHex)
            put("footerTabs", tabsArr)
            put("defaultLandingTabId", settings.defaultLandingTabId)
            put("showFooterLabels", settings.showFooterLabels)
            put("fabEdit", settings.fabEdit)
            put("fabPaste", settings.fabPaste)
            put("fabCopy", settings.fabCopy)
            put("aiFormat", settings.aiFormat)
            put("wordCount", settings.wordCount)
            put("swipeNav", settings.swipeNav)
            put("pullToRefresh", settings.pullToRefresh)
            put("screenPrivacy", settings.screenPrivacy)
        }.toString()
    }

    private fun parseFooterTabs(obj: JSONObject): List<FooterTabItem> {
        val arr = obj.optJSONArray("footerTabs")
        if (arr != null && arr.length() > 0) {
            val parsed = ArrayList<FooterTabItem>(arr.length())
            val seenIds = HashSet<String>()
            for (i in 0 until arr.length()) {
                val item = arr.optJSONObject(i) ?: continue
                val id = item.optString("id", "").trim()
                if (id.isEmpty() || !seenIds.add(id)) continue
                val builtIn = BuiltInTabType.fromKey(item.optString("builtInType", ""))
                val title = item.optString("title", "").trim()
                    .ifEmpty { builtIn?.toAppView()?.title ?: "Section" }
                val iconKey = item.optString("iconKey", FooterPresetIcon.NOTES.key)
                    .ifBlank { FooterPresetIcon.NOTES.key }
                val customSvg = item.optString("customSvg", "")
                val isEnabled = item.optBoolean("isEnabled", true)
                parsed.add(
                    FooterTabItem(
                        id = id,
                        title = title,
                        iconKey = iconKey,
                        customSvg = customSvg,
                        isEnabled = isEnabled,
                        builtInType = builtIn
                    )
                )
            }
            if (parsed.isNotEmpty()) return parsed
        }
        // Migrate legacy navHome/navPin/navCode booleans if present
        val navPin = obj.optBoolean("navPin", true)
        val navHome = obj.optBoolean("navHome", true)
        val navCode = obj.optBoolean("navCode", true)
        return FooterTabItem.defaultTabs().map { tab ->
            when (tab.builtInType) {
                BuiltInTabType.PINNED -> tab.copy(isEnabled = navPin)
                BuiltInTabType.HOME -> tab.copy(isEnabled = navHome)
                BuiltInTabType.CODE -> tab.copy(isEnabled = navCode)
                null -> tab
            }
        }
    }

    fun loadSavedAccounts(): List<SavedAccount> {
        synchronized(stateLock) {
            savedAccountsCache?.let { return it }
        }
        val raw = prefs.getString(KEY_SAVED_ACCOUNTS, null)
        val parsed = if (raw == null) {
            emptyList()
        } else {
            try {
                val arr = JSONArray(raw)
                val list = ArrayList<SavedAccount>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val uid = o.optString("uid", "").trim()
                    if (uid.isEmpty()) continue
                    list.add(
                        SavedAccount(
                            uid = uid,
                            displayName = o.optString("displayName", ""),
                            email = o.optString("email", ""),
                            photoUrl = o.optString("photoUrl", ""),
                            lastActiveAt = o.optLong("lastActiveAt", 0L)
                        )
                    )
                }
                list.sortedByDescending { it.lastActiveAt }
            } catch (_: Exception) {
                emptyList()
            }
        }
        synchronized(stateLock) {
            return savedAccountsCache ?: parsed.also { savedAccountsCache = it }
        }
    }

    fun upsertSavedAccount(account: SavedAccount): List<SavedAccount> {
        if (account.uid.isBlank()) return loadSavedAccounts()
        val updated: List<SavedAccount>
        val version: Long
        synchronized(stateLock) {
            val current = savedAccountsCache ?: loadSavedAccountsLocked()
            val existing = current.filterNot { it.uid == account.uid }
            updated = (listOf(account) + existing).sortedByDescending { it.lastActiveAt }
            savedAccountsCache = updated
            accountsWriteVersion += 1L
            version = accountsWriteVersion
        }
        saveAccountsListAsync(updated, version)
        return updated
    }

    fun removeSavedAccount(uid: String): List<SavedAccount> {
        val updated: List<SavedAccount>
        val version: Long
        synchronized(stateLock) {
            val current = savedAccountsCache ?: loadSavedAccountsLocked()
            updated = current.filterNot { it.uid == uid }
            savedAccountsCache = updated
            accountsWriteVersion += 1L
            version = accountsWriteVersion
        }
        saveAccountsListAsync(updated, version)
        if (loadActiveAccountUid() == uid) {
            saveActiveAccountUid(null)
        }
        return updated
    }

    private fun loadSavedAccountsLocked(): List<SavedAccount> {
        val raw = prefs.getString(KEY_SAVED_ACCOUNTS, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<SavedAccount>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val uid = o.optString("uid", "").trim()
                if (uid.isEmpty()) continue
                list.add(
                    SavedAccount(
                        uid = uid,
                        displayName = o.optString("displayName", ""),
                        email = o.optString("email", ""),
                        photoUrl = o.optString("photoUrl", ""),
                        lastActiveAt = o.optLong("lastActiveAt", 0L)
                    )
                )
            }
            list.sortedByDescending { it.lastActiveAt }.also { savedAccountsCache = it }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveAccountsListAsync(accounts: List<SavedAccount>, version: Long) {
        ioExecutor.execute {
            val arr = JSONArray()
            for (acc in accounts) {
                arr.put(
                    JSONObject().apply {
                        put("uid", acc.uid)
                        put("displayName", acc.displayName)
                        put("email", acc.email)
                        put("photoUrl", acc.photoUrl)
                        put("lastActiveAt", acc.lastActiveAt)
                    }
                )
            }
            val encoded = arr.toString()
            synchronized(stateLock) {
                if (accountsWriteVersion != version) return@execute
                prefs.edit().putString(KEY_SAVED_ACCOUNTS, encoded).apply()
            }
        }
    }

    fun loadActiveAccountUid(): String? {
        synchronized(stateLock) {
            if (activeUidLoaded) return activeUidCache
        }
        val stored = prefs.getString(KEY_ACTIVE_ACCOUNT_UID, null)?.takeIf { it.isNotBlank() }
        synchronized(stateLock) {
            if (!activeUidLoaded) {
                activeUidCache = stored
                activeUidLoaded = true
            }
            return activeUidCache
        }
    }

    fun saveActiveAccountUid(uid: String?) {
        val clean = uid?.takeIf { it.isNotBlank() }
        synchronized(stateLock) {
            activeUidCache = clean
            activeUidLoaded = true
        }
        val editor = prefs.edit()
        if (clean == null) {
            editor.remove(KEY_ACTIVE_ACCOUNT_UID)
        } else {
            editor.putString(KEY_ACTIVE_ACCOUNT_UID, clean)
        }
        editor.apply()
    }

    fun loadSortMode(): SortMode {
        synchronized(stateLock) {
            sortModeCache?.let { return it }
        }
        val loaded = SortMode.fromKey(prefs.getString(KEY_SORT, SortMode.NEWEST.key))
        synchronized(stateLock) {
            return sortModeCache ?: loaded.also { sortModeCache = it }
        }
    }

    fun saveSortMode(mode: SortMode) {
        synchronized(stateLock) {
            sortModeCache = mode
        }
        prefs.edit().putString(KEY_SORT, mode.key).apply()
    }

    fun getNoteHistory(uid: String, noteId: String): List<HistorySnapshot> {
        if (uid.isBlank() || noteId.isBlank()) return emptyList()
        synchronized(historyLock) {
            val map = getOrLoadHistoryMapLocked(uid)
            return map[noteId].orEmpty()
        }
    }

    fun saveRecoverySnapshot(uid: String, noteId: String, snap: HistorySnapshot) {
        if (uid.isBlank() || noteId.isBlank() || !snap.hasContent()) return
        val snapshotToWrite: Map<String, List<HistorySnapshot>>
        val version: Long
        synchronized(historyLock) {
            val map = getOrLoadHistoryMapLocked(uid)
            val list = map[noteId].orEmpty().toMutableList()

            if (snap.sessionId.isNotBlank()) {
                val existingIdx = list.indexOfFirst { it.sessionId == snap.sessionId }
                if (existingIdx >= 0) {
                    val existing = list[existingIdx]
                    if (existing.contentEquals(snap) && existing.milestone == snap.milestone) return
                    list.removeAt(existingIdx)
                    val remainingTop = list.firstOrNull()
                    if (remainingTop == null || !remainingTop.contentEquals(snap)) {
                        list.add(0, snap)
                    }
                } else {
                    val latest = list.firstOrNull()
                    if (latest != null && latest.contentEquals(snap)) return
                    list.add(0, snap)
                }
            } else {
                val latest = list.firstOrNull()
                if (latest != null && latest.contentEquals(snap)) return
                list.add(0, snap)
            }

            if (list.size > MAX_HISTORY_ENTRIES) {
                list.subList(MAX_HISTORY_ENTRIES, list.size).clear()
            }
            map[noteId] = list.toList()
            snapshotToWrite = map.mapValues { it.value.toList() }
            version = (historyWriteVersions[uid] ?: 0L) + 1L
            historyWriteVersions[uid] = version
        }
        val key = historyKeyForUid(uid)
        ioExecutor.execute {
            val serialized = serializeHistoryJson(snapshotToWrite)
            synchronized(historyLock) {
                if (historyWriteVersions[uid] != version) return@execute
                prefs.edit().putString(key, serialized).apply()
            }
        }
    }

    private fun getOrLoadHistoryMapLocked(uid: String): MutableMap<String, List<HistorySnapshot>> {
        historyCacheByUid[uid]?.let { return it }
        val loaded = readAllHistory(historyKeyForUid(uid)).toMutableMap()
        if (historyCacheByUid.size >= MAX_CACHED_ACCOUNTS) {
            val oldestKey = historyCacheByUid.keys.firstOrNull()
            if (oldestKey != null) historyCacheByUid.remove(oldestKey)
        }
        historyCacheByUid[uid] = loaded
        return loaded
    }

    private fun readAllHistory(key: String): Map<String, List<HistorySnapshot>> {
        val raw = prefs.getString(key, null) ?: return emptyMap()
        return try {
            val root = JSONObject(raw)
            val map = LinkedHashMap<String, List<HistorySnapshot>>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val noteId = keys.next()
                val arr = root.optJSONArray(noteId) ?: continue
                val items = ArrayList<HistorySnapshot>(arr.length())
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    items.add(
                        HistorySnapshot(
                            ts = o.optLong("ts", System.currentTimeMillis()),
                            isCode = o.optBoolean("isCode", false),
                            title = o.optString("title", ""),
                            body = o.optString("body", ""),
                            codeTop = o.optString("codeTop", ""),
                            codeMiddle = o.optString("codeMiddle", ""),
                            codeBottom = o.optString("codeBottom", ""),
                            sessionId = o.optString("sessionId", ""),
                            milestone = o.optString("milestone", "")
                        )
                    )
                }
                map[noteId] = items
            }
            map
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun serializeHistoryJson(map: Map<String, List<HistorySnapshot>>): String {
        val root = JSONObject()
        for ((noteId, list) in map) {
            val arr = JSONArray()
            for (item in list) {
                arr.put(
                    JSONObject().apply {
                        put("ts", item.ts)
                        put("isCode", item.isCode)
                        put("title", item.title)
                        put("body", item.body)
                        put("codeTop", item.codeTop)
                        put("codeMiddle", item.codeMiddle)
                        put("codeBottom", item.codeBottom)
                        if (item.sessionId.isNotEmpty()) put("sessionId", item.sessionId)
                        if (item.milestone.isNotEmpty()) put("milestone", item.milestone)
                    }
                )
            }
            root.put(noteId, arr)
        }
        return root.toString()
    }

    fun hasCompletedLegacyMigration(): Boolean =
        prefs.getBoolean(KEY_LEGACY_MIGRATED, false)

    fun loadLegacyLocalNotes(): List<Note> {
        val raw = prefs.getString(KEY_LEGACY_NOTES_CACHE, null) ?: return emptyList()
        return parseNotesJson(raw)
    }

    fun markLegacyMigrationCompleted(targetUid: String) {
        prefs.edit()
            .putBoolean(KEY_LEGACY_MIGRATED, true)
            .putString(KEY_LEGACY_MIGRATED_UID, targetUid)
            .remove(KEY_LEGACY_NOTES_CACHE)
            .apply()
    }

    fun loadCachedNotes(uid: String): List<Note> {
        if (uid.isBlank()) return emptyList()
        synchronized(notesLock) {
            notesCache[uid]?.let { return it }
        }
        val raw = prefs.getString(notesCacheKeyForUid(uid), null)
        val parsed = if (raw == null) emptyList() else parseNotesJson(raw)
        synchronized(notesLock) {
            return notesCache[uid] ?: parsed.also { notesCache[uid] = it }
        }
    }

    fun getCachedNoteCount(uid: String): Int {
        if (uid.isBlank()) return 0
        return loadCachedNotes(uid).count { !it.trashed }
    }

    fun saveCachedNotes(uid: String, notes: List<Note>) {
        if (uid.isBlank()) return
        val snapshot = notes.toList()
        val version: Long
        synchronized(notesLock) {
            notesCache[uid] = snapshot
            version = (notesWriteVersions[uid] ?: 0L) + 1L
            notesWriteVersions[uid] = version
        }
        val key = notesCacheKeyForUid(uid)
        ioExecutor.execute {
            val encoded = encodeNotesJson(snapshot).toString()
            synchronized(notesLock) {
                if (notesWriteVersions[uid] != version) return@execute
                prefs.edit().putString(key, encoded).apply()
            }
        }
    }

    fun saveCachedNotesSync(uid: String, notes: List<Note>) {
        if (uid.isBlank()) return
        val snapshot = notes.toList()
        val version: Long
        synchronized(notesLock) {
            notesCache[uid] = snapshot
            version = (notesWriteVersions[uid] ?: 0L) + 1L
            notesWriteVersions[uid] = version
        }
        val encoded = encodeNotesJson(snapshot).toString()
        synchronized(notesLock) {
            if (notesWriteVersions[uid] != version) return
            prefs.edit().putString(notesCacheKeyForUid(uid), encoded).commit()
        }
    }

    private fun parseNotesJson(raw: String): List<Note> {
        return try {
            val arr = JSONArray(raw)
            val list = ArrayList<Note>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val labelObj = o.optJSONObject("label")
                val label = if (labelObj != null) {
                    NoteLabel(
                        type = labelObj.optString("type", "custom"),
                        text = labelObj.optString("text", ""),
                        color = labelObj.optString("color", "#FFFFFF"),
                        background = labelObj.optString("background", "rgba(139,92,246,0.18)"),
                        border = labelObj.optString("border", "#8B5CF6")
                    ).normalized()
                } else null
                list.add(
                    Note(
                        id = o.optString("id", ""),
                        title = o.optString("title", ""),
                        body = o.optString("body", ""),
                        isCode = o.optBoolean("isCode", false),
                        codeTop = o.optString("codeTop", ""),
                        codeMiddle = o.optString("codeMiddle", ""),
                        codeBottom = o.optString("codeBottom", ""),
                        pinned = o.optBoolean("pinned", false),
                        archived = o.optBoolean("archived", false),
                        trashed = o.optBoolean("trashed", false),
                        label = label,
                        createdAt = o.optLong("createdAt", 0L),
                        updatedAt = o.optLong("updatedAt", 0L),
                        uid = o.optString("uid", ""),
                        sectionId = o.optString("sectionId", "")
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun encodeNotesJson(notes: List<Note>): JSONArray {
        val arr = JSONArray()
        for (n in notes) {
            val o = JSONObject().apply {
                put("id", n.id)
                put("title", n.title)
                put("body", n.body)
                put("isCode", n.isCode)
                put("codeTop", n.codeTop)
                put("codeMiddle", n.codeMiddle)
                put("codeBottom", n.codeBottom)
                put("pinned", n.pinned)
                put("archived", n.archived)
                put("trashed", n.trashed)
                put("createdAt", n.createdAt)
                put("updatedAt", n.updatedAt)
                put("uid", n.uid)
                put("sectionId", n.sectionId)
                if (n.label != null) {
                    put(
                        "label",
                        JSONObject().apply {
                            put("type", n.label.type)
                            put("text", n.label.text)
                            put("color", n.label.color)
                            put("background", n.label.background)
                            put("border", n.label.border)
                        }
                    )
                }
            }
            arr.put(o)
        }
        return arr
    }

    private fun notesCacheKeyForUid(uid: String): String = "${KEY_NOTES_CACHE_PREFIX}$uid"
    private fun historyKeyForUid(uid: String): String = "${KEY_HISTORY_PREFIX}$uid"

    companion object {
        private const val PREFS_NAME = "tz_notes_storage"
        private const val KEY_SORT = "trove-sort-v1"
        private const val KEY_SETTINGS = "trove-settings-v1"
        private const val KEY_LEGACY_NOTES_CACHE = "trove-notes-cache-v1"
        private const val KEY_NOTES_CACHE_PREFIX = "trove-notes-cache-v2-"
        private const val KEY_HISTORY_PREFIX = "trove-history-v2-"
        private const val KEY_LEGACY_MIGRATED = "trove-legacy-migrated-v1"
        private const val KEY_LEGACY_MIGRATED_UID = "trove-legacy-migrated-uid-v1"
        private const val KEY_SAVED_ACCOUNTS = "trove-saved-accounts-v1"
        private const val KEY_ACTIVE_ACCOUNT_UID = "trove-active-account-uid-v1"
        private const val MAX_CACHED_ACCOUNTS = 8
        const val MAX_HISTORY_ENTRIES = 12
    }
}
