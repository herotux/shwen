package io.github.herotux.shwen.data.database

import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class SessionBoundSqlCipherOpenHelperFactoryTest {
    @Test
    fun helperCloseClearsOwnedPassphraseAndFactoryRejectsEarlyRelease() {
        val callerKey = ByteArray(32) { (it + 1).toByte() }
        val originalCallerKey = callerKey.copyOf()
        var delegateKey: ByteArray? = null
        var delegateClosed = false

        val factory = SessionBoundSqlCipherOpenHelperFactory(callerKey) { ownedKey ->
            delegateKey = ownedKey
            object : SupportSQLiteOpenHelper.Factory {
                override fun create(
                    configuration: SupportSQLiteOpenHelper.Configuration
                ): SupportSQLiteOpenHelper = object : SupportSQLiteOpenHelper {
                    override fun getDatabaseName(): String? = "test.db"
                    override fun setWriteAheadLoggingEnabled(enabled: Boolean) = Unit
                    override fun getWritableDatabase(): SupportSQLiteDatabase =
                        throw UnsupportedOperationException()
                    override fun getReadableDatabase(): SupportSQLiteDatabase =
                        throw UnsupportedOperationException()
                    override fun close() {
                        delegateClosed = true
                    }
                }
            }
        }

        val helper = factory.create(null)

        assertArrayEquals(originalCallerKey, callerKey)
        assertFalse(requireNotNull(delegateKey).all { it == 0.toByte() })
        assertThrows(IllegalStateException::class.java) { factory.close() }

        helper.close()
        helper.close()

        assertTrue(delegateClosed)
        assertTrue(requireNotNull(delegateKey).all { it == 0.toByte() })
        factory.close()
        callerKey.fill(0)
        originalCallerKey.fill(0)
    }

    @Test
    fun factoryCanBeClosedBeforeCreatingAHelper() {
        val key = ByteArray(32) { 9 }
        var delegateFactoryRequested = false
        val factory = SessionBoundSqlCipherOpenHelperFactory(key) {
            delegateFactoryRequested = true
            throw AssertionError("Factory provider must not be called")
        }

        factory.close()

        assertFalse(delegateFactoryRequested)
        assertThrows(IllegalStateException::class.java) {
            factory.create(null)
        }
        key.fill(0)
    }
}
