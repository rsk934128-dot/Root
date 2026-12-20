package com.example.data

import com.example.model.CpuClusterInfo
import com.example.model.CpuProfilePreset
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Reads real Linux cpufreq sysfs cluster metrics and applies strictly validated governor
 * and min/max frequency changes via root (`su`). Never fabricates values or passes
 * unvalidated user input to shell commands.
 */
class CpuControlRepository {

    private val policyDirRegex = Regex("^policy[0-9]+$")
    private val cpuDirRegex = Regex("^cpu[0-9]+$")
    private val governorRegex = Regex("^[a-zA-Z0-9_-]{2,32}$")
    private val freqKhzRegex = Regex("^[0-9]{4,9}$")

    data class ReadClustersResult(
        val clusters: List<CpuClusterInfo>,
        val errorMessage: String = ""
    )

    data class ApplyResult(
        val success: Boolean,
        val messageBn: String,
        val clusters: List<CpuClusterInfo> = emptyList()
    )

    suspend fun readClusters(allowRootFallback: Boolean = false): ReadClustersResult = withContext(Dispatchers.IO) {
        val directClusters = readClustersDirect()
        if (directClusters.isNotEmpty()) {
            return@withContext ReadClustersResult(clusters = directClusters)
        }

        if (allowRootFallback) {
            val rootClusters = readClustersViaRoot()
            if (rootClusters.isNotEmpty()) {
                return@withContext ReadClustersResult(clusters = rootClusters)
            }
        }

        ReadClustersResult(
            clusters = emptyList(),
            errorMessage = "এই ডিভাইসে cpufreq সিস্টেম ফাইল পড়া যায়নি। Root অনুমতি থাকলে আবার রিফ্রেশ করুন।"
        )
    }

    suspend fun applyProfile(
        currentClusters: List<CpuClusterInfo>,
        profile: CpuProfilePreset
    ): ApplyResult = withContext(Dispatchers.IO) {
        if (currentClusters.isEmpty()) {
            return@withContext ApplyResult(false, "কোনো CPU ক্লাস্টার পাওয়া যায়নি")
        }

        val commands = mutableListOf<String>()
        currentClusters.forEach { cluster ->
            if (!isValidClusterPath(cluster.basePath)) return@forEach

            val targetGov = pickGovernorForProfile(cluster.availableGovernors, profile)
            val (targetMin, targetMax) = pickFrequencyRangeForProfile(cluster, profile)

            appendSafeWriteCommands(commands, cluster, targetGov, targetMin, targetMax)
        }

        if (commands.isEmpty()) {
            return@withContext ApplyResult(false, "এই প্রোফাইলের জন্য উপযুক্ত CPU মান পাওয়া যায়নি")
        }

        val script = commands.joinToString("; ")
        val exec = runSuScript(script, timeoutSec = 12L)
        if (exec.exitCode != 0) {
            val reason = when {
                exec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
                exec.stderr.isNotBlank() -> exec.stderr.lineSequence().firstOrNull().orEmpty().take(120)
                else -> "Root (su) অনুমতি পাওয়া যায়নি"
            }
            return@withContext ApplyResult(
                success = false,
                messageBn = "প্রয়োগ ব্যর্থ: $reason",
                clusters = currentClusters
            )
        }

        val refreshed = readClusters(allowRootFallback = true).clusters.ifEmpty { currentClusters }
        ApplyResult(
            success = true,
            messageBn = "CPU প্রোফাইল '${profile.labelBn}' প্রয়োগ করা হয়েছে",
            clusters = refreshed
        )
    }

