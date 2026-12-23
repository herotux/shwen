package io.github.herotux.shwen.security

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith
import androidx.test.ext.junit.runners.AndroidJUnit4

@RunWith(AndroidJUnit4::class)
class VaultKeyManagerTest {
    private val context: Context
        get() = ApplicationProvider.getApplicationContext()

    @Test
    fun createUnlockAndRotatePasswordKeepsTheSameVaultKey() {
        context.deleteSharedVaultForTest()
        val manager = VaultKeyManager(context)

        val created = manager.createVault("correct horse battery".toCharArray())
        val originalKey = created.useKey { it.copyOf() }
        created.close()

        val unlocked = manager.unlock("correct horse battery".toCharArray())
        val unlockedKey = unlocked.useKey { it.copyOf() }
        unlocked.close()
        assertArrayEquals(originalKey, unlockedKey)

        val rotated = manager.changePassword(
            "correct horse battery".toCharArray(),
            "a different strong passphrase".toCharArray()
        )
        val rotatedKey = rotated.useKey { it.copyOf() }
        rotated.close()
        assertArrayEquals(originalKey, rotatedKey)

        val afterRotation = manager.unlock("a different strong passphrase".toCharArray())
        val finalKey = afterRotation.useKey { it.copyOf() }
        afterRotation.close()
        assertArrayEquals(originalKey, finalKey)

        assertTrue(manager.unlockFails("correct horse battery"))
        assertTrue(manager.unlockFails("wrong password"))
        originalKey.fill(0)
        unlockedKey.fill(0)
        rotatedKey.fill(0)
        finalKey.fill(0)
        context.deleteSharedVaultForTest()
    }

    @Test
    fun weakPasswordIsRejectedAndInputBufferIsCleared() {
        context.deleteSharedVaultForTest()
        val manager = VaultKeyManager(context)
        val password = "short".toCharArray()

        try {
            manager.createVault(password)
            fail("Expected weak password to be rejected")
        } catch (_: WeakVaultPasswordException) {
            assertTrue(password.all { it == '\\u0000' })
        }
    }

    private fun VaultKeyManager.unlockFails(password: String): Boolean =
        try {
            unlock(password.toCharArray()).close()
            false
        } catch (_: VaultAuthenticationException) {
            true
        }

    private fun Context.deleteSharedVaultForTest() {
        java.io.File(noBackupFilesDir, "vault").deleteRecursively()
    }
}
