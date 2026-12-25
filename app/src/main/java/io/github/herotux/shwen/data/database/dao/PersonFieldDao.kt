package io.github.herotux.shwen.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.herotux.shwen.data.database.entity.PersonFieldEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface PersonFieldDao {
    @Query("SELECT * FROM person_fields WHERE personId = :personId ORDER BY sortOrder, displayLabel COLLATE NOCASE")
    fun observeForPerson(personId: String): Flow<List<PersonFieldEntity>>

    @Query("SELECT * FROM person_fields WHERE personId = :personId ORDER BY sortOrder")
    suspend fun findForPerson(personId: String): List<PersonFieldEntity>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(field: PersonFieldEntity)

    @Update
    suspend fun update(field: PersonFieldEntity)

    @Query("DELETE FROM person_fields WHERE id = :id")
    suspend fun delete(id: String)
}
