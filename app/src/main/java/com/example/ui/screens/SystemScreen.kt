package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Sensors
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.DeviceTelemetry
import com.example.model.RootCheckItem
import com.example.model.SensorInfo
import com.example.model.ShizukuCommandPreset
import com.example.model.ShizukuState
import com.example.ui.components.ConsoleSectionHeader
import com.example.ui.components.NetworkDiagnosticsCard
import com.example.ui.components.ResourceProgressBar
import com.example.ui.components.ShizukuCard
import com.example.ui.components.formatBytesShort
import com.example.ui.components.formatUptime
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun SystemScreen(
    telemetry: DeviceTelemetry,
    shizukuState: ShizukuState,
    onRefresh: () -> Unit,
    onCopyReport: () -> Unit,
    onShareReport: () -> Unit,
    onOpenWifiSettings: () -> Unit,
    onRefreshShizuku: () -> Unit,
    onRequestShizukuPermission: () -> Unit,
    onOpenShizukuApp: () -> Unit,
    onOpenDeveloperOptions: () -> Unit,
    onCopyAdbCommand: () -> Unit,
    onRunShizukuCommand: (ShizukuCommandPreset) -> Unit,
    onCopyShizukuOutput: (String) -> Unit,
    onClearShizukuOutput: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showAllSensors by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = stringResource(R.string.system_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }

        // Root Environment Status Banner
        item {
            val isRooted = telemetry.rootInfo.isRootedLikely
            val accent = if (isRooted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.tertiary
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = accent.copy(alpha = 0.12f),
                border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(accent.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isRooted) {
                                    Icons.Rounded.VerifiedUser
                                } else {
                                    Icons.Rounded.Shield
                                },
                                contentDescription = telemetry.rootInfo.statusSummary,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = telemetry.rootInfo.statusSummary,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = accent
                            )
                            Text(
                                text = "বিল্ড ট্যাগ: ${telemetry.rootInfo.buildTags}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onRefresh,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("system_refresh_btn"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = accent,
                                contentColor = MaterialTheme.colorScheme.background
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh_telemetry),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.system_refresh),
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onCopyReport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("system_copy_report_btn"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = stringResource(R.string.cd_copy_report),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.system_copy_report),
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = onShareReport,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("system_share_report_btn"),
                            shape = RoundedCornerShape(14.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 10.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Share,
                                contentDescription = stringResource(R.string.system_share_report),
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = stringResource(R.string.system_share_report),
                                maxLines = 1
                            )
                        }
                    }
                }
            }
        }

        // Shizuku Privileged Console & Safe Command Runner
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_shizuku))
                ShizukuCard(
                    state = shizukuState,
                    onRefresh = onRefreshShizuku,
                    onRequestPermission = onRequestShizukuPermission,
                    onOpenShizukuApp = onOpenShizukuApp,
                    onOpenDeveloperOptions = onOpenDeveloperOptions,
                    onCopyAdbCommand = onCopyAdbCommand,
                    onRunCommand = onRunShizukuCommand,
                    onCopyOutput = onCopyShizukuOutput,
                    onClearOutput = onClearShizukuOutput
                )
            }
        }

        // Read-Only Root Checks Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_root_check))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        telemetry.rootInfo.checks.forEachIndexed { index, item ->
                            RootCheckRow(item = item)
                            if (index < telemetry.rootInfo.checks.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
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
                                text = stringResource(R.string.root_note),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Memory & Storage Resource Bars
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_resources))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        ResourceProgressBar(
                            label = "RAM মেমোরি",
                            valueText = "${telemetry.ramUsedMb} / ${telemetry.ramTotalMb} MB",
                            detailText = "ফ্রি: ${telemetry.ramAvailableMb} MB" +
                                if (telemetry.ramLowMemory) " • লো মেমোরি সতর্কতা" else "",
                            ratio = telemetry.ramRatio,
                            color = if (telemetry.ramRatio > 0.85f) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        )
                        ResourceProgressBar(
                            label = "অভ্যন্তরীণ স্টোরেজ",
                            valueText = "${formatBytesShort(telemetry.storageUsedBytes)} / ${formatBytesShort(telemetry.storageTotalBytes)}",
                            detailText = "ফ্রি: ${formatBytesShort(telemetry.storageFreeBytes)}",
                            ratio = telemetry.storageRatio,
                            color = MaterialTheme.colorScheme.secondary
                        )
                        ResourceProgressBar(
                            label = "ব্যাটারি স্বাস্থ্য/চার্জ",
                            valueText = "${telemetry.batteryPercent}%",
                            detailText = "তাপমাত্রা: ${telemetry.batteryTempCelsius}°C • ভোল্টেজ: ${telemetry.batteryVoltageMv} mV",
                            ratio = telemetry.batteryRatio,
                            color = if (telemetry.batteryPercent <= 20 && !telemetry.batteryCharging) {
                                MaterialTheme.colorScheme.error
                            } else {
                                MaterialTheme.colorScheme.tertiary
                            }
                        )
                    }
                }
            }
        }

        // Wi-Fi & Network Connection Diagnostics Card (Read-Only)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_network_diag))
                NetworkDiagnosticsCard(
                    diagnostics = telemetry.networkDiagnostics,
                    onOpenWifiSettings = onOpenWifiSettings
                )
            }
        }

        // Battery Health & Display Diagnostics Card
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_battery_display))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    val diagSpecs = listOf(
                        "ব্যাটারি হেলথ" to telemetry.batteryHealthLabel,
                        "পাওয়ার উৎস" to telemetry.batteryPowerSource,
                        "ব্যাটারি প্রযুক্তি" to telemetry.batteryTechnology,
                        "ডিসপ্লে রেজোলিউশন" to telemetry.display.resolutionPx,
                        "পিক্সেল ঘনত্ব (DPI)" to "${telemetry.display.densityDpi} dpi (${telemetry.display.densityBucket})",
                        "রিফ্রেশ রেট" to String.format(Locale.US, "%.0f Hz", telemetry.display.refreshRateHz),
                        "স্ক্রিন সাইজ (আনুমানিক)" to if (telemetry.display.diagonalInches > 0f) {
                            String.format(Locale.US, "%.2f ইঞ্চি", telemetry.display.diagonalInches)
                        } else "অজানা"
                    )
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        diagSpecs.forEachIndexed { index, (label, value) ->
                            SpecRow(label = label, value = value)
                            if (index < diagSpecs.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Hardware Sensors List Card (Read-Only)
        if (telemetry.sensors.isNotEmpty()) {
            item {
                val visibleSensors = if (showAllSensors) {
                    telemetry.sensors
                } else {
                    telemetry.sensors.take(6)
                }
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ConsoleSectionHeader(
                        title = "${stringResource(R.string.section_sensors)} • ${telemetry.sensors.size}টি",
                        actionText = if (telemetry.sensors.size > 6) {
                            if (showAllSensors) "সংক্ষিপ্ত" else "সব দেখুন"
                        } else null,
                        onActionClick = if (telemetry.sensors.size > 6) {
                            { showAllSensors = !showAllSensors }
                        } else null
                    )
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                            visibleSensors.forEachIndexed { index, sensor ->
                                SensorItemRow(sensor = sensor)
                                if (index < visibleSensors.lastIndex) {
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Device Specs Table
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_device_profile))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    val specs = listOf(
                        "মডেল" to "${telemetry.manufacturer} ${telemetry.deviceModel}",
                        "বোর্ড / হার্ডওয়্যার" to "${telemetry.board} / ${telemetry.hardware}",
                        "Android ভার্সন" to "${telemetry.androidVersion} (API ${telemetry.sdkInt})",
                        "সিকিউরিটি প্যাচ" to telemetry.securityPatch.ifBlank { "অজানা" },
                        "কার্নেল" to telemetry.kernelVersion,
                        "CPU কোর" to "${telemetry.cpuCores} কোর",
                        "প্রসেসর তথ্য" to telemetry.cpuHardware,
                        "CPU ABI" to telemetry.supportedAbis.ifBlank { "অজানা" },
                        "নেটওয়ার্ক" to telemetry.networkLabel,
                        "সিস্টেম আপটাইম" to formatUptime(telemetry.uptimeMillis)
                    )
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
                        specs.forEachIndexed { index, (label, value) ->
                            SpecRow(label = label, value = value)
                            if (index < specs.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RootCheckRow(item: RootCheckItem) {
    val dotColor = if (item.detected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (item.detected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "সনাক্ত",
                tint = dotColor,
                modifier = Modifier.size(18.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(dotColor)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = item.detail,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun SensorItemRow(sensor: SensorInfo) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Icon(
            imageVector = Icons.Rounded.Sensors,
            contentDescription = sensor.typeLabel,
            tint = MaterialTheme.colorScheme.secondary,
            modifier = Modifier.size(18.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = sensor.typeLabel,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${sensor.name} • ${sensor.vendor}",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = String.format(Locale.US, "%.2f mA", sensor.powerMa),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun SpecRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(0.42f)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Medium
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            modifier = Modifier.weight(0.58f)
        )
    }
}
