package io.github.herotux.shwen.data.database.entity

import androidx.room.Entity
import androidx.room.PrimaryKey

/** User-defined document categories are stored inside the encrypted vault database. */
@Entity(tableName = "document_categories")
data class DocumentCategoryEntity(
    @PrimaryKey val key: String,
    val displayName: String,
    val createdAtEpochMillis: Long
)
