package com.example.model.notes

import java.text.Normalizer
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

enum class NoteType {
    TEXT,
    CHECKLIST
}

enum class NoteSection(val spanishLabel: String) {
    ACTIVE("Notas"),
    ARCHIVED("Archivadas"),
    TRASH("Papelera")
}

enum class NoteViewMode {
    GRID,
    LIST
}

enum class NoteSortOrder(val spanishLabel: String) {
    MANUAL("Orden manual"),
    UPDATED_DESC("Más recientes"),
    TITLE_ASC("Título (A–Z)")
}

enum class NoteColorOption(
    val spanishLabel: String,
    val lightColorArgb: Long,
    val darkColorArgb: Long
) {
    DEFAULT("Predeterminado", 0xFFFFFFFF, 0xFF1D222B),
    AMBER("Ámbar Nexo", 0xFFFFF3E0, 0xFF422C16),
    CORAL("Coral", 0xFFFFEBEE, 0xFF4A2024),
    SAGE("Salvia", 0xFFE8F5E9, 0xFF1B3A26),
    TEAL("Turquesa", 0xFFE0F2F1, 0xFF143936),
    SKY("Cielo", 0xFFE3F2FD, 0xFF17314A),
    LAVENDER("Lavanda", 0xFFF3E5F5, 0xFF362143),
    SAND("Arena", 0xFFF7F1E3, 0xFF3B3424),
    SLATE("Pizarra", 0xFFECEFF1, 0xFF263038);

    companion object {
        fun fromNameOrDefault(name: String?): NoteColorOption =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: DEFAULT
    }
}

enum class NoteBackgroundOption(val spanishLabel: String) {
    NONE("Sin fondo"),
    DOTS("Puntos"),
    GRID("Cuadrícula"),
    LINED("Rayas"),
    WAVES("Ondas"),
    SOFT_GRADIENT("Degradado suave");

    companion object {
        fun fromNameOrDefault(name: String?): NoteBackgroundOption =
            entries.firstOrNull { it.name.equals(name, ignoreCase = true) } ?: NONE
    }
}

data class NoteChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String = "",
    val checked: Boolean = false,
    val orderIndex: Int = 0
)

enum class NoteAttachmentKind(val spanishLabel: String) {
    PHOTO("Foto"),
    DRAWING("Dibujo"),
    AUDIO("Audio")
}

data class NoteAttachment(
    val id: String = UUID.randomUUID().toString(),
    val kind: NoteAttachmentKind,
    val localPath: String,
    val displayName: String = "",
    val mimeType: String = "application/octet-stream",
    val durationMs: Long = 0L,
    val orderIndex: Int = 0
)

enum class NoteReminderRepeat(val spanishLabel: String) {
    NONE("Una vez"),
    DAILY("Cada día"),
    WEEKLY("Cada semana"),
    MONTHLY("Cada mes")
}

data class NoteReminder(
    val enabled: Boolean = false,
    val triggerAtMillis: Long? = null,
    val repeat: NoteReminderRepeat = NoteReminderRepeat.NONE,
    val locationLabel: String = "",
    val latitude: Double? = null,
    val longitude: Double? = null,
    val radiusMeters: Float = 150f
)

data class NoteTextSpan(
    val start: Int,
    val end: Int,
    val bold: Boolean = false,
    val italic: Boolean = false,
    val underline: Boolean = false,
    val strikethrough: Boolean = false,
    val headingLevel: Int = 0,
    val highlightColorHex: String? = null,
    val textColorHex: String? = null
)

data class NoteFolder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val manualOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
)

data class NoteLabel(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
)

