package com.xiaoying.journal

import org.junit.Assert.assertEquals
import org.junit.Test

class YingModelCompatibilityTest {
    @Test
    fun classifiesRamAndStorageBeforeDownload() {
        val pack = modelPack(
            minRamBytes = 8L * GB,
            sizeBytes = 2L * GB,
        )

        assertEquals(
            YingModelFit.READY,
            YingModelCompatibility.evaluate(
                pack,
                YingDeviceProfile(
                    ramBytes = 12L * GB,
                    freeStorageBytes = 8L * GB,
                ),
            ),
        )
        assertEquals(
            YingModelFit.INSUFFICIENT_RAM,
            YingModelCompatibility.evaluate(
                pack,
                YingDeviceProfile(
                    ramBytes = 6L * GB,
                    freeStorageBytes = 8L * GB,
                ),
            ),
        )
        assertEquals(
            YingModelFit.INSUFFICIENT_STORAGE,
            YingModelCompatibility.evaluate(
                pack,
                YingDeviceProfile(
                    ramBytes = 12L * GB,
                    freeStorageBytes = 2L * GB,
                ),
            ),
        )
    }

    private fun modelPack(
        minRamBytes: Long,
        sizeBytes: Long,
    ) = YingModelPack(
        id = "test-pack",
        name = "Test Pack",
        version = "1",
        downloadUrl = "https://models.example/test.gguf",
        fileName = "test.gguf",
        sizeBytes = sizeBytes,
        sha256 = "a".repeat(64),
        minRamBytes = minRamBytes,
        contextLength = 4096,
        quantization = "Q4_K_M",
        capabilities = setOf("structured_output", "tool_calling"),
    )

    private companion object {
        const val GB = 1024L * 1024 * 1024
    }
}
