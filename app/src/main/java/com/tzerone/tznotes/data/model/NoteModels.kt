package com.tzerone.tznotes.data.model

import com.tzerone.tznotes.domain.ColorUtils

enum class AppView(val title: String) {
    HOME("Notes"),
    PINNED("Pinned"),
    CODE("Code"),
    ARCHIVE("Archive"),
    TRASH("Trash");

    val isFolder: Boolean get() = this == ARCHIVE || this == TRASH
}

enum class SortMode(val key: String, val label: String) {
    NEWEST("newest", "Newest first"),
    OLDEST("oldest", "Oldest first"),
    AZ("az", "A to Z"),
    ZA("za", "Z to A");

    companion object {
        fun fromKey(key: String?): SortMode =
            entries.firstOrNull { it.key == key } ?: NEWEST
    }
}

enum class LabelPresetType(val key: String) {
    NONE("none"),
    ULTRA("ultra"),
    HIGH("high"),
    MEDIUM("medium"),
    LOW("low"),
    CUSTOM("custom")
}

data class NoteLabel(
    val type: String = "custom",
    val text: String = "",
    val color: String = "#FFFFFF",
    val background: String = "rgba(139,92,246,0.18)",
    val border: String = "#8B5CF6"
) {
    fun normalized(): NoteLabel? {
        val trimmed = text.trim().take(32)
        if (trimmed.isEmpty()) return null
        return NoteLabel(
            type = type.ifBlank { "custom" },
            text = trimmed,
            color = color.ifBlank { "#FFFFFF" },
            background = background.ifBlank { "rgba(139,92,246,0.18)" },
            border = border.ifBlank { color.ifBlank { "#8B5CF6" } }
        )
    }

    companion object {
        val ULTRA = NoteLabel(
            type = "ultra",
            text = "Ultra",
            color = "#FFFFFF",
            background = "rgba(244,199,36,0.18)",
            border = "#F4C724"
        )
        val HIGH = NoteLabel(
            type = "high",
            text = "High",
            color = "#FFFFFF",
            background = "rgba(229,72,77,0.18)",
            border = "#E5484D"
        )
        val MEDIUM = NoteLabel(
            type = "medium",
            text = "Medium",
            color = "#FFFFFF",
            background = "rgba(74,99,231,0.18)",
            border = "#5F76FF"
        )
        val LOW = NoteLabel(
            type = "low",
            text = "Low",
            color = "#FFFFFF",
            background = "rgba(61,214,140,0.16)",
            border = "#3DD68C"
        )

        fun forPreset(type: LabelPresetType): NoteLabel? = when (type) {
            LabelPresetType.NONE, LabelPresetType.CUSTOM -> null
            LabelPresetType.ULTRA -> ULTRA
            LabelPresetType.HIGH -> HIGH
            LabelPresetType.MEDIUM -> MEDIUM
            LabelPresetType.LOW -> LOW
        }

        fun custom(text: String, hexColor: String): NoteLabel {
            val cleanText = text.trim().take(32)
            val safeHex = ColorUtils.normalizeHexOrDefault(hexColor, "#8B5CF6")
            return NoteLabel(
                type = "custom",
                text = cleanText,
                color = "#FFFFFF",
                background = ColorUtils.hexToRgbaString(safeHex, 0.18f),
                border = safeHex
            )
        }
    }
}

data class SavedAccount(
    val uid: String,
    val displayName: String = "",
    val email: String = "",
    val photoUrl: String = "",
    val lastActiveAt: Long = 0L
)

enum class BuiltInTabType(val key: String) {
    PINNED("pinned"),
    HOME("home"),
    CODE("code");

    fun toAppView(): AppView = when (this) {
        PINNED -> AppView.PINNED
        HOME -> AppView.HOME
        CODE -> AppView.CODE
    }

    companion object {
        fun fromKey(key: String?): BuiltInTabType? =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) }
    }
}

enum class FooterPresetIcon(val key: String, val label: String) {
    PIN("pin", "Pin"),
    NOTES("notes", "Notes"),
    CODE("code", "Code"),
    PROMPTS("prompts", "Prompts"),
    IMAGE("image", "Images"),
    STAR("star", "Star"),
    BOOKMARK("bookmark", "Bookmark"),
    FOLDER("folder", "Folder"),
    CHECKLIST("checklist", "Tasks"),
    BULB("bulb", "Ideas"),
    BOOK("book", "Journal"),
    TAG("tag", "Tag");

    companion object {
        fun fromKey(key: String?): FooterPresetIcon =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: NOTES
    }
}

