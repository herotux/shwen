package io.github.herotux.shwen.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A family member in the encrypted vault.
 *
 * Archiving is preferred to deletion. If a person is deleted, documents remain
 * and their optional owner reference is cleared by the database foreign key.
 */
@Entity(
    tableName = "people",
    indices = [Index(value = ["archivedAtEpochMillis"])]
)
data class PersonEntity(
    @PrimaryKey
    val id: String,
    val displayName: String,
    val relationCode: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val archivedAtEpochMillis: Long? = null,
    val profileImageEncryptedId: String? = null,
    @ColumnInfo(defaultValue = "''") val firstName: String = "",
    @ColumnInfo(defaultValue = "''") val lastName: String = "",
    val nationalId: String? = null,
    val birthCertificateNumber: String? = null,
    val birthDateEpochDay: Long? = null
)