    suspend fun applyClusterSettings(
        cluster: CpuClusterInfo,
        governor: String,
        minFreqKhz: Long,
        maxFreqKhz: Long
    ): ApplyResult = withContext(Dispatchers.IO) {
        if (!isValidClusterPath(cluster.basePath)) {
            return@withContext ApplyResult(false, "অবৈধ CPU পাথ — বাতিল করা হয়েছে")
        }
        val govValid = governorRegex.matches(governor) &&
            (cluster.availableGovernors.isEmpty() || governor in cluster.availableGovernors)
        if (!govValid) {
            return@withContext ApplyResult(false, "অবৈধ গভর্নর নাম")
        }

        val safeMin = minFreqKhz.coerceIn(cluster.hwMinKhz, cluster.hwMaxKhz)
        val safeMax = maxFreqKhz.coerceIn(safeMin, cluster.hwMaxKhz)

        val minStr = safeMin.toString()
        val maxStr = safeMax.toString()
        if (!freqKhzRegex.matches(minStr) || !freqKhzRegex.matches(maxStr)) {
            return@withContext ApplyResult(false, "অবৈধ ফ্রিকোয়েন্সি মান")
        }

        val commands = mutableListOf<String>()
        appendSafeWriteCommands(commands, cluster, governor, safeMin, safeMax)
        val exec = runSuScript(commands.joinToString("; "), timeoutSec = 12L)
        if (exec.exitCode != 0) {
            val reason = when {
                exec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
                exec.stderr.isNotBlank() -> exec.stderr.lineSequence().firstOrNull().orEmpty().take(120)
                else -> "Root (su) অনুমতি পাওয়া যায়নি"
            }
            return@withContext ApplyResult(
                success = false,
                messageBn = "আপডেট ব্যর্থ: $reason"
            )
        }

        val refreshed = readClusters(allowRootFallback = true).clusters
        ApplyResult(
            success = true,
            messageBn = "${cluster.id} আপডেট হয়েছে: $governor (${safeMin / 1000}–${safeMax / 1000} MHz)",
            clusters = refreshed
        )
    }

    suspend fun resetToHardwareDefaults(currentClusters: List<CpuClusterInfo>): ApplyResult =
        applyProfile(currentClusters, CpuProfilePreset.BALANCED)

    private fun appendSafeWriteCommands(
        out: MutableList<String>,
        cluster: CpuClusterInfo,
        governor: String?,
        targetMinKhz: Long,
        targetMaxKhz: Long
    ) {
        val base = cluster.basePath
        val minVal = targetMinKhz.coerceIn(cluster.hwMinKhz, cluster.hwMaxKhz)
        val maxVal = targetMaxKhz.coerceIn(minVal, cluster.hwMaxKhz)

        // Ensure ordering so the kernel never rejects scaling_min_freq > scaling_max_freq
        if (maxVal < cluster.scalingMinKhz) {
            out += "echo $minVal > $base/scaling_min_freq"
            out += "echo $maxVal > $base/scaling_max_freq"
        } else {
            out += "echo $maxVal > $base/scaling_max_freq"
            out += "echo $minVal > $base/scaling_min_freq"
        }
        if (governor != null && governorRegex.matches(governor)) {
            out += "echo $governor > $base/scaling_governor"
        }
    }

    private fun pickGovernorForProfile(
        available: List<String>,
        profile: CpuProfilePreset
    ): String? {
        if (available.isEmpty()) return null
        val preference = when (profile) {
            CpuProfilePreset.BATTERY -> listOf(
                "powersave", "conservative", "schedutil", "interactive", "ondemand"
            )
            CpuProfilePreset.BALANCED -> listOf(
                "schedutil", "walt", "interactive", "ondemand", "conservative", "powersave"
            )
            CpuProfilePreset.PERFORMANCE -> listOf(
                "performance", "schedutil", "walt", "interactive", "ondemand"
            )
        }
        return preference.firstOrNull { it in available } ?: available.first()
    }

    private fun pickFrequencyRangeForProfile(
        cluster: CpuClusterInfo,
        profile: CpuProfilePreset
    ): Pair<Long, Long> {
        val freqs = cluster.availableFrequenciesKhz.sorted()
        val hwMin = cluster.hwMinKhz
        val hwMax = cluster.hwMaxKhz

        if (freqs.isEmpty()) {
            return when (profile) {
                CpuProfilePreset.BATTERY -> hwMin to (hwMin + ((hwMax - hwMin) * 0.65f).toLong())
                CpuProfilePreset.BALANCED -> hwMin to hwMax
                CpuProfilePreset.PERFORMANCE -> (hwMin + ((hwMax - hwMin) * 0.25f).toLong()) to hwMax
            }
        }

        return when (profile) {
            CpuProfilePreset.BATTERY -> {
                val capIndex = ((freqs.lastIndex) * 0.65f).toInt().coerceIn(0, freqs.lastIndex)
                freqs.first() to freqs[capIndex]
            }
            CpuProfilePreset.BALANCED -> freqs.first() to freqs.last()
            CpuProfilePreset.PERFORMANCE -> {
                val minIndex = ((freqs.lastIndex) * 0.25f).toInt().coerceIn(0, freqs.lastIndex)
                freqs[minIndex] to freqs.last()
            }
        }
    }

