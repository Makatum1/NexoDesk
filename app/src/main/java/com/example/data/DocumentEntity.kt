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
    val previewSnippet: String = ""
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

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Database(entities = [DocumentEntity::class], version = 1, exportSchema = false)
abstract class NexoDeskDatabase : RoomDatabase() {
    abstract fun documentDao(): DocumentDao

    companion object {
        @Volatile
        private var INSTANCE: NexoDeskDatabase? = null

        fun getInstance(context: Context): NexoDeskDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NexoDeskDatabase::class.java,
                    "nexodesk_documents.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
