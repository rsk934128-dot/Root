package com.example.data

import android.content.Context
import com.example.model.HostsBlocklistSource
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Manages system-wide ad/tracker blocking via `/system/etc/hosts` (linked from `/etc/hosts`)
 * using root (`su`). Validates every hostname strictly, preserves a pristine backup of the
 * stock hosts file, supports offline starter rules + optional HTTPS StevenBlack hosts fetch,
 * and honestly reports read-only partition constraints (recommending Magisk Systemless Hosts).
 */
class HostsBlockerRepository(private val context: Context) {

    private val fqdnRegex = Regex(
        "^[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?(\\.[a-zA-Z0-9]([a-zA-Z0-9-]{0,61}[a-zA-Z0-9])?)+$"
    )
    private val reservedHosts = setOf(
        "localhost",
        "localhost.localdomain",
        "ip6-localhost",
        "ip6-loopback",
        "broadcasthost",
        "local"
    )

    private val stageDir: File get() = File(context.filesDir, "hosts_stage")
    private val stagedHostsFile: File get() = File(stageDir, "hosts")
    private val backupDir: File get() = File(context.filesDir, "hosts_backup")
    private val backupHostsFile: File get() = File(backupDir, "hosts.orig")
    private val cacheDir: File get() = File(context.filesDir, "hosts_cache")
    private val remoteCacheFile: File get() = File(cacheDir, "stevenblack_domains.txt")
    private val rulesDir: File get() = File(context.filesDir, "hosts_rules")
    private val customBlockFile: File get() = File(rulesDir, "custom_block.txt")
    private val whitelistFile: File get() = File(rulesDir, "whitelist.txt")

    // Conservative built-in starter domains for immediate offline ad/tracker blocking
    private val builtInStarterDomains: List<String> = listOf(
        "googleadservices.com",
        "pagead2.googlesyndication.com",
        "adservice.google.com",
        "ads.google.com",
        "doubleclick.net",
        "ad.doubleclick.net",
        "static.doubleclick.net",
        "securepubads.g.doubleclick.net",
        "stats.g.doubleclick.net",
        "google-analytics.com",
        "analytics.google.com",
        "app-measurement.com",
        "crashlyticsreports-pa.googleapis.com",
        "ads.facebook.com",
        "an.facebook.com",
        "pixel.facebook.com",
        "ads.yahoo.com",
        "analytics.yahoo.com",
        "ads.twitter.com",
        "analytics.twitter.com",
        "ads.tiktok.com",
        "analytics.tiktok.com",
        "ads.unity3d.com",
        "unityads.unity3d.com",
        "ads.mopub.com",
        "ads.applovin.com",
        "ms.applovin.com",
        "rt.applovin.com",
        "events.appsflyer.com",
        "conversions.appsflyer.com",
        "api.adjust.com",
        "app.adjust.com",
        "ads.inmobi.com",
        "telemetry.sdk.inmobi.com",
        "api.branch.io",
        "ads.vungle.com",
        "api.vungle.com",
        "ads.ironsrc.com",
        "outcome-ssp.supersonicads.com",
        "ad.xiaomi.com",
        "tracking.miui.com",
        "data.mistat.xiaomi.com",
        "metrics.data.hicloud.com",
        "logservice.hicloud.com",
        "ads.samsung.com",
        "samsungads.com",
        "metrics.icloud.com",
        "ads-api.snapchat.com",
        "tr.snapchat.com",
        "scorecardresearch.com",
        "sb.scorecardresearch.com",
        "taboola.com",
        "trc.taboola.com",
        "outbrain.com",
        "widgets.outbrain.com",
        "criteo.com",
        "static.criteo.net",
        "popads.net",
        "serve.popads.net",
        "adnxs.com",
        "ib.adnxs.com",
        "rubiconproject.com",
        "pubmatic.com",
        "openx.net",
        "casalemedia.com",
        "chartboost.com",
        "live.chartboost.com"
    )

    data class InspectResult(
        val isEnabled: Boolean,
        val activeBlockedCount: Int,
        val fileSizeBytes: Long,
        val targetPath: String,
        val hasBackup: Boolean,
        val cachedRemoteCount: Int,
        val remoteUpdatedAtMs: Long,
        val customBlockDomains: List<String>,
        val whitelistDomains: List<String>,
        val noteBn: String = ""
    )

