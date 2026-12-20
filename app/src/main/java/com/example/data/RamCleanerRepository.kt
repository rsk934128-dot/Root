package com.example.data

import android.app.ActivityManager
import android.content.Context
import android.os.PowerManager
import com.example.model.AppEntry
import com.example.model.RamCleanResult
import com.example.model.ShizukuStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

/**
 * Performs honest, non-fake background memory cleanup using official ActivityManager APIs
 * and optional authorized Shizuku `am kill-all`, measuring actual free RAM before and after.
 */
class RamCleanerRepository(
    private val context: Context,
    private val shizukuManager: ShizukuManager
) {
    fun isSystemPowerSaveMode(): Boolean {
        val pm = context.getSystemService(Context.POWER_SERVICE) as? PowerManager ?: return false
        return runCatching { pm.isPowerSaveMode }.getOrDefault(false)
    }

    suspend fun cleanBackgroundMemory(
        installedApps: List<AppEntry>,
        protectedPackages: Set<String>
    ): RamCleanResult {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val before = readMemory(am)

        val myPkg = context.packageName
        val targets = installedApps
            .asSequence()
            .filter { !it.isSystemApp }
            .map { it.packageName }
            .filter { it != myPkg && it !in protectedPackages }
            .distinct()
            .toList()

        var requestedCount = 0
        withContext(Dispatchers.IO) {
            if (am != null) {
                targets.forEach { pkg ->
                    val ok = runCatching {
                        am.killBackgroundProcesses(pkg)
                        true
                    }.getOrDefault(false)
                    if (ok) requestedCount++
                }
            }
        }

        // If Shizuku is authorized, also ask ActivityManager to clear cached background processes safely
        var usedShizuku = false
        if (shizukuManager.state.value.status == ShizukuStatus.READY) {
            val shizukuRes = shizukuManager.runKillAllCachedProcesses()
            usedShizuku = shizukuRes.success
        }

        delay(450L)
        val after = readMemory(am)
        val freedMb = (after.first - before.first).coerceAtLeast(0L)

        val summary = buildString {
            if (freedMb > 0L) {
                append("$freedMb MB RAM মুক্ত হয়েছে")
            } else {
                append("ব্যাকগ্রাউন্ড মেমোরি ইতিমধ্যে পরিষ্কার")
            }
            if (requestedCount > 0) append(" ($requestedCount অ্যাপ)")
            if (usedShizuku) append(" • Shizuku")
        }

        return RamCleanResult(
            beforeAvailMb = before.first,
            afterAvailMb = after.first,
            totalMb = after.second,
            freedMb = freedMb,
            packagesRequested = requestedCount,
            usedShizuku = usedShizuku,
            timestampMs = System.currentTimeMillis(),
            summaryBn = summary
        )
    }

    private fun readMemory(am: ActivityManager?): Pair<Long, Long> {
        if (am == null) return 0L to 0L
        val info = ActivityManager.MemoryInfo()
        am.getMemoryInfo(info)
        val mb = 1024L * 1024L
        return (info.availMem / mb) to (info.totalMem / mb)
    }
}
