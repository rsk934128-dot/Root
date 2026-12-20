package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.BlockDeviceIoInfo
import com.example.model.KernelProfilePreset
import com.example.model.KernelTweakUiState
import com.example.model.LmkAggressiveness
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@Composable
fun KernelTweakCard(
    state: KernelTweakUiState,
    allowedReadAheadKb: List<Int>,
    onRefresh: () -> Unit,
    onApplyPreset: (KernelProfilePreset) -> Unit,
    onApplyBlockIo: (BlockDeviceIoInfo, String, Int) -> Unit,
    onApplyLmkPreset: (LmkAggressiveness) -> Unit,
    onApplyVmTunables: (Int, Int) -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedManual by remember { mutableStateOf(false) }

    val hasAnyData = state.blockDevices.isNotEmpty() || state.lmk.hasLegacyLmk || state.lmk.swappiness != null

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.tertiaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Memory,
                        contentDescription = stringResource(R.string.section_kernel_tweaks),
                        tint = MaterialTheme.colorScheme.tertiary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.kernel_card_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (hasAnyData) {
                            val modeLabel = if (state.lmk.hasLegacyLmk) "Legacy LMK" else "Modern lmkd/VM"
                            "${state.blockDevices.size}টি ব্লক ডিভাইস • $modeLabel"
                        } else {
                            stringResource(R.string.kernel_card_subtitle)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isLoading && !state.isApplying,
                    modifier = Modifier.testTag("kernel_refresh_btn")
                ) {
                    if (state.isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.system_refresh)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (!hasAnyData) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = state.errorMessage.ifBlank { stringResource(R.string.kernel_empty_hint) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !state.isLoading,
                        modifier = Modifier.testTag("kernel_probe_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.kernel_btn_read), maxLines = 1)
                    }
                }
            } else {
                // One-tap kernel presets
                Text(
                    text = stringResource(R.string.kernel_presets_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    KernelProfilePreset.entries.forEach { preset ->
                        val selected = state.activePreset == preset
                        val icon = when (preset) {
                            KernelProfilePreset.BALANCED -> Icons.Rounded.Tune
                            KernelProfilePreset.BATTERY -> Icons.Rounded.BatterySaver
                            KernelProfilePreset.FAST_IO -> Icons.Rounded.Bolt
                            KernelProfilePreset.MULTITASK -> Icons.Rounded.Layers
                        }
                        val tint = when (preset) {
                            KernelProfilePreset.BALANCED -> MaterialTheme.colorScheme.secondary
                            KernelProfilePreset.BATTERY -> MaterialTheme.colorScheme.primary
                            KernelProfilePreset.FAST_IO -> MaterialTheme.colorScheme.tertiary
                            KernelProfilePreset.MULTITASK -> MaterialTheme.colorScheme.primary
                        }
                        OutlinedButton(
                            onClick = { onApplyPreset(preset) },
                            enabled = !state.isApplying,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("kernel_preset_${preset.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 4.dp, vertical = 10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(
                                containerColor = if (selected) tint.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface
                            ),
                            border = BorderStroke(
                                width = if (selected) 1.5.dp else 1.dp,
                                color = if (selected) tint else MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                            )
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = preset.labelBn,
                                    tint = tint,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = preset.labelBn,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                    ),
                                    color = if (selected) tint else MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                if (state.isApplying) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "কার্নেল টিউন প্রয়োগ হচ্ছে… Root অনুমতি পপআপ এলে Grant চাপুন।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // Live compact readouts
                Spacer(modifier = Modifier.height(12.dp))
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    state.blockDevices.take(4).forEach { dev ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Storage,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = dev.name,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFamily = JetBrainsMonoFontFamily,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "${dev.currentScheduler} • ${dev.readAheadKb} KB",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    if (state.lmk.hasLegacyLmk) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "LMK minfree (MB)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = state.lmk.minFreeMb.joinToString(", "),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    } else if (state.lmk.swappiness != null || state.lmk.vfsCachePressure != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "VM Memory (lmkd)",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "swap=${state.lmk.swappiness ?: "—"} • vfs=${state.lmk.vfsCachePressure ?: "—"}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = MaterialTheme.colorScheme.tertiary
                            )
                        }
                    }
                }

                // Expandable Manual Tuning section
                Spacer(modifier = Modifier.height(8.dp))
                TextButton(
                    onClick = { expandedManual = !expandedManual },
                    modifier = Modifier.testTag("kernel_toggle_manual_btn")
                ) {
                    Icon(
                        imageVector = if (expandedManual) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (expandedManual) "ম্যানুয়াল টিউনিং লুকান" else "ম্যানুয়াল I/O ও LMK টিউনিং"
                    )
                }

                if (expandedManual) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        state.blockDevices.take(4).forEach { dev ->
                            BlockDeviceTuner(
                                device = dev,
                                allowedReadAheadKb = allowedReadAheadKb,
                                busy = state.isApplying,
                                onApply = { sched, ra -> onApplyBlockIo(dev, sched, ra) }
                            )
                        }

                        if (state.lmk.hasLegacyLmk) {
                            LegacyLmkTuner(
                                busy = state.isApplying,
                                onApplyPreset = onApplyLmkPreset
                            )
                        } else if (state.lmk.swappiness != null || state.lmk.vfsCachePressure != null) {
                            VmMemoryTuner(
                                initialSwappiness = state.lmk.swappiness ?: 60,
                                initialVfsCache = state.lmk.vfsCachePressure ?: 100,
                                busy = state.isApplying,
                                onApply = onApplyVmTunables
                            )
                        }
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
                    text = stringResource(R.string.kernel_safety_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun BlockDeviceTuner(
    device: BlockDeviceIoInfo,
    allowedReadAheadKb: List<Int>,
    busy: Boolean,
    onApply: (String, Int) -> Unit
) {
    var selectedSched by remember(device.name, device.currentScheduler) {
        mutableStateOf(device.currentScheduler)
    }
    var selectedRa by remember(device.name, device.readAheadKb) {
        mutableIntStateOf(
            allowedReadAheadKb.minByOrNull { kotlin.math.abs(it - device.readAheadKb) } ?: 512
        )
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "${device.name} I/O সেটিংস",
            style = MaterialTheme.typography.titleSmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            )
        )

        if (device.availableSchedulers.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                device.availableSchedulers.forEach { sched ->
                    FilterChip(
                        selected = selectedSched == sched,
                        onClick = { selectedSched = sched },
                        label = {
                            Text(
                                text = sched,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.primary
                        )
                    )
                }
            }
        }

        Text(
            text = "Read-Ahead বাফার (KB):",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            allowedReadAheadKb.forEach { kb ->
                FilterChip(
                    selected = selectedRa == kb,
                    onClick = { selectedRa = kb },
                    label = {
                        Text(
                            text = "${kb} KB",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily)
                        )
                    }
                )
            }
        }

        Button(
            onClick = { onApply(selectedSched, selectedRa) },
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kernel_apply_io_${device.name}"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            Text(text = "${device.name}-এ প্রয়োগ করুন", maxLines = 1)
        }
    }
}

