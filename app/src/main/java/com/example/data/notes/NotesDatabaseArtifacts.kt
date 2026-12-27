package com.example.data.notes

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "notes")
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val checklistJson: String = "[]",
    val noteType: String = "TEXT",
    val colorName: String = "DEFAULT",
    val labelIdsJson: String = "[]",
    val folderId: String? = null,
    val attachmentPath: String? = null,
    val drawingStrokesJson: String = "[]",
    val externalUri: String? = null,
    val externalFormat: String? = null,
    val externalDisplayName: String? = null,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val manualOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long
)

@Entity(tableName = "note_folders")
data class NoteFolderEntity(
    @PrimaryKey val id: String,
    val name: String,
    val parentId: String? = null,
    val createdAt: Long
)

@Entity(tableName = "note_labels")
data class NoteLabelEntity(
    @PrimaryKey val id: String,
    val name: String,
    val colorName: String = "DEFAULT",
    val createdAt: Long
)

@Dao
interface NotesDao {

    @Query("SELECT * FROM notes ORDER BY isPinned DESC, updatedAt DESC")
    fun observeAllNotes(): Flow<List<NoteEntity>>

    @Query("SELECT * FROM note_folders ORDER BY name COLLATE NOCASE ASC")
    fun observeAllFolders(): Flow<List<NoteFolderEntity>>

    @Query("SELECT * FROM note_labels ORDER BY name COLLATE NOCASE ASC")
    fun observeAllLabels(): Flow<List<NoteLabelEntity>>

    @Query("SELECT * FROM notes WHERE id = :id LIMIT 1")
    suspend fun getNoteById(id: String): NoteEntity?

    @Query("SELECT * FROM notes")
    suspend fun getAllNotesSnapshot(): List<NoteEntity>

    @Query("SELECT * FROM note_folders")
    suspend fun getAllFoldersSnapshot(): List<NoteFolderEntity>

    @Query("SELECT * FROM note_labels")
    suspend fun getAllLabelsSnapshot(): List<NoteLabelEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNote(note: NoteEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertNotes(notes: List<NoteEntity>)

    @Query("UPDATE notes SET isPinned = :pinned, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setPinned(id: String, pinned: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET isArchived = :archived, isPinned = CASE WHEN :archived = 1 THEN 0 ELSE isPinned END, updatedAt = :updatedAt WHERE id = :id")
    suspend fun setArchived(id: String, archived: Boolean, updatedAt: Long)

    @Query("UPDATE notes SET isTrashed = 1, trashedAt = :now, isPinned = 0 WHERE id = :id")
    suspend fun moveNoteToTrash(id: String, now: Long)

    @Query("UPDATE notes SET isTrashed = 0, trashedAt = NULL WHERE id = :id")
    suspend fun restoreNoteFromTrash(id: String)

    @Query("UPDATE notes SET folderId = :folderId, updatedAt = :updatedAt WHERE id = :id")
    suspend fun moveNoteToFolder(id: String, folderId: String?, updatedAt: Long)

    @Query("UPDATE notes SET folderId = :targetParentId WHERE folderId = :deletedFolderId")
    suspend fun reassignNotesFolder(deletedFolderId: String, targetParentId: String?)

    @Query("UPDATE notes SET manualOrder = :manualOrder WHERE id = :id")
    suspend fun setNoteManualOrder(id: String, manualOrder: Int)

    @Query("SELECT COALESCE(MAX(manualOrder), -1) FROM notes")
    suspend fun maxManualOrder(): Int

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun deleteNoteById(id: String)

    @Query("SELECT * FROM notes WHERE isTrashed = 1")
    suspend fun getTrashedNotesSnapshot(): List<NoteEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertFolder(folder: NoteFolderEntity)

    @Query("UPDATE note_folders SET name = :newName WHERE id = :id")
    suspend fun renameFolder(id: String, newName: String)

    @Query("UPDATE note_folders SET parentId = :newParentId WHERE parentId = :oldParentId")
    suspend fun reparentChildFolders(oldParentId: String, newParentId: String?)

    @Query("DELETE FROM note_folders WHERE id = :id")
    suspend fun deleteFolderById(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLabel(label: NoteLabelEntity)

    @Query("DELETE FROM note_labels WHERE id = :id")
    suspend fun deleteLabelById(id: String)
}
