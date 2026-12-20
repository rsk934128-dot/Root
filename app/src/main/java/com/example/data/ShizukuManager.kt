package com.example.data

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import com.example.model.ShizukuCommandPreset
import com.example.model.ShizukuCommandResult
import com.example.model.ShizukuState
import com.example.model.ShizukuStatus
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku

/**
 * Manages the official Shizuku binder lifecycle, runtime permission checks/requests,
 * and execution of allowlisted read-only diagnostic commands without mocks or exploits.
 */
class ShizukuManager(private val context: Context) {

    private val _state = MutableStateFlow(ShizukuState())
    val state: StateFlow<ShizukuState> = _state.asStateFlow()

    private var listenersRegistered = false
    private var onPermissionCallback: ((Boolean) -> Unit)? = null

    private val binderReceivedListener = Shizuku.OnBinderReceivedListener {
        refreshState()
    }

    private val binderDeadListener = Shizuku.OnBinderDeadListener {
        refreshState()
    }

    private val permissionResultListener = Shizuku.OnRequestPermissionResultListener { requestCode, grantResult ->
        if (requestCode == SHIZUKU_REQUEST_CODE) {
            val granted = grantResult == PackageManager.PERMISSION_GRANTED
            refreshState()
            onPermissionCallback?.invoke(granted)
        }
    }

    fun register(onPermissionResult: (Boolean) -> Unit) {
        onPermissionCallback = onPermissionResult
        if (!listenersRegistered) {
            runCatching {
                Shizuku.addBinderReceivedListenerSticky(binderReceivedListener)
                Shizuku.addBinderDeadListener(binderDeadListener)
                Shizuku.addRequestPermissionResultListener(permissionResultListener)
                listenersRegistered = true
            }
        }
        refreshState()
    }

    fun unregister() {
        onPermissionCallback = null
        if (listenersRegistered) {
            runCatching {
                Shizuku.removeBinderReceivedListener(binderReceivedListener)
                Shizuku.removeBinderDeadListener(binderDeadListener)
                Shizuku.removeRequestPermissionResultListener(permissionResultListener)
            }
            listenersRegistered = false
        }
    }

    fun refreshState() {
        val installed = isShizukuInstalled()
        val binderAlive = runCatching { Shizuku.pingBinder() }.getOrDefault(false)
        if (!binderAlive) {
            _state.update {
                it.copy(
                    status = if (installed) ShizukuStatus.SERVICE_STOPPED else ShizukuStatus.NOT_INSTALLED,
                    isInstalled = installed,
                    isBinderAlive = false,
                    isPermissionGranted = false,
                    shizukuVersion = 0,
                    uid = -1,
                    isPreV11 = false
                )
            }
            return
        }

        val version = runCatching { Shizuku.getVersion() }.getOrDefault(0)
        val uid = runCatching { Shizuku.getUid() }.getOrDefault(-1)
        val preV11 = runCatching { Shizuku.isPreV11() }.getOrDefault(false)
        val granted = runCatching {
            if (preV11) false
            else Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED
        }.getOrDefault(false)

        _state.update {
            it.copy(
                status = if (granted) ShizukuStatus.READY else ShizukuStatus.PERMISSION_REQUIRED,
                isInstalled = true,
                isBinderAlive = true,
                isPermissionGranted = granted,
                shizukuVersion = version,
                uid = uid,
                isPreV11 = preV11
            )
        }
    }

    /**
     * Launches the official Shizuku permission prompt. Returns a user-facing Bengali error
     * if Shizuku is not running, outdated, or cannot be requested.
     */
    fun requestPermission(): String? {
        refreshState()
        val current = _state.value
        if (!current.isBinderAlive) {
            return if (current.isInstalled) {
                "আগে Shizuku অ্যাপ খুলে সার্ভিস চালু করুন"
            } else {
                "ডিভাইসে Shizuku অ্যাপ ইনস্টল করা নেই"
            }
        }
        if (current.isPreV11) {
            return "Shizuku-এর পুরাতন ভার্সন। অনুগ্রহ করে আপডেট করুন"
        }
        if (current.isPermissionGranted) {
            return null
        }
        return runCatching {
            Shizuku.requestPermission(SHIZUKU_REQUEST_CODE)
            null
        }.getOrElse { error ->
            "অনুমতি অনুরোধ পাঠানো যায়নি: ${error.localizedMessage ?: "অজানা ত্রুটি"}"
        }
    }

