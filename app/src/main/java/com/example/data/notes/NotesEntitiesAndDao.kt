package com.example.data.notes

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import com.example.model.notes.NoteBackgroundOption
import com.example.model.notes.NoteColorOption
import com.example.model.notes.NoteFolder
import com.example.model.notes.NoteLabel
import com.example.model.notes.NoteModel
import com.example.model.notes.NoteType
import com.example.model.notes.NotesJsonSerializer
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val typeName: String = NoteType.TEXT.name,
    val checklistJson: String = "[]",
    val attachmentsJson: String = "[]",
    val styleSpansJson: String = "[]",
    val colorName: String = NoteColorOption.DEFAULT.name,
    val backgroundName: String = NoteBackgroundOption.NONE.name,
    val labelIdsJson: String = "[]",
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
    val reminderJson: String = "",
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val lastOpenedAt: Long = 0L
) {
    fun toModel(): NoteModel = NoteModel(
        id = id,
        title = title,
        body = body,
        type = runCatching { NoteType.valueOf(typeName) }.getOrDefault(NoteType.TEXT),
        checklist = NotesJsonSerializer.decodeChecklist(checklistJson),
        attachments = NotesJsonSerializer.decodeAttachments(attachmentsJson),
        textSpans = NotesJsonSerializer.decodeSpans(styleSpansJson),
        color = NoteColorOption.fromNameOrDefault(colorName),
        background = NoteBackgroundOption.fromNameOrDefault(backgroundName),
        labelIds = NotesJsonSerializer.decodeStringList(labelIdsJson),
        folderId = folderId,
        isPinned = isPinned,
        isArchived = isArchived,
        isTrashed = isTrashed,
        trashedAt = trashedAt,
        manualOrder = manualOrder,
        hiddenFromPreview = hiddenFromPreview,
        isPinnedInPreview = isPinnedInPreview,
        previewManualOrder = previewManualOrder,
        savedFileUri = savedFileUri,
        savedDisplayName = savedDisplayName,
        reminder = NotesJsonSerializer.decodeReminder(reminderJson),
        createdAt = createdAt,
        updatedAt = updatedAt,
        lastOpenedAt = lastOpenedAt
    )

    companion object {
        fun fromModel(note: NoteModel): NoteEntity = NoteEntity(
            id = note.id,
            title = note.title,
            body = note.body,
            typeName = note.type.name,
            checklistJson = NotesJsonSerializer.encodeChecklist(note.checklist),
            attachmentsJson = NotesJsonSerializer.encodeAttachments(note.attachments),
            styleSpansJson = NotesJsonSerializer.encodeSpans(note.textSpans),
            colorName = note.color.name,
            backgroundName = note.background.name,
            labelIdsJson = NotesJsonSerializer.encodeStringList(note.labelIds),
            folderId = note.folderId,
            isPinned = note.isPinned,
            isArchived = note.isArchived,
            isTrashed = note.isTrashed,
            trashedAt = note.trashedAt,
            manualOrder = note.manualOrder,
            hiddenFromPreview = note.hiddenFromPreview,
            isPinnedInPreview = note.isPinnedInPreview,
            previewManualOrder = note.previewManualOrder,
            savedFileUri = note.savedFileUri,
            savedDisplayName = note.savedDisplayName,
            reminderJson = NotesJsonSerializer.encodeReminder(note.reminder),
            createdAt = note.createdAt,
            updatedAt = note.updatedAt,
            lastOpenedAt = note.lastOpenedAt
        )
    }
}

@Entity(tableName = "note_folders")
data class NoteFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val manualOrder: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis()
) {
    fun toModel(): NoteFolder = NoteFolder(
        id = id,
        name = name,
        manualOrder = manualOrder,
        createdAt = createdAt,
        updatedAt = updatedAt
    )
}

@Entity(tableName = "note_labels")
data class NoteLabelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toModel(): NoteLabel = NoteLabel(
        id = id,
        name = name,
        createdAt = createdAt
    )
}

