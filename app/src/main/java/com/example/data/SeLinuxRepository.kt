package com.example.data

import com.example.model.SeLinuxMode
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Inspects real Linux SELinux enforcement state and switches between Enforcing (`setenforce 1`)
 * and Permissive (`setenforce 0`) using exact allowlisted commands via root (`su`).
 */
class SeLinuxRepository {

    data class ReadResult(
        val mode: SeLinuxMode,
        val policyVersion: String,
        val noteBn: String = ""
    )

    data class SwitchResult(
        val success: Boolean,
        val verifiedMode: SeLinuxMode,
        val policyVersion: String,
        val isKernelLocked: Boolean,
        val messageBn: String
    )

    suspend fun readState(allowRootFallback: Boolean = false): ReadResult = withContext(Dispatchers.IO) {
        val directMode = readEnforceDirect()
        val directPolicy = readPolicyVersionDirect()

        if (directMode != SeLinuxMode.UNKNOWN) {
            return@withContext ReadResult(
                mode = directMode,
                policyVersion = directPolicy
            )
        }

        // Try non-root `getenforce`
        val plainExec = runProcess(arrayOf("getenforce"), timeoutSec = 3L)
        val plainMode = parseModeText(plainExec.stdout)
        if (plainExec.exitCode == 0 && plainMode != SeLinuxMode.UNKNOWN) {
            return@withContext ReadResult(
                mode = plainMode,
                policyVersion = directPolicy
            )
        }

        if (allowRootFallback) {
            val rootExec = runProcess(arrayOf("su", "-c", "getenforce"), timeoutSec = 8L)
            val rootMode = parseModeText(rootExec.stdout)
            val rootPol = if (directPolicy.isNotBlank()) directPolicy else {
                val pExec = runProcess(arrayOf("su", "-c", "cat /sys/fs/selinux/policyvers"), timeoutSec = 4L)
                if (pExec.exitCode == 0) pExec.stdout.trim() else ""
            }
            if (rootExec.exitCode == 0 && rootMode != SeLinuxMode.UNKNOWN) {
                return@withContext ReadResult(
                    mode = rootMode,
                    policyVersion = rootPol
                )
            }
            return@withContext ReadResult(
                mode = SeLinuxMode.UNKNOWN,
                policyVersion = rootPol,
                noteBn = when {
                    rootExec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
                    else -> "SELinux অবস্থা পড়া যায়নি — Root (su) অনুমতি যাচাই করুন।"
                }
            )
        }

        ReadResult(
            mode = SeLinuxMode.UNKNOWN,
            policyVersion = directPolicy,
            noteBn = "সরাসরি পড়া যায়নি। রিফ্রেশ বাটনে ট্যাপ করে Root দিয়ে যাচাই করুন।"
        )
    }

    suspend fun setMode(enforcing: Boolean): SwitchResult = withContext(Dispatchers.IO) {
        val targetMode = if (enforcing) SeLinuxMode.ENFORCING else SeLinuxMode.PERMISSIVE
        // Strictly fixed allowlisted command — never accepts arbitrary strings
        val cmd = if (enforcing) "setenforce 1" else "setenforce 0"

        val exec = runProcess(arrayOf("su", "-c", cmd), timeoutSec = 12L)
        val after = readState(allowRootFallback = true)

        if (after.mode == targetMode) {
            return@withContext SwitchResult(
                success = true,
                verifiedMode = after.mode,
                policyVersion = after.policyVersion,
                isKernelLocked = false,
                messageBn = if (enforcing) {
                    "SELinux এখন Enforcing (সুরক্ষিত) মোডে আছে"
                } else {
                    "SELinux এখন Permissive (শিথিল নীতি) মোডে আছে"
                }
            )
        }

        val combinedErr = (exec.stderr + " " + exec.stdout).trim()
        val kernelLocked = exec.exitCode == 0 ||
            combinedErr.contains("could not set enforcing", ignoreCase = true) ||
            combinedErr.contains("not permitted", ignoreCase = true) ||
            combinedErr.contains("invalid argument", ignoreCase = true)

        val message = when {
            exec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
            exec.exitCode != 0 && combinedErr.isBlank() -> "Root (su) অনুমতি পাওয়া যায়নি"
            kernelLocked && !enforcing ->
                "এই ডিভাইসের কার্নেল Permissive মোড লক করে রেখেছে (User/Production kernel)।"
            combinedErr.isNotBlank() ->
                "পরিবর্তন ব্যর্থ: ${combinedErr.lineSequence().firstOrNull().orEmpty().take(120)}"
            else -> "SELinux মোড পরিবর্তন নিশ্চিত করা যায়নি"
        }

        SwitchResult(
            success = false,
            verifiedMode = after.mode,
            policyVersion = after.policyVersion,
            isKernelLocked = kernelLocked && !enforcing,
            messageBn = message
        )
    }

    private fun readEnforceDirect(): SeLinuxMode {
        val file = File("/sys/fs/selinux/enforce")
        return runCatching {
            if (file.exists() && file.canRead()) {
                when (file.readText().trim()) {
                    "1" -> SeLinuxMode.ENFORCING
                    "0" -> SeLinuxMode.PERMISSIVE
                    else -> SeLinuxMode.UNKNOWN
                }
            } else {
                SeLinuxMode.UNKNOWN
            }
        }.getOrDefault(SeLinuxMode.UNKNOWN)
    }

    private fun readPolicyVersionDirect(): String {
        val file = File("/sys/fs/selinux/policyvers")
        return runCatching {
            if (file.exists() && file.canRead()) file.readText().trim() else ""
        }.getOrDefault("")
    }

    private fun parseModeText(raw: String): SeLinuxMode {
        return when (raw.trim().lowercase()) {
            "enforcing", "1" -> SeLinuxMode.ENFORCING
            "permissive", "0" -> SeLinuxMode.PERMISSIVE
            "disabled" -> SeLinuxMode.DISABLED
            else -> SeLinuxMode.UNKNOWN
        }
    }

    private fun runProcess(command: Array<String>, timeoutSec: Long): ExecResult {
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
        const val MAX_OUTPUT_BYTES = 4096
    }
}
