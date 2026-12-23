package io.github.herotux.shwen.data.database

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import io.github.herotux.shwen.data.database.entity.DocumentEntity
import io.github.herotux.shwen.data.database.entity.DocumentTypeEntity
import io.github.herotux.shwen.data.database.entity.DocumentFileEntity
import io.github.herotux.shwen.data.database.entity.PersonEntity
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class SqlCipherRoomVerificationTest {

    @Test
    fun databaseIsEncryptedAndReopensWithTheSameKey() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.noBackupFilesDir, "sqlcipher-verification/${UUID.randomUUID()}")
        check(directory.mkdirs())
        val databaseFile = File(directory, ShwenDatabase.DATABASE_NAME)
        val key = ByteArray(32) { (it + 1).toByte() }
        val sentinel = "SHWEN_SQLCIPHER_SENTINEL_7F3A91"

        val first = openDatabase(databaseFile, key)
        try {
            first.people.insert(
                PersonEntity("person-1", sentinel, null, 1L, 1L)
            )
            first.documentTypes.insert(
                DocumentTypeEntity("type-1", "identity", "Identity", "personal", true, 1L, 1L)
            )
            first.documents.insert(
                DocumentEntity(
                    id = "document-1",
                    documentTypeId = "type-1",
                    ownerPersonId = "person-1",
                    title = sentinel,
                    documentNumber = sentinel,
                    issuer = null,
                    issuedOnEpochDay = null,
                    expiresOnEpochDay = null,
                    notes = null,
                    createdAtEpochMillis = 1L,
                    updatedAtEpochMillis = 1L
                )
            )
        first.documentFiles.insert(DocumentFileEntity("file-1", "document-1", "opaque-file-1", "test.pdf", "application/pdf", 123L, 3L))
        } finally {
            first.close()
        }

        assertNotNull(databaseFile.takeIf { it.isFile })
        val rawDatabase = databaseFile.readBytes().toString(Charsets.ISO_8859_1)
        assertFalse("Plaintext sentinel found in encrypted database", rawDatabase.contains(sentinel))

        val reopened = openDatabase(databaseFile, key)
        try {
            assertEquals(sentinel, reopened.documents.findById("document-1")?.title)
            assertEquals(sentinel, reopened.people.findById("person-1")?.displayName)
            assertEquals("test.pdf", reopened.documentFiles.findFirstForDocument("document-1")?.displayName)
        } finally {
            reopened.close()
            key.fill(0)
            directory.deleteRecursively()
        }
    }

    @Test
    fun databaseRejectsAnIncorrectKeyWithoutDeletingTheOriginal() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.noBackupFilesDir, "sqlcipher-wrong-key/${UUID.randomUUID()}")
        check(directory.mkdirs())
        val databaseFile = File(directory, ShwenDatabase.DATABASE_NAME)
        val correctKey = ByteArray(32) { (it + 11).toByte() }
        val wrongKey = ByteArray(32) { (it + 71).toByte() }

        val created = openDatabase(databaseFile, correctKey)
        created.people.insert(PersonEntity("person-2", "Test only", null, 2L, 2L))
        created.close()
        val originalLength = databaseFile.length()

        val wrongDatabase = openDatabase(databaseFile, wrongKey)
        try {
            assertThrows(Exception::class.java) {
                runBlocking { wrongDatabase.people.findById("person-2") }
            }
        } finally {
            runCatching { wrongDatabase.close() }
            correctKey.fill(0)
            wrongKey.fill(0)
        }

        assertEquals(originalLength, databaseFile.length())
        assertNotNull(databaseFile.takeIf { it.isFile })
        directory.deleteRecursively()
    }

    private fun openDatabase(file: File, passphrase: ByteArray): VaultDatabaseHandleAccess {
        val factory = SessionBoundSqlCipherOpenHelperFactory(passphrase) { ownedKey ->
            SqlCipherNativeLibrary.load()
            net.zetetic.database.sqlcipher.SupportOpenHelperFactory(ownedKey)
        }
        val database = Room.databaseBuilder(
            InstrumentationRegistry.getInstrumentation().targetContext,
            ShwenDatabase::class.java,
            file.absolutePath
        )
            .openHelperFactory(factory)
            .setJournalMode(androidx.room.RoomDatabase.JournalMode.TRUNCATE)
            .build()

        // This verification harness intentionally does not create a VaultSession;
        // it exercises the exact SQLCipher Room helper and key-buffer lifecycle.
        return TestDatabaseHandle(database, factory)
    }

    private class TestDatabaseHandle(
        private val database: ShwenDatabase,
        private val factory: SessionBoundSqlCipherOpenHelperFactory
    ) : VaultDatabaseHandleAccess {
        override val people get() = database.personDao()
        override val documentTypes get() = database.documentTypeDao()
        override val documents get() = database.documentDao()
        override val documentFiles get() = database.documentFileDao()
        override fun close() {
            try {
                database.close()
            } finally {
                factory.close()
            }
        }
    }

    private interface VaultDatabaseHandleAccess : AutoCloseable {
        val people: io.github.herotux.shwen.data.database.dao.PersonDao
        val documentTypes: io.github.herotux.shwen.data.database.dao.DocumentTypeDao
        val documents: io.github.herotux.shwen.data.database.dao.DocumentDao
        val documentFiles: io.github.herotux.shwen.data.database.dao.DocumentFileDao
    }
}
