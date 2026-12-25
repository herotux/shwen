package io.github.herotux.shwen.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.herotux.shwen.data.database.dao.DocumentDao
import io.github.herotux.shwen.data.database.dao.DocumentTypeDao
import io.github.herotux.shwen.data.database.dao.DocumentFileDao
import io.github.herotux.shwen.data.database.dao.PersonDao
import io.github.herotux.shwen.data.database.entity.DocumentEntity
import io.github.herotux.shwen.data.database.entity.DocumentFieldEntity
import io.github.herotux.shwen.data.database.entity.DocumentTypeEntity
import io.github.herotux.shwen.data.database.entity.DocumentFileEntity
import io.github.herotux.shwen.data.database.entity.PersonEntity

/**
 * First version of SHWEN's encrypted metadata database.
 *
 * The database is never opened with the platform SQLite factory: creation is
 * centralized in VaultDatabaseHandle and always supplies SQLCipher.
 */
@Database(
    entities = [
        PersonEntity::class,
        DocumentTypeEntity::class,
        DocumentEntity::class,
        DocumentFieldEntity::class,
        DocumentFileEntity::class
    ],
    version = 4,
    exportSchema = true
)
abstract class ShwenDatabase : RoomDatabase() {
    abstract fun personDao(): PersonDao
    abstract fun documentTypeDao(): DocumentTypeDao
    abstract fun documentDao(): DocumentDao
    abstract fun documentFileDao(): DocumentFileDao

    companion object {
        const val DATABASE_NAME = "shwen-vault.db"
    }
}
