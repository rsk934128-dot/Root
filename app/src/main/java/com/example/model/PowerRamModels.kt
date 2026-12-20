package com.example.model

data class RamCleanResult(
    val beforeAvailMb: Long,
    val afterAvailMb: Long,
    val totalMb: Long,
    val freedMb: Long,
    val packagesRequested: Int,
    val usedShizuku: Boolean,
    val timestampMs: Long,
    val summaryBn: String
)

data class PowerRamUiState(
    val isSystemPowerSaveOn: Boolean = false,
    val isCleaningRam: Boolean = false,
    val lastCleanResult: RamCleanResult? = null
)
