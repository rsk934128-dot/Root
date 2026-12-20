package com.example.model

enum class BridgeScope(val key: String, val labelBn: String, val descBn: String) {
    READ_TELEMETRY(
        key = "telemetry",
        labelBn = "সিস্টেম তথ্য",
        descBn = "RAM, ব্যাটারি, SELinux ও রুট স্ট্যাটাস পড়া"
    ),
    READ_ONLY_SHELL(
        key = "readonly_shell",
        labelBn = "রিড-অনলি কমান্ড",
        descBn = "নিরাপদ id, uname, df, uptime, getenforce"
    ),
    SYSTEM_TWEAKS(
        key = "system_tweaks",
        labelBn = "সিস্টেম কন্ট্রোল",
        descBn = "ক্যাশ ক্লিন (am kill-all) ও সেভার স্ট্যাটাস"
    ),
    ROOT_SHELL_BROKER(
        key = "root_shell",
        labelBn = "Root API (su)",
        descBn = "শুধু অনুমোদিত অ্যাপের জন্য রুট কমান্ড ব্রিজ"
    ),
    TELEPHONY_CALL(
        key = "telephony_call",
        labelBn = "SIM ও কল API",
        descBn = "কল স্ট্যাটাস, সিম তথ্য ও কল পারফরম্যান্স API (IMEI ছাড়া)"
    )
}

enum class AppAuthStatus(val labelBn: String) {
    PENDING("অপেক্ষমাণ"),
    ALLOWED("অনুমোদিত"),
    DENIED("ব্লক করা")
}

data class AuthorizedBridgeApp(
    val packageName: String,
    val appLabel: String,
    val status: AppAuthStatus,
    val scopes: Set<BridgeScope>,
    val lastRequestMs: Long,
    val requestCount: Int
)

data class BridgeAuditEntry(
    val id: Long,
    val packageName: String,
    val method: String,
    val detail: String,
    val allowed: Boolean,
    val timestampMs: Long
)

data class RootBridgeUiState(
    val bridgeEnabled: Boolean = false,
    val apps: List<AuthorizedBridgeApp> = emptyList(),
    val auditLog: List<BridgeAuditEntry> = emptyList(),
    val authority: String = "",
    val isBusy: Boolean = false,
    val callBoostEnabled: Boolean = false,
    val callPerformanceMode: CallPerformanceMode = CallPerformanceMode.BALANCED
) {
    val allowedCount: Int get() = apps.count { it.status == AppAuthStatus.ALLOWED }
    val pendingCount: Int get() = apps.count { it.status == AppAuthStatus.PENDING }
}
