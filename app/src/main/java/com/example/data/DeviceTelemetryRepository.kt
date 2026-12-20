package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.hardware.Sensor
import android.hardware.SensorManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiInfo
import android.net.wifi.WifiManager
import android.os.BatteryManager
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.SystemClock
import android.util.DisplayMetrics
import android.view.WindowManager
import com.example.model.DeviceTelemetry
import com.example.model.DisplayDiagnostics
import com.example.model.NetworkDiagnostics
import com.example.model.RootCheckItem
import com.example.model.RootEnvironmentInfo
import com.example.model.RootManagerCatalog
import com.example.model.RootManagerTool
import com.example.model.SensorInfo
import java.io.File
import java.util.Locale
import kotlin.math.sqrt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Collects live hardware telemetry, battery health, display specs, and read-only root
 * environment checks using standard Android APIs. Never modifies system files.
 */
class DeviceTelemetryRepository(private val context: Context) {

    private val suBinaryPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/system/app/Superuser.apk",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/local/xbin/su",
        "/system/sd/xbin/su"
    )

    private val magiskHintPaths = listOf(
        "/sbin/.magisk",
        "/data/adb/magisk",
        "/cache/.disable_magisk"
    )

    suspend fun snapshot(): DeviceTelemetry = withContext(Dispatchers.IO) {
        val (ramUsedMb, ramTotalMb, ramAvailMb, lowMemory) = readMemoryInfo()
        val (storageUsed, storageTotal, storageFree) = readStorageInfo()
        val battery = readBatteryInfo()
        val display = readDisplayInfo()
        val sensors = readSensorsInfo()
        val netDiag = readNetworkDiagnostics()
        val rootInfo = inspectRootEnvironment()

        DeviceTelemetry(
            ramUsedMb = ramUsedMb,
            ramTotalMb = ramTotalMb,
            ramAvailableMb = ramAvailMb,
            ramLowMemory = lowMemory,
            storageUsedBytes = storageUsed,
            storageTotalBytes = storageTotal,
            storageFreeBytes = storageFree,
            batteryPercent = battery.percent,
            batteryCharging = battery.charging,
            batteryTempCelsius = battery.tempCelsius,
            batteryVoltageMv = battery.voltageMv,
            batteryHealthLabel = battery.healthLabel,
            batteryPowerSource = battery.powerSource,
            batteryTechnology = battery.technology,
            display = display,
            sensors = sensors,
            networkLabel = netDiag.connectionLabel,
            isNetworkConnected = netDiag.isConnected,
            networkDiagnostics = netDiag,
            uptimeMillis = SystemClock.elapsedRealtime(),
            cpuCores = Runtime.getRuntime().availableProcessors(),
            cpuHardware = readCpuHardware(),
            kernelVersion = System.getProperty("os.version").orEmpty().ifBlank { "অজানা" },
            androidVersion = Build.VERSION.RELEASE.orEmpty(),
            sdkInt = Build.VERSION.SDK_INT,
            securityPatch = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                Build.VERSION.SECURITY_PATCH.orEmpty()
            } else {
                "প্রযোজ্য নয়"
            },
            deviceModel = Build.MODEL.orEmpty(),
            manufacturer = Build.MANUFACTURER.orEmpty().replaceFirstChar {
                if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString()
            },
            brand = Build.BRAND.orEmpty(),
            board = Build.BOARD.orEmpty(),
            hardware = Build.HARDWARE.orEmpty(),
            supportedAbis = Build.SUPPORTED_ABIS?.joinToString(", ").orEmpty(),
            rootInfo = rootInfo
        )
    }

    private fun readMemoryInfo(): MemorySnapshot {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return MemorySnapshot(0L, 0L, 0L, false)
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val bytesInMb = 1024L * 1024L
        val totalMb = info.totalMem / bytesInMb
        val availMb = info.availMem / bytesInMb
        val usedMb = (totalMb - availMb).coerceAtLeast(0L)
        return MemorySnapshot(usedMb, totalMb, availMb, info.lowMemory)
    }

    private fun readStorageInfo(): StorageSnapshot {
        return runCatching {
            val dataDir = Environment.getDataDirectory()
            val stat = StatFs(dataDir.path)
            val total = stat.totalBytes
            val free = stat.availableBytes
            val used = (total - free).coerceAtLeast(0L)
            StorageSnapshot(used, total, free)
        }.getOrDefault(StorageSnapshot(0L, 0L, 0L))
    }

    private fun readBatteryInfo(): BatterySnapshot {
        val filter = IntentFilter(Intent.ACTION_BATTERY_CHANGED)
        val intent = runCatching { context.registerReceiver(null, filter) }.getOrNull()
            ?: return BatterySnapshot(0, false, 0f, 0, "অজানা", "ব্যাটারি", "অজানা")
        val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
        val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
        val percent = if (level >= 0 && scale > 0) (level * 100) / scale else 0
        val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, -1)
        val charging = status == BatteryManager.BATTERY_STATUS_CHARGING ||
            status == BatteryManager.BATTERY_STATUS_FULL
        val tempTenths = intent.getIntExtra(BatteryManager.EXTRA_TEMPERATURE, 0)
        val voltageMv = intent.getIntExtra(BatteryManager.EXTRA_VOLTAGE, 0)
        val healthLabel = when (intent.getIntExtra(BatteryManager.EXTRA_HEALTH, -1)) {
            BatteryManager.BATTERY_HEALTH_GOOD -> "ভালো (Good)"
            BatteryManager.BATTERY_HEALTH_OVERHEAT -> "অতিরিক্ত গরম"
            BatteryManager.BATTERY_HEALTH_DEAD -> "ক্ষতিগ্রস্ত"
            BatteryManager.BATTERY_HEALTH_OVER_VOLTAGE -> "অতিরিক্ত ভোল্টেজ"
            BatteryManager.BATTERY_HEALTH_COLD -> "খুব ঠাণ্ডা"
            else -> "অজানা"
        }
        val powerSource = when (intent.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0)) {
            BatteryManager.BATTERY_PLUGGED_AC -> "AC চার্জার"
            BatteryManager.BATTERY_PLUGGED_USB -> "USB চার্জিং"
            BatteryManager.BATTERY_PLUGGED_WIRELESS -> "ওয়্যারলেস"
            BatteryManager.BATTERY_PLUGGED_DOCK -> "ডক"
            else -> "ব্যাটারিতে চলছে"
        }
        val technology = intent.getStringExtra(BatteryManager.EXTRA_TECHNOLOGY)
            ?.takeIf { it.isNotBlank() } ?: "Li-ion"
        return BatterySnapshot(percent, charging, tempTenths / 10f, voltageMv, healthLabel, powerSource, technology)
    }

    @Suppress("DEPRECATION")
    private fun readDisplayInfo(): DisplayDiagnostics {
        return runCatching {
            val wm = context.getSystemService(Context.WINDOW_SERVICE) as? WindowManager
            val metrics = DisplayMetrics()
            val display = wm?.defaultDisplay
            if (display != null) {
                display.getRealMetrics(metrics)
            } else {
                metrics.setTo(context.resources.displayMetrics)
            }
            val w = metrics.widthPixels
            val h = metrics.heightPixels
            val dpi = metrics.densityDpi
            val bucket = when {
                dpi <= 160 -> "mdpi"
                dpi <= 240 -> "hdpi"
                dpi <= 320 -> "xhdpi"
                dpi <= 480 -> "xxhdpi"
                else -> "xxxhdpi"
            }
            val refreshHz = display?.refreshRate ?: 60f
            val xInches = if (metrics.xdpi > 0f) w / metrics.xdpi else 0f
            val yInches = if (metrics.ydpi > 0f) h / metrics.ydpi else 0f
            val diagonal = if (xInches > 0f && yInches > 0f) {
                sqrt((xInches * xInches + yInches * yInches).toDouble()).toFloat()
            } else 0f

            DisplayDiagnostics(
                resolutionPx = "$w × $h px",
                densityDpi = dpi,
                densityBucket = bucket,
                refreshRateHz = refreshHz,
                diagonalInches = diagonal
            )
        }.getOrDefault(DisplayDiagnostics())
    }

    private fun readSensorsInfo(): List<SensorInfo> {
        val sm = context.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
            ?: return emptyList()
        return runCatching {
            sm.getSensorList(Sensor.TYPE_ALL).map { sensor ->
                SensorInfo(
                    name = sensor.name.orEmpty().ifBlank { "Sensor" },
                    typeLabel = sensorTypeLabel(sensor.type),
                    vendor = sensor.vendor.orEmpty().ifBlank { "অজানা" },
                    powerMa = sensor.power
                )
            }
        }.getOrDefault(emptyList())
    }

    private fun sensorTypeLabel(type: Int): String = when (type) {
        Sensor.TYPE_ACCELEROMETER -> "অ্যাক্সিলেরোমিটার"
        Sensor.TYPE_MAGNETIC_FIELD -> "ম্যাগনেটোমিটার"
        Sensor.TYPE_GYROSCOPE -> "জাইরোস্কোপ"
        Sensor.TYPE_LIGHT -> "লাইট সেন্সর"
        Sensor.TYPE_PRESSURE -> "ব্যারোমিটার"
        Sensor.TYPE_PROXIMITY -> "প্রক্সিমিটি"
        Sensor.TYPE_GRAVITY -> "গ্র্যাভিটি"
        Sensor.TYPE_LINEAR_ACCELERATION -> "লিনিয়ার অ্যাক্সিলারেশন"
        Sensor.TYPE_ROTATION_VECTOR -> "রোটেশন ভেক্টর"
        Sensor.TYPE_AMBIENT_TEMPERATURE -> "তাপমাত্রা"
        Sensor.TYPE_RELATIVE_HUMIDITY -> "আর্দ্রতা"
        Sensor.TYPE_STEP_COUNTER -> "স্টেপ কাউন্টার"
        Sensor.TYPE_STEP_DETECTOR -> "স্টেপ ডিটেক্টর"
        Sensor.TYPE_HEART_RATE -> "হার্ট রেট"
        else -> "সিস্টেম সেন্সর"
    }

    @Suppress("DEPRECATION")
    private fun readNetworkDiagnostics(): NetworkDiagnostics {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkDiagnostics(connectionLabel = "অজানা")
        return runCatching {
            val active = cm.activeNetwork ?: return@runCatching NetworkDiagnostics()
            val caps = cm.getNetworkCapabilities(active) ?: return@runCatching NetworkDiagnostics()
            val isWifi = caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
            val label = when {
                isWifi -> "Wi-Fi"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) -> "মোবাইল ডেটা"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) -> "ইথারনেট"
                caps.hasTransport(NetworkCapabilities.TRANSPORT_BLUETOOTH) -> "ব্লুটুথ"
                else -> "সংযুক্ত"
            }
            val validated = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            val unmetered = caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            val vpn = caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            val downKbps = caps.linkDownstreamBandwidthKbps.coerceAtLeast(0)
            val upKbps = caps.linkUpstreamBandwidthKbps.coerceAtLeast(0)

            var rssiDbm: Int? = null
            var linkSpeedMbps = 0
            var freqMhz = 0

            if (isWifi) {
                // On API 31+ WifiInfo can come straight from NetworkCapabilities.transportInfo
                val capWifi = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    caps.transportInfo as? WifiInfo
                } else null
                val wifiInfo = capWifi ?: runCatching {
                    val wm = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
                    wm?.connectionInfo
                }.getOrNull()

                if (wifiInfo != null) {
                    if (wifiInfo.rssi in -126..-1) rssiDbm = wifiInfo.rssi
                    if (wifiInfo.linkSpeed > 0) linkSpeedMbps = wifiInfo.linkSpeed
                    if (wifiInfo.frequency > 0) freqMhz = wifiInfo.frequency
                }
            }

            if (rssiDbm == null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val capSig = caps.signalStrength
                if (capSig != NetworkCapabilities.SIGNAL_STRENGTH_UNSPECIFIED && capSig in -126..-1) {
                    rssiDbm = capSig
                }
            }

            val linkProps = runCatching { cm.getLinkProperties(active) }.getOrNull()
            val iface = linkProps?.interfaceName.orEmpty()
            val ipAddresses = linkProps?.linkAddresses
                ?.mapNotNull { it.address?.hostAddress?.substringBefore('%') }
                ?.distinct()
                ?.take(4)
                .orEmpty()
            val dnsList = linkProps?.dnsServers
                ?.mapNotNull { it.hostAddress?.substringBefore('%') }
                ?.distinct()
                ?.take(4)
                .orEmpty()

            NetworkDiagnostics(
                connectionLabel = label,
                isConnected = true,
                hasInternetValidated = validated,
                isMetered = !unmetered,
                isVpnActive = vpn,
                downstreamKbps = downKbps,
                upstreamKbps = upKbps,
                wifiLinkSpeedMbps = linkSpeedMbps,
                wifiFrequencyMhz = freqMhz,
                signalRssiDbm = rssiDbm,
                interfaceName = iface,
                localIpAddresses = ipAddresses,
                dnsServers = dnsList
            )
        }.getOrDefault(NetworkDiagnostics())
    }

    private fun readCpuHardware(): String {
        return runCatching {
            val cpuInfo = File("/proc/cpuinfo")
            if (cpuInfo.exists() && cpuInfo.canRead()) {
                val hardwareLine = cpuInfo.useLines { lines ->
                    lines.firstOrNull { line ->
                        line.startsWith("Hardware", ignoreCase = true) ||
                            line.startsWith("model name", ignoreCase = true)
                    }
                }
                hardwareLine?.substringAfter(':')?.trim()?.takeIf { it.isNotEmpty() }
            } else {
                null
            }
        }.getOrNull() ?: Build.HARDWARE.orEmpty().ifBlank { "অজানা" }
    }

    private fun inspectRootEnvironment(): RootEnvironmentInfo {
        val foundSu = suBinaryPaths.filter { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        val magiskFound = magiskHintPaths.any { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        val buildTags = Build.TAGS.orEmpty().ifBlank { "release-keys" }
        val hasTestKeys = buildTags.contains("test-keys", ignoreCase = true)
        val hasRootPackage = hasKnownRootManagerPackage()

        val likelyRooted = foundSu.isNotEmpty() || magiskFound || hasRootPackage
        val checks = listOf(
            RootCheckItem(
                label = "SU বাইনারি পাথ",
                detail = if (foundSu.isNotEmpty()) foundSu.joinToString(", ") else "পাওয়া যায়নি",
                detected = foundSu.isNotEmpty()
            ),
            RootCheckItem(
                label = "Magisk ডিরেক্টরি চিহ্ন",
                detail = if (magiskFound) "Magisk ফোল্ডার সনাক্ত হয়েছে" else "পাওয়া যায়নি",
                detected = magiskFound
            ),
            RootCheckItem(
                label = "রুট ম্যানেজার অ্যাপ",
                detail = if (hasRootPackage) "ম্যানেজার প্যাকেজ ইনস্টল আছে" else "পাওয়া যায়নি",
                detected = hasRootPackage
            ),
            RootCheckItem(
                label = "সিস্টেম বিল্ড ট্যাগ",
                detail = buildTags,
                detected = hasTestKeys
            )
        )

        val summary = if (likelyRooted) {
            "রুট পরিবেশ সনাক্ত হয়েছে (Read-Only)"
        } else {
            "নন-রুট বা লুকানো রুট পরিবেশ"
        }

        return RootEnvironmentInfo(
            isRootedLikely = likelyRooted,
            statusSummary = summary,
            foundSuPaths = foundSu,
            buildTags = buildTags,
            hasTestKeys = hasTestKeys,
            magiskHintDetected = magiskFound,
            checks = checks
        )
    }

    private fun hasKnownRootManagerPackage(): Boolean {
        val knownManagers = listOf(
            "com.topjohnwu.magisk",
            "eu.chainfire.supersu",
            "com.koushikdutta.superuser",
            "me.weishu.kernelsu",
            "me.bmax.apatch"
        )
        val pm = context.packageManager
        return knownManagers.any { pkg ->
            runCatching {
                pm.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
        }
    }

    fun scanInstalledRootManagers(): List<RootManagerTool> {
        val pm = context.packageManager
        return RootManagerCatalog.knownManagers.map { tool ->
            val pkgInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(
                        tool.packageName,
                        android.content.pm.PackageManager.PackageInfoFlags.of(0L)
                    )
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(tool.packageName, 0)
                }
            }.getOrNull()
            tool.copy(
                isInstalled = pkgInfo != null,
                versionName = pkgInfo?.versionName.orEmpty()
            )
        }
    }

    fun buildShareableReport(t: DeviceTelemetry): String = buildString {
        appendLine("RootDesk সিস্টেম রিপোর্ট")
        appendLine("=========================")
        appendLine("ডিভাইস: ${t.manufacturer} ${t.deviceModel} (${t.board})")
        appendLine("Android: ${t.androidVersion} (API ${t.sdkInt})")
        appendLine("সিকিউরিটি প্যাচ: ${t.securityPatch}")
        appendLine("কার্নেল: ${t.kernelVersion}")
        appendLine("ABI: ${t.supportedAbis}")
        appendLine("CPU কোর: ${t.cpuCores} | হার্ডওয়্যার: ${t.cpuHardware}")
        appendLine("RAM: ${t.ramUsedMb} / ${t.ramTotalMb} MB (ফ্রি ${t.ramAvailableMb} MB)")
        appendLine("ব্যাটারি: ${t.batteryPercent}% • ${t.batteryHealthLabel} • ${t.batteryPowerSource} (${t.batteryTechnology})")
        appendLine("তাপমাত্রা/ভোল্টেজ: ${t.batteryTempCelsius}°C, ${t.batteryVoltageMv} mV")
        appendLine("ডিসপ্লে: ${t.display.resolutionPx} • ${t.display.densityDpi} dpi (${t.display.densityBucket}) • ${String.format(Locale.US, "%.0f", t.display.refreshRateHz)} Hz")
        appendLine("সেন্সর সংখ্যা: ${t.sensors.size}টি")
        val nd = t.networkDiagnostics
        val netDetails = buildString {
            append(nd.connectionLabel)
            if (nd.wifiLinkSpeedMbps > 0) append(" • ${nd.wifiLinkSpeedMbps} Mbps")
            if (nd.wifiFrequencyMhz > 0) append(" • ${nd.wifiFrequencyMhz} MHz")
            nd.signalRssiDbm?.let { append(" • $it dBm") }
        }
        appendLine("নেটওয়ার্ক: $netDetails")
        if (nd.localIpAddresses.isNotEmpty()) {
            appendLine("IP ঠিকানা: ${nd.localIpAddresses.joinToString(", ")}")
        }
        if (nd.dnsServers.isNotEmpty()) {
            appendLine("DNS: ${nd.dnsServers.joinToString(", ")}")
        }
        appendLine("রুট স্ট্যাটাস: ${t.rootInfo.statusSummary}")
        appendLine("বিল্ড ট্যাগ: ${t.rootInfo.buildTags}")
    }

    private data class MemorySnapshot(
        val usedMb: Long,
        val totalMb: Long,
        val availMb: Long,
        val lowMemory: Boolean
    )

    private data class StorageSnapshot(
        val usedBytes: Long,
        val totalBytes: Long,
        val freeBytes: Long
    )

    private data class BatterySnapshot(
        val percent: Int,
        val charging: Boolean,
        val tempCelsius: Float,
        val voltageMv: Int,
        val healthLabel: String,
        val powerSource: String,
        val technology: String
    )
}
