package io.github.herotux.shwen.data.database.entity

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * A configurable document type. Built-in types use stable IDs so localized
 * display names can change without rewriting document references.
 */
@Entity(
    tableName = "document_types",
    indices = [Index(value = ["stableKey"], unique = true)]
)
data class DocumentTypeEntity(
    @PrimaryKey
    val id: String,
    val stableKey: String,
    val displayName: String,
    val categoryKey: String,
    val isBuiltIn: Boolean,
    val createdAtEpochMillis: Long,
    val updatedAtEpochMillis: Long
)
