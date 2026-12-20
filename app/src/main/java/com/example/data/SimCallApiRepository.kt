package com.example.data

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioManager
import android.os.Build
import android.os.Bundle
import android.telephony.SubscriptionManager
import android.telephony.TelephonyManager
import androidx.core.content.ContextCompat
import com.example.model.CallPerformanceMode
import com.example.model.SimCallApiUiState
import com.example.model.SimCallState
import com.example.model.SimSlotInfo

/**
 * Policy-compliant SIM, Telephony, and Call-State API reader.
 * Strictly avoids privileged device identifiers (never reads, modifies, or spoofs IMEI/IMSI).
 */
class SimCallApiRepository(private val context: Context) {

    fun hasPhoneStatePermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.READ_PHONE_STATE
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun readSnapshot(): SimCallApiUiState {
        RootBridgeStore.ensureInitialized(context)
        val bridgeSnap = RootBridgeStore.state.value
        val granted = hasPhoneStatePermission()

        val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
        val audioMode = audioManager?.mode ?: AudioManager.MODE_NORMAL
        val audioModeLabel = when (audioMode) {
            AudioManager.MODE_IN_CALL -> "সিম কল"
            AudioManager.MODE_IN_COMMUNICATION -> "VoIP / মিডিয়া কল"
            AudioManager.MODE_RINGTONE -> "রিং হচ্ছে"
            else -> "সাধারণ"
        }

        val telephony = context.getSystemService(Context.TELEPHONY_SERVICE) as? TelephonyManager
        val callState = resolveCallState(audioMode, telephony, granted)
        val simSlots = if (granted) readSimSlots(telephony) else emptyList()
        val primaryCarrier = simSlots.firstOrNull { it.carrierName.isNotBlank() }?.carrierName
            ?: readFallbackCarrier(telephony)

        return SimCallApiUiState(
            hasPhonePermission = granted,
            callState = callState,
            audioModeLabel = audioModeLabel,
            simSlots = simSlots,
            primaryCarrier = primaryCarrier,
            callBoostEnabled = bridgeSnap.callBoostEnabled,
            performanceMode = bridgeSnap.callPerformanceMode,
            lastRefreshMs = System.currentTimeMillis()
        )
    }

    fun applyCallPerformance(
        enabled: Boolean,
        mode: CallPerformanceMode
    ): SimCallApiUiState {
        RootBridgeStore.setCallPerformanceProfile(context, enabled, mode)
        val note = if (enabled) {
            when (mode) {
                CallPerformanceMode.BALANCED ->
                    "সুষম কল API প্রোফাইল চালু — কল ও সব অ্যাপ সমান গতিতে চলবে।"
                CallPerformanceMode.CALL_BOOST ->
                    "কল বুস্ট প্রোফাইল চালু — কলের সময় রেসপনসিভ পারফরম্যান্স সক্রিয়।"
                CallPerformanceMode.BACKGROUND_FAIR ->
                    "ফেয়ার মাল্টিটাস্ক চালু — সব ইনস্টল করা অ্যাপকে সমান অগ্রাধিকার দেওয়া হচ্ছে।"
            }
        } else {
            "কল পারফরম্যান্স বুস্ট বন্ধ করা হয়েছে; সাধারণ সিস্টেম মোড চলছে।"
        }
        return readSnapshot().copy(lastStatusNoteBn = note)
    }

    private fun resolveCallState(
        audioMode: Int,
        telephony: TelephonyManager?,
        hasPermission: Boolean
    ): SimCallState {
        when (audioMode) {
            AudioManager.MODE_IN_CALL -> return SimCallState.OFFHOOK
            AudioManager.MODE_RINGTONE -> return SimCallState.RINGING
            AudioManager.MODE_IN_COMMUNICATION -> return SimCallState.VOIP
        }
        if (!hasPermission || telephony == null) {
            return SimCallState.IDLE
        }
        return runCatching {
            @Suppress("DEPRECATION")
            when (telephony.callState) {
                TelephonyManager.CALL_STATE_RINGING -> SimCallState.RINGING
                TelephonyManager.CALL_STATE_OFFHOOK -> SimCallState.OFFHOOK
                TelephonyManager.CALL_STATE_IDLE -> SimCallState.IDLE
                else -> SimCallState.UNKNOWN
            }
        }.getOrDefault(SimCallState.IDLE)
    }