@Composable
private fun LegacyLmkTuner(
    busy: Boolean,
    onApplyPreset: (LmkAggressiveness) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Low-Memory Killer (LMK minfree)",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LmkAggressiveness.entries.forEach { lvl ->
                OutlinedButton(
                    onClick = { onApplyPreset(lvl) },
                    enabled = !busy,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("kernel_lmk_${lvl.name.lowercase()}"),
                    shape = RoundedCornerShape(10.dp),
                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    Text(text = lvl.labelBn, maxLines = 1, style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun VmMemoryTuner(
    initialSwappiness: Int,
    initialVfsCache: Int,
    busy: Boolean,
    onApply: (Int, Int) -> Unit
) {
    var swapVal by remember(initialSwappiness) { mutableFloatStateOf(initialSwappiness.coerceIn(0, 100).toFloat()) }
    var vfsVal by remember(initialVfsCache) { mutableFloatStateOf(initialVfsCache.coerceIn(10, 200).toFloat()) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "VM মেমোরি টিউনার (Modern lmkd)",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("vm.swappiness", style = MaterialTheme.typography.labelSmall)
            Text(
                "${swapVal.roundToInt()}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.primary
            )
        }
        Slider(
            value = swapVal,
            onValueChange = { swapVal = it },
            valueRange = 0f..100f,
            enabled = !busy
        )

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("vm.vfs_cache_pressure", style = MaterialTheme.typography.labelSmall)
            Text(
                "${vfsVal.roundToInt()}",
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold
                ),
                color = MaterialTheme.colorScheme.secondary
            )
        }
        Slider(
            value = vfsVal,
            onValueChange = { vfsVal = it },
            valueRange = 10f..200f,
            enabled = !busy
        )

        Button(
            onClick = { onApply(swapVal.roundToInt(), vfsVal.roundToInt()) },
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("kernel_apply_vm_btn"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            Text(text = "VM মেমোরি মান প্রয়োগ করুন", maxLines = 1)
        }
    }
}
