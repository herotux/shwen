package io.github.herotux.shwen.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "document_files",
    foreignKeys = [ForeignKey(entity = DocumentEntity::class, parentColumns = ["id"], childColumns = ["documentId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["documentId", "createdAtEpochMillis"]), Index(value = ["encryptedFileId"], unique = true)]
)
data class DocumentFileEntity(
    @PrimaryKey val id: String,
    val documentId: String,
    val encryptedFileId: String,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val createdAtEpochMillis: Long,
    val imageNote: String? = null,
    @ColumnInfo(defaultValue = "'[]'") val imageTagsText: String = "[]"
)
