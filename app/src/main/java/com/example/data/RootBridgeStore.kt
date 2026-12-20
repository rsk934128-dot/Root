package com.example.data

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.example.model.AppAuthStatus
import com.example.model.AuthorizedBridgeApp
import com.example.model.BridgeAuditEntry
import com.example.model.BridgeScope
import com.example.model.CallPerformanceMode
import com.example.model.RootBridgeUiState
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject

/**
 * Thread-safe, persistent store and execution broker backing RootDesk's exported IPC Bridge
 * (`RootDeskBridgeProvider`). Enforces default-deny per-app authorization, granular scopes,
 * caller-UID verification, audit logging, and strict bounds on command execution.
 */
object RootBridgeStore {

    private val lock = Any()
    private val auditSeq = AtomicLong(System.currentTimeMillis())

    @Volatile
    private var initialized = false

    private lateinit var configFile: File
    private lateinit var authorityValue: String

    private val _state = MutableStateFlow(RootBridgeUiState())
    val state: StateFlow<RootBridgeUiState> = _state.asStateFlow()

    val readOnlyAllowlist: Map<String, Array<String>> = mapOf(
        "id" to arrayOf("id"),
        "uname" to arrayOf("uname", "-a"),
        "getenforce" to arrayOf("getenforce"),
        "df" to arrayOf("df", "-h"),
        "uptime" to arrayOf("uptime"),
        "battery" to arrayOf("dumpsys", "battery")
    )

    fun ensureInitialized(context: Context) {
        if (initialized) return
        synchronized(lock) {
            if (initialized) return
            val appCtx = context.applicationContext
            val dir = File(appCtx.filesDir, "root_bridge").apply { mkdirs() }
            configFile = File(dir, "bridge_config.json")
            authorityValue = "${appCtx.packageName}.bridge"
            val loaded = readConfigLocked()
            _state.value = loaded.copy(authority = authorityValue)
            initialized = true
        }
    }

    fun getAuthority(context: Context): String {
        ensureInitialized(context)
        return authorityValue
    }

    fun setBridgeEnabled(context: Context, enabled: Boolean) {
        ensureInitialized(context)
        synchronized(lock) {
            val next = _state.value.copy(bridgeEnabled = enabled)
            _state.value = next
            saveConfigLocked(next)
            appendAuditLocked(
                packageName = context.packageName,
                method = "master_switch",
                detail = if (enabled) "API ব্রিজ চালু হয়েছে" else "API ব্রিজ বন্ধ হয়েছে",
                allowed = true
            )
        }
    }

    fun setCallPerformanceProfile(
        context: Context,
        enabled: Boolean,
        mode: CallPerformanceMode,
        actorPackage: String = context.packageName
    ) {
        ensureInitialized(context)
        synchronized(lock) {
            val next = _state.value.copy(
                callBoostEnabled = enabled,
                callPerformanceMode = mode
            )
            _state.value = next
            saveConfigLocked(next)
            appendAuditLocked(
                packageName = actorPackage,
                method = "call_perf_profile",
                detail = if (enabled) "${mode.labelBn} চালু" else "কল বুস্ট বন্ধ",
                allowed = true
            )
        }
    }

