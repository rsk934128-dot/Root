package com.example.model

import androidx.compose.ui.graphics.ImageBitmap

enum class SystemAppState {
    ENABLED,
    DISABLED,
    UNINSTALLED_FOR_USER
}

enum class BloatAction(val labelBn: String) {
    FREEZE("ফ্রিজ"),
    UNFREEZE("চালু"),
    UNINSTALL_SAFE("রিমুভ"),
    RESTORE("ফেরত আনুন")
}

enum class SystemAppFilter(val labelBn: String) {
    ALL("সব"),
    ENABLED("সক্রিয়"),
    DISABLED("ফ্রিজ করা"),
    REMOVED("রিমুভড"),
    PROTECTED("সুরক্ষিত")
}

data class ManagedSystemApp(
    val packageName: String,
    val label: String,
    val state: SystemAppState,
    val isProtected: Boolean,
    val isCommonBloatwareHint: Boolean,
    val icon: ImageBitmap?
)

data class BloatActionResult(
    val packageName: String,
    val action: BloatAction,
    val success: Boolean,
    val usedEngine: String,
    val messageBn: String,
    val rawOutput: String = ""
)

data class SystemAppManagerUiState(
    val apps: List<ManagedSystemApp> = emptyList(),
    val isLoading: Boolean = false,
    val isExecuting: Boolean = false,
    val activeEngineLabel: String = "যাচাই হয়নি",
    val searchQuery: String = "",
    val filter: SystemAppFilter = SystemAppFilter.ALL,
    val lastResult: BloatActionResult? = null,
    val errorMessage: String = ""
) {
    val enabledCount: Int get() = apps.count { it.state == SystemAppState.ENABLED }
    val disabledCount: Int get() = apps.count { it.state == SystemAppState.DISABLED }
    val removedCount: Int get() = apps.count { it.state == SystemAppState.UNINSTALLED_FOR_USER }
    val bloatHintCount: Int get() = apps.count { it.isCommonBloatwareHint && !it.isProtected }
}
