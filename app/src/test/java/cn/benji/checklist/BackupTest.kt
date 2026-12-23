package cn.benji.checklist

import java.io.ByteArrayInputStream
import java.security.GeneralSecurityException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Test

class BackupTest {
    private val payload = """{"notes":[{"title":"骑行清单","items":[{"name":"能量胶","amount":4,"target":6}],"history":[{"amount":6}]}]}"""

    @Test fun roundTripWithUnicodePassword() {
        val key = "山地骑行🏔2026".toCharArray()
        val file = BackupCodec.encrypt(payload, key)
        assertFalse(file.contentEquals(BackupCodec.encrypt(payload, key)))
        val selected = BackupCodec.read(ByteArrayInputStream(file))
        assertEquals(payload, BackupCodec.decrypt(selected, key))
    }

    @Test fun rejectsInvalidPin() {
        val file = BackupCodec.encrypt(payload, "12049852".toCharArray())
        assertThrows(GeneralSecurityException::class.java) {
            BackupCodec.decrypt(file, "12049853".toCharArray())
        }
    }

    @Test fun rejectsDamagedFileBeforeImport() {
        val key = "八个字以上的密码".toCharArray()
        val file = BackupCodec.encrypt(payload, key)
        file[file.lastIndex] = (file.last().toInt() xor 1).toByte()
        assertThrows(GeneralSecurityException::class.java) { BackupCodec.decrypt(file, key) }
        assertThrows(UnknownBackupFormat::class.java) { BackupCodec.decrypt(file.copyOf(15), key) }
    }

    @Test fun enforcesByteLimitOnBothPaths() {
        assertThrows(BackupTooLarge::class.java) {
            BackupCodec.encrypt("物".repeat(BackupCodec.MAX_PLAIN / 3 + 1), "12345678".toCharArray())
        }
        assertThrows(BackupTooLarge::class.java) {
            BackupCodec.read(ByteArrayInputStream(ByteArray(BackupCodec.MAX_PLAIN + 128)))
        }
    }
}
