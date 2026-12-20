package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.model.AppEntry
import com.example.model.BloatAction
import com.example.model.BloatActionResult
import com.example.model.ManagedSystemApp
import com.example.model.ShizukuStatus
import com.example.model.SystemAppState
import java.io.ByteArrayOutputStream
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Safely lists and manages system applications using root (`su`) or authorized Shizuku
 * `pm` / `cmd package` commands. Strictly validates package names, locks critical Android
 * components from accidental disabling, and keeps actions reversible (user 0 only).
 */
class SystemAppManagerRepository(
    private val context: Context,
    private val shizukuManager: ShizukuManager
) {

    private val packageNameRegex = Regex("^[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+$")

    private val protectedPackages: Set<String> by lazy {
        setOf(
            "android",
            "com.android.systemui",
            "com.android.settings",
            "com.android.phone",
            "com.android.server.telecom",
            "com.android.providers.settings",
            "com.android.providers.telephony",
            "com.android.providers.contacts",
            "com.android.providers.media",
            "com.android.providers.downloads",
            "com.android.shell",
            "com.android.packageinstaller",
            "com.google.android.packageinstaller",
            "com.android.permissioncontroller",
            "com.google.android.permissioncontroller",
            "com.android.vending",
            "com.google.android.gms",
            "com.google.android.gsf",
            "com.android.webview",
            "com.google.android.webview",
            "com.android.keychain",
            "com.android.inputdevices",
            "com.android.localtransport",
            "com.topjohnwu.magisk",
            "me.weishu.kernelsu",
            "me.bmax.apatch",
            "eu.chainfire.supersu",
            "com.koushikdutta.superuser",
            "moe.shizuku.privileged.api",
            context.packageName
        )
    }

    // Conservative informational hints only — nothing is ever disabled automatically
    private val commonBloatHints = setOf(
        "com.facebook.services",
        "com.facebook.system",
        "com.facebook.appmanager",
        "com.facebook.katana",
        "com.miui.analytics",
        "com.miui.msa.global",
        "com.miui.daemon",
        "com.miui.yellowpage",
        "com.miui.bugreport",
        "com.samsung.android.bixby.agent",
        "com.samsung.android.app.spage",
        "com.samsung.android.game.gamehome",
        "com.samsung.android.game.gametools",
        "com.samsung.android.kidsinstaller",
        "com.google.android.feedback",
        "com.google.android.printservice.recommendation",
        "com.android.printspooler",
        "com.android.bips",
        "com.netflix.partner.activation",
        "com.amazon.appmanager",
        "com.heytap.market",
        "com.oppo.market",
        "com.vivo.appstore",
        "com.transsion.phoenix"
    )

    data class LoadResult(
        val apps: List<ManagedSystemApp>,
        val engineLabel: String,
        val note: String = ""
    )

    suspend fun loadSystemApps(
        installedApps: List<AppEntry>,
        preferRootGranted: Boolean
    ): LoadResult = withContext(Dispatchers.IO) {
        val byPkg = installedApps.associateBy { it.packageName }
        val pm = context.packageManager

        val enabledPkgs = mutableSetOf<String>()
        val disabledPkgs = mutableSetOf<String>()
        val allWithUninstalled = mutableSetOf<String>()
        var engineLabel = "Read-Only তালিকা"
        var note = ""

        val shizukuReady = shizukuManager.state.value.status == ShizukuStatus.READY

        val queriedViaPrivilege = when {
            preferRootGranted -> {
                val e = runSuCommand("pm list packages -s -e", timeoutSec = 8L)
                val d = runSuCommand("pm list packages -s -d", timeoutSec = 8L)
                val u = runSuCommand("pm list packages -s -u", timeoutSec = 8L)
                if (e.exitCode == 0 || d.exitCode == 0) {
                    enabledPkgs += parsePmList(e.stdout)
                    disabledPkgs += parsePmList(d.stdout)
                    allWithUninstalled += parsePmList(u.stdout)
                    engineLabel = "Root (su)"
                    true
                } else {
                    false
                }
            }
            shizukuReady -> {
                val e = shizukuManager.runValidatedPmCommand(
                    id = "pm_sys_enabled",
                    labelBn = "সক্রিয় সিস্টেম অ্যাপ",
                    displayCmd = "pm list packages -s -e",
                    args = listOf("pm", "list", "packages", "-s", "-e")
                )
                val d = shizukuManager.runValidatedPmCommand(
                    id = "pm_sys_disabled",
                    labelBn = "ফ্রিজ করা সিস্টেম অ্যাপ",
                    displayCmd = "pm list packages -s -d",
                    args = listOf("pm", "list", "packages", "-s", "-d")
                )
                val u = shizukuManager.runValidatedPmCommand(
                    id = "pm_sys_all_u",
                    labelBn = "সব সিস্টেম প্যাকেজ",
                    displayCmd = "pm list packages -s -u",
                    args = listOf("pm", "list", "packages", "-s", "-u")
                )
                if (e.success || d.success) {
                    enabledPkgs += parsePmList(e.output)
                    disabledPkgs += parsePmList(d.output)
                    allWithUninstalled += parsePmList(u.output)
                    engineLabel = "Shizuku"
                    true
                } else {
                    false
                }
            }
            else -> false
        }

        if (!queriedViaPrivilege) {
            note = "Root বা Shizuku সক্রিয় না থাকায় শুধুমাত্র দৃশ্যমান সিস্টেম অ্যাপগুলো দেখানো হচ্ছে।"
            installedApps
                .filter { it.isSystemApp }
                .forEach { enabledPkgs += it.packageName }
        }

        val combinedPkgs = (enabledPkgs + disabledPkgs + allWithUninstalled)
            .filter { packageNameRegex.matches(it) }
            .toSet()

        val managed = combinedPkgs.map { pkg ->
            val appEntry = byPkg[pkg]
            val state = when {
                pkg in disabledPkgs -> SystemAppState.DISABLED
                pkg in enabledPkgs -> SystemAppState.ENABLED
                else -> SystemAppState.UNINSTALLED_FOR_USER
            }
            val label = appEntry?.label ?: resolveLabel(pm, pkg)
            ManagedSystemApp(
                packageName = pkg,
                label = label,
                state = state,
                isProtected = pkg in protectedPackages,
                isCommonBloatwareHint = pkg in commonBloatHints,
                icon = appEntry?.icon
            )
        }.sortedWith(
            compareByDescending<ManagedSystemApp> { it.isCommonBloatwareHint && !it.isProtected }
                .thenBy { it.state != SystemAppState.DISABLED }
                .thenBy { it.isProtected }
                .thenBy { it.label.lowercase() }
        )

        LoadResult(
            apps = managed,
            engineLabel = engineLabel,
            note = note
        )
    }

    suspend fun executeAction(
        packageName: String,
        action: BloatAction,
        preferRootGranted: Boolean
    ): BloatActionResult = withContext(Dispatchers.IO) {
        if (!packageNameRegex.matches(packageName)) {
            return@withContext BloatActionResult(
                packageName = packageName,
                action = action,
                success = false,
                usedEngine = "None",
                messageBn = "অবৈধ প্যাকেজ নাম — নিরাপত্তা কারণে বাতিল করা হয়েছে"
            )
        }

        if (packageName in protectedPackages && (action == BloatAction.FREEZE || action == BloatAction.UNINSTALL_SAFE)) {
            return@withContext BloatActionResult(
                packageName = packageName,
                action = action,
                success = false,
                usedEngine = "Guard",
                messageBn = "এটি একটি জরুরি সিস্টেম অ্যাপ — নিরাপত্তার জন্য লক করা আছে"
            )
        }

        val (args, displayCmd) = when (action) {
            BloatAction.FREEZE -> listOf("pm", "disable-user", "--user", "0", packageName) to
                "pm disable-user --user 0 $packageName"
            BloatAction.UNFREEZE -> listOf("pm", "enable", packageName) to
                "pm enable $packageName"
            BloatAction.UNINSTALL_SAFE -> listOf("pm", "uninstall", "-k", "--user", "0", packageName) to
                "pm uninstall -k --user 0 $packageName"
            BloatAction.RESTORE -> listOf("cmd", "package", "install-existing", packageName) to
                "cmd package install-existing $packageName"
        }

        val shizukuReady = shizukuManager.state.value.status == ShizukuStatus.READY

        // Prefer verified Root `su`, then Shizuku, else request Root `su` on demand
        if (preferRootGranted || !shizukuReady) {
            val exec = runSuCommand(displayCmd, timeoutSec = 14L)
            val combined = (exec.stdout + "\n" + exec.stderr).trim()
            val ok = isActionOutputSuccess(action, exec.exitCode, combined)
            if (ok) {
                return@withContext BloatActionResult(
                    packageName = packageName,
                    action = action,
                    success = true,
                    usedEngine = "Root (su)",
                    messageBn = successMessage(action, packageName),
                    rawOutput = combined.take(240)
                )
            }
            if (!shizukuReady) {
                val failMsg = when {
                    exec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
                    combined.isNotBlank() -> "ব্যর্থ: ${combined.lineSequence().firstOrNull().orEmpty().take(110)}"
                    else -> "Root (su) অনুমতি পাওয়া যায়নি — Shizuku চালু করে চেষ্টা করতে পারেন"
                }
                return@withContext BloatActionResult(
                    packageName = packageName,
                    action = action,
                    success = false,
                    usedEngine = "Root (su)",
                    messageBn = failMsg,
                    rawOutput = combined.take(240)
                )
            }
        }

        // Fallback via authorized Shizuku binder
        val shizukuRes = shizukuManager.runValidatedPmCommand(
            id = "bloat_${action.name.lowercase()}",
            labelBn = action.labelBn,
            displayCmd = displayCmd,
            args = args
        )
        val combined = (shizukuRes.output + "\n" + shizukuRes.errorOutput).trim()
        val ok = isActionOutputSuccess(action, shizukuRes.exitCode, combined)
        BloatActionResult(
            packageName = packageName,
            action = action,
            success = ok,
            usedEngine = "Shizuku",
            messageBn = if (ok) {
                successMessage(action, packageName)
            } else {
                "ব্যর্থ: ${combined.lineSequence().firstOrNull().orEmpty().take(110).ifBlank { "অনুমতি নেই" }}"
            },
            rawOutput = combined.take(240)
        )
    }

    private fun isActionOutputSuccess(action: BloatAction, exitCode: Int, output: String): Boolean {
        if (exitCode != 0) return false
        val lower = output.lowercase()
        return when (action) {
            BloatAction.FREEZE -> lower.contains("disabled") || lower.contains("new state") || output.isBlank()
            BloatAction.UNFREEZE -> lower.contains("enabled") || lower.contains("new state") || output.isBlank()
            BloatAction.UNINSTALL_SAFE -> lower.contains("success")
            BloatAction.RESTORE -> lower.contains("installed") || lower.contains("success")
        }
    }

    private fun successMessage(action: BloatAction, pkg: String): String {
        val shortName = pkg.substringAfterLast('.')
        return when (action) {
            BloatAction.FREEZE -> "$shortName সফলভাবে ফ্রিজ করা হয়েছে"
            BloatAction.UNFREEZE -> "$shortName আবার চালু করা হয়েছে"
            BloatAction.UNINSTALL_SAFE -> "$shortName নিরাপদভাবে রিমুভ হয়েছে (user 0)"
            BloatAction.RESTORE -> "$shortName সফলভাবে ফেরত আনা হয়েছে"
        }
    }

    private fun parsePmList(raw: String): Set<String> {
        return raw.lineSequence()
            .map { it.trim() }
            .filter { it.startsWith("package:") }
            .map { it.removePrefix("package:").trim() }
            .filter { packageNameRegex.matches(it) }
            .toSet()
    }

    private fun resolveLabel(pm: PackageManager, packageName: String): String {
        runCatching {
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            val label = pm.getApplicationLabel(info).toString().trim()
            if (label.isNotEmpty() && label != packageName) return label
        }
        val parts = packageName.split('.')
        return if (parts.size >= 2) {
            parts.takeLast(2).joinToString(" ") { p ->
                p.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
            }
        } else {
            packageName
        }
    }

    private fun runSuCommand(exactCommand: String, timeoutSec: Long): ExecResult {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", exactCommand).start()
            val p = process
            var stdout = ""
            var stderr = ""
            val outThread = Thread {
                stdout = readStreamBounded(p.inputStream, MAX_OUTPUT_BYTES)
            }.apply {
                isDaemon = true
                start()
            }
            val errThread = Thread {
                stderr = readStreamBounded(p.errorStream, MAX_OUTPUT_BYTES)
            }.apply {
                isDaemon = true
                start()
            }
            val finished = p.waitFor(timeoutSec, TimeUnit.SECONDS)
            if (!finished) {
                p.destroy()
                return ExecResult(-1, "", "", timedOut = true)
            }
            runCatching { outThread.join(500L) }
            runCatching { errThread.join(500L) }
            ExecResult(p.exitValue(), stdout, stderr, timedOut = false)
        } catch (t: Throwable) {
            ExecResult(-1, "", t.message.orEmpty(), timedOut = false)
        } finally {
            runCatching { process?.destroy() }
        }
    }

    private fun readStreamBounded(stream: InputStream, maxBytes: Int): String {
        val buffer = ByteArray(1024)
        val out = ByteArrayOutputStream()
        var total = 0
        runCatching {
            while (total < maxBytes) {
                val read = stream.read(buffer, 0, minOf(buffer.size, maxBytes - total))
                if (read <= 0) break
                out.write(buffer, 0, read)
                total += read
            }
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private data class ExecResult(
        val exitCode: Int,
        val stdout: String,
        val stderr: String,
        val timedOut: Boolean
    )

    private companion object {
        const val MAX_OUTPUT_BYTES = 128 * 1024
    }
}
