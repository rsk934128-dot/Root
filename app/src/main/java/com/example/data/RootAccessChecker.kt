package com.example.data

import android.content.Context
import android.os.Build
import com.example.model.RootAccessStatus
import com.example.model.RootBinaryCheckResult
import com.example.model.RootCheckItem
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Performs a direct, read-only root access check by inspecting common `su` binary paths,
 * `which su`, BusyBox, SELinux state, and executing `su -c id` with strict fixed arguments
 * and bounded timeouts. Never writes to or modifies system partitions.
 */
class RootAccessChecker(private val context: Context) {

    private val suBinaryPaths = listOf(
        "/system/bin/su",
        "/system/xbin/su",
        "/sbin/su",
        "/su/bin/su",
        "/system/sd/xbin/su",
        "/system/bin/failsafe/su",
        "/data/local/su",
        "/data/local/bin/su",
        "/data/local/xbin/su",
        "/system/bin/.ext/.su",
        "/system/usr/we-need-root/su-backup",
        "/system/xbin/mu",
        "/odm/bin/su",
        "/vendor/bin/su",
        "/vendor/xbin/su",
        "/product/bin/su",
        "/apex/com.android.runtime/bin/su",
        "/data/adb/ksu/bin/su",
        "/data/adb/ap/bin/su"
    )

    private val busyBoxPaths = listOf(
        "/system/bin/busybox",
        "/system/xbin/busybox",
        "/sbin/busybox",
        "/su/bin/busybox",
        "/data/local/bin/busybox",
        "/data/local/xbin/busybox",
        "/data/adb/magisk/busybox",
        "/data/adb/ksu/bin/busybox",
        "/data/adb/ap/bin/busybox"
    )

    private val magiskHintPaths = listOf(
        "/sbin/.magisk",
        "/data/adb/magisk",
        "/data/adb/ksu",
        "/data/adb/ap",
        "/cache/.disable_magisk"
    )

    private val knownRootPackages = listOf(
        "com.topjohnwu.magisk",
        "me.weishu.kernelsu",
        "me.bmax.apatch",
        "eu.chainfire.supersu",
        "com.koushikdutta.superuser"
    )

