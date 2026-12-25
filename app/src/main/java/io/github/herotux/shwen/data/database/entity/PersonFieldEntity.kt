package io.github.herotux.shwen.data.database.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "person_fields",
    foreignKeys = [ForeignKey(entity = PersonEntity::class, parentColumns = ["id"], childColumns = ["personId"], onDelete = ForeignKey.CASCADE)],
    indices = [Index(value = ["personId", "fieldKey"], unique = true), Index(value = ["personId", "sortOrder"])]
)
data class PersonFieldEntity(
    @PrimaryKey val id: String,
    val personId: String,
    val fieldKey: String,
    val displayLabel: String,
    val value: String,
    val sortOrder: Int,
    @ColumnInfo(defaultValue = "'TEXT'") val fieldType: String = "TEXT"
)
