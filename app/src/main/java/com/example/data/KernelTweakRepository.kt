package com.example.data

import com.example.model.BlockDeviceIoInfo
import com.example.model.KernelProfilePreset
import com.example.model.LmkAggressiveness
import com.example.model.LmkInfo
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads and safely tunes real Linux kernel I/O schedulers, read-ahead buffers, legacy LMK
 * `minfree`, and VM memory pressure parameters (`swappiness`, `vfs_cache_pressure`) via root
 * (`su`). Strictly validates all identifiers and numeric ranges before executing any command.
 */
class KernelTweakRepository {

    private val blockNameRegex = Regex("^(mmcblk[0-9]+|sd[a-z]+|nvme[0-9]+n[0-9]+|dm-[0-9]+)$")
    private val schedulerRegex = Regex("^[a-zA-Z0-9_-]{2,24}$")

    val allowedReadAheadKb: List<Int> = listOf(128, 256, 512, 1024, 2048)

    data class ReadResult(
        val blockDevices: List<BlockDeviceIoInfo>,
        val lmk: LmkInfo,
        val errorMessage: String = ""
    )

    data class ApplyResult(
        val success: Boolean,
        val messageBn: String,
        val readResult: ReadResult? = null
    )

    suspend fun readState(allowRootFallback: Boolean = false): ReadResult = withContext(Dispatchers.IO) {
        var devices = readBlockDevicesDirect()
        var lmk = readLmkDirect()

        if (devices.isEmpty() && allowRootFallback) {
            devices = readBlockDevicesViaRoot()
        }
        if (!lmk.hasLegacyLmk && lmk.swappiness == null && allowRootFallback) {
            lmk = readLmkViaRoot()
        }

        val error = if (devices.isEmpty() && !lmk.hasLegacyLmk && lmk.swappiness == null) {
            "কার্নেল I/O বা মেমোরি প্যারামিটার সরাসরি পড়া যায়নি। রিফ্রেশ করে Root দিয়ে চেষ্টা করুন।"
        } else {
            ""
        }

        ReadResult(
            blockDevices = devices,
            lmk = lmk,
            errorMessage = error
        )
    }

    suspend fun applyProfile(
        devices: List<BlockDeviceIoInfo>,
        lmk: LmkInfo,
        preset: KernelProfilePreset
    ): ApplyResult = withContext(Dispatchers.IO) {
        val commands = mutableListOf<String>()

        val targetReadAhead = when (preset) {
            KernelProfilePreset.BATTERY -> 128
            KernelProfilePreset.BALANCED -> 512
            KernelProfilePreset.FAST_IO -> 2048
            KernelProfilePreset.MULTITASK -> 1024
        }

        devices.forEach { dev ->
            if (!isSafeBlockQueuePath(dev.queuePath)) return@forEach
            val targetSched = pickSchedulerForPreset(dev.availableSchedulers, preset)
            if (targetSched != null && schedulerRegex.matches(targetSched)) {
                commands += "echo $targetSched > ${dev.queuePath}/scheduler"
            }
            commands += "echo $targetReadAhead > ${dev.queuePath}/read_ahead_kb"
        }

        if (lmk.hasLegacyLmk) {
            val pages = when (preset) {
                KernelProfilePreset.MULTITASK -> LmkAggressiveness.LIGHT.pages6
                KernelProfilePreset.BALANCED -> LmkAggressiveness.BALANCED.pages6
                KernelProfilePreset.BATTERY -> LmkAggressiveness.AGGRESSIVE.pages6
                KernelProfilePreset.FAST_IO -> LmkAggressiveness.BALANCED.pages6
            }
            commands += "echo ${pages.joinToString(",")} > $LMK_MINFREE_PATH"
        } else {
            val (swap, vfs) = when (preset) {
                KernelProfilePreset.BATTERY -> 40 to 100
                KernelProfilePreset.BALANCED -> 60 to 100
                KernelProfilePreset.FAST_IO -> 30 to 50
                KernelProfilePreset.MULTITASK -> 80 to 60
            }
            if (lmk.swappiness != null) {
                commands += "echo $swap > $VM_SWAPPINESS_PATH"
            }
            if (lmk.vfsCachePressure != null) {
                commands += "echo $vfs > $VM_VFS_CACHE_PATH"
            }
        }

        if (commands.isEmpty()) {
            return@withContext ApplyResult(false, "কোনো পরিবর্তনযোগ্য কার্নেল প্যারামিটার পাওয়া যায়নি")
        }

        val exec = runSuScript(commands.joinToString("; "), timeoutSec = 12L)
        if (exec.exitCode != 0) {
            return@withContext ApplyResult(false, formatRootError(exec))
        }

        val refreshed = readState(allowRootFallback = true)
        ApplyResult(
            success = true,
            messageBn = "কার্নেল প্রোফাইল '${preset.labelBn}' প্রয়োগ করা হয়েছে",
            readResult = refreshed
        )
    }

