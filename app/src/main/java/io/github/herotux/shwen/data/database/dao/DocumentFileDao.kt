package io.github.herotux.shwen.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.herotux.shwen.data.database.entity.DocumentFileEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentFileDao {
    @Query("SELECT * FROM document_files ORDER BY createdAtEpochMillis DESC")
    fun observeAll(): Flow<List<DocumentFileEntity>>

    @Query("SELECT * FROM document_files WHERE documentId = :documentId ORDER BY createdAtEpochMillis")
    fun observeForDocument(documentId: String): Flow<List<DocumentFileEntity>>

    @Query("SELECT * FROM document_files WHERE documentId = :documentId ORDER BY createdAtEpochMillis LIMIT 1")
    suspend fun findFirstForDocument(documentId: String): DocumentFileEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(file: DocumentFileEntity)

    @Update
    suspend fun update(file: DocumentFileEntity)

    @Query("DELETE FROM document_files WHERE id = :id")
    suspend fun delete(id: String): Int
}
