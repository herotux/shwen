package io.github.herotux.shwen.data.database

import android.content.Context
import androidx.room.Room
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.herotux.shwen.data.database.dao.DocumentCategoryDao
import io.github.herotux.shwen.data.database.dao.DocumentDao
import io.github.herotux.shwen.data.database.dao.DocumentTypeDao
import io.github.herotux.shwen.data.database.dao.DocumentFileDao
import io.github.herotux.shwen.data.database.dao.PersonDao
import io.github.herotux.shwen.data.database.dao.PersonFieldDao
import io.github.herotux.shwen.data.database.dao.BankCardDao
import io.github.herotux.shwen.security.VaultSession
import java.io.File

/**
 * Owns one Room database, its SQLCipher passphrase, and the unlocked vault
 * session from which that passphrase was derived.
 *
 * Ownership of [session] transfers to this handle only after [open] succeeds.
 * Always close this handle to close Room first, release SQLCipher key bytes,
 * and finally clear the vault session. Do not close the transferred session
 * independently while this handle is active.
 */
class VaultDatabaseHandle private constructor(
    private val database: ShwenDatabase,
    private val sqlCipherFactory: SessionBoundSqlCipherOpenHelperFactory,
    private val session: VaultSession
) : AutoCloseable {
    private val lock = Any()
    private var closed = false

    val personFields: PersonFieldDao
        get() = synchronized(lock) { checkOpen(); database.personFieldDao() }

    val bankCards: BankCardDao
        get() = synchronized(lock) { checkOpen(); database.bankCardDao() }

    val people: PersonDao
        get() = synchronized(lock) {
            checkOpen()
            database.personDao()
        }

    val documentCategories: DocumentCategoryDao
        get() = synchronized(lock) { checkOpen(); database.documentCategoryDao() }

    val documentTypes: DocumentTypeDao
        get() = synchronized(lock) {
            checkOpen()
            database.documentTypeDao()
        }

    val documents: DocumentDao
        get() = synchronized(lock) {
            checkOpen()
            database.documentDao()
        }

    val documentFiles: DocumentFileDao
        get() = synchronized(lock) {
            checkOpen()
            database.documentFileDao()
        }

    override fun close() = synchronized(lock) {
        if (closed) return@synchronized
        closed = true
        try {
            database.close()
        } finally {
            try {
                sqlCipherFactory.close()
            } finally {
                session.close()
            }
        }
    }

    private fun checkOpen() {
        check(!closed) { "Vault database is closed" }
    }

    companion object {
        private val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE IF NOT EXISTS document_categories (\"key\" TEXT NOT NULL, displayName TEXT NOT NULL, createdAtEpochMillis INTEGER NOT NULL, PRIMARY KEY(\"key\"))")
            }
        }

        private val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN categoryKey TEXT NOT NULL DEFAULT 'general'")
                db.execSQL("UPDATE documents SET categoryKey = COALESCE((SELECT categoryKey FROM document_types WHERE document_types.id = documents.documentTypeId), 'general')")
            }
        }

        private val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE bank_cards ADD COLUMN photoEncryptedId TEXT")
            }
        }

        private val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE people ADD COLUMN firstName TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE people ADD COLUMN lastName TEXT NOT NULL DEFAULT ''")
                db.execSQL("UPDATE people SET firstName = CASE WHEN instr(trim(displayName), ' ') > 0 THEN substr(trim(displayName), 1, instr(trim(displayName), ' ') - 1) ELSE trim(displayName) END, lastName = CASE WHEN instr(trim(displayName), ' ') > 0 THEN substr(trim(displayName), instr(trim(displayName), ' ') + 1) ELSE '' END")
                db.execSQL("ALTER TABLE people ADD COLUMN nationalId TEXT")
                db.execSQL("ALTER TABLE people ADD COLUMN birthCertificateNumber TEXT")
                db.execSQL("ALTER TABLE people ADD COLUMN birthDateEpochDay INTEGER")
                db.execSQL("CREATE TABLE IF NOT EXISTS person_fields (id TEXT NOT NULL, personId TEXT NOT NULL, fieldKey TEXT NOT NULL, displayLabel TEXT NOT NULL, value TEXT NOT NULL, sortOrder INTEGER NOT NULL, fieldType TEXT NOT NULL DEFAULT 'TEXT', PRIMARY KEY(id), FOREIGN KEY(personId) REFERENCES people(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_person_fields_personId_fieldKey ON person_fields(personId, fieldKey)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_person_fields_personId_sortOrder ON person_fields(personId, sortOrder)")
                db.execSQL("CREATE TABLE IF NOT EXISTS bank_cards (id TEXT NOT NULL, personId TEXT NOT NULL, bankCode TEXT NOT NULL, bankName TEXT NOT NULL, cardNumber TEXT NOT NULL, holderName TEXT NOT NULL, iban TEXT, accountNumber TEXT, createdAtEpochMillis INTEGER NOT NULL, updatedAtEpochMillis INTEGER NOT NULL, PRIMARY KEY(id), FOREIGN KEY(personId) REFERENCES people(id) ON UPDATE NO ACTION ON DELETE CASCADE)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_bank_cards_personId_createdAtEpochMillis ON bank_cards(personId, createdAtEpochMillis)")
            }
        }

        private val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE people ADD COLUMN profileImageEncryptedId TEXT")
            }
        }

        private val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE document_fields ADD COLUMN fieldType TEXT NOT NULL DEFAULT 'TEXT'")
            }
        }

        private val MIGRATION_4_5 = object : Migration(4, 5) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN coverFileId TEXT")
                db.execSQL("ALTER TABLE document_files ADD COLUMN imageNote TEXT")
                db.execSQL("ALTER TABLE document_files ADD COLUMN imageTagsText TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_3_4 = object : Migration(3, 4) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN isFavorite INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE documents ADD COLUMN lastViewedAtEpochMillis INTEGER")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_documents_isFavorite_updatedAtEpochMillis ON documents(isFavorite, updatedAtEpochMillis)")
                db.execSQL("CREATE INDEX IF NOT EXISTS index_documents_lastViewedAtEpochMillis ON documents(lastViewedAtEpochMillis)")
            }
        }

        private val MIGRATION_2_3 = object : Migration(2, 3) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE documents ADD COLUMN tagsText TEXT NOT NULL DEFAULT '[]'")
            }
        }

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS document_files (id TEXT NOT NULL, documentId TEXT NOT NULL, encryptedFileId TEXT NOT NULL, displayName TEXT NOT NULL, mimeType TEXT NOT NULL, sizeBytes INTEGER NOT NULL, createdAtEpochMillis INTEGER NOT NULL, PRIMARY KEY(id), FOREIGN KEY(documentId) REFERENCES documents(id) ON UPDATE NO ACTION ON DELETE CASCADE)"
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS index_document_files_documentId_createdAtEpochMillis ON document_files(documentId, createdAtEpochMillis)")
                db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_document_files_encryptedFileId ON document_files(encryptedFileId)")
            }
        }

        /**
         * Opens the database and transfers session ownership to the returned
         * handle. If construction fails, the caller still owns the session.
         */
        fun open(context: Context, session: VaultSession): VaultDatabaseHandle {
            val factory = SessionBoundSqlCipherOpenHelperFactory.fromVaultSession(session)
            return try {
                val databaseFile = File(
                    context.noBackupFilesDir,
                    "databases/${ShwenDatabase.DATABASE_NAME}"
                )
                val databaseDirectory = requireNotNull(databaseFile.parentFile)
                check(databaseDirectory.isDirectory || databaseDirectory.mkdirs()) {
                    "Unable to create the private vault database directory"
                }
                val database = Room.databaseBuilder(
                    context.applicationContext,
                    ShwenDatabase::class.java,
                    databaseFile.absolutePath
                )
                    .openHelperFactory(factory)
                    .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8, MIGRATION_8_9, MIGRATION_9_10, MIGRATION_10_11)
                    // Avoid persistent WAL/SHM sidecars until their on-device
                    // confidentiality and lock cleanup are explicitly verified.
                    .setJournalMode(androidx.room.RoomDatabase.JournalMode.TRUNCATE)
                    .build()
                VaultDatabaseHandle(database, factory, session)
            } catch (error: Throwable) {
                factory.close()
                throw error
            }
        }
    }
}
