package com.example.data

import android.app.ActivityManager
import android.content.ContentProvider
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.database.Cursor
import android.net.Uri
import android.os.BatteryManager
import android.os.Binder
import android.os.Build
import android.os.Bundle
import com.example.model.AppAuthStatus
import com.example.model.BridgeScope
import com.example.model.CallPerformanceMode
import java.io.File

/**
 * Exported IPC ContentProvider allowing other installed Android apps to access RootDesk's
 * Root & Telemetry APIs ONLY after explicit user authorization inside RootDesk.
 * Caller identity is strictly verified via `Binder.getCallingUid()`.
 */
class RootDeskBridgeProvider : ContentProvider() {

    override fun onCreate(): Boolean {
        context?.let { RootBridgeStore.ensureInitialized(it) }
        return true
    }

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle {
        val ctx = context ?: return errorBundle("Provider context unavailable")
        RootBridgeStore.ensureInitialized(ctx)

        val callingUid = Binder.getCallingUid()
        val callerPkg = ctx.packageManager.getPackagesForUid(callingUid)?.firstOrNull()
            ?: return errorBundle("Unable to verify calling package UID")

        return when (method) {
            "ping" -> handlePing(ctx, callerPkg)
            "request_access" -> handleRequestAccess(ctx, callerPkg, arg)
            "get_device_api_caps" -> handleGetDeviceApiCaps(ctx)
            "get_status" -> handleGetStatus(ctx, callerPkg)
            "get_sim_call_info" -> handleGetSimCallInfo(ctx, callerPkg)
            "set_call_boost" -> handleSetCallBoost(ctx, callerPkg, arg)
            "exec_readonly" -> handleExecReadOnly(ctx, callerPkg, arg)
            "exec_system_clean" -> handleSystemClean(ctx, callerPkg)
            "exec_root" -> handleExecRoot(ctx, callerPkg, arg)
            else -> errorBundle("Unsupported bridge method: $method")
        }
    }

    private fun handlePing(ctx: Context, callerPkg: String): Bundle {
        val snap = RootBridgeStore.state.value
        val app = snap.apps.firstOrNull { it.packageName == callerPkg }
        val isAllowed = snap.bridgeEnabled && app?.status == AppAuthStatus.ALLOWED
        return Bundle().apply {
            putBoolean("ok", true)
            putInt("bridgeVersion", 2)
            putBoolean("bridgeEnabled", snap.bridgeEnabled)
            putString("authority", RootBridgeStore.getAuthority(ctx))
            putBoolean("authorized", isAllowed)
            putString("status", app?.status?.name ?: "UNREGISTERED")
            putStringArray(
                "grantedScopes",
                if (isAllowed) app?.scopes?.map { it.key }?.toTypedArray() ?: emptyArray()
                else emptyArray()
            )
        }
    }

    private fun handleRequestAccess(ctx: Context, callerPkg: String, arg: String?): Bundle {
        val requested = arg.orEmpty()
            .split(',')
            .map { it.trim().lowercase() }
            .mapNotNull { key -> BridgeScope.entries.firstOrNull { it.key == key } }
            .toSet()

        val entry = RootBridgeStore.recordAccessRequest(ctx, callerPkg, requested)
        val enabled = RootBridgeStore.state.value.bridgeEnabled
        return Bundle().apply {
            putBoolean("ok", true)
            putBoolean("bridgeEnabled", enabled)
            putString("status", entry.status.name)
            putString(
                "message",
                if (entry.status == AppAuthStatus.ALLOWED) "Already authorized"
                else "Request logged. Ask the user to approve $callerPkg inside RootDesk."
            )
        }
    }

    private fun handleGetDeviceApiCaps(ctx: Context): Bundle {
        val snap = RootBridgeStore.state.value
        return Bundle().apply {
            putBoolean("ok", true)
            putInt("bridgeVersion", 2)
            putString("authority", RootBridgeStore.getAuthority(ctx))
            putStringArray(
                "supportedScopes",
                BridgeScope.entries.map { it.key }.toTypedArray()
            )
            putStringArray(
                "supportedMethods",
                arrayOf(
                    "ping",
                    "request_access",
                    "get_device_api_caps",
                    "get_status",
                    "get_sim_call_info",
                    "set_call_boost",
                    "exec_readonly",
                    "exec_system_clean",
                    "exec_root"
                )
            )
            putBoolean("callBoostEnabled", snap.callBoostEnabled)
            putString("callPerformanceMode", snap.callPerformanceMode.key)
            putBoolean("imeiModificationSupported", false)
        }
    }

    private fun handleGetSimCallInfo(ctx: Context, callerPkg: String): Bundle {
        val (ok, reason) = RootBridgeStore.checkAuthorized(
            ctx, callerPkg, BridgeScope.TELEPHONY_CALL, "get_sim_call_info"
        )
        if (!ok) return errorBundle(reason)

        val bundle = SimCallApiRepository.buildBridgeCallBundle(ctx)
        RootBridgeStore.appendAudit(ctx, callerPkg, "get_sim_call_info", "সিম ও কল স্ট্যাটাস প্রদান", allowed = true)
        return bundle
    }

