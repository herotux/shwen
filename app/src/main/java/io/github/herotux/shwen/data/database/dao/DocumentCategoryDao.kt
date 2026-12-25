package io.github.herotux.shwen.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import io.github.herotux.shwen.data.database.entity.DocumentCategoryEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface DocumentCategoryDao {
    @Query("SELECT * FROM document_categories ORDER BY displayName COLLATE NOCASE")
    fun observeAll(): Flow<List<DocumentCategoryEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(category: DocumentCategoryEntity)

    @Query("SELECT * FROM document_categories WHERE key = :key LIMIT 1")
    suspend fun findByKey(key: String): DocumentCategoryEntity?
}
