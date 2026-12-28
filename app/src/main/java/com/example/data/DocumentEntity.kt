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
    val hiddenFromPreview: Boolean = false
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

    @Query("SELECT * FROM documents WHERE isTrashed = 1")
    suspend fun getTrashed(): List<DocumentEntity>

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [DocumentEntity::class], version = 4, exportSchema = false)
abstract class NexoDeskDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao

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

        private fun rebuildDocumentsAndDropNotesTables(db: SupportSQLiteDatabase) {
            db.execSQL(
                """
                CREATE TABLE IF NOT EXISTS documents_v4 (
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
                    hiddenFromPreview INTEGER NOT NULL
                )
                """.trimIndent()
            )
            db.execSQL(
                """
                INSERT INTO documents_v4 (
                    id, title, fileName, filePath, formatExtension, moduleName,
                    sizeBytes, lastModified, isFavorite, previewSnippet,
                    folderName, isTrashed, trashedAt, lastOpenedAt, hiddenFromPreview
                )
                SELECT
                    id, title, fileName, filePath, formatExtension, moduleName,
                    sizeBytes, lastModified, isFavorite, previewSnippet,
                    folderName, isTrashed, trashedAt, lastOpenedAt, hiddenFromPreview
                FROM documents
                """.trimIndent()
            )
            db.execSQL("DROP TABLE documents")
            db.execSQL("ALTER TABLE documents_v4 RENAME TO documents")
            db.execSQL("DROP TABLE IF EXISTS notes")
            db.execSQL("DROP TABLE IF EXISTS note_folders")
            db.execSQL("DROP TABLE IF EXISTS note_labels")
        }

        private val MIGRATION_5_4 = object : Migration(5, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = rebuildDocumentsAndDropNotesTables(db)
        }

        private val MIGRATION_6_4 = object : Migration(6, 4) {
            override fun migrate(db: SupportSQLiteDatabase) = rebuildDocumentsAndDropNotesTables(db)
        }

        internal val ALL_MIGRATIONS = arrayOf(
            MIGRATION_1_2,
            MIGRATION_2_3,
            MIGRATION_3_4,
            MIGRATION_5_4,
            MIGRATION_6_4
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
    }
}