    suspend fun verifyRootAccess(): RootBinaryCheckResult = withContext(Dispatchers.IO) {
        val startMs = System.currentTimeMillis()

        val foundSuPaths = suBinaryPaths.filter { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        val pathEnvSu = findSuInPathEnv()
        val whichSu = runWhichSu()
        val allSuPaths = (foundSuPaths + listOfNotNull(pathEnvSu, whichSu)).distinct()
        val primarySuPath = allSuPaths.firstOrNull()

        val busyBoxPath = busyBoxPaths.firstOrNull { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        val magiskHintFound = magiskHintPaths.any { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
        val rootManagerFound = hasKnownRootManagerPackage()
        val buildTags = Build.TAGS.orEmpty().ifBlank { "release-keys" }
        val testKeysFound = buildTags.contains("test-keys", ignoreCase = true)
        val seLinuxMode = readSeLinuxMode()

        // Run direct read-only `su -c id` check with fixed argv (no user input, no shell chaining)
        val suCandidate = primarySuPath ?: "su"
        val idExec = executeReadOnly(
            command = arrayOf(suCandidate, "-c", "id"),
            timeoutSeconds = 12L
        )
        val idOutput = idExec.stdout.trim()
        val uidZeroGranted = idExec.exitCode == 0 && idOutput.contains("uid=0")

        // Optionally fetch `su -v` if the binary exists or responded
        val suVersion = if (uidZeroGranted || primarySuPath != null || idExec.exitCode != -1) {
            val verExec = executeReadOnly(
                command = arrayOf(suCandidate, "-v"),
                timeoutSeconds = 3L
            )
            verExec.stdout.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.isNotEmpty() }
                .orEmpty()
        } else {
            ""
        }

        val errDetail = when {
            idExec.timedOut -> "অনুমতি পপআপের সময় শেষ হয়েছে (Timeout)"
            idExec.errorMessage.isNotBlank() -> idExec.errorMessage
            idExec.stderr.isNotBlank() -> idExec.stderr.trim().take(180)
            else -> ""
        }

        val status = when {
            uidZeroGranted -> RootAccessStatus.ROOTED_GRANTED
            allSuPaths.isNotEmpty() || rootManagerFound || magiskHintFound || idExec.timedOut -> {
                RootAccessStatus.SU_FOUND_DENIED
            }
            else -> RootAccessStatus.NOT_ROOTED
        }

        val checks = listOf(
            RootCheckItem(
                label = "SU বাইনারি উপস্থিতি",
                detail = if (allSuPaths.isNotEmpty()) allSuPaths.joinToString(", ") else "পাওয়া যায়নি",
                detected = allSuPaths.isNotEmpty()
            ),
            RootCheckItem(
                label = "which su কমান্ড",
                detail = whichSu ?: "PATH-এ পাওয়া যায়নি",
                detected = whichSu != null
            ),
            RootCheckItem(
                label = "UID=0 রুট এক্সেস (su -c id)",
                detail = when {
                    uidZeroGranted -> idOutput.ifBlank { "uid=0(root)" }
                    idExec.timedOut -> "সময় শেষ — রুট পপআপে Grant চাপুন"
                    errDetail.isNotBlank() -> errDetail
                    else -> "অনুমতি পাওয়া যায়নি"
                },
                detected = uidZeroGranted
            ),
            RootCheckItem(
                label = "SU ভার্সন (su -v)",
                detail = suVersion.ifBlank { "পাওয়া যায়নি" },
                detected = suVersion.isNotBlank()
            ),
            RootCheckItem(
                label = "BusyBox বাইনারি",
                detail = busyBoxPath ?: "পাওয়া যায়নি",
                detected = busyBoxPath != null
            ),
            RootCheckItem(
                label = "রুট ম্যানেজার অ্যাপ",
                detail = if (rootManagerFound) "ইনস্টল আছে" else "পাওয়া যায়নি",
                detected = rootManagerFound
            ),
            RootCheckItem(
                label = "SELinux মোড",
                detail = seLinuxMode,
                detected = seLinuxMode.startsWith("Permissive")
            ),
            RootCheckItem(
                label = "সিস্টেম বিল্ড ট্যাগ",
                detail = buildTags,
                detected = testKeysFound
            )
        )

        val finishedMs = System.currentTimeMillis()
        RootBinaryCheckResult(
            status = status,
            suPath = primarySuPath,
            allFoundSuPaths = allSuPaths,
            whichSuPath = whichSu,
            idOutput = idOutput,
            suVersion = suVersion,
            busyBoxFound = busyBoxPath != null,
            busyBoxPath = busyBoxPath,
            rootManagerFound = rootManagerFound,
            magiskHintFound = magiskHintFound,
            testKeysFound = testKeysFound,
            seLinuxMode = seLinuxMode,
            errorMessage = if (uidZeroGranted) "" else errDetail,
            checkedAtMs = finishedMs,
            durationMs = (finishedMs - startMs).coerceAtLeast(1L),
            checks = checks
        )
    }

    fun buildTextReport(result: RootBinaryCheckResult): String = buildString {
        appendLine("RootDesk রুট এক্সেস রিপোর্ট")
        appendLine("=========================")
        val statusLabel = when (result.status) {
            RootAccessStatus.ROOTED_GRANTED -> "সফলভাবে রুটেড (UID=0)"
            RootAccessStatus.SU_FOUND_DENIED -> "SU সনাক্ত, কিন্তু রুট অনুমতি মেলেনি"
            RootAccessStatus.NOT_ROOTED -> "রুট এক্সেস পাওয়া যায়নি"
            RootAccessStatus.CHECKING -> "যাচাই চলছে"
            RootAccessStatus.NOT_CHECKED -> "এখনো যাচাই হয়নি"
        }
        appendLine("ফলাফল: $statusLabel")
        appendLine("ডিভাইস: ${Build.MANUFACTURER} ${Build.MODEL} (Android ${Build.VERSION.RELEASE})")
        appendLine("SU পাথ: ${result.suPath ?: "পাওয়া যায়নি"}")
        if (result.suVersion.isNotBlank()) appendLine("SU ভার্সন: ${result.suVersion}")
        if (result.idOutput.isNotBlank()) appendLine("ID আউটপুট: ${result.idOutput}")
        appendLine("BusyBox: ${result.busyBoxPath ?: "পাওয়া যায়নি"}")
        appendLine("SELinux: ${result.seLinuxMode}")
        appendLine("বিল্ড ট্যাগ: ${Build.TAGS ?: "release-keys"}")
        appendLine("যাচাই সময়: ${result.durationMs} ms")
    }

    private fun findSuInPathEnv(): String? {
        val pathEnv = System.getenv("PATH").orEmpty()
        if (pathEnv.isBlank()) return null
        return pathEnv.split(File.pathSeparatorChar)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { File(it, "su") }
            .firstOrNull { file -> runCatching { file.exists() }.getOrDefault(false) }
            ?.absolutePath
    }

    private fun runWhichSu(): String? {
        val candidates = listOf(
            arrayOf("/system/bin/which", "su"),
            arrayOf("which", "su")
        )
        for (cmd in candidates) {
            val res = executeReadOnly(cmd, timeoutSeconds = 2L)
            val line = res.stdout.lineSequence()
                .map { it.trim() }
                .firstOrNull { it.startsWith("/") && it.endsWith("/su") }
            if (res.exitCode == 0 && line != null) return line
        }
        return null
    }

    private fun readSeLinuxMode(): String {
        val enforceFile = File("/sys/fs/selinux/enforce")
        runCatching {
            if (enforceFile.exists() && enforceFile.canRead()) {
                return when (enforceFile.readText().trim()) {
                    "1" -> "Enforcing"
                    "0" -> "Permissive"
                    else -> "অজানা"
                }
            }
        }
        val exec = executeReadOnly(arrayOf("getenforce"), timeoutSeconds = 2L)
        val out = exec.stdout.trim()
        return if (exec.exitCode == 0 && out.isNotBlank()) out else "অজানা"
    }

    private fun hasKnownRootManagerPackage(): Boolean {
        val pm = context.packageManager
        return knownRootPackages.any { pkg ->
            runCatching {
                pm.getPackageInfo(pkg, 0)
                true
            }.getOrDefault(false)
        }
    }

    private fun executeReadOnly(command: Array<String>, timeoutSeconds: Long): ExecResult {
        var process: Process? = null
        return try {
            process = ProcessBuilder(*command).start()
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
            val finished = p.waitFor(timeoutSeconds, TimeUnit.SECONDS)
            if (!finished) {
                p.destroy()
                return ExecResult(
                    exitCode = -1,
                    stdout = "",
                    stderr = "",
                    timedOut = true,
                    errorMessage = ""
                )
            }
            runCatching { outThread.join(500L) }
            runCatching { errThread.join(500L) }
            ExecResult(
                exitCode = p.exitValue(),
                stdout = stdout,
                stderr = stderr,
                timedOut = false,
                errorMessage = ""
            )
        } catch (t: Throwable) {
            ExecResult(
                exitCode = -1,
                stdout = "",
                stderr = "",
                timedOut = false,
                errorMessage = t.message?.take(140) ?: "চালানো যায়নি"
            )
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
        val timedOut: Boolean,
        val errorMessage: String
    )

    private companion object {
        const val MAX_OUTPUT_BYTES = 4096
    }
}