    suspend fun applyBlockDeviceIo(
        device: BlockDeviceIoInfo,
        scheduler: String,
        readAheadKb: Int
    ): ApplyResult = withContext(Dispatchers.IO) {
        if (!isSafeBlockQueuePath(device.queuePath)) {
            return@withContext ApplyResult(false, "অবৈধ ব্লক ডিভাইস পাথ")
        }
        val validSched = schedulerRegex.matches(scheduler) &&
            (device.availableSchedulers.isEmpty() || scheduler in device.availableSchedulers)
        if (!validSched) {
            return@withContext ApplyResult(false, "অবৈধ I/O শিডিউলার")
        }
        val safeRa = readAheadKb.coerceIn(64, 4096)

        val script = "echo $scheduler > ${device.queuePath}/scheduler; " +
            "echo $safeRa > ${device.queuePath}/read_ahead_kb"
        val exec = runSuScript(script, timeoutSec = 12L)
        if (exec.exitCode != 0) {
            return@withContext ApplyResult(false, formatRootError(exec))
        }

        val refreshed = readState(allowRootFallback = true)
        ApplyResult(
            success = true,
            messageBn = "${device.name} আপডেট হয়েছে: $scheduler • ${safeRa} KB",
            readResult = refreshed
        )
    }

    suspend fun applyLmkMinFree(pages: List<Int>): ApplyResult = withContext(Dispatchers.IO) {
        if (pages.size != 6) {
            return@withContext ApplyResult(false, "LMK minfree-তে অবশ্যই ৬টি মান থাকতে হবে")
        }
        val safePages = pages.map { it.coerceIn(512, 262_144) }
        val script = "echo ${safePages.joinToString(",")} > $LMK_MINFREE_PATH"
        val exec = runSuScript(script, timeoutSec = 12L)
        if (exec.exitCode != 0) {
            return@withContext ApplyResult(false, formatRootError(exec))
        }
        val refreshed = readState(allowRootFallback = true)
        ApplyResult(
            success = true,
            messageBn = "LMK minfree আপডেট করা হয়েছে",
            readResult = refreshed
        )
    }

    suspend fun applyVmMemoryTunables(swappiness: Int, vfsCachePressure: Int): ApplyResult =
        withContext(Dispatchers.IO) {
            val safeSwap = swappiness.coerceIn(0, 100)
            val safeVfs = vfsCachePressure.coerceIn(10, 200)
            val script = "echo $safeSwap > $VM_SWAPPINESS_PATH; echo $safeVfs > $VM_VFS_CACHE_PATH"
            val exec = runSuScript(script, timeoutSec = 12L)
            if (exec.exitCode != 0) {
                return@withContext ApplyResult(false, formatRootError(exec))
            }
            val refreshed = readState(allowRootFallback = true)
            ApplyResult(
                success = true,
                messageBn = "VM মেমোরি আপডেট: swappiness=$safeSwap, vfs_cache=$safeVfs",
                readResult = refreshed
            )
        }