    fun openShizukuApp(): Boolean {
        val launchIntent = context.packageManager.getLaunchIntentForPackage(SHIZUKU_PACKAGE)
            ?: return false
        launchIntent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(launchIntent)
            true
        }.getOrDefault(false)
    }

    fun clearOutput() {
        _state.update { it.copy(lastResult = null) }
    }

    suspend fun runReadOnlyCommand(preset: ShizukuCommandPreset): ShizukuCommandResult {
        refreshState()
        val current = _state.value
        if (current.status != ShizukuStatus.READY) {
            val message = when (current.status) {
                ShizukuStatus.NOT_INSTALLED -> "Shizuku অ্যাপ ইনস্টল করা নেই"
                ShizukuStatus.SERVICE_STOPPED -> "Shizuku সার্ভিস চালু নেই"
                ShizukuStatus.PERMISSION_REQUIRED -> "আগে Shizuku অনুমতি প্রদান করুন"
                ShizukuStatus.READY -> ""
            }
            val fail = ShizukuCommandResult(
                displayCmd = preset.displayCmd,
                output = "",
                errorOutput = message,
                exitCode = -1,
                durationMs = 0L,
                timestampMs = System.currentTimeMillis(),
                success = false
            )
            _state.update { it.copy(lastResult = fail) }
            return fail
        }

        _state.update { it.copy(isExecuting = true) }
        val startNs = System.nanoTime()

        val result = withContext(Dispatchers.IO) {
            executeViaShizukuReflection(preset.displayCmd, preset.args.toTypedArray(), startNs)
        }

        _state.update {
            it.copy(
                isExecuting = false,
                lastResult = result
            )
        }
        return result
    }

    suspend fun runKillAllCachedProcesses(): ShizukuCommandResult {
        return runReadOnlyCommand(
            com.example.model.ShizukuCommandPreset(
                id = "am_kill_all",
                labelBn = "ক্যাশড প্রসেস ক্লিন",
                displayCmd = "am kill-all",
                descriptionBn = "শুধুমাত্র ব্যাকগ্রাউন্ড ক্যাশড প্রসেসগুলো নিরাপদভাবে বন্ধ করে",
                args = listOf("am", "kill-all")
            )
        )
    }

    suspend fun setSystemLowPowerMode(enabled: Boolean): ShizukuCommandResult {
        val value = if (enabled) "1" else "0"
        return runReadOnlyCommand(
            com.example.model.ShizukuCommandPreset(
                id = "low_power_$value",
                labelBn = if (enabled) "ব্যাটারি সেভার চালু" else "ব্যাটারি সেভার বন্ধ",
                displayCmd = "settings put global low_power $value",
                descriptionBn = "Android সিস্টেম ব্যাটারি সেভার মোড পরিবর্তন করুন",
                args = listOf("settings", "put", "global", "low_power", value)
            )
        )
    }

    suspend fun runValidatedPmCommand(
        id: String,
        labelBn: String,
        displayCmd: String,
        args: List<String>
    ): ShizukuCommandResult {
        val head = args.firstOrNull()
        require(head == "pm" || head == "cmd") {
            "Only pm/cmd commands are allowed via runValidatedPmCommand"
        }
        return runReadOnlyCommand(
            com.example.model.ShizukuCommandPreset(
                id = id,
                labelBn = labelBn,
                displayCmd = displayCmd,
                descriptionBn = labelBn,
                args = args
            )
        )
    }

    private fun executeViaShizukuReflection(
        displayCmd: String,
        cmdArgs: Array<String>,
        startNs: Long
    ): ShizukuCommandResult {
        var remoteProcess: Any? = null
        return try {
            val shizukuClass = Shizuku::class.java
            val newProcessMethod = shizukuClass.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java
            )
            newProcessMethod.isAccessible = true

            remoteProcess = newProcessMethod.invoke(null, cmdArgs, null, null)
                ?: throw IllegalStateException("Shizuku প্রসেস তৈরি করতে পারেনি")

            val procClass = remoteProcess.javaClass
            val inputStream = procClass.getMethod("getInputStream").invoke(remoteProcess) as InputStream
            val errorStream = procClass.getMethod("getErrorStream").invoke(remoteProcess) as InputStream

            val stdout = readStreamBounded(inputStream, MAX_OUTPUT_CHARS)
            val stderr = readStreamBounded(errorStream, MAX_OUTPUT_CHARS)

            val exitCode = if (remoteProcess is Process && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val finished = remoteProcess.waitFor(COMMAND_TIMEOUT_SEC, TimeUnit.SECONDS)
                if (finished) remoteProcess.exitValue() else -2
            } else {
                runCatching {
                    procClass.getMethod("waitFor").invoke(remoteProcess) as? Int ?: -1
                }.getOrDefault(-1)
            }

            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            ShizukuCommandResult(
                displayCmd = displayCmd,
                output = stdout.trim(),
                errorOutput = stderr.trim(),
                exitCode = exitCode,
                durationMs = elapsedMs,
                timestampMs = System.currentTimeMillis(),
                success = exitCode == 0
            )
        } catch (t: Throwable) {
            val elapsedMs = ((System.nanoTime() - startNs) / 1_000_000L).coerceAtLeast(1L)
            val rootCause = t.cause?.localizedMessage ?: t.localizedMessage ?: "কমান্ড রান করতে ব্যর্থ"
            ShizukuCommandResult(
                displayCmd = displayCmd,
                output = "",
                errorOutput = rootCause,
                exitCode = -1,
                durationMs = elapsedMs,
                timestampMs = System.currentTimeMillis(),
                success = false
            )
        } finally {
            if (remoteProcess != null) {
                runCatching {
                    remoteProcess.javaClass.getMethod("destroy").invoke(remoteProcess)
                }
            }
        }
    }

    private fun readStreamBounded(stream: InputStream, maxChars: Int): String {
        val sb = StringBuilder()
        stream.bufferedReader(Charsets.UTF_8).use { reader ->
            val buf = CharArray(1024)
            var total = 0
            while (total < maxChars) {
                val read = reader.read(buf, 0, minOf(buf.size, maxChars - total))
                if (read <= 0) break
                sb.append(buf, 0, read)
                total += read
            }
            if (total >= maxChars) {
                sb.append("\n… (আউটপুট সংক্ষিপ্ত করা হয়েছে)")
            }
        }
        return sb.toString()
    }

    private fun isShizukuInstalled(): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                context.packageManager.getPackageInfo(
                    SHIZUKU_PACKAGE,
                    PackageManager.PackageInfoFlags.of(0L)
                )
            } else {
                @Suppress("DEPRECATION")
                context.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
            }
            true
        }.getOrDefault(false)
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        private const val SHIZUKU_REQUEST_CODE = 4077
        private const val MAX_OUTPUT_CHARS = 16_000
        private const val COMMAND_TIMEOUT_SEC = 8L
    }
}
