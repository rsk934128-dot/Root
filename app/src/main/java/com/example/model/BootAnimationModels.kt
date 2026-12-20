package com.example.model

import androidx.compose.ui.graphics.ImageBitmap

data class BootAnimPart(
    val type: Char,
    val count: Int,
    val pauseFrames: Int,
    val folderName: String,
    val frameEntries: List<String>
)

data class BootAnimSpec(
    val fileName: String,
    val stagedPath: String,
    val fileSizeBytes: Long,
    val width: Int,
    val height: Int,
    val fps: Int,
    val parts: List<BootAnimPart>,
    val totalFrames: Int,
    val hasCompressedEntries: Boolean,
    val isValid: Boolean,
    val validationNoteBn: String
)

data class BootAnimUiState(
    val selectedSpec: BootAnimSpec? = null,
    val previewFrames: List<ImageBitmap> = emptyList(),
    val isPreviewPlaying: Boolean = true,
    val isParsing: Boolean = false,
    val isInstalling: Boolean = false,
    val detectedPaths: List<String> = emptyList(),
    val selectedTargetPath: String = "/data/local/bootanimation.zip",
    val hasBackup: Boolean = false,
    val backupTargetPath: String = "",
    val errorMessage: String = "",
    val lastStatusMessage: String = ""
)