    data class FetchResult(
        val success: Boolean,
        val domainCount: Int,
        val updatedAtMs: Long,
        val messageBn: String
    )

    data class ApplyResult(
        val success: Boolean,
        val messageBn: String,
        val inspect: InspectResult
    )

    fun resolveTargetPath(): String {
        val systemHosts = File("/system/etc/hosts")
        return if (systemHosts.exists()) "/system/etc/hosts" else "/etc/hosts"
    }

    suspend fun inspectCurrentHosts(): InspectResult = withContext(Dispatchers.IO) {
        val targetPath = resolveTargetPath()
        val targetFile = File(targetPath)
        var isEnabled = false
        var blockedCount = 0
        var sizeBytes = 0L
        var note = ""

        runCatching {
            if (targetFile.exists() && targetFile.canRead()) {
                sizeBytes = targetFile.length()
                targetFile.useLines { lines ->
                    for (raw in lines) {
                        val line = raw.trim()
                        if (line.contains(ROOTDESK_MARKER)) {
                            isEnabled = true
                        }
                        if (line.startsWith("0.0.0.0 ") || line.startsWith("127.0.0.1 ")) {
                            val host = line.substringAfter(' ').substringBefore('#').trim().lowercase()
                            if (host.isNotEmpty() && host !in reservedHosts) {
                                blockedCount++
                            }
                        }
                    }
                }
            } else {
                note = "/etc/hosts সরাসরি পড়া যায়নি — Root প্রয়োগ করলে যাচাই হবে।"
            }
        }.onFailure {
            note = "hosts ফাইল পড়তে সমস্যা হয়েছে"
        }

        val cachedDomains = readDomainListFile(remoteCacheFile)
        val remoteTime = if (remoteCacheFile.exists()) remoteCacheFile.lastModified() else 0L

        InspectResult(
            isEnabled = isEnabled,
            activeBlockedCount = blockedCount,
            fileSizeBytes = sizeBytes,
            targetPath = targetPath,
            hasBackup = backupHostsFile.exists() && backupHostsFile.length() > 0L,
            cachedRemoteCount = cachedDomains.size,
            remoteUpdatedAtMs = remoteTime,
            customBlockDomains = readDomainListFile(customBlockFile),
            whitelistDomains = readDomainListFile(whitelistFile),
            noteBn = note
        )
    }

    fun isValidDomain(raw: String): Boolean {
        val normalized = raw.trim().lowercase()
        return normalized.length <= 253 &&
            normalized !in reservedHosts &&
            fqdnRegex.matches(normalized)
    }

