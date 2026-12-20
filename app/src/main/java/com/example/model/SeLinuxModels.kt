package com.example.model

enum class SeLinuxMode(val labelEn: String, val labelBn: String) {
    ENFORCING("Enforcing", "সুরক্ষিত (Enforcing)"),
    PERMISSIVE("Permissive", "শিথিল নীতি (Permissive)"),
    DISABLED("Disabled", "নিষ্ক্রিয় (Disabled)"),
    UNKNOWN("Unknown", "অজানা")
}

data class SeLinuxUiState(
    val mode: SeLinuxMode = SeLinuxMode.UNKNOWN,
    val policyVersion: String = "",
    val isLoading: Boolean = false,
    val isApplying: Boolean = false,
    val isKernelLocked: Boolean = false,
    val lastCheckedMs: Long = 0L,
    val statusNoteBn: String = ""
)