@Dao
interface NotesDao {
    @Query("SELECT * FROM notes ORDER BY isPinned DESC, manualOrder ASC, updatedAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note_folders ORDER BY manualOrder ASC, name COLLATE NOCASE ASC")
    fun observeAllFolders(): Flow<List<NoteFolderEntity>>

    @Query("SELECT * FROM note_labels ORDER BY name COLLATE NOCASE ASC")
    fun observeAllLabels(): Flow<List<NoteLabelEntity>>

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesSnapshot(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): NoteEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)

    @Query("SELECT * FROM notes WHERE isTrashed = 1")
    suspend fun getAllTrashedNotes(): List<NoteEntity>

    @Query("SELECT * FROM notes WHERE isTrashed = 1 AND trashedAt IS NOT NULL AND trashedAt <= :cutoffMillis")
    suspend fun getExpiredTrashedNotes(cutoffMillis: Long): List<NoteEntity>

    @Query("UPDATE notes SET folderId = NULL, updatedAt = :updatedAt WHERE folderId = :folderId")
    suspend fun detachFolderFromNotes(folderId: String, updatedAt: Long)

    @Query("UPDATE notes SET folderId = :folderId, updatedAt = :updatedAt WHERE id = :noteId")
    suspend fun setNoteFolder(noteId: String, folderId: String?, updatedAt: Long)

    /**
     * Contrato Vista Previa: una nota NO puede estar anclada y oculta de Vista Previa a la vez.
     * Al fijar `isPinnedInPreview = true`, se limpia automáticamente `hiddenFromPreview = false`.
     */
    @Query("UPDATE notes SET isPinnedInPreview = :pinned, previewManualOrder = :manualOrder, hiddenFromPreview = CASE WHEN :pinned = 1 THEN 0 ELSE hiddenFromPreview END, updatedAt = :updatedAt WHERE id = :noteId")
    suspend fun setPinnedInPreview(noteId: String, pinned: Boolean, manualOrder: Int, updatedAt: Long)

    /**
     * Contrato Vista Previa: ocultar una nota de Vista Previa (`hiddenFromPreview = true`)
     * desactiva automáticamente `isPinnedInPreview = false` sin borrar la nota ni su archivo `.nxn`.
     */
    @Query("UPDATE notes SET hiddenFromPreview = :hidden, isPinnedInPreview = CASE WHEN :hidden = 1 THEN 0 ELSE isPinnedInPreview END WHERE id = :noteId")
    suspend fun setHiddenFromPreview(noteId: String, hidden: Boolean)

    @Query("UPDATE notes SET previewManualOrder = :manualOrder WHERE id = :noteId")
    suspend fun setPreviewManualOrder(noteId: String, manualOrder: Int)

    @Query("UPDATE notes SET manualOrder = :manualOrder WHERE id = :noteId")
    suspend fun setManualOrder(noteId: String, manualOrder: Int)

    @Query("SELECT * FROM note_folders ORDER BY manualOrder ASC, name COLLATE NOCASE ASC")
    suspend fun getAllFoldersSnapshot(): List<NoteFolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: NoteFolderEntity)

    @Query("UPDATE note_folders SET name = :newName, updatedAt = :updatedAt WHERE id = :id")
    suspend fun renameFolder(id: String, newName: String, updatedAt: Long)

    @Query("DELETE FROM note_folders WHERE id = :id")
    suspend fun deleteFolderById(id: String)

    @Query("SELECT * FROM note_labels ORDER BY name COLLATE NOCASE ASC")
    suspend fun getAllLabelsSnapshot(): List<NoteLabelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLabel(label: NoteLabelEntity)

    @Query("UPDATE note_labels SET name = :newName WHERE id = :id")
    suspend fun renameLabel(id: String, newName: String)

    @Query("DELETE FROM note_labels WHERE id = :id")
    suspend fun deleteLabelById(id: String)
}
