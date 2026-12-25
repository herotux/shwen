package io.github.herotux.shwen.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import io.github.herotux.shwen.data.database.entity.DocumentEntity
import io.github.herotux.shwen.data.database.entity.DocumentFieldEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentDao {
    @Query("SELECT * FROM documents WHERE archivedAtEpochMillis IS NULL ORDER BY updatedAtEpochMillis DESC")
    fun observeActive(): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE ownerPersonId = :personId AND archivedAtEpochMillis IS NULL ORDER BY updatedAtEpochMillis DESC")
    fun observeForPerson(personId: String): Flow<List<DocumentEntity>>

    @Query("SELECT * FROM documents WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): DocumentEntity?

    @Query("SELECT * FROM document_fields WHERE documentId = :documentId ORDER BY sortOrder, fieldKey")
    suspend fun fieldsForDocument(documentId: String): List<DocumentFieldEntity>

    @Query("SELECT * FROM document_fields ORDER BY documentId, sortOrder, fieldKey")
    suspend fun fieldsForAllDocuments(): List<DocumentFieldEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(document: DocumentEntity)

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertFields(fields: List<DocumentFieldEntity>)

    @Update
    suspend fun update(document: DocumentEntity)

    @Query("DELETE FROM document_fields WHERE documentId = :documentId")
    suspend fun deleteFields(documentId: String): Int

    @Query("DELETE FROM documents WHERE id = :id")
    suspend fun delete(id: String): Int

    @Query("UPDATE documents SET archivedAtEpochMillis = :archivedAt, updatedAtEpochMillis = :archivedAt WHERE id = :id AND archivedAtEpochMillis IS NULL")
    suspend fun archive(id: String, archivedAt: Long): Int

    @Query("UPDATE documents SET archivedAtEpochMillis = NULL, updatedAtEpochMillis = :updatedAt WHERE id = :id AND archivedAtEpochMillis IS NOT NULL")
    suspend fun restore(id: String, updatedAt: Long): Int

    @Transaction
    suspend fun replaceFields(documentId: String, fields: List<DocumentFieldEntity>) {
        deleteFields(documentId)
        if (fields.isNotEmpty()) insertFields(fields)
    }

    @Transaction
    suspend fun updateWithFields(document: DocumentEntity, fields: List<DocumentFieldEntity>) {
        update(document)
        deleteFields(document.id)
        if (fields.isNotEmpty()) insertFields(fields)
    }

    @Transaction
    suspend fun insertWithFields(document: DocumentEntity, fields: List<DocumentFieldEntity>) {
        insert(document)
        if (fields.isNotEmpty()) insertFields(fields)
    }
}
