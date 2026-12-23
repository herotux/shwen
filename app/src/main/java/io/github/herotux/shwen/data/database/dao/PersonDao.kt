package io.github.herotux.shwen.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.herotux.shwen.data.database.entity.PersonEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonDao {
    @Query("SELECT * FROM people WHERE archivedAtEpochMillis IS NULL ORDER BY displayName COLLATE NOCASE")
    fun observeActive(): Flow<List<PersonEntity>>

    @Query("SELECT * FROM people WHERE id = :id LIMIT 1")
    suspend fun findById(id: String): PersonEntity?

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(person: PersonEntity)

    @Update
    suspend fun update(person: PersonEntity)

    @Query("UPDATE people SET archivedAtEpochMillis = :archivedAt, updatedAtEpochMillis = :archivedAt WHERE id = :id AND archivedAtEpochMillis IS NULL")
    suspend fun archive(id: String, archivedAt: Long): Int
}