data class FooterTabItem(
    val id: String,
    val title: String,
    val iconKey: String = FooterPresetIcon.NOTES.key,
    val customSvg: String = "",
    val isEnabled: Boolean = true,
    val builtInType: BuiltInTabType? = null
) {
    val isCustomSvg: Boolean
        get() = iconKey == CUSTOM_SVG_ICON_KEY && customSvg.isNotBlank()

    val isCustomSection: Boolean
        get() = builtInType == null

    companion object {
        const val CUSTOM_SVG_ICON_KEY = "custom_svg"
        const val TAB_ID_PINNED = "pinned"
        const val TAB_ID_HOME = "home"
        const val TAB_ID_CODE = "code"

        fun defaultTabs(): List<FooterTabItem> = listOf(
            FooterTabItem(
                id = TAB_ID_PINNED,
                title = "Pinned",
                iconKey = FooterPresetIcon.PIN.key,
                isEnabled = true,
                builtInType = BuiltInTabType.PINNED
            ),
            FooterTabItem(
                id = TAB_ID_HOME,
                title = "Notes",
                iconKey = FooterPresetIcon.NOTES.key,
                isEnabled = true,
                builtInType = BuiltInTabType.HOME
            ),
            FooterTabItem(
                id = TAB_ID_CODE,
                title = "Code",
                iconKey = FooterPresetIcon.CODE.key,
                isEnabled = true,
                builtInType = BuiltInTabType.CODE
            )
        )
    }
}

data class Note(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val isCode: Boolean = false,
    val codeTop: String = "",
    val codeMiddle: String = "",
    val codeBottom: String = "",
    val pinned: Boolean = false,
    val archived: Boolean = false,
    val trashed: Boolean = false,
    val label: NoteLabel? = null,
    val createdAt: Long = 0L,
    val updatedAt: Long = 0L,
    val uid: String = "",
    val sectionId: String = ""
) {
    fun displayBody(): String = if (isCode) {
        combineCodeParts(codeTop, codeMiddle, codeBottom).ifEmpty { body }
    } else {
        body
    }

    fun alphaKey(): String =
        title.trim().ifEmpty { body.trim() }.lowercase()

    fun matchesQuery(query: String): Boolean {
        val q = query.trim()
        if (q.isEmpty()) return true
        if (title.contains(q, ignoreCase = true) || body.contains(q, ignoreCase = true)) {
            return true
        }
        return isCode && (
            codeTop.contains(q, ignoreCase = true) ||
                codeMiddle.contains(q, ignoreCase = true) ||
                codeBottom.contains(q, ignoreCase = true)
            )
    }

    companion object {
        const val MAX_TITLE_LENGTH = 200

        fun combineCodeParts(top: String?, middle: String?, bottom: String?): String =
            listOf(top.orEmpty().trim(), middle.orEmpty().trim(), bottom.orEmpty().trim())
                .filter { it.isNotEmpty() }
                .joinToString("\n\n")
    }
}

enum class ThemeMode(val key: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SYSTEM
    }
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val accentColorHex: String = DEFAULT_ACCENT_HEX,
    val footerTabs: List<FooterTabItem> = FooterTabItem.defaultTabs(),
    val defaultLandingTabId: String = FooterTabItem.TAB_ID_HOME,
    val showFooterLabels: Boolean = false,
    val fabEdit: Boolean = true,
    val fabPaste: Boolean = true,
    val fabCopy: Boolean = true,
    val aiFormat: Boolean = true,
    val wordCount: Boolean = true,
    val swipeNav: Boolean = true,
    val pullToRefresh: Boolean = true,
    val screenPrivacy: Boolean = false
) {
    fun enabledFooterTabs(): List<FooterTabItem> = footerTabs.filter { it.isEnabled }

    val anyNavVisible: Boolean get() = footerTabs.any { it.isEnabled }

    fun resolveLandingTabId(): String {
        val enabled = enabledFooterTabs()
        return enabled.firstOrNull { it.id == defaultLandingTabId }?.id
            ?: enabled.firstOrNull()?.id
            ?: FooterTabItem.TAB_ID_HOME
    }

    fun findTab(tabId: String): FooterTabItem? = footerTabs.firstOrNull { it.id == tabId }

    companion object {
        const val DEFAULT_ACCENT_HEX = "#4A63E7"
    }
}

data class HistorySnapshot(
    val ts: Long,
    val isCode: Boolean,
    val title: String,
    val body: String,
    val codeTop: String,
    val codeMiddle: String,
    val codeBottom: String,
    val sessionId: String = "",
    val milestone: String = ""
) {
    fun hasContent(): Boolean =
        (title + body + codeTop + codeMiddle + codeBottom).trim().isNotEmpty()

    fun contentEquals(other: HistorySnapshot): Boolean =
        title == other.title &&
            body == other.body &&
            codeTop == other.codeTop &&
            codeMiddle == other.codeMiddle &&
            codeBottom == other.codeBottom

    fun previewText(): String = if (isCode) {
        Note.combineCodeParts(codeTop, codeMiddle, codeBottom).ifEmpty { body }.ifEmpty { "(Empty)" }
    } else {
        body.ifEmpty { "(Empty)" }
    }

    fun wordCount(): Int {
        val full = buildString {
            if (title.isNotBlank()) append(title).append(' ')
            if (isCode) {
                append(Note.combineCodeParts(codeTop, codeMiddle, codeBottom).ifEmpty { body })
            } else {
                append(body)
            }
        }
        var count = 0
        var inWord = false
        for (i in 0 until full.length) {
            if (full[i].isWhitespace()) {
                inWord = false
            } else if (!inWord) {
                inWord = true
                count++
            }
        }
        return count
    }
}

data class EditorSnapshot(
    val isCode: Boolean,
    val title: String,
    val body: String,
    val codeTop: String,
    val codeMiddle: String,
    val codeBottom: String
)

enum class DownloadFormat { PDF, TXT }
enum class PdfTheme { LIGHT, DARK }
