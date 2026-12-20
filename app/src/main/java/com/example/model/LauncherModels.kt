package com.example.model

import androidx.compose.ui.graphics.ImageBitmap

enum class LauncherTab(val route: String, val testTag: String) {
    HOME("home", "nav_home"),
    APPS("apps", "nav_apps"),
    SYSTEM("system", "nav_system"),
    SETTINGS("settings", "nav_settings")
}

enum class AccentPreset(val key: String, val labelBn: String) {
    EMERALD("emerald", "সবুজ"),
    AMBER("amber", "অ্যাম্বার"),
    CYAN("cyan", "সায়ান")
}

enum class PollingRate(val key: String, val intervalMs: Long, val labelBn: String, val shortLabel: String) {
    FAST("fast", 2_000L, "দ্রুত (2s)", "2s"),
    NORMAL("normal", 4_000L, "সাধারণ (4s)", "4s"),
    SAVER("saver", 15_000L, "সেভার (15s)", "15s")
}

enum class AppSortOrder(val key: String, val labelBn: String) {
    NAME("name", "নাম (A–Z)"),
    MOST_USED("most_used", "বেশি ব্যবহৃত"),
    NEWEST("newest", "নতুন ইনস্টল")
}

enum class AppIconSize(
    val key: String,
    val labelBn: String,
    val gridIconDp: Int,
    val listIconDp: Int
) {
    SMALL("small", "ছোট", 36, 34),
    MEDIUM("medium", "সাধারণ", 44, 42),
    LARGE("large", "বড়", 52, 48)
}

enum class AppFilter {
    ALL,
    PINNED,
    SYSTEM,
    HIDDEN
}

data class TelemetryPoint(
    val timestampMs: Long,
    val ramPercent: Float,
    val storagePercent: Float
)

data class RootCheckItem(
    val label: String,
    val detail: String,
    val detected: Boolean
)

data class RootEnvironmentInfo(
    val isRootedLikely: Boolean,
    val statusSummary: String,
    val foundSuPaths: List<String>,
    val buildTags: String,
    val hasTestKeys: Boolean,
    val magiskHintDetected: Boolean,
    val checks: List<RootCheckItem>
)

data class DisplayDiagnostics(
    val resolutionPx: String = "অজানা",
    val densityDpi: Int = 0,
    val densityBucket: String = "",
    val refreshRateHz: Float = 0f,
    val diagonalInches: Float = 0f
)

data class SensorInfo(
    val name: String,
    val typeLabel: String,
    val vendor: String,
    val powerMa: Float
)

data class NetworkDiagnostics(
    val connectionLabel: String = "অফলাইন",
    val isConnected: Boolean = false,
    val hasInternetValidated: Boolean = false,
    val isMetered: Boolean = true,
    val isVpnActive: Boolean = false,
    val downstreamKbps: Int = 0,
    val upstreamKbps: Int = 0,
    val wifiLinkSpeedMbps: Int = 0,
    val wifiFrequencyMhz: Int = 0,
    val signalRssiDbm: Int? = null,
    val interfaceName: String = "",
    val localIpAddresses: List<String> = emptyList(),
    val dnsServers: List<String> = emptyList()
)

data class DeviceTelemetry(
    val ramUsedMb: Long = 0L,
    val ramTotalMb: Long = 0L,
    val ramAvailableMb: Long = 0L,
    val ramLowMemory: Boolean = false,
    val storageUsedBytes: Long = 0L,
    val storageTotalBytes: Long = 0L,
    val storageFreeBytes: Long = 0L,
    val batteryPercent: Int = 0,
    val batteryCharging: Boolean = false,
    val batteryTempCelsius: Float = 0f,
    val batteryVoltageMv: Int = 0,
    val batteryHealthLabel: String = "অজানা",
    val batteryPowerSource: String = "ব্যাটারি",
    val batteryTechnology: String = "অজানা",
    val display: DisplayDiagnostics = DisplayDiagnostics(),
    val sensors: List<SensorInfo> = emptyList(),
    val networkLabel: String = "অফলাইন",
    val isNetworkConnected: Boolean = false,
    val networkDiagnostics: NetworkDiagnostics = NetworkDiagnostics(),
    val uptimeMillis: Long = 0L,
    val cpuCores: Int = 0,
    val cpuHardware: String = "অজানা",
    val kernelVersion: String = "অজানা",
    val androidVersion: String = "",
    val sdkInt: Int = 0,
    val securityPatch: String = "",
    val deviceModel: String = "",
    val manufacturer: String = "",
    val brand: String = "",
    val board: String = "",
    val hardware: String = "",
    val supportedAbis: String = "",
    val rootInfo: RootEnvironmentInfo = RootEnvironmentInfo(
        isRootedLikely = false,
        statusSummary = "যাচাই হচ্ছে…",
        foundSuPaths = emptyList(),
        buildTags = "",
        hasTestKeys = false,
        magiskHintDetected = false,
        checks = emptyList()
    )
) {
    val ramRatio: Float
        get() = if (ramTotalMb > 0L) (ramUsedMb.toFloat() / ramTotalMb.toFloat()).coerceIn(0f, 1f) else 0f

    val storageRatio: Float
        get() = if (storageTotalBytes > 0L) {
            (storageUsedBytes.toFloat() / storageTotalBytes.toFloat()).coerceIn(0f, 1f)
        } else 0f

    val batteryRatio: Float
        get() = (batteryPercent / 100f).coerceIn(0f, 1f)
}

data class AppEntry(
    val packageName: String,
    val activityName: String,
    val label: String,
    val versionName: String,
    val isSystemApp: Boolean,
    val installTimeMs: Long = 0L,
    val icon: ImageBitmap?
)

data class LauncherSettingsState(
    val darkMode: Boolean = true,
    val amoledBlack: Boolean = false,
    val keepScreenOn: Boolean = false,
    val use24HourClock: Boolean = false,
    val compactMode: Boolean = false,
    val gridColumns: Int = 4,
    val drawerColumns: Int = 4,
    val drawerIconSize: AppIconSize = AppIconSize.MEDIUM,
    val accentPreset: AccentPreset = AccentPreset.EMERALD,
    val pollingRate: PollingRate = PollingRate.NORMAL,
    val appSortOrder: AppSortOrder = AppSortOrder.NAME,
    val showTelemetryGauges: Boolean = true,
    val showTrendChart: Boolean = true,
    val showQuickTools: Boolean = true,
    val showSystemShortcuts: Boolean = true,
    val showPowerRamCard: Boolean = true,
    val showVolumeMedia: Boolean = true,
    val showQuickNote: Boolean = true,
    val quickNoteText: String = "",
    val pinnedPackages: List<String> = emptyList(),
    val hiddenPackages: Set<String> = emptySet(),
    val recentPackages: List<String> = emptyList(),
    val launchCounts: Map<String, Int> = emptyMap(),
    val customLabels: Map<String, String> = emptyMap(),
    val nightDimEnabled: Boolean = false,
    val nightDimStrength: Float = 0.34f,
    val ultraBatterySaver: Boolean = false,
    val appDrawerGridMode: Boolean = true
)
