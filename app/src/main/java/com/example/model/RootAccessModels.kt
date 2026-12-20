package com.example.model

enum class RootAccessStatus {
    NOT_CHECKED,
    CHECKING,
    ROOTED_GRANTED,
    SU_FOUND_DENIED,
    NOT_ROOTED
}

data class RootBinaryCheckResult(
    val status: RootAccessStatus = RootAccessStatus.NOT_CHECKED,
    val suPath: String? = null,
    val allFoundSuPaths: List<String> = emptyList(),
    val whichSuPath: String? = null,
    val idOutput: String = "",
    val suVersion: String = "",
    val busyBoxFound: Boolean = false,
    val busyBoxPath: String? = null,
    val rootManagerFound: Boolean = false,
    val magiskHintFound: Boolean = false,
    val testKeysFound: Boolean = false,
    val seLinuxMode: String = "অজানা",
    val errorMessage: String = "",
    val checkedAtMs: Long = 0L,
    val durationMs: Long = 0L,
    val checks: List<RootCheckItem> = emptyList()
)
