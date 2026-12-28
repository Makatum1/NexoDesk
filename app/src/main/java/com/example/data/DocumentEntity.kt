package com.example.data

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import com.example.data.notes.NoteEntity
import com.example.data.notes.NoteFolderEntity
import com.example.data.notes.NoteLabelEntity
import com.example.data.notes.NotesDao
import com.example.model.DocumentFormat
import com.example.model.OfficeModule
import kotlinx.coroutines.flow.Flow

@Entity(tableName = "documents")
data class DocumentEntity(
    @PrimaryKey val id: String,
    val title: String,
    val fileName: String,
    val filePath: String,
    val formatExtension: String,
    val moduleName: String,
    val sizeBytes: Long,
    val lastModified: Long,
    val isFavorite: Boolean = false,
    val previewSnippet: String = "",
    val folderName: String = "",
    val isTrashed: Boolean = false,
    val trashedAt: Long? = null,
    val lastOpenedAt: Long = 0L,
    val hiddenFromPreview: Boolean = false,
    val isPinnedInPreview: Boolean = false,
    val previewManualOrder: Int = 0
) {
    val format: DocumentFormat
        get() = DocumentFormat.fromExtension(formatExtension)

    val module: OfficeModule
        get() = runCatching { OfficeModule.valueOf(moduleName) }.getOrDefault(format.module)
}

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents ORDER BY lastModified DESC")
    fun observeAll(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): DocumentEntity?

    @Query("SELECT COUNT(*) FROM documents")
    suspend fun count(): Int

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(doc: DocumentEntity)

    @Query("UPDATE documents SET isFavorite = :favorite WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE documents SET folderName = :folderName, lastModified = :now WHERE id = :id")
    suspend fun setFolder(id: String, folderName: String, now: Long)

    @Query("UPDATE documents SET folderName = '' WHERE folderName = :folderName")
    suspend fun clearFolderName(folderName: String)

    @Query("UPDATE documents SET isTrashed = 1, trashedAt = :now WHERE id = :id")
    suspend fun moveToTrash(id: String, now: Long)

    @Query("UPDATE documents SET isTrashed = 0, trashedAt = NULL WHERE id = :id")
    suspend fun restoreFromTrash(id: String)

    @Query("SELECT * FROM documents WHERE isTrashed = 0")
    suspend fun getNonTrashed(): List<DocumentEntity>

    @Query("UPDATE documents SET lastOpenedAt = :openedAt, hiddenFromPreview = 0 WHERE id = :id")
    suspend fun setLastOpenedAt(id: String, openedAt: Long)

    @Query("UPDATE documents SET hiddenFromPreview = 1 WHERE id = :id")
    suspend fun hideFromPreview(id: String)

    @Query("UPDATE documents SET hiddenFromPreview = 1 WHERE isTrashed = 0 AND LOWER(TRIM(title)) = LOWER(TRIM(:title)) AND LOWER(formatExtension) = LOWER(:ext)")
    suspend fun hideGroupFromPreview(title: String, ext: String)

    @Query("UPDATE documents SET isPinnedInPreview = :pinned, previewManualOrder = :manualOrder, hiddenFromPreview = CASE WHEN :pinned = 1 THEN 0 ELSE hiddenFromPreview END WHERE id = :id")
    suspend fun setPinnedInPreview(id: String, pinned: Boolean, manualOrder: Int)

    @Query("UPDATE documents SET previewManualOrder = :manualOrder WHERE id = :id")
    suspend fun setPreviewManualOrder(id: String, manualOrder: Int)

    @Query("SELECT * FROM documents WHERE isTrashed = 1")
    suspend fun getTrashed(): List<DocumentEntity>

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(
    entities = [
        DocumentEntity::class,
        NoteEntity::class,
        NoteFolderEntity::class,
        NoteLabelEntity::class
    ],
    version = 7,
    exportSchema = false
)
abstract class NexoDeskDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao
    abstract fun notesDao(): NotesDao

    companion object {
        @Volatile
        private var INSTANCE: NexoDeskDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN folderName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE documents ADD COLUMN isTrashed INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE documents ADD COLUMN trashedAt INTEGER")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN lastOpenedAt INTEGER NOT NULL DEFAULT 0")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN hiddenFromPreview INTEGER NOT NULL DEFAULT 0")
            }
        }

        private fun createFreshNotesTables(db: SupportSQLiteDatabase) {
            db.execSQL("DROP TABLE IF EXISTS notes")
            db.execSQL("DROP TABLE IF EXISTS note_folders")
            db.execSQL("DROP TABLE IF EXISTS note_labels")
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS notes (
                    id TEXT NOT NULL PRIMARY KEY,
                    title TEXT NOT NULL,
                    body TEXT NOT NULL,
                    typeName TEXT NOT NULL,
                    checklistJson TEXT NOT NULL,
                    attachmentsJson TEXT NOT NULL,
                    styleSpansJson TEXT NOT NULL,
                    colorName TEXT NOT NULL,
                    backgroundName TEXT NOT NULL,
                    labelIdsJson TEXT NOT NULL,
                    folderId TEXT,
                    isPinned INTEGER NOT NULL,
                    isArchived INTEGER NOT NULL,
                    isTrashed INTEGER NOT NULL,
                    trashedAt INTEGER,
                    manualOrder INTEGER NOT NULL,
                    hiddenFromPreview INTEGER NOT NULL,
                    isPinnedInPreview INTEGER NOT NULL,
                    previewManualOrder INTEGER NOT NULL,
                    savedFileUri TEXT,
                    savedDisplayName TEXT,
                    reminderJson TEXT NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL,
                    lastOpenedAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS note_folders (
                    id TEXT NOT NULL PRIMARY KEY,
                    name TEXT NOT NULL,
                    manualOrder INTEGER NOT NULL,
                    createdAt INTEGER NOT NULL,
                    updatedAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS note_labels (
                    id TEXT NOT NULL PRIMARY KEY,
                    name TEXT NOT NULL,
                    createdAt INTEGER NOT NULL
                )
                """.trimIndent()
            )
        }

        private fun rebuildDocumentsV7(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS documents_v7 (
                    id TEXT NOT NULL PRIMARY KEY,
                    title TEXT NOT NULL,
                    fileName TEXT NOT NULL,
                    filePath TEXT NOT NULL,
                    formatExtension TEXT NOT NULL,
                    moduleName TEXT NOT NULL,
                    sizeBytes INTEGER NOT NULL,
                    lastModified INTEGER NOT NULL,
                    isFavorite INTEGER NOT NULL,
                    previewSnippet TEXT NOT NULL,
                    folderName TEXT NOT NULL,
                    isTrashed INTEGER NOT NULL,
                    trashedAt INTEGER,
                    lastOpenedAt INTEGER NOT NULL,
                    hiddenFromPreview INTEGER NOT NULL,
                    isPinnedInPreview INTEGER NOT NULL,
                    previewManualOrder INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO documents_v7 (
                    id, title, fileName, filePath, formatExtension, moduleName,
                    sizeBytes, lastModified, isFavorite, previewSnippet,
                    folderName, isTrashed, trashedAt, lastOpenedAt, hiddenFromPreview,
                    isPinnedInPreview, previewManualOrder
                )
                SELECT
                    id, title, fileName, filePath, formatExtension, moduleName,
                    sizeBytes, lastModified, isFavorite, previewSnippet,
                    folderName, isTrashed, trashedAt, lastOpenedAt, hiddenFromPreview,
                    0, 0
                FROM documents
                """.trimIndent()
            )
            db.execSQL("DROP TABLE documents")
            db.execSQL("ALTER TABLE documents_v7 RENAME TO documents")
        }

        private val MIGRATION_4_7 = object : Migration(4, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN isPinnedInPreview INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE documents ADD COLUMN previewManualOrder INTEGER NOT NULL DEFAULT 0")
                createFreshNotesTables(db)
            }
        }

        private val MIGRATION_5_7 = object : Migration(5, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildDocumentsV7(db)
                createFreshNotesTables(db)
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                rebuildDocumentsV7(db)
                createFreshNotesTables(db)
            }
        }

        internal val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_4_7,
            MIGRATION_5_7,
            MIGRATION_6_7
        )

        fun getInstance(context: Context): NexoDeskDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexoDeskDatabase::class.java,
                    "nexodesk_documents.db"
                )
                    .addMigrations(*ALL_MIGRATIONS)
                    .build()
                    .also { INSTANCE = it }
            }
        }

        internal fun setInstanceForTesting(db: NexoDeskDatabase?) {
            synchronized(this) {
                INSTANCE = db
            }
        }
    }
}
