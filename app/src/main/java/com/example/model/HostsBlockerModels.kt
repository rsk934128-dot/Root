package com.example.model

enum class HostsBlocklistSource(val labelBn: String, val url: String?) {
    BUILT_IN("বিল্ট-ইন স্টার্টার", null),
    STEVEN_BLACK(
        "StevenBlack (Ads+Malware)",
        "https://raw.githubusercontent.com/StevenBlack/hosts/master/hosts"
    )
}

data class HostsBlockerUiState(
    val isEnabled: Boolean = false,
    val activeBlockedCount: Int = 0,
    val fileSizeBytes: Long = 0L,
    val targetPath: String = "/system/etc/hosts",
    val hasBackup: Boolean = false,
    val cachedRemoteCount: Int = 0,
    val remoteUpdatedAtMs: Long = 0L,
    val selectedSource: HostsBlocklistSource = HostsBlocklistSource.BUILT_IN,
    val customBlockDomains: List<String> = emptyList(),
    val whitelistDomains: List<String> = emptyList(),
    val isLoading: Boolean = false,
    val isUpdatingRemote: Boolean = false,
    val isApplying: Boolean = false,
    val statusNoteBn: String = "",
    val errorMessage: String = ""
)
