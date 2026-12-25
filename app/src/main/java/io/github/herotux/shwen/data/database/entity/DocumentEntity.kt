package io.github.herotux.shwen.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Document metadata is stored only inside the SQLCipher database.
 * Dates use epoch-day values to avoid timezone-dependent date shifts.
 */
@Entity(
    tableName = "documents",
    foreignKeys = [
        ForeignKey(
            entity = PersonEntity::class,
            parentColumns = ["id"],
            childColumns = ["ownerPersonId"],
            onDelete = ForeignKey.SET_NULL
        ),
        ForeignKey(
            entity = DocumentTypeEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentTypeId"],
            onDelete = ForeignKey.RESTRICT
        )
    ],
    indices = [
        Index(value = ["ownerPersonId"]),
        Index(value = ["documentTypeId"]),
        Index(value = ["archivedAtEpochMillis"]),
        Index(value = ["expiresOnEpochDay"]),
        Index(value = ["isFavorite", "updatedAtEpochMillis"]),
        Index(value = ["lastViewedAtEpochMillis"])
    ]
)
data class DocumentEntity(
    @PrimaryKey
    val id: String,
    val documentTypeId: String,
    val ownerPersonId: String?,
    val title: String,
    val documentNumber: String?,
    val issuer: String?,
    val issuedOnEpochDay: Long?,
    val expiresOnEpochDay: Long?,
    val notes: String?,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long,
    val archivedAtEpochMillis: Long? = null,
    @ColumnInfo(defaultValue = "'[]'")
    val tagsText: String = "[]",
    @ColumnInfo(defaultValue = "0")
    val isFavorite: Boolean = false,
    val lastViewedAtEpochMillis: Long? = null,
    val coverFileId: String? = null,
    @ColumnInfo(defaultValue = "'general'")
    val categoryKey: String = "general"
)
