package io.github.herotux.shwen.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "bank_cards",
    foreignKeys = [ForeignKey(entity = PersonEntity::class, parentColumns = ["id"], childColumns = ["personId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["personId", "createdAtEpochMillis"])]
)
data class BankCardEntity(
    @PrimaryKey val id: String,
    val personId: String,
    val bankCode: String,
    val bankName: String,
    val cardNumber: String,
    val holderName: String,
    val iban: String?,
    val accountNumber: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val photoEncryptedId: String? = null
)