data class NoteModel(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val type: NoteType = NoteType.TEXT,
    val checklist: List<NoteChecklistItem> = emptyList(),
    val attachments: List<NoteAttachment> = emptyList(),
    val textSpans: List<NoteTextSpan> = emptyList(),
    val color: NoteColorOption = NoteColorOption.DEFAULT,
    val background: NoteBackgroundOption = NoteBackgroundOption.NONE,
    val labelIds: List<String> = emptyList(),
    val folderId: String? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val manualOrder: Int = 0,
    val hiddenFromPreview: Boolean = false,
    val isPinnedInPreview: Boolean = false,
    val previewManualOrder: Int = 0,
    val savedFileUri: String? = null,
    val savedDisplayName: String? = null,
    val reminder: NoteReminder? = null,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L
) {
    val isUnlocated: Boolean
        get() = savedFileUri.isNullOrBlank()

    fun isCompletelyEmpty(): Boolean {
        val hasTitle = title.isNotBlank()
        val hasBody = body.isNotBlank()
        val hasChecklist = checklist.any { it.text.isNotBlank() }
        val hasAttachments = attachments.isNotEmpty()
        return !hasTitle && !hasBody && !hasChecklist && !hasAttachments
    }

    fun effectiveTitle(): String {
        val trimmedTitle = title.trim()
        if (trimmedTitle.isNotEmpty()) return trimmedTitle
        val firstBodyLine = body.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
        if (!firstBodyLine.isNullOrEmpty()) return firstBodyLine.take(60)
        val firstItem = checklist.firstOrNull { it.text.isNotBlank() }?.text?.trim()
        if (!firstItem.isNullOrEmpty()) return firstItem.take(60)
        return "Nota sin título"
    }

    fun previewSnippet(maxLines: Int = 4): String {
        return when {
            type == NoteType.CHECKLIST && checklist.isNotEmpty() -> {
                checklist.sortedBy { it.orderIndex }
                    .take(maxLines)
                    .joinToString("\n") { item ->
                        val box = if (item.checked) "☑" else "☐"
                        "$box ${item.text}"
                    }
            }
            body.isNotBlank() -> body.lines().take(maxLines).joinToString("\n")
            attachments.isNotEmpty() -> attachments.joinToString(" • ") { it.kind.spanishLabel }
            else -> ""
        }
    }

    fun allSearchableText(folderName: String = "", labelNames: List<String> = emptyList()): String {
        val sb = StringBuilder()
        if (title.isNotBlank()) sb.append(title).append('\n')
        if (body.isNotBlank()) sb.append(body).append('\n')
        checklist.forEach { if (it.text.isNotBlank()) sb.append(it.text).append('\n') }
        if (folderName.isNotBlank()) sb.append(folderName).append('\n')
        labelNames.forEach { if (it.isNotBlank()) sb.append(it).append('\n') }
        return sb.toString()
    }
}

object NotesJsonSerializer {
    fun encodeChecklist(items: List<NoteChecklistItem>): String {
        val arr = JSONArray()
        items.forEachIndexed { idx, item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("checked", item.checked)
                    put("orderIndex", idx)
                }
            )
        }
        return arr.toString()
    }

    fun decodeChecklist(raw: String): List<NoteChecklistItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                NoteChecklistItem(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    text = obj.optString("text", ""),
                    checked = obj.optBoolean("checked", false),
                    orderIndex = obj.optInt("orderIndex", i)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeAttachments(items: List<NoteAttachment>): String {
        val arr = JSONArray()
        items.forEachIndexed { idx, item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("kind", item.kind.name)
                    put("localPath", item.localPath)
                    put("displayName", item.displayName)
                    put("mimeType", item.mimeType)
                    put("durationMs", item.durationMs)
                    put("orderIndex", idx)
                }
            )
        }
        return arr.toString()
    }

    fun decodeAttachments(raw: String): List<NoteAttachment> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                val kind = runCatching { NoteAttachmentKind.valueOf(obj.optString("kind")) }
                    .getOrNull() ?: return@mapNotNull null
                NoteAttachment(
                    id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                    kind = kind,
                    localPath = obj.optString("localPath", ""),
                    displayName = obj.optString("displayName", ""),
                    mimeType = obj.optString("mimeType", "application/octet-stream"),
                    durationMs = obj.optLong("durationMs", 0L),
                    orderIndex = obj.optInt("orderIndex", i)
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeSpans(spans: List<NoteTextSpan>): String {
        val arr = JSONArray()
        spans.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("start", s.start)
                    put("end", s.end)
                    put("bold", s.bold)
                    put("italic", s.italic)
                    put("underline", s.underline)
                    put("strikethrough", s.strikethrough)
                    put("headingLevel", s.headingLevel)
                    if (!s.highlightColorHex.isNullOrBlank()) put("highlightColorHex", s.highlightColorHex)
                    if (!s.textColorHex.isNullOrBlank()) put("textColorHex", s.textColorHex)
                }
            )
        }
        return arr.toString()
    }

    fun decodeSpans(raw: String): List<NoteTextSpan> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val obj = arr.optJSONObject(i) ?: return@mapNotNull null
                NoteTextSpan(
                    start = obj.optInt("start", 0),
                    end = obj.optInt("end", 0),
                    bold = obj.optBoolean("bold", false),
                    italic = obj.optBoolean("italic", false),
                    underline = obj.optBoolean("underline", false),
                    strikethrough = obj.optBoolean("strikethrough", false),
                    headingLevel = obj.optInt("headingLevel", 0),
                    highlightColorHex = obj.optString("highlightColorHex", "").takeIf { it.isNotBlank() },
                    textColorHex = obj.optString("textColorHex", "").takeIf { it.isNotBlank() }
                )
            }
        }.getOrDefault(emptyList())
    }

    fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.distinct().forEach { arr.put(it) }
        return arr.toString()
    }

    fun decodeStringList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                arr.optString(i).takeIf { it.isNotBlank() }
            }.distinct()
        }.getOrDefault(emptyList())
    }

    fun encodeReminder(reminder: NoteReminder?): String {
        if (reminder == null || !reminder.enabled) return ""
        return JSONObject().apply {
            put("enabled", true)
            if (reminder.triggerAtMillis != null) put("triggerAtMillis", reminder.triggerAtMillis)
            put("repeat", reminder.repeat.name)
            put("locationLabel", reminder.locationLabel)
            if (reminder.latitude != null) put("latitude", reminder.latitude)
            if (reminder.longitude != null) put("longitude", reminder.longitude)
            put("radiusMeters", reminder.radiusMeters.toDouble())
        }.toString()
    }

    fun decodeReminder(raw: String): NoteReminder? {
        if (raw.isBlank()) return null
        return runCatching {
            val obj = JSONObject(raw)
            if (!obj.optBoolean("enabled", false)) return null
            val repeat = runCatching { NoteReminderRepeat.valueOf(obj.optString("repeat")) }
                .getOrDefault(NoteReminderRepeat.NONE)
            NoteReminder(
                enabled = true,
                triggerAtMillis = if (obj.has("triggerAtMillis")) obj.optLong("triggerAtMillis") else null,
                repeat = repeat,
                locationLabel = obj.optString("locationLabel", ""),
                latitude = if (obj.has("latitude")) obj.optDouble("latitude") else null,
                longitude = if (obj.has("longitude")) obj.optDouble("longitude") else null,
                radiusMeters = obj.optDouble("radiusMeters", 150.0).toFloat()
            )
        }.getOrNull()
    }
}

