package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test

class YingModelPackManifestTest {
    @Test
    fun parsesValidPack() {
        val packs = YingModelPackManifest.parse(
            """
            {"packs":[{
              "id":"ying-small",
              "name":"Ying Small",
              "version":"1",
              "downloadUrl":"https://models.example/ying-small.gguf",
              "fileName":"ying-small.gguf",
              "sizeBytes":1048576,
              "sha256":"aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa",
              "minRamBytes":4294967296,
              "contextLength":4096,
              "quantization":"Q4_K_M",
              "capabilities":["structured_output","tool_calling"]
            }]}
            """.trimIndent(),
        )

        assertEquals(1, packs.size)
        assertEquals("ying-small", packs.single().id)
        assertEquals(4096, packs.single().contextLength)
    }

    @Test
    fun rejectsInsecureUrlAndInvalidHash() {
        assertThrows(IllegalArgumentException::class.java) {
            YingModelPackManifest.parse(
                """
                {"packs":[{
                  "id":"bad",
                  "name":"Bad",
                  "version":"1",
                  "downloadUrl":"http://models.example/bad.gguf",
                  "fileName":"bad.gguf",
                  "sizeBytes":100,
                  "sha256":"abc",
                  "minRamBytes":1,
                  "contextLength":4096
                }]}
                """.trimIndent(),
            )
        }
    }
}
