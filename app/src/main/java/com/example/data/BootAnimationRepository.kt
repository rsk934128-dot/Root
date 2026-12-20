package com.example.data

import android.content.Context
import android.graphics.BitmapFactory
import android.net.Uri
import android.provider.OpenableColumns
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import com.example.model.BootAnimPart
import com.example.model.BootAnimSpec
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Validates, previews in memory (without extracting arbitrary paths), backs up, and installs
 * custom `bootanimation.zip` files via root (`su`) against strictly allowlisted target paths.
 */
class BootAnimationRepository(private val context: Context) {

    val allowedTargetPaths: List<String> = listOf(
        "/data/local/bootanimation.zip",
        "/system/media/bootanimation.zip",
        "/product/media/bootanimation.zip",
        "/system/product/media/bootanimation.zip",
        "/vendor/media/bootanimation.zip"
    )

    private val stageDir: File get() = File(context.filesDir, "bootanim_stage")
    private val stagedFile: File get() = File(stageDir, "bootanimation.zip")
    private val backupDir: File get() = File(context.filesDir, "bootanim_backup")
    private val backupFile: File get() = File(backupDir, "bootanimation.zip.bak")
    private val backupMetaFile: File get() = File(backupDir, "target_path.txt")

    data class ParseResult(
        val spec: BootAnimSpec?,
        val previewFrames: List<ImageBitmap>,
        val errorMessage: String = ""
    )

    data class InstallResult(
        val success: Boolean,
        val messageBn: String,
        val hasBackup: Boolean,
        val backupTargetPath: String
    )

    fun detectExistingTargets(): List<String> {
        return allowedTargetPaths.filter { path ->
            runCatching { File(path).exists() }.getOrDefault(false)
        }
    }

    fun hasBackup(): Boolean = backupFile.exists() && backupFile.length() > 0L

    fun getBackupTargetPath(): String {
        return runCatching {
            if (backupMetaFile.exists()) backupMetaFile.readText().trim() else ""
        }.getOrDefault("")
    }

