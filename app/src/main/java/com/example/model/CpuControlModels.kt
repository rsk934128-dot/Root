package com.example.model

enum class CpuProfilePreset(val labelBn: String, val descBn: String) {
    BATTERY("ব্যাটারি সেভার", "কম ফ্রিকোয়েন্সি ও সাশ্রয়ী গভর্নর"),
    BALANCED("ব্যালেন্সড", "স্বাভাবিক গতি ও ব্যাটারির ভারসাম্য"),
    PERFORMANCE("পারফরম্যান্স", "সর্বোচ্চ স্পিড ও দ্রুত রেসপন্স")
}

data class CpuClusterInfo(
    val id: String,
    val basePath: String,
    val cpusLabel: String,
    val currentFreqKhz: Long,
    val scalingMinKhz: Long,
    val scalingMaxKhz: Long,
    val hwMinKhz: Long,
    val hwMaxKhz: Long,
    val currentGovernor: String,
    val availableGovernors: List<String>,
    val availableFrequenciesKhz: List<Long>
) {
    val currentMhz: Int get() = (currentFreqKhz / 1000L).toInt()
    val scalingMinMhz: Int get() = (scalingMinKhz / 1000L).toInt()
    val scalingMaxMhz: Int get() = (scalingMaxKhz / 1000L).toInt()
    val hwMinMhz: Int get() = (hwMinKhz / 1000L).toInt()
    val hwMaxMhz: Int get() = (hwMaxKhz / 1000L).toInt()

    val currentRatio: Float
        get() = if (hwMaxKhz > hwMinKhz) {
            ((currentFreqKhz - hwMinKhz).toFloat() / (hwMaxKhz - hwMinKhz).toFloat()).coerceIn(0f, 1f)
        } else 0f

    val maxCapRatio: Float
        get() = if (hwMaxKhz > hwMinKhz) {
            ((scalingMaxKhz - hwMinKhz).toFloat() / (hwMaxKhz - hwMinKhz).toFloat()).coerceIn(0f, 1f)
        } else 1f
}

data class CpuControlUiState(
    val clusters: List<CpuClusterInfo> = emptyList(),
    val isLoading: Boolean = false,
    val isApplying: Boolean = false,
    val rootWritable: Boolean = false,
    val activeProfile: CpuProfilePreset? = null,
    val errorMessage: String = "",
    val lastUpdatedMs: Long = 0L
)