    @SuppressLint("MissingPermission")
    private fun readSimSlots(telephony: TelephonyManager?): List<SimSlotInfo> {
        val result = mutableListOf<SimSlotInfo>()
        val defaultDataSubId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
            runCatching { SubscriptionManager.getDefaultDataSubscriptionId() }
                .getOrDefault(SubscriptionManager.INVALID_SUBSCRIPTION_ID)
        } else {
            SubscriptionManager.INVALID_SUBSCRIPTION_ID
        }

        val subManager = context.getSystemService(Context.TELEPHONY_SUBSCRIPTION_SERVICE) as? SubscriptionManager
        val activeList = runCatching { subManager?.activeSubscriptionInfoList }.getOrNull().orEmpty()

        activeList.forEach { info ->
            val subTelephony = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                runCatching { telephony?.createForSubscriptionId(info.subscriptionId) }.getOrNull()
            } else {
                telephony
            }
            val netLabel = mapNetworkType(
                runCatching {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                        subTelephony?.dataNetworkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
                    } else {
                        @Suppress("DEPRECATION")
                        subTelephony?.networkType ?: TelephonyManager.NETWORK_TYPE_UNKNOWN
                    }
                }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
            )
            result += SimSlotInfo(
                slotIndex = info.simSlotIndex + 1,
                carrierName = info.carrierName?.toString().orEmpty().ifBlank { "অজানা অপারেটর" },
                displayName = info.displayName?.toString().orEmpty().ifBlank { "SIM ${info.simSlotIndex + 1}" },
                networkTypeLabel = netLabel,
                isDataDefault = info.subscriptionId == defaultDataSubId
            )
        }

        if (result.isEmpty() && telephony != null) {
            val carrier = readFallbackCarrier(telephony)
            if (carrier.isNotBlank()) {
                val netLabel = mapNetworkType(
                    runCatching {
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                            telephony.dataNetworkType
                        } else {
                            @Suppress("DEPRECATION")
                            telephony.networkType
                        }
                    }.getOrDefault(TelephonyManager.NETWORK_TYPE_UNKNOWN)
                )
                result += SimSlotInfo(
                    slotIndex = 1,
                    carrierName = carrier,
                    displayName = "SIM 1",
                    networkTypeLabel = netLabel,
                    isDataDefault = true
                )
            }
        }

        return result.sortedBy { it.slotIndex }
    }

    private fun readFallbackCarrier(telephony: TelephonyManager?): String {
        if (telephony == null) return ""
        return runCatching {
            telephony.networkOperatorName.orEmpty().ifBlank { telephony.simOperatorName.orEmpty() }
        }.getOrDefault("")
    }

    private fun mapNetworkType(networkType: Int): String = when (networkType) {
        TelephonyManager.NETWORK_TYPE_NR -> "5G NR"
        TelephonyManager.NETWORK_TYPE_LTE -> "4G LTE"
        TelephonyManager.NETWORK_TYPE_HSPAP,
        TelephonyManager.NETWORK_TYPE_HSPA,
        TelephonyManager.NETWORK_TYPE_HSDPA,
        TelephonyManager.NETWORK_TYPE_HSUPA,
        TelephonyManager.NETWORK_TYPE_UMTS -> "3G"
        TelephonyManager.NETWORK_TYPE_EDGE,
        TelephonyManager.NETWORK_TYPE_GPRS,
        TelephonyManager.NETWORK_TYPE_CDMA,
        TelephonyManager.NETWORK_TYPE_1xRTT -> "2G"
        else -> "নেটওয়ার্ক সক্রিয়"
    }

    companion object {
        fun buildBridgeCallBundle(context: Context): Bundle {
            val snap = SimCallApiRepository(context).readSnapshot()
            val slotSummary = snap.simSlots.map { slot ->
                "SIM${slot.slotIndex}:${slot.carrierName} (${slot.networkTypeLabel})"
            }.toTypedArray()

            return Bundle().apply {
                putBoolean("ok", true)
                putBoolean("hasPhonePermission", snap.hasPhonePermission)
                putString("callState", snap.callState.key)
                putString("callStateLabel", snap.callState.labelBn)
                putString("audioMode", snap.audioModeLabel)
                putInt("simCount", snap.simSlots.size)
                putString("primaryCarrier", snap.primaryCarrier)
                putStringArray("simSlots", slotSummary)
                putBoolean("callBoostEnabled", snap.callBoostEnabled)
                putString("performanceMode", snap.performanceMode.key)
                putBoolean("imeiModificationSupported", false)
            }
        }
    }
}
