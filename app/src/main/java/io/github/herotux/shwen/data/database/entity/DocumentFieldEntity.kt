package io.github.herotux.shwen.data.database.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * User-defined document fields. Values are protected at rest by SQLCipher;
 * field-level encryption/search policy remains a separate security decision.
 */
@Entity(
    tableName = "document_fields",
    foreignKeys = [
        ForeignKey(
            entity = DocumentEntity::class,
            parentColumns = ["id"],
            childColumns = ["documentId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [
        Index(value = ["documentId", "fieldKey"], unique = true),
        Index(value = ["documentId", "sortOrder"])
    ]
)
data class DocumentFieldEntity(
    @PrimaryKey
    val id: String,
    val documentId: String,
    val fieldKey: String,
    val displayLabel: String,
    val value: String,
    val sortOrder: Int,
    val fieldType: String = "TEXT"
)