    private fun pickSchedulerForPreset(
        available: List<String>,
        preset: KernelProfilePreset
    ): String? {
        if (available.isEmpty()) return null
        val pref = when (preset) {
            KernelProfilePreset.FAST_IO -> listOf("mq-deadline", "deadline", "bfq", "cfq", "kyber", "none", "noop")
            KernelProfilePreset.BATTERY -> listOf("kyber", "noop", "none", "bfq", "cfq", "mq-deadline")
            KernelProfilePreset.BALANCED -> listOf("bfq", "mq-deadline", "cfq", "kyber", "deadline", "none")
            KernelProfilePreset.MULTITASK -> listOf("bfq", "cfq", "mq-deadline", "kyber", "none")
        }
        return pref.firstOrNull { it in available } ?: available.first()
    }

    private fun readBlockDevicesDirect(): List<BlockDeviceIoInfo> {
        val root = File("/sys/block")
        val dirs = runCatching {
            root.listFiles { f -> f.isDirectory && blockNameRegex.matches(f.name) }
                ?.sortedBy { it.name }
                .orEmpty()
        }.getOrDefault(emptyList())

        return dirs.mapNotNull { devDir ->
            val qDir = File(devDir, "queue")
            if (!qDir.exists() || !qDir.isDirectory) return@mapNotNull null
            val schedRaw = readText(File(qDir, "scheduler"))
            val raKb = readText(File(qDir, "read_ahead_kb")).toIntOrNull() ?: 0
            if (schedRaw.isBlank() && raKb <= 0) return@mapNotNull null

            val (current, avail) = parseSchedulerLine(schedRaw)
            BlockDeviceIoInfo(
                name = devDir.name,
                queuePath = qDir.absolutePath,
                currentScheduler = current,
                availableSchedulers = avail,
                readAheadKb = raKb
            )
        }
    }

    private fun readBlockDevicesViaRoot(): List<BlockDeviceIoInfo> {
        val script =
            "for d in /sys/block/mmcblk* /sys/block/sd* /sys/block/nvme*; do " +
                "[ -d \"\$d/queue\" ] || continue; " +
                "echo \"=== \$(basename \$d)|\$d/queue\"; " +
                "echo \"SCH:\$(cat \$d/queue/scheduler 2>/dev/null)\"; " +
                "echo \"RA:\$(cat \$d/queue/read_ahead_kb 2>/dev/null)\"; " +
                "done"
        val exec = runSuScript(script, timeoutSec = 8L)
        if (exec.exitCode != 0 || exec.stdout.isBlank()) return emptyList()

        return exec.stdout.split("=== ").map { it.trim() }.filter { it.isNotEmpty() }.mapNotNull { block ->
            val lines = block.lines()
            val header = lines.firstOrNull().orEmpty().split("|")
            val name = header.getOrNull(0)?.trim().orEmpty()
            val qPath = header.getOrNull(1)?.trim().orEmpty()
            if (!blockNameRegex.matches(name) || !isSafeBlockQueuePath(qPath)) return@mapNotNull null

            val schRaw = lines.firstOrNull { it.startsWith("SCH:") }?.removePrefix("SCH:")?.trim().orEmpty()
            val raKb = lines.firstOrNull { it.startsWith("RA:") }?.removePrefix("RA:")?.trim()?.toIntOrNull() ?: 0
            if (schRaw.isBlank() && raKb <= 0) return@mapNotNull null

            val (current, avail) = parseSchedulerLine(schRaw)
            BlockDeviceIoInfo(
                name = name,
                queuePath = qPath,
                currentScheduler = current,
                availableSchedulers = avail,
                readAheadKb = raKb
            )
        }
    }

