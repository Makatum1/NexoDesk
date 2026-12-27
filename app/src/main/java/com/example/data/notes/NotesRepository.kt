package com.example.data.notes

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.net.Uri
import android.provider.OpenableColumns
import com.example.model.EsFormat
import com.example.model.notes.Note
import com.example.model.notes.NoteChecklistItem
import com.example.model.notes.NoteColor
import com.example.model.notes.NoteDrawingPoint
import com.example.model.notes.NoteDrawingStroke
import com.example.model.notes.NoteExternalFormat
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteType
import com.example.model.notes.NotesDomainRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.util.UUID

class NotesRepository(
    private val context: Context,
    private val dao: NotesDao
) {
    val notesMediaDir: File
        get() = File(context.filesDir, "NexoDeskNotesMedia").apply { mkdirs() }

    val notesExportDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    val cameraTempDir: File
        get() = File(context.cacheDir, "scans").apply { mkdirs() }

    val notesFlow: Flow<List<Note>> = dao.observeAllNotes().map { list -> list.map { it.toDomain() } }
    val foldersFlow: Flow<List<NoteFolder>> = dao.observeAllFolders().map { list -> list.map { it.toDomain() } }
    val labelsFlow: Flow<List<NoteLabel>> = dao.observeAllLabels().map { list -> list.map { it.toDomain() } }

    suspend fun getNoteById(id: String): Note? = withContext(Dispatchers.IO) {
        dao.getNoteById(id)?.toDomain()
    }

    suspend fun saveNote(note: Note): Result<Note> = withContext(Dispatchers.IO) {
        runCatching {
            val existing = dao.getNoteById(note.id)
            val now = System.currentTimeMillis()
            val manualOrder = if (existing == null && note.manualOrder == 0) {
                dao.maxManualOrder() + 1
            } else {
                note.manualOrder
            }
            val saved = note.copy(
                manualOrder = manualOrder,
                createdAt = existing?.createdAt ?: note.createdAt,
                updatedAt = now
            )
            dao.upsertNote(saved.toEntity())
            saved
        }
    }

    suspend fun createQuickNote(
        title: String = "",
        body: String = "",
        checklistItems: List<NoteChecklistItem> = emptyList(),
        noteType: NoteType = NoteType.TEXT,
        color: NoteColor = NoteColor.DEFAULT,
        folderId: String? = null,
        labelIds: List<String> = emptyList(),
        attachmentPath: String? = null,
        drawingStrokes: List<NoteDrawingStroke> = emptyList(),
        externalUri: String? = null,
        externalFormat: String? = null,
        externalDisplayName: String? = null
    ): Result<Note> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            val nextOrder = dao.maxManualOrder() + 1
            val note = Note(
                id = UUID.randomUUID().toString(),
                title = title,
                body = body,
                checklistItems = checklistItems,
                noteType = noteType,
                color = color,
                labelIds = labelIds,
                folderId = folderId,
                attachmentPath = attachmentPath,
                drawingStrokes = drawingStrokes,
                externalUri = externalUri,
                externalFormat = externalFormat,
                externalDisplayName = externalDisplayName,
                isPinned = false,
                isArchived = false,
                isTrashed = false,
                manualOrder = nextOrder,
                createdAt = now,
                updatedAt = now
            )
            dao.upsertNote(note.toEntity())
            note
        }
    }

    suspend fun duplicateNote(note: Note): Result<Note> = withContext(Dispatchers.IO) {
        runCatching {
            val now = System.currentTimeMillis()
            val nextOrder = dao.maxManualOrder() + 1
            val copiedAttachment = note.attachmentPath?.let { path ->
                val src = File(path)
                if (src.exists()) {
                    val dst = File(notesMediaDir, "note_${UUID.randomUUID().toString().take(8)}.${src.extension.ifBlank { "png" }}")
                    src.copyTo(dst, overwrite = true)
                    dst.absolutePath
                } else null
            }
            val copy = note.copy(
                id = UUID.randomUUID().toString(),
                title = if (note.title.isBlank()) "Copia de nota" else "${note.title} (copia)",
                attachmentPath = copiedAttachment,
                externalUri = null,
                externalFormat = null,
                externalDisplayName = null,
                isPinned = false,
                isTrashed = false,
                trashedAt = null,
                manualOrder = nextOrder,
                createdAt = now,
                updatedAt = now
            )
            dao.upsertNote(copy.toEntity())
            copy
        }
    }

    suspend fun togglePin(noteId: String, pinned: Boolean) = withContext(Dispatchers.IO) {
        dao.setPinned(noteId, pinned, System.currentTimeMillis())
    }

    suspend fun setArchived(noteId: String, archived: Boolean) = withContext(Dispatchers.IO) {
        dao.setArchived(noteId, archived, System.currentTimeMillis())
    }

    suspend fun moveNoteToTrash(noteId: String) = withContext(Dispatchers.IO) {
        dao.moveNoteToTrash(noteId, System.currentTimeMillis())
    }

    suspend fun restoreNoteFromTrash(noteId: String) = withContext(Dispatchers.IO) {
        dao.restoreNoteFromTrash(noteId)
    }

    suspend fun deleteNotePermanently(noteId: String) = withContext(Dispatchers.IO) {
        val existing = dao.getNoteById(noteId)
        existing?.attachmentPath?.let { path ->
            runCatching { File(path).delete() }
        }
        dao.deleteNoteById(noteId)
    }

    suspend fun emptyTrashedNotes(): Int = withContext(Dispatchers.IO) {
        val trashed = dao.getTrashedNotesSnapshot()
        trashed.forEach { entity ->
            entity.attachmentPath?.let { path -> runCatching { File(path).delete() } }
            dao.deleteNoteById(entity.id)
        }
        trashed.size
    }

    suspend fun moveNoteToFolder(noteId: String, folderId: String?) = withContext(Dispatchers.IO) {
        dao.moveNoteToFolder(noteId, folderId, System.currentTimeMillis())
    }

    suspend fun updateNotesManualOrder(orderedIds: List<String>) = withContext(Dispatchers.IO) {
        orderedIds.forEachIndexed { idx, id ->
            dao.setNoteManualOrder(id, idx)
        }
    }

    suspend fun createFolder(rawName: String, parentId: String?): Result<NoteFolder> = withContext(Dispatchers.IO) {
        val existing = dao.getAllFoldersSnapshot().map { it.toDomain() }
        val validated = NotesDomainRules.validateFolderName(rawName, parentId, existing)
        validated.mapCatching { cleanName ->
            val folder = NoteFolder(
                id = UUID.randomUUID().toString(),
                name = cleanName,
                parentId = parentId,
                createdAt = System.currentTimeMillis()
            )
            dao.upsertFolder(folder.toEntity())
            folder
        }
    }

    suspend fun renameFolder(folderId: String, rawNewName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val existing = dao.getAllFoldersSnapshot().map { it.toDomain() }
        val target = existing.firstOrNull { it.id == folderId }
            ?: return@withContext Result.failure(IllegalArgumentException("No se encontró la carpeta."))
        val validated = NotesDomainRules.validateFolderName(
            rawName = rawNewName,
            parentId = target.parentId,
            existingFolders = existing,
            ignoreFolderId = folderId
        )
        validated.mapCatching { cleanName ->
            dao.renameFolder(folderId, cleanName)
        }
    }

    suspend fun folderContentCount(folderId: String): Pair<Int, Int> = withContext(Dispatchers.IO) {
        val noteCount = dao.getAllNotesSnapshot().count { !it.isTrashed && it.folderId == folderId }
        val subfolderCount = dao.getAllFoldersSnapshot().count { it.parentId == folderId }
        noteCount to subfolderCount
    }

    suspend fun deleteFolder(folderId: String, moveContentsToRoot: Boolean = true): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val targetFolder = dao.getAllFoldersSnapshot().firstOrNull { it.id == folderId }
                val targetDestination = if (moveContentsToRoot) null else targetFolder?.parentId
                dao.reassignNotesFolder(folderId, targetDestination)
                dao.reparentChildFolders(folderId, targetDestination)
                dao.deleteFolderById(folderId)
            }
        }

    suspend fun createLabel(rawName: String, color: NoteColor = NoteColor.FOG): Result<NoteLabel> =
        withContext(Dispatchers.IO) {
            val existing = dao.getAllLabelsSnapshot().map { it.toDomain() }
            NotesDomainRules.validateLabelName(rawName, existing).mapCatching { cleanName ->
                val label = NoteLabel(
                    id = UUID.randomUUID().toString(),
                    name = cleanName,
                    color = color,
                    createdAt = System.currentTimeMillis()
                )
                dao.upsertLabel(label.toEntity())
                label
            }
        }

    suspend fun deleteLabel(labelId: String) = withContext(Dispatchers.IO) {
        val notes = dao.getAllNotesSnapshot().map { it.toDomain() }
        val updated = notes.filter { labelId in it.labelIds }.map { note ->
            note.copy(labelIds = note.labelIds.filterNot { it == labelId }).toEntity()
        }
        if (updated.isNotEmpty()) dao.upsertNotes(updated)
        dao.deleteLabelById(labelId)
    }

    suspend fun importImageUriToMedia(uri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val ext = context.contentResolver.getType(uri)
                ?.substringAfter('/')
                ?.lowercase()
                ?.takeIf { it in setOf("png", "jpg", "jpeg", "webp") }
                ?: "jpg"
            val dest = File(notesMediaDir, "img_${UUID.randomUUID().toString().take(8)}.$ext")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(dest).use { out -> input.copyTo(out) }
            } ?: throw IllegalStateException("No se pudo abrir la imagen seleccionada.")
            if (!dest.exists() || dest.length() == 0L) {
                throw IllegalStateException("La imagen seleccionada está vacía.")
            }
            dest.absolutePath
        }
    }

    suspend fun renderDrawingToPngFile(
        strokes: List<NoteDrawingStroke>,
        existingPath: String? = null
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = existingPath?.let { File(it) }
                ?: File(notesMediaDir, "draw_${UUID.randomUUID().toString().take(8)}.png")
            file.parentFile?.mkdirs()
            FileOutputStream(file).use { out ->
                renderDrawingBitmapToStream(strokes, out)
            }
            file.absolutePath
        }
    }

    private fun renderDrawingBitmapToStream(strokes: List<NoteDrawingStroke>, out: OutputStream) {
        val width = 960
        val height = 720
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bitmap)
            canvas.drawColor(android.graphics.Color.WHITE)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeCap = Paint.Cap.ROUND
                strokeJoin = Paint.Join.ROUND
            }
            strokes.forEach { stroke ->
                if (stroke.points.isEmpty()) return@forEach
                paint.color = stroke.colorArgb
                paint.strokeWidth = (stroke.strokeWidthPx * 2.2f).coerceIn(3f, 28f)
                if (stroke.points.size == 1) {
                    val p = stroke.points.first()
                    canvas.drawPoint(p.x * width, p.y * height, paint)
                } else {
                    val path = Path()
                    val first = stroke.points.first()
                    path.moveTo(first.x * width, first.y * height)
                    for (i in 1 until stroke.points.size) {
                        val pt = stroke.points[i]
                        path.lineTo(pt.x * width, pt.y * height)
                    }
                    canvas.drawPath(path, paint)
                }
            }
            bitmap.compress(Bitmap.CompressFormat.PNG, 92, out)
        } finally {
            bitmap.recycle()
        }
    }

    fun persistUriPermission(uri: Uri) {
        runCatching {
            context.contentResolver.takePersistableUriPermission(
                uri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            )
        }
    }

    fun resolveUriDisplayName(uri: Uri): String? {
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) return cursor.getString(idx)?.takeIf { it.isNotBlank() }
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
    }

    private fun openWritableUriStream(uri: Uri): OutputStream {
        return runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull()
            ?: context.contentResolver.openOutputStream(uri, "w")
            ?: throw IllegalStateException("No se obtuvo permiso de escritura sobre el archivo seleccionado.")
    }

    suspend fun syncNoteToExternalUri(note: Note, folderPath: String): Result<String?> =
        withContext(Dispatchers.IO) {
            val rawUri = note.externalUri
            if (rawUri.isNullOrBlank()) return@withContext Result.success(null)
            runCatching {
                val uri = Uri.parse(rawUri)
                val targetFormat = NoteExternalFormat.fromExtension(note.externalFormat)
                openWritableUriStream(uri).use { out ->
                    if (targetFormat == NoteExternalFormat.PNG) {
                        val att = note.attachmentPath?.let { File(it) }?.takeIf { it.exists() }
                        if (att != null) {
                            att.inputStream().use { it.copyTo(out) }
                        } else {
                            renderDrawingBitmapToStream(note.drawingStrokes, out)
                        }
                    } else {
                        val text = buildNoteExportText(
                            note = note,
                            folderPath = folderPath,
                            asMarkdown = targetFormat == NoteExternalFormat.MD
                        )
                        out.write(text.toByteArray(Charsets.UTF_8))
                    }
                }
                note.externalDisplayName ?: resolveUriDisplayName(uri) ?: "archivo.${targetFormat.extension}"
            }
        }

    suspend fun exportNoteShareFile(
        note: Note,
        folderPath: String,
        asMarkdown: Boolean = false
    ): File = withContext(Dispatchers.IO) {
        val ext = if (asMarkdown) "md" else "txt"
        val cleanBase = note.effectiveTitle()
            .replace(Regex("[^A-Za-z0-9áéíóúÁÉÍÓÚñÑüÜ _-]"), "_")
            .trim()
            .ifBlank { "nota_nexodesk" }
        val file = File(notesExportDir, "${cleanBase}_${note.id.take(6)}.$ext")
        file.writeText(buildNoteExportText(note, folderPath, asMarkdown), Charsets.UTF_8)
        file
    }

    private fun buildNoteExportText(
        note: Note,
        folderPath: String,
        asMarkdown: Boolean
    ): String = buildString {
        val titleLine = if (note.title.isNotBlank()) note.title.trim() else note.effectiveTitle()
        if (asMarkdown) {
            append("# ").append(titleLine).append("\n\n")
            if (note.body.isNotBlank()) append(note.body.trim()).append("\n\n")
            if (note.checklistItems.isNotEmpty()) {
                note.checklistItems.forEach { item ->
                    val box = if (item.isChecked) "[x]" else "[ ]"
                    append("- ").append(box).append(' ').append(item.text).append('\n')
                }
                append('\n')
            }
            if (!note.attachmentPath.isNullOrBlank()) {
                append("Adjunto: ").append(File(note.attachmentPath).name).append("\n\n")
            }
            append("---\n")
            append("Tipo: ").append(note.noteType.spanishLabel).append('\n')
            append("Carpeta: ").append(folderPath).append('\n')
            append("Actualizado: ").append(EsFormat.formatShortDateTime(note.updatedAt))
        } else {
            append(titleLine).append("\n")
            append("=".repeat(titleLine.length.coerceIn(6, 40))).append("\n\n")
            if (note.body.isNotBlank()) append(note.body.trim()).append("\n\n")
            if (note.checklistItems.isNotEmpty()) {
                note.checklistItems.forEach { item ->
                    val box = if (item.isChecked) "[✓]" else "[ ]"
                    append(box).append(' ').append(item.text).append('\n')
                }
                append('\n')
            }
            if (!note.attachmentPath.isNullOrBlank()) {
                append("Adjunto: ").append(File(note.attachmentPath).name).append("\n\n")
            }
            append("Tipo: ").append(note.noteType.spanishLabel).append('\n')
            append("Carpeta: ").append(folderPath).append('\n')
            append("Actualizado: ").append(EsFormat.formatShortDateTime(note.updatedAt))
        }
    }

    // ==================== MAPPERS & JSON ====================

    private fun NoteEntity.toDomain(): Note = Note(
        id = id,
        title = title,
        body = body,
        checklistItems = decodeChecklist(checklistJson),
        noteType = NoteType.fromName(noteType),
        color = NoteColor.fromName(colorName),
        labelIds = decodeStringList(labelIdsJson),
        folderId = folderId,
        attachmentPath = attachmentPath,
        drawingStrokes = decodeDrawingStrokes(drawingStrokesJson),
        externalUri = externalUri,
        externalFormat = externalFormat,
        externalDisplayName = externalDisplayName,
        isPinned = isPinned,
        isArchived = isArchived,
        isTrashed = isTrashed,
        trashedAt = trashedAt,
        manualOrder = manualOrder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun Note.toEntity(): NoteEntity = NoteEntity(
        id = id,
        title = title,
        body = body,
        checklistJson = encodeChecklist(checklistItems),
        noteType = noteType.name,
        colorName = color.name,
        labelIdsJson = encodeStringList(labelIds),
        folderId = folderId,
        attachmentPath = attachmentPath,
        drawingStrokesJson = encodeDrawingStrokes(drawingStrokes),
        externalUri = externalUri,
        externalFormat = externalFormat,
        externalDisplayName = externalDisplayName,
        isPinned = isPinned,
        isArchived = isArchived,
        isTrashed = isTrashed,
        trashedAt = trashedAt,
        manualOrder = manualOrder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )

    private fun NoteFolderEntity.toDomain(): NoteFolder = NoteFolder(
        id = id,
        name = name,
        parentId = parentId,
        createdAt = createdAt
    )

    private fun NoteFolder.toEntity(): NoteFolderEntity = NoteFolderEntity(
        id = id,
        name = name,
        parentId = parentId,
        createdAt = createdAt
    )

    private fun NoteLabelEntity.toDomain(): NoteLabel = NoteLabel(
        id = id,
        name = name,
        color = NoteColor.fromName(colorName),
        createdAt = createdAt
    )

    private fun NoteLabel.toEntity(): NoteLabelEntity = NoteLabelEntity(
        id = id,
        name = name,
        colorName = color.name,
        createdAt = createdAt
    )

    private fun encodeChecklist(items: List<NoteChecklistItem>): String {
        val arr = JSONArray()
        items.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("text", item.text)
                    put("checked", item.isChecked)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeChecklist(raw: String): List<NoteChecklistItem> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    add(
                        NoteChecklistItem(
                            id = obj.optString("id", UUID.randomUUID().toString()),
                            text = obj.optString("text", ""),
                            isChecked = obj.optBoolean("checked", false)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeStringList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeStringList(raw: String): List<String> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "")
                    if (value.isNotEmpty()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun encodeDrawingStrokes(strokes: List<NoteDrawingStroke>): String {
        val arr = JSONArray()
        strokes.forEach { stroke ->
            val ptsArr = JSONArray()
            stroke.points.forEach { pt ->
                ptsArr.put(JSONArray().put(pt.x.toDouble()).put(pt.y.toDouble()))
            }
            arr.put(
                JSONObject().apply {
                    put("color", stroke.colorArgb)
                    put("width", stroke.strokeWidthPx.toDouble())
                    put("points", ptsArr)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeDrawingStrokes(raw: String): List<NoteDrawingStroke> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val ptsArr = obj.optJSONArray("points") ?: continue
                    val pts = buildList {
                        for (j in 0 until ptsArr.length()) {
                            val pair = ptsArr.optJSONArray(j) ?: continue
                            add(
                                NoteDrawingPoint(
                                    x = pair.optDouble(0, 0.0).toFloat(),
                                    y = pair.optDouble(1, 0.0).toFloat()
                                )
                            )
                        }
                    }
                    add(
                        NoteDrawingStroke(
                            colorArgb = obj.optInt("color", android.graphics.Color.BLACK),
                            strokeWidthPx = obj.optDouble("width", 5.0).toFloat(),
                            points = pts
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