    private fun readClustersDirect(): List<CpuClusterInfo> {
        val policyRoot = File("/sys/devices/system/cpu/cpufreq")
        val policyDirs = runCatching {
            policyRoot.listFiles { f -> f.isDirectory && policyDirRegex.matches(f.name) }
                ?.sortedBy { it.name.removePrefix("policy").toIntOrNull() ?: 0 }
                .orEmpty()
        }.getOrDefault(emptyList())

        if (policyDirs.isNotEmpty()) {
            return policyDirs.mapNotNull { dir -> parseClusterFromDir(dir) }
        }

        // Legacy single/per-cpu cpufreq layout fallback
        val cpuRoot = File("/sys/devices/system/cpu")
        val cpuDirs = runCatching {
            cpuRoot.listFiles { f -> f.isDirectory && cpuDirRegex.matches(f.name) }
                ?.sortedBy { it.name.removePrefix("cpu").toIntOrNull() ?: 0 }
                .orEmpty()
        }.getOrDefault(emptyList())

        val seenGroups = mutableSetOf<String>()
        val legacyClusters = mutableListOf<CpuClusterInfo>()
        for (cpuDir in cpuDirs) {
            val freqDir = File(cpuDir, "cpufreq")
            if (!freqDir.exists() || !freqDir.isDirectory) continue
            val related = readFileText(File(freqDir, "related_cpus")).ifBlank { cpuDir.name.removePrefix("cpu") }
            if (!seenGroups.add(related)) continue
            parseClusterFromDir(freqDir, customId = "Cluster ${legacyClusters.size}")?.let {
                legacyClusters += it
            }
        }
        return legacyClusters
    }

    private fun parseClusterFromDir(dir: File, customId: String? = null): CpuClusterInfo? {
        val hwMin = readFileLong(File(dir, "cpuinfo_min_freq"))
        val hwMax = readFileLong(File(dir, "cpuinfo_max_freq"))
        val scalingMin = readFileLong(File(dir, "scaling_min_freq")).takeIf { it > 0 } ?: hwMin
        val scalingMax = readFileLong(File(dir, "scaling_max_freq")).takeIf { it > 0 } ?: hwMax
        val curFreq = readFileLong(File(dir, "scaling_cur_freq"))
            .takeIf { it > 0 } ?: readFileLong(File(dir, "cpuinfo_cur_freq"))
        val curGov = readFileText(File(dir, "scaling_governor"))

        if (hwMax <= 0L && curFreq <= 0L && curGov.isBlank()) return null

        val availGovs = readFileText(File(dir, "scaling_available_governors"))
            .split(Regex("\\s+"))
            .filter { governorRegex.matches(it) }
            .distinct()

        val availFreqs = readFileText(File(dir, "scaling_available_frequencies"))
            .split(Regex("\\s+"))
            .mapNotNull { it.toLongOrNull() }
            .filter { it > 0L }
            .distinct()
            .sorted()

        val cpusRaw = readFileText(File(dir, "affected_cpus"))
            .ifBlank { readFileText(File(dir, "related_cpus")) }
        val cpusLabel = if (cpusRaw.isNotBlank()) "Core ${cpusRaw.trim().replace(' ', ',')}" else dir.name

        val id = customId ?: dir.name.replaceFirstChar { it.uppercase() }
        val resolvedMin = if (hwMin > 0L) hwMin else (availFreqs.firstOrNull() ?: scalingMin)
        val resolvedMax = if (hwMax > 0L) hwMax else (availFreqs.lastOrNull() ?: scalingMax)

        return CpuClusterInfo(
            id = id,
            basePath = dir.absolutePath,
            cpusLabel = cpusLabel,
            currentFreqKhz = curFreq.coerceAtLeast(resolvedMin),
            scalingMinKhz = scalingMin.coerceIn(resolvedMin, resolvedMax.coerceAtLeast(resolvedMin)),
            scalingMaxKhz = scalingMax.coerceIn(resolvedMin, resolvedMax.coerceAtLeast(resolvedMin)),
            hwMinKhz = resolvedMin,
            hwMaxKhz = resolvedMax.coerceAtLeast(resolvedMin),
            currentGovernor = curGov.ifBlank { "অজানা" },
            availableGovernors = availGovs,
            availableFrequenciesKhz = availFreqs
        )
    }

