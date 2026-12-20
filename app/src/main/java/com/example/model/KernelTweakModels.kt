package com.example.model

enum class KernelProfilePreset(val labelBn: String) {
    BALANCED("ব্যালেন্স"),
    BATTERY("ব্যাটারি"),
    FAST_IO("স্পিড I/O"),
    MULTITASK("মাল্টিটাস্ক")
}

enum class LmkAggressiveness(val labelBn: String, val pages6: List<Int>) {
    // 4 KB pages: fg, visible, secondary, hidden, content, empty
    LIGHT("হালকা", listOf(1024, 2048, 4096, 8192, 12288, 16384)),
    BALANCED("মাঝারি", listOf(2048, 4096, 8192, 16384, 24576, 32768)),
    AGGRESSIVE("আক্রমনাত্মক", listOf(4096, 8192, 12288, 24576, 36864, 49152))
}

data class BlockDeviceIoInfo(
    val name: String,
    val queuePath: String,
    val currentScheduler: String,
    val availableSchedulers: List<String>,
    val readAheadKb: Int
)

data class LmkInfo(
    val hasLegacyLmk: Boolean = false,
    val minFreePages: List<Int> = emptyList(),
    val swappiness: Int? = null,
    val vfsCachePressure: Int? = null
) {
    val minFreeMb: List<Int>
        get() = minFreePages.map { (it * 4) / 1024 }
}

data class KernelTweakUiState(
    val blockDevices: List<BlockDeviceIoInfo> = emptyList(),
    val lmk: LmkInfo = LmkInfo(),
    val activePreset: KernelProfilePreset? = null,
    val isLoading: Boolean = false,
    val isApplying: Boolean = false,
    val statusNoteBn: String = "",
    val errorMessage: String = "",
    val lastUpdatedMs: Long = 0L
)
