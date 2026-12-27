package com.example.model.notes

import com.example.engine.PdfSearchEngine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Paleta oficial estilo Google Keep adaptada al modo claro y oscuro de NexoDesk
 * manteniendo contraste alto de texto.
 */
enum class NoteColor(
    val spanishLabel: String,
    val lightBgArgb: Long,
    val darkBgArgb: Long,
    val swatchArgb: Long
) {
    DEFAULT("Predeterminado", 0xFFFFFFFF, 0xFF1F242D, 0xFFE2E8F0),
    CORAL("Coral", 0xFFFAAFA8, 0xFF77172E, 0xFFEF6C5D),
    PEACH("Melocotón", 0xFFF39F76, 0xFF692B17, 0xFFE88754),
    SAND("Arena", 0xFFFFF8B8, 0xFF7C4A03, 0xFFF5D85D),
    MINT("Menta", 0xFFE2F6D3, 0xFF264D3B, 0xFF7CC47F),
    SAGE("Salvia", 0xFFB4DDD3, 0xFF0C625D, 0xFF4FB3A2),
    FOG("Niebla", 0xFFD4E4ED, 0xFF256377, 0xFF74AFC8),
    STORM("Tormenta", 0xFFAECCDC, 0xFF284255, 0xFF5A8CA8),
    DUSK("Crepúsculo", 0xFFD3BFDB, 0xFF472E5B, 0xFF9F79B8),
    BLOSSOM("Flor", 0xFFF6E2DD, 0xFF6C394F, 0xFFD98DA4),
    CLAY("Arcilla", 0xFFE9E3D4, 0xFF4B443A, 0xFFBFB19A),
    CHALK("Tiza", 0xFFEFEFF1, 0xFF232427, 0xFFCBD5E1);

    fun backgroundColorLong(isDarkTheme: Boolean): Long =
        if (isDarkTheme) darkBgArgb else lightBgArgb

    companion object {
        fun fromName(raw: String?): NoteColor {
            if (raw.isNullOrBlank()) return DEFAULT
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: DEFAULT
        }
    }
}

enum class NoteExternalFormat(
    val extension: String,
    val mimeType: String,
    val shortLabel: String
) {
    MD("md", "text/markdown", "Markdown (.md)"),
    TXT("txt", "text/plain", "Texto (.txt)"),
    PNG("png", "image/png", "Imagen (.png)");

    companion object {
        fun fromExtension(raw: String?): NoteExternalFormat {
            val normalized = raw?.trim()?.lowercase()?.removePrefix(".")
            return entries.firstOrNull { it.extension == normalized } ?: MD
        }
    }
}

enum class NoteType(val spanishLabel: String) {
    TEXT("Nota de texto"),
    CHECKLIST("Lista de casillas"),
    DRAWING("Dibujo"),
    IMAGE("Imagen"),
    VOICE("Nota de voz");

    fun defaultExternalFormat(): NoteExternalFormat = when (this) {
        TEXT, CHECKLIST, VOICE -> NoteExternalFormat.MD
        DRAWING, IMAGE -> NoteExternalFormat.PNG
    }

    fun supportedExternalFormats(): List<NoteExternalFormat> = when (this) {
        TEXT, CHECKLIST, VOICE -> listOf(NoteExternalFormat.MD, NoteExternalFormat.TXT)
        DRAWING, IMAGE -> listOf(NoteExternalFormat.PNG, NoteExternalFormat.MD, NoteExternalFormat.TXT)
    }

    fun suggestedFilePrefix(): String = when (this) {
        TEXT -> "Nota"
        CHECKLIST -> "Lista"
        DRAWING -> "Dibujo"
        IMAGE -> "Imagen"
        VOICE -> "Nota_de_voz"
    }

    companion object {
        fun fromName(raw: String?): NoteType {
            if (raw.isNullOrBlank()) return TEXT
            return entries.firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: TEXT
        }
    }
}

data class NoteChecklistItem(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val isChecked: Boolean = false
)

data class NoteDrawingPoint(
    val x: Float,
    val y: Float
)

data class NoteDrawingStroke(
    val colorArgb: Int,
    val strokeWidthPx: Float,
    val points: List<NoteDrawingPoint>
)

enum class NoteSortOrder(val spanishLabel: String) {
    PINNED_FIRST("Anclados primero"),
    UPDATED_DESC("Última modificación"),
    TITLE_ASC("Título (A–Z)"),
    COLOR("Por color"),
    MANUAL("Orden manual")
}

enum class NoteSection(val spanishLabel: String) {
    ACTIVE("Notas"),
    ARCHIVED("Archivadas"),
    TRASH("Papelera")
}