    private fun handleSetCallBoost(ctx: Context, callerPkg: String, arg: String?): Bundle {
        val (ok, reason) = RootBridgeStore.checkAuthorized(
            ctx, callerPkg, BridgeScope.TELEPHONY_CALL, "set_call_boost"
        )
        if (!ok) return errorBundle(reason)

        val normalized = arg?.trim()?.lowercase().orEmpty()
        val (enabled, mode) = when (normalized) {
            "off", "disable", "false" -> false to RootBridgeStore.state.value.callPerformanceMode
            "balanced", "call_boost", "background_fair" -> true to CallPerformanceMode.fromKey(normalized)
            "" -> true to CallPerformanceMode.CALL_BOOST
            else -> return errorBundle("Invalid mode. Use: balanced, call_boost, background_fair, or off")
        }
        RootBridgeStore.setCallPerformanceProfile(ctx, enabled, mode, actorPackage = callerPkg)
        return Bundle().apply {
            putBoolean("ok", true)
            putBoolean("callBoostEnabled", enabled)
            putString("performanceMode", mode.key)
        }
    }

    private fun handleGetStatus(ctx: Context, callerPkg: String): Bundle {
        val (ok, reason) = RootBridgeStore.checkAuthorized(
            ctx, callerPkg, BridgeScope.READ_TELEMETRY, "get_status"
        )
        if (!ok) return errorBundle(reason)

        val am = ctx.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)

        val batteryIntent = runCatching {
            ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        }.getOrNull()
        val level = batteryIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batteryIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val batteryPct = if (level >= 0 && scale > 0) (level * 100) / scale else -1

        val seLinux = runCatching {
            val f = File("/sys/fs/selinux/enforce")
            if (f.exists() && f.canRead()) {
                when (f.readText().trim()) {
                    "1" -> "Enforcing"
                    "0" -> "Permissive"
                    else -> "Unknown"
                }
            } else "Unknown"
        }.getOrDefault("Unknown")

        RootBridgeStore.appendAudit(ctx, callerPkg, "get_status", "সিস্টেম তথ্য প্রদান", allowed = true)

        return Bundle().apply {
            putBoolean("ok", true)
            putLong("ramTotalMb", memInfo.totalMem / (1024L * 1024L))
            putLong("ramAvailableMb", memInfo.availMem / (1024L * 1024L))
            putInt("batteryPercent", batteryPct)
            putString("seLinux", seLinux)
            putString("androidVersion", Build.VERSION.RELEASE.orEmpty())
            putInt("sdkInt", Build.VERSION.SDK_INT)
        }
    }

    private fun handleExecReadOnly(ctx: Context, callerPkg: String, arg: String?): Bundle {
        val (ok, reason) = RootBridgeStore.checkAuthorized(
            ctx, callerPkg, BridgeScope.READ_ONLY_SHELL, "exec_readonly"
        )
        if (!ok) return errorBundle(reason)

        val key = arg?.trim()?.lowercase().orEmpty()
        val cmd = RootBridgeStore.readOnlyAllowlist[key]
            ?: return errorBundle("Command key not allowed. Valid keys: ${RootBridgeStore.readOnlyAllowlist.keys.joinToString()}")

        val exec = RootBridgeStore.executeBoundedProcess(cmd, timeoutSec = 8L)
        RootBridgeStore.appendAudit(ctx, callerPkg, "exec_readonly", key, allowed = true)
        return Bundle().apply {
            putBoolean("ok", exec.exitCode == 0)
            putInt("exitCode", exec.exitCode)
            putString("output", exec.stdout)
            putString("error", exec.stderr)
        }
    }

    private fun handleSystemClean(ctx: Context, callerPkg: String): Bundle {
        val (ok, reason) = RootBridgeStore.checkAuthorized(
            ctx, callerPkg, BridgeScope.SYSTEM_TWEAKS, "exec_system_clean"
        )
        if (!ok) return errorBundle(reason)

        val exec = RootBridgeStore.executeBoundedProcess(arrayOf("su", "-c", "am kill-all"), timeoutSec = 10L)
        RootBridgeStore.appendAudit(ctx, callerPkg, "exec_system_clean", "am kill-all", allowed = true)
        return Bundle().apply {
            putBoolean("ok", exec.exitCode == 0)
            putInt("exitCode", exec.exitCode)
            putString("output", exec.stdout)
            putString("error", exec.stderr)
        }
    }

    private fun handleExecRoot(ctx: Context, callerPkg: String, arg: String?): Bundle {
        val (ok, reason) = RootBridgeStore.checkAuthorized(
            ctx, callerPkg, BridgeScope.ROOT_SHELL_BROKER, "exec_root"
        )
        if (!ok) return errorBundle(reason)

        val cmd = arg?.trim().orEmpty()
        if (cmd.isEmpty() || cmd.length > MAX_ROOT_CMD_LENGTH) {
            return errorBundle("Invalid command length (1..$MAX_ROOT_CMD_LENGTH chars required)")
        }

        val exec = RootBridgeStore.executeBoundedProcess(arrayOf("su", "-c", cmd), timeoutSec = 12L)
        RootBridgeStore.appendAudit(
            ctx,
            callerPkg,
            "exec_root",
            cmd.take(64),
            allowed = true
        )
        return Bundle().apply {
            putBoolean("ok", exec.exitCode == 0)
            putInt("exitCode", exec.exitCode)
            putString("output", exec.stdout)
            putString("error", exec.stderr)
        }
    }

    private fun errorBundle(message: String): Bundle = Bundle().apply {
        putBoolean("ok", false)
        putString("error", message)
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?
    ): Int = 0

    private companion object {
        const val MAX_ROOT_CMD_LENGTH = 512
    }
}