    suspend fun addCustomBlockDomain(raw: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val domain = raw.trim().lowercase()
        if (!isValidDomain(domain)) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক ডোমেইন নাম দিন (যেমন: ads.example.com)"))
        }
        val next = (readDomainListFile(customBlockFile) + domain).distinct().sorted()
        writeDomainListFile(customBlockFile, next)
        Result.success(next)
    }

    suspend fun removeCustomBlockDomain(domain: String): List<String> = withContext(Dispatchers.IO) {
        val next = readDomainListFile(customBlockFile).filterNot { it == domain.trim().lowercase() }
        writeDomainListFile(customBlockFile, next)
        next
    }

    suspend fun addWhitelistDomain(raw: String): Result<List<String>> = withContext(Dispatchers.IO) {
        val domain = raw.trim().lowercase()
        if (!isValidDomain(domain)) {
            return@withContext Result.failure(IllegalArgumentException("সঠিক ডোমেইন নাম দিন (যেমন: example.com)"))
        }
        val next = (readDomainListFile(whitelistFile) + domain).distinct().sorted()
        writeDomainListFile(whitelistFile, next)
        Result.success(next)
    }

    suspend fun removeWhitelistDomain(domain: String): List<String> = withContext(Dispatchers.IO) {
        val next = readDomainListFile(whitelistFile).filterNot { it == domain.trim().lowercase() }
        writeDomainListFile(whitelistFile, next)
        next
    }

    suspend fun fetchRemoteBlocklist(source: HostsBlocklistSource): FetchResult = withContext(Dispatchers.IO) {
        val urlStr = source.url ?: return@withContext FetchResult(
            success = false,
            domainCount = 0,
            updatedAtMs = 0L,
            messageBn = "বিল্ট-ইন লিস্টের জন্য ডাউনলোড প্রয়োজন নেই"
        )
        runCatching {
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("User-Agent", "RootDesk-Android")
            }
            try {
                val code = conn.responseCode
                if (code !in 200..299) {
                    throw IllegalStateException("সার্ভার ত্রুটি (HTTP $code)")
                }
                val parsed = linkedSetOf<String>()
                var bytesRead = 0L
                conn.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                    while (bytesRead < MAX_REMOTE_BYTES) {
                        val line = reader.readLine() ?: break
                        bytesRead += line.length + 1
                        val trimmed = line.trim()
                        if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                        if (trimmed.startsWith("0.0.0.0 ") || trimmed.startsWith("127.0.0.1 ")) {
                            val parts = trimmed.split(Regex("\\s+"))
                            val host = parts.getOrNull(1)?.substringBefore('#')?.trim()?.lowercase().orEmpty()
                            if (host.isNotEmpty() && host !in reservedHosts && fqdnRegex.matches(host)) {
                                parsed += host
                            }
                        }
                    }
                }
                if (parsed.isEmpty()) {
                    throw IllegalStateException("কোনো বৈধ ব্লক ডোমেইন পাওয়া যায়নি")
                }
                cacheDir.mkdirs()
                remoteCacheFile.writeText(parsed.joinToString("\n"))
                FetchResult(
                    success = true,
                    domainCount = parsed.size,
                    updatedAtMs = remoteCacheFile.lastModified(),
                    messageBn = "${parsed.size}টি অ্যাড/ট্র্যাকার ডোমেইন ডাউনলোড হয়েছে"
                )
            } finally {
                conn.disconnect()
            }
        }.getOrElse { err ->
            FetchResult(
                success = false,
                domainCount = readDomainListFile(remoteCacheFile).size,
                updatedAtMs = if (remoteCacheFile.exists()) remoteCacheFile.lastModified() else 0L,
                messageBn = "লিস্ট আপডেট ব্যর্থ: ${err.message?.take(100) ?: "ইন্টারনেট সংযোগ যাচাই করুন"}"
            )
        }
    }

    suspend fun applyBlocklist(source: HostsBlocklistSource): ApplyResult = withContext(Dispatchers.IO) {
        val customBlocks = readDomainListFile(customBlockFile)
        val whitelist = readDomainListFile(whitelistFile).toSet()
        val remoteCached = readDomainListFile(remoteCacheFile)

        val baseDomains = when (source) {
            HostsBlocklistSource.BUILT_IN -> builtInStarterDomains
            HostsBlocklistSource.STEVEN_BLACK -> {
                if (remoteCached.isNotEmpty()) remoteCached else builtInStarterDomains
            }
        }

        val finalDomains = (baseDomains + customBlocks)
            .map { it.trim().lowercase() }
            .filter { it !in whitelist && it !in reservedHosts && fqdnRegex.matches(it) }
            .distinct()
            .sorted()

        stageDir.mkdirs()
        backupDir.mkdirs()

        val hostsContent = buildString {
            appendLine(ROOTDESK_MARKER)
            appendLine("# Source: ${source.labelBn}")
            appendLine("# Blocked domains: ${finalDomains.size}")
            appendLine("127.0.0.1 localhost")
            appendLine("::1 ip6-localhost")
            appendLine()
            for (domain in finalDomains) {
                append("0.0.0.0 ").appendLine(domain)
            }
        }
        stagedHostsFile.writeText(hostsContent)

        val targetPath = resolveTargetPath()
        val stagedPath = stagedHostsFile.absolutePath
        val backupPath = backupHostsFile.absolutePath

        val script = buildString {
            // Backup stock hosts file only if backup does not exist OR live file isn't managed by RootDesk yet
            append("if [ ! -f '").append(backupPath).append("' ] || ! grep -q '").append(ROOTDESK_MARKER).append("' '").append(targetPath).append("' 2>/dev/null; then ")
            append("if [ -f '").append(targetPath).append("' ]; then cp -f '").append(targetPath).append("' '").append(backupPath).append("' && chmod 600 '").append(backupPath).append("'; fi; ")
            append("fi; ")
            append("mount -o rw,remount /system 2>/dev/null || mount -o rw,remount / 2>/dev/null || true; ")
            append("cp -f '").append(stagedPath).append("' '").append(targetPath).append("' && ")
            append("chmod 644 '").append(targetPath).append("' && ")
            append("chown 0:0 '").append(targetPath).append("' 2>/dev/null || true; ")
            append("restorecon '").append(targetPath).append("' 2>/dev/null || true")
        }

        val exec = runSuScript(script, timeoutSec = 18L)
        val after = inspectCurrentHosts()

        if (exec.exitCode != 0) {
            val err = (exec.stderr + " " + exec.stdout).trim()
            val msg = when {
                exec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
                err.contains("Read-only", ignoreCase = true) ->
                    "/system/etc/hosts পার্টিশনটি Read-only! Magisk সেটিংস থেকে 'Systemless hosts' চালু করে রিস্টার্ট করুন।"
                err.isNotBlank() ->
                    "প্রয়োগ ব্যর্থ: ${err.lineSequence().firstOrNull().orEmpty().take(120)}"
                else -> "Root (su) অনুমতি পাওয়া যায়নি"
            }
            return@withContext ApplyResult(success = false, messageBn = msg, inspect = after)
        }

        ApplyResult(
            success = true,
            messageBn = "সফল! ${after.activeBlockedCount.takeIf { it > 0 } ?: finalDomains.size}টি ডোমেইন সিস্টেম-ওয়াইড ব্লক করা হয়েছে",
            inspect = after
        )
    }

    suspend fun disableAndRestoreHosts(): ApplyResult = withContext(Dispatchers.IO) {
        stageDir.mkdirs()
        val targetPath = resolveTargetPath()
        val backupPath = backupHostsFile.absolutePath

        val restoreSource = if (backupHostsFile.exists() && backupHostsFile.length() > 0L) {
            backupPath
        } else {
            val stockFile = File(stageDir, "hosts.stock")
            stockFile.writeText("127.0.0.1 localhost\n::1 ip6-localhost\n")
            stockFile.absolutePath
        }

        val script =
            "mount -o rw,remount /system 2>/dev/null || mount -o rw,remount / 2>/dev/null || true; " +
                "cp -f '$restoreSource' '$targetPath' && chmod 644 '$targetPath' && " +
                "(chown 0:0 '$targetPath' 2>/dev/null || true) && " +
                "(restorecon '$targetPath' 2>/dev/null || true)"

        val exec = runSuScript(script, timeoutSec = 16L)
        val after = inspectCurrentHosts()

        if (exec.exitCode != 0) {
            val err = (exec.stderr + " " + exec.stdout).trim()
            val msg = when {
                exec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
                err.contains("Read-only", ignoreCase = true) ->
                    "/system/etc/hosts পার্টিশনটি Read-only! Magisk 'Systemless hosts' যাচাই করুন।"
                err.isNotBlank() ->
                    "রিস্টোর ব্যর্থ: ${err.lineSequence().firstOrNull().orEmpty().take(120)}"
                else -> "Root (su) অনুমতি পাওয়া যায়নি"
            }
            return@withContext ApplyResult(success = false, messageBn = msg, inspect = after)
        }

        ApplyResult(
            success = true,
            messageBn = "অ্যাড-ব্লকার বন্ধ হয়েছে এবং ডিফল্ট /etc/hosts রিস্টোর করা হয়েছে",
            inspect = after
        )
    }

    private fun readDomainListFile(file: File): List<String> {
        return runCatching {
            if (!file.exists()) return emptyList()
            file.readLines()
                .map { it.trim().lowercase() }
                .filter { it.isNotEmpty() && fqdnRegex.matches(it) && it !in reservedHosts }
                .distinct()
        }.getOrDefault(emptyList())
    }

    private fun writeDomainListFile(file: File, domains: List<String>) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(domains.joinToString("\n"))
        }
    }

    private fun runSuScript(script: String, timeoutSec: Long): ExecResult {
        var process: Process? = null
        return try {
            process = ProcessBuilder("su", "-c", script).start()
            val p = process
            var stdout = ""
            var stderr = ""
            val outThread = Thread {
                stdout = readStreamBounded(p.inputStream, MAX_LOG_BYTES)
            }.apply {
                isDaemon = true
                start()
            }
            val errThread = Thread {
                stderr = readStreamBounded(p.errorStream, MAX_LOG_BYTES)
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

    companion object {
        const val ROOTDESK_MARKER = "# RootDesk Hosts Ad-Blocker"
        private const val MAX_REMOTE_BYTES = 8L * 1024L * 1024L
        private const val MAX_LOG_BYTES = 16 * 1024
    }
}