data class Note(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val body: String = "",
    val checklistItems: List<NoteChecklistItem> = emptyList(),
    val noteType: NoteType = NoteType.TEXT,
    val color: NoteColor = NoteColor.DEFAULT,
    val labelIds: List<String> = emptyList(),
    val folderId: String? = null,
    val attachmentPath: String? = null,
    val drawingStrokes: List<NoteDrawingStroke> = emptyList(),
    val externalUri: String? = null,
    val externalFormat: String? = null,
    val externalDisplayName: String? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val manualOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = createdAt
) {
    fun hasExternalLink(): Boolean = !externalUri.isNullOrBlank()
    fun effectiveTitle(): String {
        val clean = title.trim()
        if (clean.isNotEmpty()) return clean
        val bodyLine = body.lineSequence().firstOrNull { it.isNotBlank() }?.trim()
        if (!bodyLine.isNullOrEmpty()) return bodyLine
        val firstItem = checklistItems.firstOrNull { it.text.isNotBlank() }?.text?.trim()
        if (!firstItem.isNullOrEmpty()) return firstItem
        return when (noteType) {
            NoteType.DRAWING -> "Dibujo sin título"
            NoteType.IMAGE -> "Imagen sin título"
            NoteType.VOICE -> "Nota de voz"
            else -> "Nota sin título"
        }
    }

    fun previewText(): String {
        val parts = mutableListOf<String>()
        val cleanBody = body.trim()
        if (cleanBody.isNotEmpty()) {
            parts.add(cleanBody)
        }
        if (checklistItems.isNotEmpty()) {
            val previewItems = checklistItems.take(5).joinToString("\n") { item ->
                val mark = if (item.isChecked) "☑" else "☐"
                "$mark ${item.text.trim()}"
            }
            if (previewItems.isNotBlank()) parts.add(previewItems)
        }
        return parts.joinToString("\n").trim()
    }

    fun hasContent(): Boolean =
        title.isNotBlank() ||
            body.isNotBlank() ||
            checklistItems.any { it.text.isNotBlank() } ||
            !attachmentPath.isNullOrBlank() ||
            drawingStrokes.isNotEmpty()
}

data class NoteFolder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val parentId: String? = null,
    val createdAt: Long = System.currentTimeMillis()
)

data class NoteLabel(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val color: NoteColor = NoteColor.DEFAULT,
    val createdAt: Long = System.currentTimeMillis()
)

/**
 * Reglas puras e inmutables para jerarquías de carpetas, filtrado, búsqueda sin tildes
 * y ordenación de notas estilo Google Keep.
 */
object NotesDomainRules {

    const val ROOT_FOLDER_LABEL = "Raíz de notas (Sin carpeta)"
    const val ARCHIVED_FOLDER_LABEL = "Archivadas"

    fun buildBreadcrumbChain(folderId: String?, allFolders: List<NoteFolder>): List<NoteFolder> {
        if (folderId.isNullOrBlank()) return emptyList()
        val byId = allFolders.associateBy { it.id }
        val chain = mutableListOf<NoteFolder>()
        val visited = mutableSetOf<String>()
        var cursor: NoteFolder? = byId[folderId]
        while (cursor != null && cursor.id !in visited) {
            visited.add(cursor.id)
            chain.add(0, cursor)
            cursor = cursor.parentId?.let { byId[it] }
        }
        return chain
    }

    fun formatFolderPath(folderId: String?, allFolders: List<NoteFolder>): String {
        if (folderId.isNullOrBlank()) return ROOT_FOLDER_LABEL
        val chain = buildBreadcrumbChain(folderId, allFolders)
        return if (chain.isEmpty()) {
            ROOT_FOLDER_LABEL
        } else {
            chain.joinToString(" / ") { it.name }
        }
    }

    fun flattenedFoldersWithPaths(allFolders: List<NoteFolder>): List<Pair<NoteFolder, String>> {
        val result = mutableListOf<Pair<NoteFolder, String>>()
        val childrenByParent = allFolders.groupBy { it.parentId }

        fun visit(parentId: String?, depth: Int, visited: MutableSet<String>) {
            val children = childrenByParent[parentId].orEmpty()
                .sortedBy { it.name.lowercase() }
            for (folder in children) {
                if (folder.id in visited) continue
                visited.add(folder.id)
                result.add(folder to formatFolderPath(folder.id, allFolders))
                visit(folder.id, depth + 1, visited)
            }
        }
        visit(parentId = null, depth = 0, visited = mutableSetOf())
        // Salvaguarda ante carpetas huérfanas cuyo parentId ya no exista
        val included = result.map { it.first.id }.toSet()
        allFolders.filter { it.id !in included }.sortedBy { it.name.lowercase() }.forEach { orphan ->
            result.add(orphan to orphan.name)
        }
        return result
    }

