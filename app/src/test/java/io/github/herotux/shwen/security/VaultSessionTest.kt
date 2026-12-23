package io.github.herotux.shwen.security

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class VaultSessionTest {
    @Test
    fun useKeyClearsTemporaryCopyAfterCallback() {
        val session = VaultSession(byteArrayOf(1, 2, 3, 4))
        var captured: ByteArray? = null

        session.useKey { temporary ->
            captured = temporary
            assertArrayEquals(byteArrayOf(1, 2, 3, 4), temporary)
        }

        assertArrayEquals(byteArrayOf(0, 0, 0, 0), captured)
        session.close()
    }

    @Test
    fun closedSessionRejectsFurtherKeyAccess() {
        val session = VaultSession(byteArrayOf(9, 8, 7))
        session.close()

        assertThrows(IllegalStateException::class.java) {
            session.useKey { it.size }
        }
        assertThrows(IllegalStateException::class.java) {
            session.copyKeyForInternalUse()
        }
    }

    @Test
    fun closeIsIdempotent() {
        val session = VaultSession(byteArrayOf(5, 6, 7))
        session.close()
        session.close()
    }
}
