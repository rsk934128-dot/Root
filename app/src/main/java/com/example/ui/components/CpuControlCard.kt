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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import com.example.model.CpuClusterInfo
import com.example.model.CpuControlUiState
import com.example.model.CpuProfilePreset
import com.example.ui.theme.JetBrainsMonoFontFamily
import kotlin.math.roundToInt

@Composable
fun CpuControlCard(
    state: CpuControlUiState,
    onRefresh: () -> Unit,
    onApplyProfile: (CpuProfilePreset) -> Unit,
    onApplyCluster: (CpuClusterInfo, String, Long, Long) -> Unit,
    onResetDefaults: () -> Unit,
    modifier: Modifier = Modifier
) {
    var expandedManual by remember { mutableStateOf(false) }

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
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Speed,
                        contentDescription = stringResource(R.string.section_cpu_control),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.cpu_card_title),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (state.clusters.isNotEmpty()) {
                            "${state.clusters.size}টি CPU ক্লাস্টার সনাক্ত"
                        } else {
                            stringResource(R.string.cpu_card_subtitle)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isLoading && !state.isApplying,
                    modifier = Modifier.testTag("cpu_refresh_btn")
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

            if (state.clusters.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f))
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = state.errorMessage.ifBlank { stringResource(R.string.cpu_empty_hint) },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedButton(
                        onClick = onRefresh,
                        enabled = !state.isLoading,
                        modifier = Modifier.testTag("cpu_probe_btn"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Speed,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = stringResource(R.string.cpu_btn_read_clusters), maxLines = 1)
                    }
                }
            } else {
                // One-tap profile buttons
                Text(
                    text = stringResource(R.string.cpu_profiles_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CpuProfilePreset.entries.forEach { preset ->
                        val selected = state.activeProfile == preset
                        val icon = when (preset) {
                            CpuProfilePreset.BATTERY -> Icons.Rounded.BatterySaver
                            CpuProfilePreset.BALANCED -> Icons.Rounded.Tune
                            CpuProfilePreset.PERFORMANCE -> Icons.Rounded.Bolt
                        }
                        val tint = when (preset) {
                            CpuProfilePreset.BATTERY -> MaterialTheme.colorScheme.primary
                            CpuProfilePreset.BALANCED -> MaterialTheme.colorScheme.secondary
                            CpuProfilePreset.PERFORMANCE -> MaterialTheme.colorScheme.tertiary
                        }
                        OutlinedButton(
                            onClick = { onApplyProfile(preset) },
                            enabled = !state.isApplying,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("cpu_profile_${preset.name.lowercase()}"),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 10.dp),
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
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = when (preset) {
                                        CpuProfilePreset.BATTERY -> "ব্যাটারি"
                                        CpuProfilePreset.BALANCED -> "ব্যালেন্স"
                                        CpuProfilePreset.PERFORMANCE -> "স্পিড"
                                    },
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
                            text = "CPU সেটিংস প্রয়োগ হচ্ছে… Root অনুমতি পপআপ এলে Grant চাপুন।",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Live cluster summaries
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    state.clusters.forEach { cluster ->
                        CpuClusterSummaryBox(cluster = cluster)
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Expand manual per-cluster tuning + Reset button
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { expandedManual = !expandedManual },
                        modifier = Modifier.testTag("cpu_toggle_manual_btn")
                    ) {
                        Icon(
                            imageVector = if (expandedManual) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (expandedManual) "ম্যানুয়াল টিউনিং লুকান" else "ম্যানুয়াল টিউনিং"
                        )
                    }

                    TextButton(
                        onClick = onResetDefaults,
                        enabled = !state.isApplying,
                        modifier = Modifier.testTag("cpu_reset_defaults_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(text = "ডিফল্ট")
                    }
                }

                if (expandedManual) {
                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 6.dp),
                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        state.clusters.forEach { cluster ->
                            CpuClusterTuner(
                                cluster = cluster,
                                busy = state.isApplying,
                                onApply = { gov, minKhz, maxKhz ->
                                    onApplyCluster(cluster, gov, minKhz, maxKhz)
                                }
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
                    text = stringResource(R.string.cpu_safety_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun CpuClusterSummaryBox(cluster: CpuClusterInfo) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${cluster.id} • ${cluster.cpusLabel}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "${cluster.scalingMinMhz}–${cluster.scalingMaxMhz} MHz (HW: ${cluster.hwMinMhz}–${cluster.hwMaxMhz})",
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${cluster.currentMhz} MHz",
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = cluster.currentGovernor,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }
        }
        LinearProgressIndicator(
            progress = { cluster.currentRatio },
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(RoundedCornerShape(3.dp)),
            color = MaterialTheme.colorScheme.primary,
            trackColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)
        )
    }
}

@Composable
private fun CpuClusterTuner(
    cluster: CpuClusterInfo,
    busy: Boolean,
    onApply: (governor: String, minKhz: Long, maxKhz: Long) -> Unit
) {
    var selectedGov by remember(cluster.id, cluster.currentGovernor) {
        mutableStateOf(cluster.currentGovernor)
    }
    val freqSteps = remember(cluster.availableFrequenciesKhz, cluster.hwMinKhz, cluster.hwMaxKhz) {
        cluster.availableFrequenciesKhz.ifEmpty {
            listOf(cluster.hwMinKhz, cluster.hwMaxKhz).distinct().sorted()
        }
    }
    val maxIdx = (freqSteps.lastIndex).coerceAtLeast(1)

    val initialMinIdx = remember(freqSteps, cluster.scalingMinKhz) {
        freqSteps.indexOfFirst { it >= cluster.scalingMinKhz }.takeIf { it >= 0 } ?: 0
    }
    val initialMaxIdx = remember(freqSteps, cluster.scalingMaxKhz) {
        freqSteps.indexOfLast { it <= cluster.scalingMaxKhz }.takeIf { it >= 0 } ?: freqSteps.lastIndex
    }

    var minSlider by remember(cluster.id, initialMinIdx) { mutableFloatStateOf(initialMinIdx.toFloat()) }
    var maxSlider by remember(cluster.id, initialMaxIdx) { mutableFloatStateOf(initialMaxIdx.toFloat()) }

    val minIdx = minSlider.roundToInt().coerceIn(0, freqSteps.lastIndex)
    val maxIdxSel = maxSlider.roundToInt().coerceIn(minIdx, freqSteps.lastIndex)
    val selectedMinKhz = freqSteps[minIdx]
    val selectedMaxKhz = freqSteps[maxIdxSel]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "${cluster.id} ম্যানুয়াল কন্ট্রোল",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )

        if (cluster.availableGovernors.isNotEmpty()) {
            Text(
                text = "গভর্নর নির্বাচন:",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                cluster.availableGovernors.forEach { gov ->
                    FilterChip(
                        selected = selectedGov == gov,
                        onClick = { selectedGov = gov },
                        label = {
                            Text(
                                text = gov,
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

        if (freqSteps.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Min ফ্রিকোয়েন্সি",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${selectedMinKhz / 1000} MHz",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }
            Slider(
                value = minSlider,
                onValueChange = { next ->
                    minSlider = next.coerceAtMost(maxSlider)
                },
                valueRange = 0f..maxIdx.toFloat(),
                steps = (freqSteps.size - 2).coerceAtLeast(0),
                enabled = !busy
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Max ফ্রিকোয়েন্সি",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${selectedMaxKhz / 1000} MHz",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.secondary
                )
            }
            Slider(
                value = maxSlider,
                onValueChange = { next ->
                    maxSlider = next.coerceAtLeast(minSlider)
                },
                valueRange = 0f..maxIdx.toFloat(),
                steps = (freqSteps.size - 2).coerceAtLeast(0),
                enabled = !busy
            )
        }

        Button(
            onClick = { onApply(selectedGov, selectedMinKhz, selectedMaxKhz) },
            enabled = !busy,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("cpu_apply_${cluster.id.lowercase().replace(' ', '_')}"),
            shape = RoundedCornerShape(12.dp),
            contentPadding = PaddingValues(vertical = 10.dp)
        ) {
            Text(text = "${cluster.id}-এ প্রয়োগ করুন", maxLines = 1)
        }
    }
}
