package com.example.model

enum class SimCallState(val key: String, val labelBn: String) {
    IDLE("idle", "কল নেই"),
    RINGING("ringing", "রিং হচ্ছে"),
    OFFHOOK("offhook", "কল চালু"),
    VOIP("voip", "ইন্টারনেট কল"),
    UNKNOWN("unknown", "অজানা")
}

enum class CallPerformanceMode(val key: String, val labelBn: String, val descBn: String) {
    BALANCED(
        key = "balanced",
        labelBn = "সুষম",
        descBn = "কল ও সব অ্যাপের সাধারণ সমান পারফরম্যান্স"
    ),
    CALL_BOOST(
        key = "call_boost",
        labelBn = "কল বুস্ট",
        descBn = "কলের সময় স্মুথ অডিও ও স্থিতিশীল ব্যাকগ্রাউন্ড প্রোফাইল"
    ),
    BACKGROUND_FAIR(
        key = "background_fair",
        labelBn = "ফেয়ার মাল্টিটাস্ক",
        descBn = "কলের সময় অন্যান্য অ্যাপকে সমান অগ্রাধিকার ও র‍্যাম সুরক্ষা"
    );

    companion object {
        fun fromKey(raw: String?): CallPerformanceMode {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull { it.key == normalized } ?: BALANCED
        }
    }
}

data class SimSlotInfo(
    val slotIndex: Int,
    val carrierName: String,
    val displayName: String,
    val networkTypeLabel: String,
    val isDataDefault: Boolean
)

data class SimCallApiUiState(
    val hasPhonePermission: Boolean = false,
    val callState: SimCallState = SimCallState.IDLE,
    val audioModeLabel: String = "সাধারণ",
    val simSlots: List<SimSlotInfo> = emptyList(),
    val primaryCarrier: String = "",
    val callBoostEnabled: Boolean = false,
    val performanceMode: CallPerformanceMode = CallPerformanceMode.BALANCED,
    val lastRefreshMs: Long = 0L,
    val lastStatusNoteBn: String = ""
)
