package com.example.data.notes

import android.content.Context
import android.net.Uri
import android.provider.DocumentsContract
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteModel
import com.example.model.notes.NotesJsonSerializer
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

    suspend fun saveNote(note: NoteModel): NoteModel = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val updated = note.copy(
            updatedAt = now,
            lastOpenedAt = maxOf(note.lastOpenedAt, now)
        )
        dao.upsertNote(NoteEntity.fromModel(updated))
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
    }

    suspend fun moveNoteToFolder(noteId: String, folderId: String?) = withContext(Dispatchers.IO) {
        dao.setNoteFolder(noteId, folderId, System.currentTimeMillis())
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
        }

    suspend fun restoreNoteFromTrash(noteId: String) = withContext(Dispatchers.IO) {
        val entity = dao.getNoteById(noteId) ?: return@withContext
        dao.upsertNote(
            entity.copy(
                isTrashed = false,
                trashedAt = null,
                updatedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun deleteNotePermanently(noteId: String) = withContext(Dispatchers.IO) {
        val entity = dao.getNoteById(noteId) ?: return@withContext
        cleanupOwnedFilesForNote(entity.toModel())
        dao.deleteNoteById(noteId)
    }

    suspend fun emptyTrash(): Int = withContext(Dispatchers.IO) {
        val trashed = dao.getAllTrashedNotes()
        trashed.forEach { entity ->
            cleanupOwnedFilesForNote(entity.toModel())
            dao.deleteNoteById(entity.id)
        }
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

    suspend fun renameFolder(folderId: String, rawNewName: String) = withContext(Dispatchers.IO) {
        val clean = rawNewName.trim()
        if (clean.isEmpty()) return@withContext
        val duplicate = dao.getAllFoldersSnapshot()
            .any { it.id != folderId && it.name.equals(clean, ignoreCase = true) }
        if (!duplicate) {
            dao.renameFolder(folderId, clean, System.currentTimeMillis())
        }
    }

    /**
     * Borrar una carpeta NUNCA borra sus notas: solo las desvincula (pasan a Sin carpeta).
     */
    suspend fun deleteFolder(folderId: String) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        dao.detachFolderFromNotes(folderId, now)
        dao.deleteFolderById(folderId)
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
