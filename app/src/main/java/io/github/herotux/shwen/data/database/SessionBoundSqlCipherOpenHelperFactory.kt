package io.github.herotux.shwen.data.database

import androidx.sqlite.db.SupportSQLiteOpenHelper
import io.github.herotux.shwen.security.VaultKeyPurpose
import io.github.herotux.shwen.security.VaultSession
import io.github.herotux.shwen.security.VaultSubkeyDeriver
import net.zetetic.database.sqlcipher.SupportOpenHelperFactory

/**
 * A single-use SQLCipher Room helper factory whose passphrase lifetime is
 * bounded by the helper. Close the Room database before closing this factory.
 *
 * SQLCipher's SupportOpenHelperFactory retains the supplied byte array rather
 * than copying it. This wrapper therefore owns that exact array and clears it
 * only after the underlying helper has closed.
 */
class SessionBoundSqlCipherOpenHelperFactory internal constructor(
    passphrase: ByteArray,
    private val delegateFactoryProvider: (ByteArray) -> SupportSQLiteOpenHelper.Factory
) : SupportSQLiteOpenHelper.Factory, AutoCloseable {
    private val lock = Any()
    private var ownedPassphrase: ByteArray? = passphrase.copyOf()
    private var helperCreated = false
    private var helperClosed = false
    private var factoryClosed = false

    override fun create(
        configuration: SupportSQLiteOpenHelper.Configuration
    ): SupportSQLiteOpenHelper = synchronized(lock) {
        check(!factoryClosed) { "SQLCipher factory is closed" }
        check(!helperCreated) { "SQLCipher factory can create only one helper" }
        val key = checkNotNull(ownedPassphrase) { "SQLCipher passphrase is unavailable" }
        helperCreated = true

        try {
            val delegate = delegateFactoryProvider(key).create(configuration)
            object : SupportSQLiteOpenHelper by delegate {
                private var delegateClosed = false

                override fun close() {
                    val shouldClose = synchronized(lock) {
                        if (delegateClosed) {
                            false
                        } else {
                            delegateClosed = true
                            true
                        }
                    }
                    if (!shouldClose) return

                    try {
                        delegate.close()
                    } finally {
                        onHelperClosed()
                    }
                }
            }
        } catch (error: Throwable) {
            helperClosed = true
            releasePassphraseLocked()
            throw error
        }
    }

    /**
     * May be called after RoomDatabase.close(). Calling it while the helper
     * is still open is rejected so the passphrase cannot be cleared too early.
     */
    override fun close() = synchronized(lock) {
        check(!helperCreated || helperClosed) {
            "Close the Room database before releasing its SQLCipher key"
        }
        releasePassphraseLocked()
    }

    private fun onHelperClosed() = synchronized(lock) {
        helperClosed = true
        releasePassphraseLocked()
    }

    private fun releasePassphraseLocked() {
        ownedPassphrase?.fill(0)
        ownedPassphrase = null
        factoryClosed = true
    }

    companion object {
        /**
         * Derives a database-only subkey from the active vault session.
         * The temporary returned by HKDF is cleared after the factory copies it.
         */
        fun fromVaultSession(session: VaultSession): SessionBoundSqlCipherOpenHelperFactory {
            val databaseKey = VaultSubkeyDeriver.derive(session, VaultKeyPurpose.DATABASE)
            try {
                return SessionBoundSqlCipherOpenHelperFactory(databaseKey) { passphrase ->
                    SqlCipherNativeLibrary.load()
                    SupportOpenHelperFactory(passphrase)
                }
            } finally {
                databaseKey.fill(0)
            }
        }
    }
}

internal object SqlCipherNativeLibrary {
    @Volatile
    private var loaded = false

    @Synchronized
    fun load() {
        if (loaded) return
        System.loadLibrary("sqlcipher")
        loaded = true
    }
}
