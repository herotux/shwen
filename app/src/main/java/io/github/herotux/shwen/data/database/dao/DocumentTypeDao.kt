package io.github.herotux.shwen.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.herotux.shwen.data.database.entity.DocumentTypeEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentTypeDao {
    @Query("SELECT * FROM document_types ORDER BY categoryKey, displayName COLLATE NOCASE")
    fun observeAll(): Flow<List<DocumentTypeEntity>>

    @Query("SELECT * FROM document_types WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): DocumentTypeEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(type: DocumentTypeEntity)

    @Update
    suspend fun update(type: DocumentTypeEntity)
}
