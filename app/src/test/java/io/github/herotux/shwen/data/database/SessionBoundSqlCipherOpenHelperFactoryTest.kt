package io.github.herotux.shwen.data.database

import android.content.Context
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.mockito.Mockito.mock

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
                    override val databaseName: String? = "test.db"
                    override val writableDatabase: SupportSQLiteDatabase
                        get() = throw UnsupportedOperationException()
                    override val readableDatabase: SupportSQLiteDatabase
                        get() = throw UnsupportedOperationException()
                    override fun setWriteAheadLoggingEnabled(enabled: Boolean) = Unit
                    override fun close() {
                        delegateClosed = true
                    }
                }
            }
        }

        val helper = factory.create(testConfiguration())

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
            factory.create(testConfiguration())
        }
        key.fill(0)
    }

    private fun testConfiguration(): SupportSQLiteOpenHelper.Configuration =
        SupportSQLiteOpenHelper.Configuration.builder(mock(Context::class.java))
            .name("test.db")
            .callback(object : SupportSQLiteOpenHelper.Callback(1) {
                override fun onCreate(db: SupportSQLiteDatabase) = Unit
                override fun onUpgrade(
                    db: SupportSQLiteDatabase,
                    oldVersion: Int,
                    newVersion: Int
                ) = Unit
            })
            .build()
}
