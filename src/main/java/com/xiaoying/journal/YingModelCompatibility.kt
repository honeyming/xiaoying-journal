package com.xiaoying.journal

data class YingDeviceProfile(
    val ramBytes: Long,
    val freeStorageBytes: Long,
)

enum class YingModelFit {
    READY,
    TIGHT,
    INSUFFICIENT_RAM,
    INSUFFICIENT_STORAGE,
}

object YingModelCompatibility {
    private const val STORAGE_HEADROOM_MIN = 64L * 1024 * 1024

    fun evaluate(
        pack: YingModelPack,
        device: YingDeviceProfile,
    ): YingModelFit {
        if (device.ramBytes < pack.minRamBytes) {
            return YingModelFit.INSUFFICIENT_RAM
        }
        val reserve = maxOf(
            STORAGE_HEADROOM_MIN,
            pack.sizeBytes / 20,
        )
        val requiredStorage =
            if (pack.sizeBytes > Long.MAX_VALUE - reserve) {
                Long.MAX_VALUE
            } else {
                pack.sizeBytes + reserve
            }
        if (device.freeStorageBytes < requiredStorage) {
            return YingModelFit.INSUFFICIENT_STORAGE
        }
        val tightRam = device.ramBytes < pack.minRamBytes * 5 / 4
        val tightStorage =
            device.freeStorageBytes < requiredStorage * 3 / 2
        return if (tightRam || tightStorage) {
            YingModelFit.TIGHT
        } else {
            YingModelFit.READY
        }
    }
}