    private fun parseSchedulerLine(raw: String): Pair<String, List<String>> {
        if (raw.isBlank()) return "অজানা" to emptyList()
        var current = ""
        val avail = mutableListOf<String>()
        raw.split(Regex("\\s+")).forEach { token ->
            val trimmed = token.trim()
            if (trimmed.startsWith("[") && trimmed.endsWith("]")) {
                val name = trimmed.removeSurrounding("[", "]")
                if (schedulerRegex.matches(name)) {
                    current = name
                    avail += name
                }
            } else if (schedulerRegex.matches(trimmed)) {
                avail += trimmed
            }
        }
        val finalCurrent = current.ifBlank { avail.firstOrNull() ?: "অজানা" }
        return finalCurrent to avail.distinct()
    }

    private fun readLmkDirect(): LmkInfo {
        val minFreeRaw = readText(File(LMK_MINFREE_PATH))
        val pages = parseMinFreePages(minFreeRaw)
        val swap = readText(File(VM_SWAPPINESS_PATH)).toIntOrNull()
        val vfs = readText(File(VM_VFS_CACHE_PATH)).toIntOrNull()
        return LmkInfo(
            hasLegacyLmk = pages.size == 6,
            minFreePages = pages,
            swappiness = swap,
            vfsCachePressure = vfs
        )
    }

    private fun readLmkViaRoot(): LmkInfo {
        val script =
            "echo \"MF:\$(cat $LMK_MINFREE_PATH 2>/dev/null)\"; " +
                "echo \"SW:\$(cat $VM_SWAPPINESS_PATH 2>/dev/null)\"; " +
                "echo \"VF:\$(cat $VM_VFS_CACHE_PATH 2>/dev/null)\""
        val exec = runSuScript(script, timeoutSec = 6L)
        if (exec.exitCode != 0) return LmkInfo()
        val lines = exec.stdout.lines()
        val mf = lines.firstOrNull { it.startsWith("MF:") }?.removePrefix("MF:")?.trim().orEmpty()
        val sw = lines.firstOrNull { it.startsWith("SW:") }?.removePrefix("SW:")?.trim()?.toIntOrNull()
        val vf = lines.firstOrNull { it.startsWith("VF:") }?.removePrefix("VF:")?.trim()?.toIntOrNull()
        val pages = parseMinFreePages(mf)
        return LmkInfo(
            hasLegacyLmk = pages.size == 6,
            minFreePages = pages,
            swappiness = sw,
            vfsCachePressure = vf
        )
    }

    private fun parseMinFreePages(raw: String): List<Int> {
        if (raw.isBlank()) return emptyList()
        val parsed = raw.split(',').mapNotNull { it.trim().toIntOrNull() }.filter { it > 0 }
        return if (parsed.size == 6) parsed else emptyList()
    }

    private fun isSafeBlockQueuePath(path: String): Boolean {
        val match = Regex("^/sys/block/([a-zA-Z0-9-]+)/queue$").matchEntire(path) ?: return false
        return blockNameRegex.matches(match.groupValues[1])
    }

    private fun formatRootError(exec: ExecResult): String = when {
        exec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
        exec.stderr.isNotBlank() -> "প্রয়োগ ব্যর্থ: ${exec.stderr.lineSequence().firstOrNull().orEmpty().take(120)}"
        else -> "Root (su) অনুমতি পাওয়া যায়নি"
    }

    private fun readText(file: File): String {
        return runCatching {
            if (file.exists() && file.canRead()) file.readText().trim() else ""
        }.getOrDefault("")
    }

    private fun runSuScript(script: String, timeoutSec: Long): ExecResult {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", script).start()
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
        const val LMK_MINFREE_PATH = "/sys/module/lowmemorykiller/parameters/minfree"
        const val VM_SWAPPINESS_PATH = "/proc/sys/vm/swappiness"
        const val VM_VFS_CACHE_PATH = "/proc/sys/vm/vfs_cache_pressure"
        const val MAX_OUTPUT_BYTES = 16 * 1024
    }
}