    fun validateFolderName(
        rawName: String,
        parentId: String?,
        existingFolders: List<NoteFolder>,
        ignoreFolderId: String? = null
    ): Result<String> {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("El nombre de la carpeta no puede estar vacío."))
        }
        if (trimmed.equals(ARCHIVED_FOLDER_LABEL, ignoreCase = true) && parentId == null) {
            return Result.failure(IllegalArgumentException("«$ARCHIVED_FOLDER_LABEL» está reservada como carpeta fija."))
        }
        val duplicate = existingFolders.any {
            it.id != ignoreFolderId &&
                it.parentId == parentId &&
                it.name.trim().equals(trimmed, ignoreCase = true)
        }
        if (duplicate) {
            return Result.failure(IllegalArgumentException("Ya existe una carpeta llamada «$trimmed» en esta ubicación."))
        }
        return Result.success(trimmed)
    }

    fun validateLabelName(
        rawName: String,
        existingLabels: List<NoteLabel>,
        ignoreLabelId: String? = null
    ): Result<String> {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) {
            return Result.failure(IllegalArgumentException("El nombre de la etiqueta no puede estar vacío."))
        }
        val duplicate = existingLabels.any {
            it.id != ignoreLabelId && it.name.trim().equals(trimmed, ignoreCase = true)
        }
        if (duplicate) {
            return Result.failure(IllegalArgumentException("Ya existe la etiqueta «$trimmed»."))
        }
        return Result.success(trimmed)
    }

    fun computeVisibleNotes(
        allNotes: List<Note>,
        section: NoteSection,
        activeFolderId: String?,
        activeLabelId: String?,
        query: String,
        sortOrder: NoteSortOrder
    ): List<Note> {
        val foldedQuery = PdfSearchEngine.foldForTextMatch(query)

        val filtered = allNotes.filter { note ->
            val matchesSection = when (section) {
                NoteSection.ACTIVE -> !note.isTrashed && !note.isArchived
                NoteSection.ARCHIVED -> !note.isTrashed && note.isArchived
                NoteSection.TRASH -> note.isTrashed
            }
            val matchesFolder = when {
                section != NoteSection.ACTIVE -> true
                activeLabelId != null -> true
                activeFolderId == null && foldedQuery.isNotEmpty() -> true
                else -> note.folderId == activeFolderId
            }
            val matchesLabel = activeLabelId == null || activeLabelId in note.labelIds
            val matchesSearch = foldedQuery.isEmpty() || matchesSearchQuery(note, foldedQuery)
            matchesSection && matchesFolder && matchesLabel && matchesSearch
        }

        val comparator = when (sortOrder) {
            NoteSortOrder.PINNED_FIRST -> compareByDescending<Note> { it.isPinned }
                .thenByDescending { it.updatedAt }
            NoteSortOrder.UPDATED_DESC -> compareByDescending<Note> { it.isPinned }
                .thenByDescending { it.updatedAt }
            NoteSortOrder.TITLE_ASC -> compareByDescending<Note> { it.isPinned }
                .thenBy { it.effectiveTitle().lowercase() }
            NoteSortOrder.COLOR -> compareByDescending<Note> { it.isPinned }
                .thenBy { it.color.ordinal }
                .thenByDescending { it.updatedAt }
            NoteSortOrder.MANUAL -> compareByDescending<Note> { it.isPinned }
                .thenBy { it.manualOrder }
                .thenByDescending { it.updatedAt }
        }
        return filtered.sortedWith(comparator)
    }

    fun matchesSearchQuery(note: Note, foldedQuery: String): Boolean {
        if (foldedQuery.isEmpty()) return true
        if (PdfSearchEngine.foldForTextMatch(note.title).contains(foldedQuery)) return true
        if (PdfSearchEngine.foldForTextMatch(note.body).contains(foldedQuery)) return true
        return note.checklistItems.any { item ->
            PdfSearchEngine.foldForTextMatch(item.text).contains(foldedQuery)
        }
    }

    fun buildSuggestedExternalFileName(
        noteType: NoteType,
        rawTitle: String,
        format: NoteExternalFormat,
        nowMillis: Long = System.currentTimeMillis()
    ): String {
        val base = rawTitle.trim()
            .ifBlank {
                val stamp = SimpleDateFormat("ddMMyy_HHmm", Locale.forLanguageTag("es-ES")).format(Date(nowMillis))
                "${noteType.suggestedFilePrefix()}_$stamp"
            }
            .replace(Regex("[^A-Za-z0-9áéíóúÁÉÍÓÚñÑüÜ _-]"), "_")
            .trim()
            .ifBlank { noteType.suggestedFilePrefix() }
        val suffix = ".${format.extension}"
        return if (base.lowercase().endsWith(suffix)) base else "$base$suffix"
    }
}