    fun recordAccessRequest(
        context: Context,
        callingPackage: String,
        requestedScopes: Set<BridgeScope>
    ): AuthorizedBridgeApp {
        ensureInitialized(context)
        val label = resolveAppLabel(context, callingPackage)
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val current = _state.value.apps.toMutableList()
            val existingIdx = current.indexOfFirst { it.packageName == callingPackage }
            val updated = if (existingIdx >= 0) {
                val ex = current[existingIdx]
                ex.copy(
                    appLabel = label,
                    lastRequestMs = now,
                    requestCount = ex.requestCount + 1
                ).also { current[existingIdx] = it }
            } else {
                AuthorizedBridgeApp(
                    packageName = callingPackage,
                    appLabel = label,
                    status = AppAuthStatus.PENDING,
                    scopes = requestedScopes.ifEmpty { setOf(BridgeScope.READ_TELEMETRY) },
                    lastRequestMs = now,
                    requestCount = 1
                ).also { current.add(0, it) }
            }
            val next = _state.value.copy(apps = sortApps(current))
            _state.value = next
            saveConfigLocked(next)
            appendAuditLocked(
                packageName = callingPackage,
                method = "request_access",
                detail = if (updated.status == AppAuthStatus.ALLOWED) "আগে থেকে অনুমোদিত" else "অনুমতির অপেক্ষায়",
                allowed = updated.status == AppAuthStatus.ALLOWED
            )
            return updated
        }
    }

    fun authorizeApp(
        context: Context,
        packageName: String,
        appLabel: String,
        status: AppAuthStatus,
        scopes: Set<BridgeScope>
    ) {
        ensureInitialized(context)
        synchronized(lock) {
            val now = System.currentTimeMillis()
            val list = _state.value.apps.toMutableList()
            val idx = list.indexOfFirst { it.packageName == packageName }
            val item = if (idx >= 0) {
                list[idx].copy(
                    appLabel = appLabel.ifBlank { list[idx].appLabel },
                    status = status,
                    scopes = if (status == AppAuthStatus.ALLOWED) scopes else emptySet(),
                    lastRequestMs = now
                ).also { list[idx] = it }
            } else {
                AuthorizedBridgeApp(
                    packageName = packageName,
                    appLabel = appLabel.ifBlank { packageName },
                    status = status,
                    scopes = if (status == AppAuthStatus.ALLOWED) scopes else emptySet(),
                    lastRequestMs = now,
                    requestCount = 0
                ).also { list.add(0, it) }
            }
            val next = _state.value.copy(apps = sortApps(list))
            _state.value = next
            saveConfigLocked(next)
            appendAuditLocked(
                packageName = packageName,
                method = "policy_update",
                detail = "${status.labelBn} (${item.scopes.size} স্কোপ)",
                allowed = status == AppAuthStatus.ALLOWED
            )
        }
    }

    fun toggleAppScope(context: Context, packageName: String, scope: BridgeScope) {
        ensureInitialized(context)
        synchronized(lock) {
            val list = _state.value.apps.map { app ->
                if (app.packageName != packageName) {
                    app
                } else {
                    val nextScopes = if (scope in app.scopes) {
                        app.scopes - scope
                    } else {
                        app.scopes + scope
                    }
                    app.copy(
                        scopes = nextScopes,
                        status = if (nextScopes.isNotEmpty() && app.status != AppAuthStatus.DENIED) {
                            AppAuthStatus.ALLOWED
                        } else {
                            app.status
                        }
                    )
                }
            }
            val next = _state.value.copy(apps = sortApps(list))
            _state.value = next
            saveConfigLocked(next)
        }
    }

    fun removeApp(context: Context, packageName: String) {
        ensureInitialized(context)
        synchronized(lock) {
            val list = _state.value.apps.filterNot { it.packageName == packageName }
            val next = _state.value.copy(apps = list)
            _state.value = next
            saveConfigLocked(next)
        }
    }

    fun revokeAllAndDisable(context: Context) {
        ensureInitialized(context)
        synchronized(lock) {
            val revoked = _state.value.apps.map { app ->
                if (app.status == AppAuthStatus.ALLOWED) {
                    app.copy(status = AppAuthStatus.DENIED, scopes = emptySet())
                } else {
                    app
                }
            }
            val next = _state.value.copy(bridgeEnabled = false, apps = revoked)
            _state.value = next
            saveConfigLocked(next)
            appendAuditLocked(
                packageName = context.packageName,
                method = "revoke_all",
                detail = "সব অনুমতি বাতিল ও ব্রিজ বন্ধ",
                allowed = true
            )
        }
    }

    fun clearAuditLog(context: Context) {
        ensureInitialized(context)
        synchronized(lock) {
            val next = _state.value.copy(auditLog = emptyList())
            _state.value = next
            saveConfigLocked(next)
        }
    }

    fun checkAuthorized(
        context: Context,
        callingPackage: String,
        requiredScope: BridgeScope,
        method: String
    ): Pair<Boolean, String> {
        ensureInitialized(context)
        val snap = _state.value
        if (!snap.bridgeEnabled) {
            appendAudit(context, callingPackage, method, "ব্রিজ বন্ধ আছে", allowed = false)
            return false to "RootDesk API Bridge is currently disabled by the user"
        }
        val app = snap.apps.firstOrNull { it.packageName == callingPackage }
        if (app == null || app.status != AppAuthStatus.ALLOWED) {
            appendAudit(context, callingPackage, method, "অনুমতি নেই", allowed = false)
            return false to "App is not authorized in RootDesk Bridge Manager"
        }
        if (requiredScope !in app.scopes) {
            appendAudit(context, callingPackage, method, "${requiredScope.key} স্কোপ নেই", allowed = false)
            return false to "Missing required scope: ${requiredScope.key}"
        }
        return true to ""
    }

    fun appendAudit(
        context: Context,
        packageName: String,
        method: String,
        detail: String,
        allowed: Boolean
    ) {
        ensureInitialized(context)
        synchronized(lock) {
            appendAuditLocked(packageName, method, detail, allowed)
        }
    }

    fun executeBoundedProcess(command: Array<String>, timeoutSec: Long = 10L): ExecOutput {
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
                return ExecOutput(-1, "", "Command timed out", timedOut = true)
            }
            runCatching { outThread.join(500L) }
            runCatching { errThread.join(500L) }
            ExecOutput(p.exitValue(), stdout.trim(), stderr.trim(), timedOut = false)
        } catch (t: Throwable) {
            ExecOutput(-1, "", t.message?.take(200) ?: "Execution failed", timedOut = false)
        } finally {
            runCatching { process?.destroy() }
        }
    }

    fun buildDeveloperSnippet(authority: String): String = """
        // 1) Request access (user approves inside RootDesk)
        val uri = Uri.parse("content://$authority")
        val req = contentResolver.call(
            uri, "request_access", "telemetry,telephony_call,readonly_shell", null
        )

        // 2) Check connection, granted scopes & capabilities
        val ping = contentResolver.call(uri, "ping", null, null)
        val caps = contentResolver.call(uri, "get_device_api_caps", null, null)

        // 3) Read system status (requires: telemetry)
        val info = contentResolver.call(uri, "get_status", null, null)

        // 4) Read SIM & Call-State API (requires: telephony_call)
        // Note: Hardware IMEI modification is NOT supported.
        val callInfo = contentResolver.call(uri, "get_sim_call_info", null, null)

        // 5) Sync call performance mode (requires: telephony_call)
        // Valid values: balanced, call_boost, background_fair, off
        val boost = contentResolver.call(uri, "set_call_boost", "call_boost", null)

        // 6) Safe read-only command (requires: readonly_shell)
        // Allowed keys: id, uname, getenforce, df, uptime, battery
        val out = contentResolver.call(uri, "exec_readonly", "id", null)

        // 7) Root command (requires: root_shell + user approval)
        val rootRes = contentResolver.call(uri, "exec_root", "id", null)
    """.trimIndent()

    private fun appendAuditLocked(
        packageName: String,
        method: String,
        detail: String,
        allowed: Boolean
    ) {
        val entry = BridgeAuditEntry(
            id = auditSeq.incrementAndGet(),
            packageName = packageName,
            method = method,
            detail = detail.take(120),
            allowed = allowed,
            timestampMs = System.currentTimeMillis()
        )
        val nextLog = (listOf(entry) + _state.value.auditLog).take(MAX_AUDIT_ENTRIES)
        val next = _state.value.copy(auditLog = nextLog)
        _state.value = next
        saveConfigLocked(next)
    }

    private fun sortApps(list: List<AuthorizedBridgeApp>): List<AuthorizedBridgeApp> {
        return list.sortedWith(
            compareBy<AuthorizedBridgeApp> {
                when (it.status) {
                    AppAuthStatus.PENDING -> 0
                    AppAuthStatus.ALLOWED -> 1
                    AppAuthStatus.DENIED -> 2
                }
            }.thenByDescending { it.lastRequestMs }
        )
    }

    private fun resolveAppLabel(context: Context, packageName: String): String {
        return runCatching {
            val pm = context.packageManager
            val info = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(info).toString().ifBlank { packageName }
        }.getOrDefault(packageName)
    }

    private fun readConfigLocked(): RootBridgeUiState {
        return runCatching {
            if (!configFile.exists()) return RootBridgeUiState()
            val obj = JSONObject(configFile.readText())
            val enabled = obj.optBoolean("enabled", false)
            val appsArr = obj.optJSONArray("apps") ?: JSONArray()
            val apps = mutableListOf<AuthorizedBridgeApp>()
            for (i in 0 until appsArr.length()) {
                val a = appsArr.optJSONObject(i) ?: continue
                val pkg = a.optString("pkg").trim()
                if (pkg.isEmpty()) continue
                val status = runCatching {
                    AppAuthStatus.valueOf(a.optString("status", AppAuthStatus.PENDING.name))
                }.getOrDefault(AppAuthStatus.PENDING)
                val scopesArr = a.optJSONArray("scopes") ?: JSONArray()
                val scopes = mutableSetOf<BridgeScope>()
                for (j in 0 until scopesArr.length()) {
                    val key = scopesArr.optString(j)
                    BridgeScope.entries.firstOrNull { it.key == key }?.let { scopes += it }
                }
                apps += AuthorizedBridgeApp(
                    packageName = pkg,
                    appLabel = a.optString("label", pkg),
                    status = status,
                    scopes = scopes,
                    lastRequestMs = a.optLong("lastMs", 0L),
                    requestCount = a.optInt("count", 0)
                )
            }
            val logArr = obj.optJSONArray("audit") ?: JSONArray()
            val logs = mutableListOf<BridgeAuditEntry>()
            for (i in 0 until logArr.length()) {
                val l = logArr.optJSONObject(i) ?: continue
                logs += BridgeAuditEntry(
                    id = l.optLong("id", auditSeq.incrementAndGet()),
                    packageName = l.optString("pkg"),
                    method = l.optString("method"),
                    detail = l.optString("detail"),
                    allowed = l.optBoolean("allowed", false),
                    timestampMs = l.optLong("ts", 0L)
                )
            }
            val callBoostEnabled = obj.optBoolean("callBoostEnabled", false)
            val callMode = CallPerformanceMode.fromKey(obj.optString("callPerformanceMode", "balanced"))
            RootBridgeUiState(
                bridgeEnabled = enabled,
                apps = sortApps(apps),
                auditLog = logs.take(MAX_AUDIT_ENTRIES),
                callBoostEnabled = callBoostEnabled,
                callPerformanceMode = callMode
            )
        }.getOrDefault(RootBridgeUiState())
    }

    private fun saveConfigLocked(state: RootBridgeUiState) {
        runCatching {
            val obj = JSONObject()
            obj.put("enabled", state.bridgeEnabled)
            obj.put("callBoostEnabled", state.callBoostEnabled)
            obj.put("callPerformanceMode", state.callPerformanceMode.key)
            val appsArr = JSONArray()
            state.apps.forEach { app ->
                val a = JSONObject()
                a.put("pkg", app.packageName)
                a.put("label", app.appLabel)
                a.put("status", app.status.name)
                val sc = JSONArray()
                app.scopes.forEach { sc.put(it.key) }
                a.put("scopes", sc)
                a.put("lastMs", app.lastRequestMs)
                a.put("count", app.requestCount)
                appsArr.put(a)
            }
            obj.put("apps", appsArr)
            val logArr = JSONArray()
            state.auditLog.take(MAX_AUDIT_ENTRIES).forEach { l ->
                val item = JSONObject()
                item.put("id", l.id)
                item.put("pkg", l.packageName)
                item.put("method", l.method)
                item.put("detail", l.detail)
                item.put("allowed", l.allowed)
                item.put("ts", l.timestampMs)
                logArr.put(item)
            }
            obj.put("audit", logArr)
            configFile.writeText(obj.toString())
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

    data class ExecOutput(
        val exitCode: Int,
        val stdout: String,
        val stderr: String,
        val timedOut: Boolean
    )

    private const val MAX_OUTPUT_BYTES = 16 * 1024
    private const val MAX_AUDIT_ENTRIES = 40
}
