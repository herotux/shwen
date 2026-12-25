package io.github.herotux.shwen.data.database

import androidx.room.Database
import androidx.room.RoomDatabase
import io.github.herotux.shwen.data.database.dao.DocumentCategoryDao
import io.github.herotux.shwen.data.database.dao.DocumentDao
import io.github.herotux.shwen.data.database.dao.DocumentTypeDao
import io.github.herotux.shwen.data.database.dao.DocumentFileDao
import io.github.herotux.shwen.data.database.dao.PersonDao
import io.github.herotux.shwen.data.database.dao.PersonFieldDao
import io.github.herotux.shwen.data.database.dao.BankCardDao
import io.github.herotux.shwen.data.database.entity.DocumentCategoryEntity
import io.github.herotux.shwen.data.database.entity.DocumentEntity
import io.github.herotux.shwen.data.database.entity.DocumentFieldEntity
import io.github.herotux.shwen.data.database.entity.DocumentTypeEntity
import io.github.herotux.shwen.data.database.entity.DocumentFileEntity
import io.github.herotux.shwen.data.database.entity.PersonEntity
import io.github.herotux.shwen.data.database.entity.PersonFieldEntity
import io.github.herotux.shwen.data.database.entity.BankCardEntity

/**
 * First version of SHWEN's encrypted metadata database.
 *
 * The database is never opened with the platform SQLite factory: creation is
 * centralized in VaultDatabaseHandle and always supplies SQLCipher.
 */
@Database(
    entities = [
        PersonEntity::class,
        DocumentCategoryEntity::class,
        DocumentTypeEntity::class,
        DocumentEntity::class,
        DocumentFieldEntity::class,
        DocumentFileEntity::class,
        PersonFieldEntity::class,
        BankCardEntity::class
    ],
    version = 11,
    exportSchema = true
)
abstract class ShwenDatabase : RoomDatabase() {
    abstract fun personDao(): PersonDao
    abstract fun personFieldDao(): PersonFieldDao
    abstract fun bankCardDao(): BankCardDao
    abstract fun documentCategoryDao(): DocumentCategoryDao
    abstract fun documentTypeDao(): DocumentTypeDao
    abstract fun documentDao(): DocumentDao
    abstract fun documentFileDao(): DocumentFileDao

    companion object {
        const val DATABASE_NAME = "shwen-vault.db"
    }
}
