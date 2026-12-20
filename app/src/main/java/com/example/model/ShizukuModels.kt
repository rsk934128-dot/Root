package com.example.model

enum class ShizukuStatus {
    NOT_INSTALLED,
    SERVICE_STOPPED,
    PERMISSION_REQUIRED,
    READY
}

data class ShizukuCommandPreset(
    val id: String,
    val labelBn: String,
    val displayCmd: String,
    val descriptionBn: String,
    val args: List<String>
)

data class ShizukuCommandResult(
    val displayCmd: String,
    val output: String,
    val errorOutput: String,
    val exitCode: Int,
    val durationMs: Long,
    val timestampMs: Long,
    val success: Boolean
)

data class ShizukuState(
    val status: ShizukuStatus = ShizukuStatus.NOT_INSTALLED,
    val isInstalled: Boolean = false,
    val isBinderAlive: Boolean = false,
    val isPermissionGranted: Boolean = false,
    val shizukuVersion: Int = 0,
    val uid: Int = -1,
    val isPreV11: Boolean = false,
    val isExecuting: Boolean = false,
    val lastResult: ShizukuCommandResult? = null
) {
    val privilegeLabelBn: String
        get() = when {
            !isBinderAlive -> "সংযুক্ত নয়"
            uid == 0 -> "Root (UID 0)"
            uid == 2000 -> "ADB Shell (UID 2000)"
            uid >= 0 -> "UID $uid"
            else -> "অজানা"
        }
}

object ShizukuCommandPresets {
    const val ADB_START_COMMAND =
        "adb shell sh /sdcard/Android/data/moe.shizuku.privileged.api/start.sh"

    /**
     * Strictly read-only diagnostic commands invoked directly by argv (no shell interpolation)
     * so users can safely inspect privileged system info through an authorized Shizuku binder.
     */
    val readOnlyPresets: List<ShizukuCommandPreset> = listOf(
        ShizukuCommandPreset(
            id = "id",
            labelBn = "UID ও পরিচয়",
            displayCmd = "id",
            descriptionBn = "বর্তমান Shizuku প্রিভিলেজ (root/shell) যাচাই করুন",
            args = listOf("id")
        ),
        ShizukuCommandPreset(
            id = "uname",
            labelBn = "কার্নেল তথ্য",
            displayCmd = "uname -a",
            descriptionBn = "Linux কার্নেল ভার্সন ও আর্কিটেকচার দেখুন",
            args = listOf("uname", "-a")
        ),
        ShizukuCommandPreset(
            id = "battery",
            labelBn = "ব্যাটারি ডাম্প",
            displayCmd = "dumpsys battery",
            descriptionBn = "বিস্তারিত চার্জিং, ভোল্টেজ ও তাপমাত্রা স্ট্যাটাস",
            args = listOf("dumpsys", "battery")
        ),
        ShizukuCommandPreset(
            id = "wm_size",
            labelBn = "ডিসপ্লে সাইজ",
            displayCmd = "wm size",
            descriptionBn = "ফিজিক্যাল ও ওভাররাইড স্ক্রিন রেজোলিউশন",
            args = listOf("wm", "size")
        ),
        ShizukuCommandPreset(
            id = "wm_density",
            labelBn = "ডিসপ্লে DPI",
            displayCmd = "wm density",
            descriptionBn = "বর্তমান পিক্সেল ঘনত্ব (DPI) দেখুন",
            args = listOf("wm", "density")
        ),
        ShizukuCommandPreset(
            id = "df",
            labelBn = "পার্টিশন স্পেস",
            displayCmd = "df -h",
            descriptionBn = "স্টোরেজ ও সিস্টেম পার্টিশনের খালি জায়গা",
            args = listOf("df", "-h")
        ),
        ShizukuCommandPreset(
            id = "packages_3p",
            labelBn = "ইউজার অ্যাপ তালিকা",
            displayCmd = "pm list packages -3",
            descriptionBn = "ডিভাইসে ইনস্টল করা থার্ড-পার্টি প্যাকেজসমূহ",
            args = listOf("pm", "list", "packages", "-3")
        ),
        ShizukuCommandPreset(
            id = "fingerprint",
            labelBn = "বিল্ড ফিঙ্গারপ্রিন্ট",
            displayCmd = "getprop ro.build.fingerprint",
            descriptionBn = "অফিসিয়াল Android বিল্ড ফিঙ্গারপ্রিন্ট প্রোপার্টি",
            args = listOf("getprop", "ro.build.fingerprint")
        ),
        ShizukuCommandPreset(
            id = "uptime",
            labelBn = "সিস্টেম আপটাইম",
            displayCmd = "uptime",
            descriptionBn = "ডিভাইস চালু থাকার সময় ও লোড অ্যাভারেজ",
            args = listOf("uptime")
        ),
        ShizukuCommandPreset(
            id = "adb_state",
            labelBn = "ADB অবস্থা",
            displayCmd = "settings get global adb_enabled",
            descriptionBn = "গ্লোবাল USB ডিবাগিং (ADB) চালু কি না দেখুন",
            args = listOf("settings", "get", "global", "adb_enabled")
        )
    )
}
