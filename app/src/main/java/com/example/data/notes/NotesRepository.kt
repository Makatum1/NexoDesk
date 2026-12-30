package com.example.data.notes

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteModel
import com.example.model.notes.NotesJsonSerializer
import com.example.notes.NoteReminderScheduler
import com.example.notes.widgets.NexoNotesWidgetContract
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID
import kotlin.math.ceil

class NotesRepository(
    private val context: Context,
    private val dao: NotesDao
) {
    companion object {
        const val TRASH_RETENTION_DAYS = 7L
        const val TRASH_RETENTION_MILLIS = TRASH_RETENTION_DAYS * 24L * 60L * 60L * 1000L
        const val PRIVATE_FOLDER_ID = "nexodesk_private_notes_folder"
        const val PRIVATE_FOLDER_NAME = "Privadas"

        fun isPrivateFolderName(id: String?, name: String?): Boolean =
            id == PRIVATE_FOLDER_ID || name?.trim().equals(PRIVATE_FOLDER_NAME, ignoreCase = true)

        fun isPrivateFolder(folder: NoteFolder?): Boolean =
            folder != null && isPrivateFolderName(folder.id, folder.name)

        fun daysRemainingInTrash(trashedAt: Long?, nowMillis: Long = System.currentTimeMillis()): Int {
            if (trashedAt == null) return TRASH_RETENTION_DAYS.toInt()
            val remainingMs = (trashedAt + TRASH_RETENTION_MILLIS) - nowMillis
            if (remainingMs <= 0L) return 0
            return ceil(remainingMs.toDouble() / (24.0 * 60.0 * 60.0 * 1000.0))
                .toInt()
                .coerceIn(1, TRASH_RETENTION_DAYS.toInt())
        }
    }

    val notesFlow: Flow<List<NoteModel>> = dao.observeAllNotes().map { list ->
        list.map { it.toModel() }
    }

    val foldersFlow: Flow<List<NoteFolder>> = dao.observeAllFolders().map { list ->
        list.map { it.toModel() }
    }

    val labelsFlow: Flow<List<NoteLabel>> = dao.observeAllLabels().map { list ->
        list.map { it.toModel() }
    }

    suspend fun getNoteById(id: String): NoteModel? = withContext(Dispatchers.IO) {
        dao.getNoteById(id)?.toModel()
    }

    suspend fun getAllFoldersSnapshot(): List<NoteFolder> = withContext(Dispatchers.IO) {
        dao.getAllFoldersSnapshot().map { it.toModel() }
    }

    suspend fun saveNote(note: NoteModel): NoteModel = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val updated = note.copy(
            updatedAt = now,
            lastOpenedAt = maxOf(note.lastOpenedAt, now)
        )
        dao.upsertNote(NoteEntity.fromModel(updated))
        runCatching {
            if (!updated.isTrashed && updated.reminder?.enabled == true) {
                NoteReminderScheduler.scheduleNoteReminder(context, updated)
            } else {
                NoteReminderScheduler.cancelNoteReminder(context, updated.id)
            }
            NexoNotesWidgetContract.notifyAllWidgetsChanged(context)
        }
        updated
    }

    suspend fun togglePinInNotes(noteId: String) = withContext(Dispatchers.IO) {
        val entity = dao.getNoteById(noteId) ?: return@withContext
        val now = System.currentTimeMillis()
        dao.upsertNote(
            entity.copy(
                isPinned = !entity.isPinned,
                isArchived = false,
                updatedAt = now
            )
        )
        runCatching { NexoNotesWidgetContract.notifyAllWidgetsChanged(context) }
    }

    suspend fun toggleArchive(noteId: String) = withContext(Dispatchers.IO) {
        val entity = dao.getNoteById(noteId) ?: return@withContext
        val now = System.currentTimeMillis()
        val nextArchived = !entity.isArchived
        dao.upsertNote(
            entity.copy(
                isArchived = nextArchived,
                isPinned = if (nextArchived) false else entity.isPinned,
                updatedAt = now
            )
        )
        runCatching { NexoNotesWidgetContract.notifyAllWidgetsChanged(context) }
    }

    suspend fun moveNoteToFolder(noteId: String, folderId: String?) = withContext(Dispatchers.IO) {
        dao.setNoteFolder(noteId, folderId, System.currentTimeMillis())
    }

    suspend fun togglePinInPreview(noteId: String, nextOrderOverride: Int? = null) = withContext(Dispatchers.IO) {
        val all = dao.getAllNotesSnapshot()
        val entity = all.firstOrNull { it.id == noteId } ?: return@withContext
        val nextPinned = !entity.isPinnedInPreview
        val nextOrder = if (nextPinned) {
            nextOrderOverride ?: ((all.filter { it.isPinnedInPreview }.maxOfOrNull { it.previewManualOrder } ?: -1) + 1)
        } else {
            0
        }
        dao.setPinnedInPreview(noteId, nextPinned, nextOrder, System.currentTimeMillis())
    }

    suspend fun removeFromPreview(noteId: String) = withContext(Dispatchers.IO) {
        dao.setHiddenFromPreview(noteId, true)
    }

    suspend fun setNotePreviewOrder(noteId: String, manualOrder: Int) = withContext(Dispatchers.IO) {
        dao.setPreviewManualOrder(noteId, manualOrder)
    }

    suspend fun reorderNotesInSection(orderedNoteIds: List<String>) = withContext(Dispatchers.IO) {
        orderedNoteIds.forEachIndexed { index, id ->
            dao.setManualOrder(id, index)
        }
    }

    suspend fun setPinnedBatch(noteIds: Set<String>, pinned: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        noteIds.forEach { id ->
            val entity = dao.getNoteById(id) ?: return@forEach
            dao.upsertNote(
                entity.copy(
                    isPinned = pinned,
                    isArchived = if (pinned) false else entity.isArchived,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun setArchivedBatch(noteIds: Set<String>, archived: Boolean) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        noteIds.forEach { id ->
            val entity = dao.getNoteById(id) ?: return@forEach
            dao.upsertNote(
                entity.copy(
                    isArchived = archived,
                    isPinned = if (archived) false else entity.isPinned,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun moveNotesToFolderBatch(noteIds: Set<String>, folderId: String?) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        noteIds.forEach { id ->
            dao.setNoteFolder(id, folderId, now)
        }
    }

    suspend fun moveNotesToTrashBatch(noteIds: Set<String>, nowMillis: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            noteIds.forEach { id ->
                val entity = dao.getNoteById(id) ?: return@forEach
                dao.upsertNote(
                    entity.copy(
                        isTrashed = true,
                        trashedAt = nowMillis,
                        isPinned = false,
                        isPinnedInPreview = false,
                        updatedAt = nowMillis
                    )
                )
            }
        }

    suspend fun applyColorAndBackgroundBatch(
        noteIds: Set<String>,
        color: com.example.model.notes.NoteColorOption,
        background: com.example.model.notes.NoteBackgroundOption
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        noteIds.forEach { id ->
            val entity = dao.getNoteById(id) ?: return@forEach
            dao.upsertNote(
                entity.copy(
                    colorName = color.name,
                    backgroundName = background.name,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun applyLabelsBatch(noteIds: Set<String>, labelIds: List<String>) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val encoded = NotesJsonSerializer.encodeStringList(labelIds)
        noteIds.forEach { id ->
            val entity = dao.getNoteById(id) ?: return@forEach
            dao.upsertNote(
                entity.copy(
                    labelIdsJson = encoded,
                    updatedAt = now
                )
            )
        }
    }

    suspend fun duplicateNotes(noteIds: Set<String>): List<NoteModel> = withContext(Dispatchers.IO) {
        val created = mutableListOf<NoteModel>()
        val existingAll = dao.getAllNotesSnapshot()
        var nextManualOrder = (existingAll.minOfOrNull { it.manualOrder } ?: 0) - 1
        noteIds.forEach { sourceId ->
            val source = dao.getNoteById(sourceId)?.toModel() ?: return@forEach
            val newId = UUID.randomUUID().toString()
            val now = System.currentTimeMillis()
            val newMediaDir = File(context.filesDir, "NexoNotesMedia/$newId").apply { mkdirs() }
            val clonedAttachments = source.attachments.mapIndexed { idx, att ->
                val srcFile = File(att.localPath)
                val destPath = if (srcFile.exists()) {
                    val dst = File(newMediaDir, "${idx}_${srcFile.name}")
                    runCatching { srcFile.copyTo(dst, overwrite = true) }
                    dst.absolutePath
                } else {
                    att.localPath
                }
                att.copy(
                    id = UUID.randomUUID().toString(),
                    localPath = destPath
                )
            }
            val copyTitle = if (source.title.isBlank()) "" else "${source.title} (copia)"
            val cloned = source.copy(
                id = newId,
                title = copyTitle,
                attachments = clonedAttachments,
                isPinned = false,
                isPinnedInPreview = false,
                hiddenFromPreview = false,
                previewManualOrder = 0,
                manualOrder = nextManualOrder--,
                savedFileUri = null,
                savedDisplayName = null,
                reminder = null,
                createdAt = now,
                updatedAt = now,
                lastOpenedAt = now
            )
            dao.upsertNote(NoteEntity.fromModel(cloned))
            created += cloned
        }
        created
    }

    suspend fun updateNoteSavedLocation(noteId: String, uriString: String?, displayName: String?) =
        withContext(Dispatchers.IO) {
            val entity = dao.getNoteById(noteId) ?: return@withContext
            dao.upsertNote(
                entity.copy(
                    savedFileUri = uriString,
                    savedDisplayName = displayName,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }

    suspend fun moveNoteToTrash(noteId: String, nowMillis: Long = System.currentTimeMillis()) =
        withContext(Dispatchers.IO) {
            val entity = dao.getNoteById(noteId) ?: return@withContext
            dao.upsertNote(
                entity.copy(
                    isTrashed = true,
                    trashedAt = nowMillis,
                    isPinned = false,
                    isPinnedInPreview = false,
                    updatedAt = nowMillis
                )
            )
            runCatching {
                NoteReminderScheduler.cancelNoteReminder(context, noteId)
                NexoNotesWidgetContract.notifyAllWidgetsChanged(context)
            }
        }

    suspend fun restoreNoteFromTrash(noteId: String) = withContext(Dispatchers.IO) {
        val entity = dao.getNoteById(noteId) ?: return@withContext
        val restored = entity.copy(
            isTrashed = false,
            trashedAt = null,
            updatedAt = System.currentTimeMillis()
        )
        dao.upsertNote(restored)
        runCatching {
            val model = restored.toModel()
            if (model.reminder?.enabled == true) {
                NoteReminderScheduler.scheduleNoteReminder(context, model)
            }
            NexoNotesWidgetContract.notifyAllWidgetsChanged(context)
        }
    }

    suspend fun deleteNotePermanently(noteId: String) = withContext(Dispatchers.IO) {
        val entity = dao.getNoteById(noteId) ?: return@withContext
        runCatching { NoteReminderScheduler.cancelNoteReminder(context, noteId) }
        cleanupOwnedFilesForNote(entity.toModel())
        dao.deleteNoteById(noteId)
        runCatching { NexoNotesWidgetContract.notifyAllWidgetsChanged(context) }
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val trashed = dao.getAllTrashedNotes()
        trashed.forEach { entity ->
            runCatching { NoteReminderScheduler.cancelNoteReminder(context, entity.id) }
            cleanupOwnedFilesForNote(entity.toModel())
            dao.deleteNoteById(entity.id)
        }
        runCatching { NexoNotesWidgetContract.notifyAllWidgetsChanged(context) }
        trashed.size
    }

    suspend fun purgeExpiredTrash(nowMillis: Long = System.currentTimeMillis()): Int =
        withContext(Dispatchers.IO) {
            val cutoff = nowMillis - TRASH_RETENTION_MILLIS
            val expired = dao.getExpiredTrashedNotes(cutoff)
            expired.forEach { entity ->
                cleanupOwnedFilesForNote(entity.toModel())
                dao.deleteNoteById(entity.id)
            }
            expired.size
        }

    suspend fun ensureDefaultPrivateFolder(): NoteFolder = withContext(Dispatchers.IO) {
        val existing = dao.getAllFoldersSnapshot()
            .firstOrNull { it.id == PRIVATE_FOLDER_ID || it.name.trim().equals(PRIVATE_FOLDER_NAME, ignoreCase = true) }
        if (existing != null) return@withContext existing.toModel()
        val now = System.currentTimeMillis()
        val entity = NoteFolderEntity(
            id = PRIVATE_FOLDER_ID,
            name = PRIVATE_FOLDER_NAME,
            manualOrder = -1,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertFolder(entity)
        entity.toModel()
    }

    suspend fun createFolder(rawName: String): NoteFolder = withContext(Dispatchers.IO) {
        val clean = rawName.trim()
        require(clean.isNotEmpty()) { "El nombre de la carpeta no puede estar vacío." }
        val existing = dao.getAllFoldersSnapshot()
        val duplicate = existing.firstOrNull { it.name.equals(clean, ignoreCase = true) }
        if (duplicate != null) return@withContext duplicate.toModel()

        val now = System.currentTimeMillis()
        val nextOrder = (existing.maxOfOrNull { it.manualOrder } ?: -1) + 1
        val entity = NoteFolderEntity(
            id = UUID.randomUUID().toString(),
            name = clean,
            manualOrder = nextOrder,
            createdAt = now,
            updatedAt = now
        )
        dao.upsertFolder(entity)
        entity.toModel()
    }

    suspend fun renameFolder(folderId: String, rawNewName: String): Result<Unit> = withContext(Dispatchers.IO) {
        val currentFolder = dao.getAllFoldersSnapshot().firstOrNull { it.id == folderId }
        if (currentFolder != null && isPrivateFolderName(currentFolder.id, currentFolder.name)) {
            return@withContext Result.failure(IllegalArgumentException("La carpeta «Privadas» está protegida y no se puede renombrar."))
        }
        val clean = rawNewName.trim()
        if (clean.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("El nombre de la carpeta no puede estar vacío."))
        }
        if (clean.contains(Regex("[\\\\/:*?\"<>|]"))) {
            return@withContext Result.failure(IllegalArgumentException("El nombre contiene caracteres no válidos."))
        }
        val duplicate = dao.getAllFoldersSnapshot()
            .any { it.id != folderId && it.name.equals(clean, ignoreCase = true) }
        if (duplicate) {
            return@withContext Result.failure(IllegalArgumentException("Ya existe una carpeta llamada «$clean»."))
        }
        dao.renameFolder(folderId, clean, System.currentTimeMillis())
        Result.success(Unit)
    }

    /**
     * Borra una carpeta. Si [moveNotesToRoot] es true (por defecto), las notas pasan a raíz (folderId = null);
     * si es false, se eliminan también las notas que contenía.
     */
    suspend fun deleteFolder(folderId: String, moveNotesToRoot: Boolean = true) = withContext(Dispatchers.IO) {
        val currentFolder = dao.getAllFoldersSnapshot().firstOrNull { it.id == folderId }
        if (currentFolder != null && isPrivateFolderName(currentFolder.id, currentFolder.name)) {
            return@withContext
        }
        val now = System.currentTimeMillis()
        if (moveNotesToRoot) {
            dao.detachFolderFromNotes(folderId, now)
        } else {
            val notesInFolder = dao.getAllNotesSnapshot().filter { it.folderId == folderId }
            notesInFolder.forEach { entity ->
                runCatching { NoteReminderScheduler.cancelNoteReminder(context, entity.id) }
                cleanupOwnedFilesForNote(entity.toModel())
                dao.deleteNoteById(entity.id)
            }
        }
        dao.deleteFolderById(folderId)
        runCatching { NexoNotesWidgetContract.notifyAllWidgetsChanged(context) }
    }

    suspend fun createLabel(rawName: String): NoteLabel = withContext(Dispatchers.IO) {
        val clean = rawName.trim()
        require(clean.isNotEmpty()) { "El nombre de la etiqueta no puede estar vacío." }
        val existing = dao.getAllLabelsSnapshot()
        val duplicate = existing.firstOrNull { it.name.equals(clean, ignoreCase = true) }
        if (duplicate != null) return@withContext duplicate.toModel()

        val entity = NoteLabelEntity(
            id = UUID.randomUUID().toString(),
            name = clean,
            createdAt = System.currentTimeMillis()
        )
        dao.upsertLabel(entity)
        entity.toModel()
    }

    suspend fun renameLabel(labelId: String, rawNewName: String) = withContext(Dispatchers.IO) {
        val clean = rawNewName.trim()
        if (clean.isEmpty()) return@withContext
        val duplicate = dao.getAllLabelsSnapshot()
            .any { it.id != labelId && it.name.equals(clean, ignoreCase = true) }
        if (!duplicate) {
            dao.renameLabel(labelId, clean)
        }
    }

    suspend fun deleteLabel(labelId: String) = withContext(Dispatchers.IO) {
        val notes = dao.getAllNotesSnapshot()
        val now = System.currentTimeMillis()
        notes.forEach { entity ->
            val labels = NotesJsonSerializer.decodeStringList(entity.labelIdsJson)
            if (labelId in labels) {
                val filtered = labels.filterNot { it == labelId }
                dao.upsertNote(
                    entity.copy(
                        labelIdsJson = NotesJsonSerializer.encodeStringList(filtered),
                        updatedAt = now
                    )
                )
            }
        }
        dao.deleteLabelById(labelId)
    }

    private fun cleanupOwnedFilesForNote(note: NoteModel) {
        note.attachments.forEach { att ->
            if (att.localPath.isNotBlank()) {
                runCatching { File(att.localPath).delete() }
            }
        }
        val uriStr = note.savedFileUri
        if (!uriStr.isNullOrBlank()) {
            runCatching {
                val uri = Uri.parse(uriStr)
                if (uri.scheme == "file") {
                    uri.path?.let { File(it).delete() }
                } else {
                    DocumentsContract.deleteDocument(context.contentResolver, uri)
                }
            }
        }
    }
}
