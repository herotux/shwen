package io.github.herotux.shwen.data.database

import android.content.Context
import androidx.room.Room
import io.github.herotux.shwen.data.database.dao.DocumentDao
import io.github.herotux.shwen.data.database.dao.DocumentTypeDao
import io.github.herotux.shwen.data.database.dao.PersonDao
import io.github.herotux.shwen.security.VaultSession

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

    val people: PersonDao
        get() = synchronized(lock) {
            checkOpen()
            database.personDao()
        }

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
        /**
         * Opens the database and transfers session ownership to the returned
         * handle. If construction fails, the caller still owns the session.
         */
        fun open(context: Context, session: VaultSession): VaultDatabaseHandle {
            val factory = SessionBoundSqlCipherOpenHelperFactory.fromVaultSession(session)
            return try {
                val database = Room.databaseBuilder(
                    context.applicationContext,
                    ShwenDatabase::class.java,
                    ShwenDatabase.DATABASE_NAME
                )
                    .openHelperFactory(factory)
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
