package io.github.herotux.shwen.data.database.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import io.github.herotux.shwen.data.database.entity.BankCardEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface BankCardDao {
    @Query("SELECT * FROM bank_cards WHERE personId = :personId ORDER BY createdAtEpochMillis DESC")
    fun observeForPerson(personId: String): Flow<List<BankCardEntity>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(card: BankCardEntity)

    @Update
    suspend fun update(card: BankCardEntity)

    @Query("DELETE FROM bank_cards WHERE id = :id")
    suspend fun delete(id: String)
}