    suspend fun stageAndInspectZip(uri: Uri): ParseResult = withContext(Dispatchers.IO) {
        val displayName = queryFileName(uri).ifBlank { "bootanimation.zip" }

        runCatching {
            stageDir.mkdirs()
            if (stagedFile.exists()) stagedFile.delete()

            val resolver = context.contentResolver
            var totalCopied = 0L
            resolver.openInputStream(uri)?.use { input ->
                stagedFile.outputStream().use { output ->
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        totalCopied += read
                        if (totalCopied > MAX_ZIP_SIZE_BYTES) {
                            throw IllegalArgumentException("ফাইলটি ১৫০ MB-এর চেয়ে বড়। ছোট bootanimation.zip নির্বাচন করুন।")
                        }
                        output.write(buffer, 0, read)
                    }
                }
            } ?: throw IllegalStateException("নির্বাচিত ফাইলটি পড়া যায়নি")

            if (totalCopied < 64L) {
                throw IllegalArgumentException("ফাইলটি খালি বা বৈধ ZIP নয়")
            }

            parseStagedZip(displayName, stagedFile)
        }.getOrElse { err ->
            ParseResult(
                spec = null,
                previewFrames = emptyList(),
                errorMessage = err.message ?: "bootanimation.zip পড়া যায়নি"
            )
        }
    }

    private fun parseStagedZip(displayName: String, zipPath: File): ParseResult {
        ZipFile(zipPath).use { zip ->
            val allEntries = zip.entries().toList().filter { !it.isDirectory }
            val descEntry = allEntries.firstOrNull { entry ->
                entry.name.trimStart('/', '.').equals("desc.txt", ignoreCase = true)
            } ?: return ParseResult(
                spec = BootAnimSpec(
                    fileName = displayName,
                    stagedPath = zipPath.absolutePath,
                    fileSizeBytes = zipPath.length(),
                    width = 0,
                    height = 0,
                    fps = 0,
                    parts = emptyList(),
                    totalFrames = 0,
                    hasCompressedEntries = false,
                    isValid = false,
                    validationNoteBn = "desc.txt পাওয়া যায়নি — এটি বৈধ Android bootanimation.zip নয়।"
                ),
                previewFrames = emptyList(),
                errorMessage = "desc.txt পাওয়া যায়নি"
            )

            val hasCompressed = allEntries.any { it.method != ZipEntry.STORED }
            val descText = readZipTextBounded(zip, descEntry, maxBytes = 16 * 1024)
            val lines = descText.lineSequence()
                .map { it.trim() }
                .filter { it.isNotEmpty() && !it.startsWith("#") }
                .toList()

            val headerTokens = lines.firstOrNull()?.split(Regex("\\s+")).orEmpty()
            val width = headerTokens.getOrNull(0)?.toIntOrNull() ?: 0
            val height = headerTokens.getOrNull(1)?.toIntOrNull() ?: 0
            val fps = headerTokens.getOrNull(2)?.toIntOrNull() ?: 0

            if (width <= 0 || height <= 0 || fps <= 0) {
                return ParseResult(
                    spec = BootAnimSpec(
                        fileName = displayName,
                        stagedPath = zipPath.absolutePath,
                        fileSizeBytes = zipPath.length(),
                        width = width,
                        height = height,
                        fps = fps,
                        parts = emptyList(),
                        totalFrames = 0,
                        hasCompressedEntries = hasCompressed,
                        isValid = false,
                        validationNoteBn = "desc.txt হেডার অবৈধ (উদাহরণ: 1080 1920 30)।"
                    ),
                    previewFrames = emptyList(),
                    errorMessage = "desc.txt হেডার অবৈধ"
                )
            }

            val parsedParts = mutableListOf<BootAnimPart>()
            val imageExtensions = setOf("png", "jpg", "jpeg", "webp")

            for (line in lines.drop(1)) {
                val parts = line.split(Regex("\\s+"))
                if (parts.size < 4) continue
                val typeChar = parts[0].lowercase().firstOrNull() ?: continue
                if (typeChar != 'p' && typeChar != 'c') continue
                val count = parts[1].toIntOrNull() ?: 0
                val pause = parts[2].toIntOrNull() ?: 0
                val folder = parts[3].trim('/', ' ')
                if (folder.isEmpty() || folder.contains("..")) continue

                val frameNames = allEntries
                    .asSequence()
                    .filter { entry ->
                        val norm = entry.name.trimStart('/')
                        val parent = norm.substringBefore('/', "")
                        val ext = norm.substringAfterLast('.', "").lowercase()
                        parent.equals(folder, ignoreCase = true) && ext in imageExtensions
                    }
                    .map { it.name }
                    .sorted()
                    .toList()

                if (frameNames.isNotEmpty()) {
                    parsedParts += BootAnimPart(
                        type = typeChar,
                        count = count,
                        pauseFrames = pause,
                        folderName = folder,
                        frameEntries = frameNames
                    )
                }
            }

            val allFrames = parsedParts.flatMap { it.frameEntries }
            val totalFrames = allFrames.size
            val isValid = totalFrames > 0

            val previewFrames = if (isValid) {
                decodeSampledPreviewFrames(zip, allFrames, maxFrames = MAX_PREVIEW_FRAMES)
            } else {
                emptyList()
            }

            val note = when {
                !isValid -> "desc.txt-এ উল্লেখিত ফোল্ডারে কোনো PNG/JPG ফ্রেম পাওয়া যায়নি।"
                hasCompressed -> "বৈধ অ্যানিমেশন, তবে কিছু এন্ট্রি Compressed (DEFLATE)। কিছু ফোনে Store (Uncompressed) ZIP প্রয়োজন হতে পারে।"
                else -> "বৈধ Android bootanimation.zip (Uncompressed STORE ফরম্যাট)।"
            }

            return ParseResult(
                spec = BootAnimSpec(
                    fileName = displayName,
                    stagedPath = zipPath.absolutePath,
                    fileSizeBytes = zipPath.length(),
                    width = width,
                    height = height,
                    fps = fps,
                    parts = parsedParts,
                    totalFrames = totalFrames,
                    hasCompressedEntries = hasCompressed,
                    isValid = isValid,
                    validationNoteBn = note
                ),
                previewFrames = previewFrames
            )
        }
    }

    private fun decodeSampledPreviewFrames(
        zip: ZipFile,
        frameEntryNames: List<String>,
        maxFrames: Int
    ): List<ImageBitmap> {
        val step = if (frameEntryNames.size <= maxFrames) 1 else (frameEntryNames.size / maxFrames).coerceAtLeast(1)
        val picked = frameEntryNames.filterIndexed { index, _ -> index % step == 0 }.take(maxFrames)
        val decoded = mutableListOf<ImageBitmap>()

        for (name in picked) {
            val entry = zip.getEntry(name) ?: continue
            if (entry.size > MAX_SINGLE_FRAME_BYTES) continue
            runCatching {
                val bytes = readZipBytesBounded(zip, entry, MAX_SINGLE_FRAME_BYTES.toInt())
                val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size, boundsOpts)
                val maxDim = maxOf(boundsOpts.outWidth, boundsOpts.outHeight).coerceAtLeast(1)
                var sample = 1
                while (maxDim / sample > PREVIEW_MAX_DIM_PX) {
                    sample *= 2
                }
                val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sample }
                val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                if (bmp != null) {
                    decoded += bmp.asImageBitmap()
                }
            }
        }
        return decoded
    }

    suspend fun installStagedZip(targetPath: String): InstallResult = withContext(Dispatchers.IO) {
        if (targetPath !in allowedTargetPaths) {
            return@withContext InstallResult(
                success = false,
                messageBn = "অবৈধ ইনস্টল পাথ — নিরাপত্তা কারণে বাতিল করা হয়েছে",
                hasBackup = hasBackup(),
                backupTargetPath = getBackupTargetPath()
            )
        }
        if (!stagedFile.exists() || stagedFile.length() <= 0L) {
            return@withContext InstallResult(
                success = false,
                messageBn = "আগে একটি বৈধ bootanimation.zip নির্বাচন করুন",
                hasBackup = hasBackup(),
                backupTargetPath = getBackupTargetPath()
            )
        }

        backupDir.mkdirs()
        val stagedPath = stagedFile.absolutePath
        val backupPath = backupFile.absolutePath
        val parentDir = File(targetPath).parent ?: "/data/local"

        val mountCmd = when {
            targetPath.startsWith("/system/product") ->
                "mount -o rw,remount /product 2>/dev/null || mount -o rw,remount /system 2>/dev/null || true"
            targetPath.startsWith("/product") ->
                "mount -o rw,remount /product 2>/dev/null || true"
            targetPath.startsWith("/system") ->
                "mount -o rw,remount /system 2>/dev/null || mount -o rw,remount / 2>/dev/null || true"
            targetPath.startsWith("/vendor") ->
                "mount -o rw,remount /vendor 2>/dev/null || true"
            else -> "true"
        }

        // Only backup if a target file currently exists
        val script = buildString {
            append(mountCmd).append("; ")
            append("mkdir -p '").append(parentDir).append("'; ")
            append("if [ -f '").append(targetPath).append("' ]; then ")
            append("cp -f '").append(targetPath).append("' '").append(backupPath).append("' && chmod 600 '").append(backupPath).append("'; ")
            append("fi; ")
            append("cp -f '").append(stagedPath).append("' '").append(targetPath).append("' && ")
            append("chmod 644 '").append(targetPath).append("' && ")
            append("chown 0:0 '").append(targetPath).append("' 2>/dev/null || true; ")
            append("restorecon '").append(targetPath).append("' 2>/dev/null || true; ")
            append("ls -l '").append(targetPath).append("'")
        }

        val exec = runSuScript(script, timeoutSec = 20L)
        if (exec.exitCode != 0) {
            val err = (exec.stderr + " " + exec.stdout).trim()
            val msg = when {
                exec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
                err.contains("Read-only", ignoreCase = true) ->
                    "এই পার্টিশনটি Read-only (dm-verity)। /data/local/bootanimation.zip চেষ্টা করুন অথবা Magisk মডিউল ব্যবহার করুন।"
                err.isNotBlank() -> "ইনস্টল ব্যর্থ: ${err.lineSequence().firstOrNull().orEmpty().take(120)}"
                else -> "Root (su) অনুমতি পাওয়া যায়নি"
            }
            return@withContext InstallResult(
                success = false,
                messageBn = msg,
                hasBackup = hasBackup(),
                backupTargetPath = getBackupTargetPath()
            )
        }

        // Persist the target path only if we actually backed up an existing file
        if (hasBackup()) {
            runCatching { backupMetaFile.writeText(targetPath) }
        }

        InstallResult(
            success = true,
            messageBn = "সফলভাবে ইনস্টল হয়েছে: $targetPath (রিস্টার্ট করে দেখুন)",
            hasBackup = hasBackup(),
            backupTargetPath = getBackupTargetPath()
        )
    }

    suspend fun restoreBackup(): InstallResult = withContext(Dispatchers.IO) {
        if (!hasBackup()) {
            return@withContext InstallResult(
                success = false,
                messageBn = "কোনো পুরাতন ব্যাকআপ পাওয়া যায়নি",
                hasBackup = false,
                backupTargetPath = ""
            )
        }
        val targetPath = getBackupTargetPath().takeIf { it in allowedTargetPaths }
            ?: "/data/local/bootanimation.zip"
        val backupPath = backupFile.absolutePath

        val mountCmd = when {
            targetPath.startsWith("/product") || targetPath.startsWith("/system/product") ->
                "mount -o rw,remount /product 2>/dev/null || mount -o rw,remount /system 2>/dev/null || true"
            targetPath.startsWith("/system") ->
                "mount -o rw,remount /system 2>/dev/null || mount -o rw,remount / 2>/dev/null || true"
            targetPath.startsWith("/vendor") ->
                "mount -o rw,remount /vendor 2>/dev/null || true"
            else -> "true"
        }

        val script = "$mountCmd; cp -f '$backupPath' '$targetPath' && chmod 644 '$targetPath' && (restorecon '$targetPath' 2>/dev/null || true)"
        val exec = runSuScript(script, timeoutSec = 18L)
        if (exec.exitCode != 0) {
            val err = (exec.stderr + " " + exec.stdout).trim()
            return@withContext InstallResult(
                success = false,
                messageBn = when {
                    exec.timedOut -> "Root অনুমতি পপআপের সময় শেষ হয়েছে"
                    err.isNotBlank() -> "রিস্টোর ব্যর্থ: ${err.lineSequence().firstOrNull().orEmpty().take(120)}"
                    else -> "Root (su) অনুমতি পাওয়া যায়নি"
                },
                hasBackup = hasBackup(),
                backupTargetPath = getBackupTargetPath()
            )
        }

        InstallResult(
            success = true,
            messageBn = "আসল বুট অ্যানিমেশন রিস্টোর হয়েছে: $targetPath",
            hasBackup = hasBackup(),
            backupTargetPath = getBackupTargetPath()
        )
    }

    private fun queryFileName(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0).orEmpty() else ""
                }.orEmpty()
        }.getOrDefault("")
    }

    private fun readZipTextBounded(zip: ZipFile, entry: ZipEntry, maxBytes: Int): String {
        return readZipBytesBounded(zip, entry, maxBytes).toString(Charsets.UTF_8)
    }

    private fun readZipBytesBounded(zip: ZipFile, entry: ZipEntry, maxBytes: Int): ByteArray {
        val out = ByteArrayOutputStream()
        zip.getInputStream(entry).use { input ->
            val buf = ByteArray(4096)
            var total = 0
            while (total < maxBytes) {
                val read = input.read(buf, 0, minOf(buf.size, maxBytes - total))
                if (read <= 0) break
                out.write(buf, 0, read)
                total += read
            }
        }
        return out.toByteArray()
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

    private companion object {
        const val MAX_ZIP_SIZE_BYTES = 150L * 1024L * 1024L
        const val MAX_SINGLE_FRAME_BYTES = 4L * 1024L * 1024L
        const val MAX_PREVIEW_FRAMES = 40
        const val PREVIEW_MAX_DIM_PX = 480
        const val MAX_LOG_BYTES = 16 * 1024
    }
}
