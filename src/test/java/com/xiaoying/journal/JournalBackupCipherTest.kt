package com.xiaoying.journal

import java.io.File
import java.io.IOException
import java.util.Base64
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class JournalBackupCipherTest {
    @get:Rule
    val temporaryFolder = TemporaryFolder()

    @Test
    fun encryptedBackupRoundTripsWithoutPlaintext() {
        val source = temporaryFolder.newFile("backup.zip")
        val plaintext = "private journal bytes".toByteArray()
        source.writeBytes(plaintext)
        val encrypted = File(temporaryFolder.root, "backup.xyjb")
        val restored = File(temporaryFolder.root, "restored.zip")

        JournalBackupCipher.encrypt(
            source,
            encrypted,
            "correct horse battery staple",
        )
        JournalBackupCipher.decrypt(
            encrypted,
            restored,
            "correct horse battery staple",
        )

        assertTrue(JournalBackupCipher.isEncrypted(encrypted))
        assertArrayEquals(plaintext, restored.readBytes())
        assertFalse(
            encrypted.readBytes().toString(Charsets.UTF_8)
                .contains("private journal bytes"),
        )
    }

    @Test
    fun encryptedBackupRejectsWrongPassword() {
        val source = temporaryFolder.newFile("backup.zip")
        source.writeText("private journal bytes")
        val encrypted = File(temporaryFolder.root, "backup.xyjb")
        JournalBackupCipher.encrypt(
            source,
            encrypted,
            "right-password",
        )

        assertThrows(IOException::class.java) {
            JournalBackupCipher.decrypt(
                encrypted,
                File(temporaryFolder.root, "restored.zip"),
                "wrong-password",
            )
        }
    }

    @Test
    fun decryptsBackendEncryptedFixture() {
        val encrypted = File(temporaryFolder.root, "backend.xyjb")
        encrypted.writeBytes(
            Base64.getDecoder().decode(
                "WFlKQjIAAAAAs3siY2lwaGVyIjoiQUVTLTI1Ni1HQ00iLCJmb3JtYXQiOiJ4" +
                    "eWpiLWFlcy0yNTYtZ2NtLXYxIiwiaXRlcmF0aW9ucyI6MjEwMDAwLCJr" +
                    "ZGYiOiJQQktERjItSE1BQy1TSEEyNTYiLCJub25jZSI6IkFpTmRkS0RT" +
                    "UnNXYXhvN08iLCJzYWx0IjoiTjduUmVEN1ZDc1Z5NjVMSk05TXVDZz09" +
                    "IiwidGFnX2xlbmd0aCI6MTZ9zjijXxxPbtnNIvLk3VP3OiEO6JGn1tef" +
                    "AGwnnVByDsQbx1HzdccFc5lY/n8=",
            ),
        )
        val restored = File(temporaryFolder.root, "restored.bin")

        JournalBackupCipher.decrypt(
            encrypted,
            restored,
            "phase40-fixture-password",
        )

        assertArrayEquals(
            "cross-client journal fixture".toByteArray(),
            restored.readBytes(),
        )
    }
}