    private fun readClustersViaRoot(): List<CpuClusterInfo> {
        val probeScript =
            "for d in /sys/devices/system/cpu/cpufreq/policy*; do " +
                "[ -d \"\$d\" ] || continue; " +
                "echo \"=== \$d\"; " +
                "echo \"CUR:\$(cat \$d/scaling_cur_freq 2>/dev/null)\"; " +
                "echo \"SMIN:\$(cat \$d/scaling_min_freq 2>/dev/null)\"; " +
                "echo \"SMAX:\$(cat \$d/scaling_max_freq 2>/dev/null)\"; " +
                "echo \"HMIN:\$(cat \$d/cpuinfo_min_freq 2>/dev/null)\"; " +
                "echo \"HMAX:\$(cat \$d/cpuinfo_max_freq 2>/dev/null)\"; " +
                "echo \"GOV:\$(cat \$d/scaling_governor 2>/dev/null)\"; " +
                "echo \"GOVS:\$(cat \$d/scaling_available_governors 2>/dev/null)\"; " +
                "echo \"FREQS:\$(cat \$d/scaling_available_frequencies 2>/dev/null)\"; " +
                "echo \"CPUS:\$(cat \$d/affected_cpus 2>/dev/null)\"; " +
                "done"
        val exec = runSuScript(probeScript, timeoutSec = 8L)
        if (exec.exitCode != 0 || exec.stdout.isBlank()) return emptyList()

        val blocks = exec.stdout.split("=== ").map { it.trim() }.filter { it.isNotEmpty() }
        return blocks.mapNotNull { block ->
            val lines = block.lines()
            val path = lines.firstOrNull()?.trim().orEmpty()
            if (!isValidClusterPath(path)) return@mapNotNull null

            val map = lines.drop(1).associate { line ->
                val idx = line.indexOf(':')
                if (idx > 0) line.substring(0, idx).trim() to line.substring(idx + 1).trim()
                else "" to ""
            }
            val hwMin = map["HMIN"]?.toLongOrNull() ?: 0L
            val hwMax = map["HMAX"]?.toLongOrNull() ?: 0L
            val cur = map["CUR"]?.toLongOrNull() ?: hwMin
            val sMin = map["SMIN"]?.toLongOrNull() ?: hwMin
            val sMax = map["SMAX"]?.toLongOrNull() ?: hwMax
            val gov = map["GOV"].orEmpty()
            if (hwMax <= 0L && cur <= 0L && gov.isBlank()) return@mapNotNull null

            val govs = map["GOVS"].orEmpty()
                .split(Regex("\\s+"))
                .filter { governorRegex.matches(it) }
                .distinct()
            val freqs = map["FREQS"].orEmpty()
                .split(Regex("\\s+"))
                .mapNotNull { it.toLongOrNull() }
                .filter { it > 0L }
                .distinct()
                .sorted()
            val cpusRaw = map["CPUS"].orEmpty()
            val cpusLabel = if (cpusRaw.isNotBlank()) "Core ${cpusRaw.replace(' ', ',')}" else path.substringAfterLast('/')
            val resolvedMin = if (hwMin > 0L) hwMin else (freqs.firstOrNull() ?: sMin)
            val resolvedMax = if (hwMax > 0L) hwMax else (freqs.lastOrNull() ?: sMax)

            CpuClusterInfo(
                id = path.substringAfterLast('/').replaceFirstChar { it.uppercase() },
                basePath = path,
                cpusLabel = cpusLabel,
                currentFreqKhz = cur.coerceAtLeast(resolvedMin),
                scalingMinKhz = sMin.coerceIn(resolvedMin, resolvedMax.coerceAtLeast(resolvedMin)),
                scalingMaxKhz = sMax.coerceIn(resolvedMin, resolvedMax.coerceAtLeast(resolvedMin)),
                hwMinKhz = resolvedMin,
                hwMaxKhz = resolvedMax.coerceAtLeast(resolvedMin),
                currentGovernor = gov.ifBlank { "অজানা" },
                availableGovernors = govs,
                availableFrequenciesKhz = freqs
            )
        }
    }

    private fun isValidClusterPath(path: String): Boolean {
        return path.matches(Regex("^/sys/devices/system/cpu/cpufreq/policy[0-9]+$")) ||
            path.matches(Regex("^/sys/devices/system/cpu/cpu[0-9]+/cpufreq$"))
    }

    private fun readFileText(file: File): String {
        return runCatching {
            if (file.exists() && file.canRead()) file.readText().trim() else ""
        }.getOrDefault("")
    }

    private fun readFileLong(file: File): Long = readFileText(file).toLongOrNull() ?: 0L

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
        const val MAX_OUTPUT_BYTES = 32 * 1024
    }
}
