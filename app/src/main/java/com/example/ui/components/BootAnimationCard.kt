package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Animation
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.InstallMobile
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BootAnimUiState
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlinx.coroutines.delay

@Composable
fun BootAnimationCard(
    state: BootAnimUiState,
    allowedTargets: List<String>,
    onPickZip: () -> Unit,
    onTogglePlay: () -> Unit,
    onSelectTarget: (String) -> Unit,
    onInstallClick: () -> Unit,
    onRestoreBackupClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirmInstall by remember { mutableStateOf(false) }
    var showConfirmRestore by remember { mutableStateOf(false) }
    var frameIndex by remember(state.selectedSpec?.fileName, state.previewFrames.size) {
        mutableIntStateOf(0)
    }

    val spec = state.selectedSpec
    val frameCount = state.previewFrames.size

    LaunchedEffect(state.isPreviewPlaying, frameCount, spec?.fps) {
        if (state.isPreviewPlaying && frameCount > 1) {
            val safeFps = (spec?.fps ?: 15).coerceIn(2, 30)
            val delayMs = (1000L / safeFps).coerceAtLeast(33L)
            while (true) {
                delay(delayMs)
                frameIndex = (frameIndex + 1) % frameCount
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Animation,
                        contentDescription = stringResource(R.string.section_boot_anim),
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.bootanim_card_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = stringResource(R.string.bootanim_card_subtitle),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Pick zip button (zero-permission SAF picker)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onPickZip,
                    enabled = !state.isParsing && !state.isInstalling,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("pick_bootanim_btn"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp)
                ) {
                    if (state.isParsing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (state.isParsing) "যাচাই হচ্ছে…" else stringResource(R.string.bootanim_btn_pick),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (state.hasBackup) {
                    OutlinedButton(
                        onClick = { showConfirmRestore = true },
                        enabled = !state.isInstalling,
                        modifier = Modifier.testTag("bootanim_restore_btn"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Restore,
                            contentDescription = stringResource(R.string.bootanim_btn_restore),
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (state.errorMessage.isNotBlank() && spec == null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = state.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Loaded ZIP spec + Live Preview
            if (spec != null) {
                Spacer(modifier = Modifier.height(14.dp))

                // Preview player box (pure black simulates real boot screen)
                if (state.previewFrames.isNotEmpty()) {
                    val safeIdx = frameIndex.coerceIn(0, state.previewFrames.lastIndex)
                    val ratio = if (spec.width > 0 && spec.height > 0) {
                        (spec.width.toFloat() / spec.height.toFloat()).coerceIn(0.45f, 1.8f)
                    } else {
                        0.6f
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .background(Color.Black),
                        contentAlignment = Alignment.Center
                    ) {
                        Image(
                            bitmap = state.previewFrames[safeIdx],
                            contentDescription = "বুট অ্যানিমেশন প্রিভিউ ফ্রেম ${safeIdx + 1}",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .aspectRatio(ratio, matchHeightConstraintsFirst = true)
                        )

                        // Frame badge top-left
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(8.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text(
                                text = "ফ্রেম ${safeIdx + 1} / ${state.previewFrames.size}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = Color.White
                            )
                        }

                        // Play/Pause button bottom-right
                        Surface(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(8.dp),
                            shape = RoundedCornerShape(12.dp),
                            color = Color.Black.copy(alpha = 0.68f)
                        ) {
                            IconButton(
                                onClick = onTogglePlay,
                                modifier = Modifier.testTag("bootanim_play_pause_btn")
                            ) {
                                Icon(
                                    imageVector = if (state.isPreviewPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (state.isPreviewPlaying) "বিরতি" else "চালান",
                                    tint = Color.White
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                }

                // Validation status row
                val statusColor = when {
                    !spec.isValid -> MaterialTheme.colorScheme.error
                    spec.hasCompressedEntries -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(statusColor.copy(alpha = 0.12f))
                        .padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = if (spec.isValid && !spec.hasCompressedEntries) {
                            Icons.Rounded.CheckCircle
                        } else {
                            Icons.Rounded.WarningAmber
                        },
                        contentDescription = null,
                        tint = statusColor,
                        modifier = Modifier.size(18.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = spec.fileName,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = spec.validationNoteBn,
                            style = MaterialTheme.typography.labelSmall,
                            color = statusColor
                        )
                    }
                }

                // Spec metadata pills
                if (spec.width > 0 || spec.totalFrames > 0) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BootMetaPill(
                            label = "রেজোলিউশন",
                            value = "${spec.width}×${spec.height}",
                            modifier = Modifier.weight(1f)
                        )
                        BootMetaPill(
                            label = "FPS",
                            value = "${spec.fps}",
                            modifier = Modifier.weight(0.65f)
                        )
                        BootMetaPill(
                            label = "ফ্রেম",
                            value = "${spec.totalFrames}",
                            modifier = Modifier.weight(0.65f)
                        )
                        BootMetaPill(
                            label = "সাইজ",
                            value = formatBytesShort(spec.fileSizeBytes),
                            modifier = Modifier.weight(0.8f)
                        )
                    }
                }

                // Target path chips + Install button (only for valid zips)
                if (spec.isValid) {
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = stringResource(R.string.bootanim_target_label),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val targetOptions = remember(allowedTargets, state.detectedPaths) {
                        (state.detectedPaths + allowedTargets).distinct()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        targetOptions.forEach { path ->
                            val isDetected = path in state.detectedPaths
                            FilterChip(
                                selected = state.selectedTargetPath == path,
                                onClick = { onSelectTarget(path) },
                                label = {
                                    Text(
                                        text = if (isDetected) "$path •" else path,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontFamily = JetBrainsMonoFontFamily
                                        )
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.primary
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = { showConfirmInstall = true },
                        enabled = !state.isInstalling,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("bootanim_install_btn"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        if (state.isInstalling) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.InstallMobile,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (state.isInstalling) "ইনস্টল হচ্ছে…" else stringResource(R.string.bootanim_btn_install),
                            maxLines = 1
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f))
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = stringResource(R.string.bootanim_safety_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showConfirmInstall && spec != null) {
        AlertDialog(
            onDismissRequest = { showConfirmInstall = false },
            title = { Text("বুট অ্যানিমেশন ইনস্টল করবেন?") },
            text = {
                Text(
                    "${spec.fileName} ফাইলটি ${state.selectedTargetPath}-এ কপি করা হবে (Root অনুমতি লাগবে)। আগের ফাইল থাকলে স্বয়ংক্রিয়ভাবে ব্যাকআপ রাখা হবে।"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmInstall = false
                        onInstallClick()
                    },
                    modifier = Modifier.testTag("bootanim_confirm_install_btn")
                ) {
                    Text(stringResource(R.string.bootanim_btn_install))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmInstall = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }

    if (showConfirmRestore) {
        AlertDialog(
            onDismissRequest = { showConfirmRestore = false },
            title = { Text("আসল বুট অ্যানিমেশন ফেরাবেন?") },
            text = {
                val dest = state.backupTargetPath.ifBlank { "/data/local/bootanimation.zip" }
                Text("সংরক্ষিত ব্যাকআপ ফাইলটি আবার $dest পাথে রিস্টোর করা হবে।")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmRestore = false
                        onRestoreBackupClick()
                    },
                    modifier = Modifier.testTag("bootanim_confirm_restore_btn")
                ) {
                    Text(stringResource(R.string.bootanim_btn_restore))
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmRestore = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun BootMetaPill(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
            .padding(horizontal = 8.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