object NotesFilterRules {
    private val combiningMarksRegex = Regex("\\p{M}+")

    fun foldForSearch(input: String): String {
        if (input.isEmpty()) return ""
        val decomposed = Normalizer.normalize(input, Normalizer.Form.NFD)
        return combiningMarksRegex.replace(decomposed, "").lowercase()
    }

    fun computeVisibleNotes(
        allNotes: List<NoteModel>,
        folders: List<NoteFolder>,
        labels: List<NoteLabel>,
        section: NoteSection,
        selectedFolderId: String? = null,
        selectedLabelId: String? = null,
        onlyUnlocated: Boolean = false,
        query: String = "",
        sortOrder: NoteSortOrder = NoteSortOrder.MANUAL
    ): List<NoteModel> {
        val folderNames = folders.associate { it.id to it.name }
        val labelNames = labels.associate { it.id to it.name }
        val foldedQuery = foldForSearch(query.trim())

        val filtered = allNotes.filter { note ->
            val matchesSection = when (section) {
                NoteSection.ACTIVE -> !note.isTrashed && !note.isArchived
                NoteSection.ARCHIVED -> !note.isTrashed && note.isArchived
                NoteSection.TRASH -> note.isTrashed
            }
            val matchesFolder = when {
                section != NoteSection.ACTIVE -> true
                selectedFolderId != null -> note.folderId == selectedFolderId
                onlyUnlocated -> note.folderId == null
                selectedLabelId != null -> true
                foldedQuery.isNotEmpty() -> true
                else -> note.folderId == null
            }
            val matchesLabel = selectedLabelId == null || selectedLabelId in note.labelIds
            val matchesUnlocated = !onlyUnlocated || (note.isUnlocated && note.folderId == null)

            val fName = note.folderId?.let { folderNames[it] }.orEmpty()
            val lNames = note.labelIds.mapNotNull { labelNames[it] }
            val matchesQuery = foldedQuery.isEmpty() ||
                foldForSearch(note.allSearchableText(fName, lNames)).contains(foldedQuery)

            matchesSection && matchesFolder && matchesLabel && matchesUnlocated && matchesQuery
        }

        return when (sortOrder) {
            NoteSortOrder.MANUAL -> filtered.sortedWith(
                compareByDescending<NoteModel> { it.isPinned && section == NoteSection.ACTIVE }
                    .thenBy { it.manualOrder }
                    .thenByDescending { it.updatedAt }
            )
            NoteSortOrder.UPDATED_DESC -> filtered.sortedWith(
                compareByDescending<NoteModel> { it.isPinned && section == NoteSection.ACTIVE }
                    .thenByDescending { it.updatedAt }
            )
            NoteSortOrder.TITLE_ASC -> filtered.sortedWith(
                compareByDescending<NoteModel> { it.isPinned && section == NoteSection.ACTIVE }
                    .thenBy { it.effectiveTitle().lowercase() }
            )
        }
    }
}
