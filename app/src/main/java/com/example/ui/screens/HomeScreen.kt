package com.example.ui.screens

import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryStd
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.BrightnessHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FlashlightOff
import androidx.compose.material.icons.rounded.FlashlightOn
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NetworkCheck
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.model.AppEntry
import com.example.model.DeviceTelemetry
import com.example.model.LauncherSettingsState
import com.example.model.PowerRamUiState
import com.example.model.TelemetryPoint
import com.example.ui.components.ConsoleSectionHeader
import com.example.ui.components.HomeQuickSearchCard
import com.example.ui.components.LiveTrendChartCard
import com.example.ui.components.PowerRamControlCard
import com.example.ui.components.QuickMemoCard
import com.example.ui.components.QuickToolTile
import com.example.ui.components.RenameAppLabelDialog
import com.example.ui.components.RootStatusPill
import com.example.ui.components.SystemHealthAlertBanner
import com.example.ui.components.SystemShortcutsGridCard
import com.example.ui.components.TelemetryGaugeCard
import com.example.ui.components.VolumeMediaCard
import com.example.ui.components.formatBytesShort
import com.example.ui.components.formatUptime
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.delay

@Composable
fun HomeScreen(
    telemetry: DeviceTelemetry,
    telemetryHistory: List<TelemetryPoint>,
    allApps: List<AppEntry>,
    pinnedApps: List<AppEntry>,
    searchQuery: String,
    settings: LauncherSettingsState,
    powerRamState: PowerRamUiState,
    shizukuReady: Boolean,
    torchOn: Boolean,
    torchAvailable: Boolean,
    isDefaultLauncher: Boolean,
    mediaVolume: Int,
    mediaMaxVolume: Int,
    ringVolume: Int,
    ringMaxVolume: Int,
    onSearchChange: (String) -> Unit,
    onOpenApps: () -> Unit,
    onOpenSystem: () -> Unit,
    onOpenSettings: () -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onUnpinApp: (String) -> Unit,
    onMovePinnedApp: (String, Int) -> Unit,
    onRenameApp: (String, String?) -> Unit,
    onMediaVolumeChange: (Int) -> Unit,
    onRingVolumeChange: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onMediaKey: (Int) -> Unit,
    onToggleTorch: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleNightDim: () -> Unit,
    onCleanRam: () -> Unit,
    onToggleUltraBatterySaver: (Boolean) -> Unit,
    onToggleSystemBatterySaver: () -> Unit,
    onSaveQuickNote: (String) -> Unit,
    onOpenSystemAction: (String) -> Unit,
    onSetDefaultLauncher: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editingPins by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<AppEntry?>(null) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(Unit) {
        while (true) {
            nowMillis = System.currentTimeMillis()
            delay(15_000L)
        }
    }

    val timePattern = if (settings.use24HourClock) "HH:mm" else "hh:mm"
    val timeText = remember(nowMillis, timePattern) {
        SimpleDateFormat(timePattern, Locale.US).format(Date(nowMillis))
    }
    val amPmText = remember(nowMillis, settings.use24HourClock) {
        if (settings.use24HourClock) "24H"
        else SimpleDateFormat("a", Locale.US).format(Date(nowMillis))
    }
    val dateText = remember(nowMillis) {
        SimpleDateFormat("EEEE, d MMM yyyy", Locale.getDefault()).format(Date(nowMillis))
    }

    val spacing = if (settings.compactMode) 12.dp else 16.dp
    val horizPad = if (settings.compactMode) 14.dp else 16.dp

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = horizPad,
            end = horizPad,
            top = 12.dp,
            bottom = 24.dp
        ),
        verticalArrangement = Arrangement.spacedBy(spacing)
    ) {
        // Hero Clock & Console Header Card
        item {
            ClockHeroCard(
                timeText = timeText,
                amPmText = amPmText,
                dateText = dateText,
                uptimeText = formatUptime(telemetry.uptimeMillis),
                deviceTitle = "${telemetry.manufacturer} ${telemetry.deviceModel}".trim()
                    .ifEmpty { "Android Console" },
                androidBadge = "API ${telemetry.sdkInt}",
                isRootedLikely = telemetry.rootInfo.isRootedLikely,
                keepScreenOn = settings.keepScreenOn,
                nightDimEnabled = settings.nightDimEnabled,
                compact = settings.compactMode,
                onRootPillClick = onOpenSystem,
                onToggleKeepAwake = onToggleKeepAwake,
                onToggleNightDim = onToggleNightDim
            )
        }

        // Real threshold-driven Health Alert Banner (high RAM, low battery, overheat, full storage)
        item {
            SystemHealthAlertBanner(
                telemetry = telemetry,
                onClick = onOpenSystem
            )
        }

        // Quick inline App Search Bar on Home
        item {
            HomeQuickSearchCard(
                query = searchQuery,
                allApps = allApps,
                hiddenPackages = settings.hiddenPackages,
                customLabels = settings.customLabels,
                onQueryChange = onSearchChange,
                onLaunchApp = onLaunchApp,
                onOpenDrawer = onOpenApps
            )
        }

        // Optional prompt banner to set RootDesk as Default Launcher
        if (!isDefaultLauncher) {
            item {
                AnimatedVisibility(visible = true, enter = fadeIn(), exit = fadeOut()) {
                    DefaultLauncherBanner(
                        onClick = onSetDefaultLauncher
                    )
                }
            }
        }

        // Live Telemetry 2x2 Grid
        if (settings.showTelemetryGauges) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(
                    title = stringResource(R.string.section_telemetry),
                    actionText = "বিস্তারিত",
                    onActionClick = onOpenSystem
                )
                val ramColor = if (telemetry.ramRatio > 0.85f) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
                val batteryColor = when {
                    telemetry.batteryPercent <= 18 && !telemetry.batteryCharging -> MaterialTheme.colorScheme.error
                    telemetry.batteryPercent <= 35 && !telemetry.batteryCharging -> MaterialTheme.colorScheme.tertiary
                    else -> MaterialTheme.colorScheme.primary
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryGaugeCard(
                        title = stringResource(R.string.metric_ram),
                        primaryValue = "${(telemetry.ramRatio * 100).toInt()}%",
                        subtitle = "${telemetry.ramAvailableMb} MB ফ্রি",
                        ratio = telemetry.ramRatio,
                        accentColor = ramColor,
                        icon = Icons.Rounded.Memory,
                        compact = settings.compactMode,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryGaugeCard(
                        title = stringResource(R.string.metric_storage),
                        primaryValue = "${(telemetry.storageRatio * 100).toInt()}%",
                        subtitle = "${formatBytesShort(telemetry.storageFreeBytes)} ফ্রি",
                        ratio = telemetry.storageRatio,
                        accentColor = MaterialTheme.colorScheme.secondary,
                        icon = Icons.Rounded.Storage,
                        compact = settings.compactMode,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TelemetryGaugeCard(
                        title = stringResource(R.string.metric_battery),
                        primaryValue = "${telemetry.batteryPercent}%",
                        subtitle = if (telemetry.batteryCharging) {
                            "চার্জিং • ${telemetry.batteryTempCelsius}°C"
                        } else {
                            "${telemetry.batteryTempCelsius}°C • ${telemetry.batteryVoltageMv}mV"
                        },
                        ratio = telemetry.batteryRatio,
                        accentColor = batteryColor,
                        icon = if (telemetry.batteryCharging) {
                            Icons.Rounded.BatteryChargingFull
                        } else {
                            Icons.Rounded.BatteryStd
                        },
                        compact = settings.compactMode,
                        modifier = Modifier.weight(1f)
                    )
                    TelemetryGaugeCard(
                        title = stringResource(R.string.metric_network),
                        primaryValue = telemetry.networkLabel,
                        subtitle = "${telemetry.cpuCores} কোর • Android ${telemetry.androidVersion}",
                        ratio = if (telemetry.isNetworkConnected) 1f else 0.12f,
                        accentColor = if (telemetry.isNetworkConnected) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        icon = Icons.Rounded.NetworkCheck,
                        compact = settings.compactMode,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
        }

        // Live RAM & Storage Trend Chart
        if (settings.showTrendChart) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ConsoleSectionHeader(title = stringResource(R.string.section_trend_chart))
                    LiveTrendChartCard(
                        history = telemetryHistory,
                        compact = settings.compactMode,
                        updateRateLabel = settings.pollingRate.shortLabel
                    )
                }
            }
        }

        // Quick Tools Dock
        if (settings.showQuickTools) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ConsoleSectionHeader(title = stringResource(R.string.section_quick_tools))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickToolTile(
                            label = stringResource(R.string.tool_flashlight),
                            icon = if (torchOn) Icons.Rounded.FlashlightOn else Icons.Rounded.FlashlightOff,
                            active = torchOn && torchAvailable,
                            testTag = "quick_tool_torch",
                            onClick = onToggleTorch,
                            modifier = Modifier.weight(1f)
                        )
                        QuickToolTile(
                            label = stringResource(R.string.tool_wifi),
                            icon = Icons.Rounded.Wifi,
                            active = telemetry.networkLabel == "Wi-Fi",
                            testTag = "quick_tool_wifi",
                            onClick = { onOpenSystemAction(Settings.ACTION_WIFI_SETTINGS) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickToolTile(
                            label = stringResource(R.string.tool_sound),
                            icon = Icons.Rounded.VolumeUp,
                            active = false,
                            testTag = "quick_tool_sound",
                            onClick = { onOpenSystemAction(Settings.ACTION_SOUND_SETTINGS) },
                            modifier = Modifier.weight(1f)
                        )
                        QuickToolTile(
                            label = stringResource(R.string.tool_settings),
                            icon = Icons.Rounded.Settings,
                            active = false,
                            testTag = "quick_tool_settings",
                            onClick = onOpenSettings,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        // Quick System Settings Shortcuts Grid
        if (settings.showSystemShortcuts) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ConsoleSectionHeader(title = stringResource(R.string.section_home_shortcuts_grid))
                    SystemShortcutsGridCard(
                        compact = settings.compactMode,
                        onOpenSystemAction = onOpenSystemAction
                    )
                }
            }
        }

        // Battery Saver & RAM Cleaner Card
        if (settings.showPowerRamCard) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ConsoleSectionHeader(title = stringResource(R.string.section_power_ram))
                    PowerRamControlCard(
                        telemetry = telemetry,
                        powerRamState = powerRamState,
                        ultraBatterySaverOn = settings.ultraBatterySaver,
                        shizukuReady = shizukuReady,
                        compact = settings.compactMode,
                        onCleanRam = onCleanRam,
                        onToggleUltraBatterySaver = onToggleUltraBatterySaver,
                        onToggleSystemBatterySaver = onToggleSystemBatterySaver
                    )
                }
            }
        }

        // Volume & Media Controls Card
        if (settings.showVolumeMedia) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ConsoleSectionHeader(title = stringResource(R.string.section_volume_media))
                    VolumeMediaCard(
                        mediaVolume = mediaVolume,
                        mediaMaxVolume = mediaMaxVolume,
                        ringVolume = ringVolume,
                        ringMaxVolume = ringMaxVolume,
                        compact = settings.compactMode,
                        onMediaVolumeChange = onMediaVolumeChange,
                        onRingVolumeChange = onRingVolumeChange,
                        onToggleMute = onToggleMute,
                        onMediaKey = onMediaKey
                    )
                }
            }
        }

        // Quick Memo / Reminder Card
        if (settings.showQuickNote) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ConsoleSectionHeader(title = stringResource(R.string.section_quick_note))
                    QuickMemoCard(
                        noteText = settings.quickNoteText,
                        compact = settings.compactMode,
                        onSaveNote = onSaveQuickNote
                    )
                }
            }
        }

        // Pinned Apps Dock
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(
                    title = stringResource(R.string.section_pinned_apps),
                    actionText = if (pinnedApps.size > 1) {
                        stringResource(if (editingPins) R.string.action_done_pins else R.string.action_manage_pins)
                    } else {
                        stringResource(R.string.action_open_drawer)
                    },
                    onActionClick = {
                        if (pinnedApps.size > 1) {
                            editingPins = !editingPins
                        } else {
                            onOpenApps()
                        }
                    }
                )
                if (pinnedApps.isEmpty()) {
                    editingPins = false
                    EmptyPinnedCard(onOpenApps = onOpenApps)
                } else {
                    PinnedAppsGrid(
                        apps = pinnedApps,
                        customLabels = settings.customLabels,
                        columns = settings.gridColumns,
                        editing = editingPins,
                        onLaunchApp = onLaunchApp,
                        onUnpinApp = onUnpinApp,
                        onMovePinnedApp = onMovePinnedApp,
                        onRenameApp = { renameTarget = it }
                    )
                }
            }
        }
    }

    renameTarget?.let { app ->
        RenameAppLabelDialog(
            app = app,
            currentCustomLabel = settings.customLabels[app.packageName],
            onDismiss = { renameTarget = null },
            onSave = { newLabel ->
                renameTarget = null
                onRenameApp(app.packageName, newLabel)
            }
        )
    }
}

@Composable
private fun ClockHeroCard(
    timeText: String,
    amPmText: String,
    dateText: String,
    uptimeText: String,
    deviceTitle: String,
    androidBadge: String,
    isRootedLikely: Boolean,
    keepScreenOn: Boolean,
    nightDimEnabled: Boolean,
    compact: Boolean,
    onRootPillClick: () -> Unit,
    onToggleKeepAwake: () -> Unit,
    onToggleNightDim: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Image(
                painter = painterResource(id = R.drawable.img_console_backdrop),
                contentDescription = stringResource(R.string.cd_backdrop),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .matchParentSize()
                    .alpha(0.38f)
            )
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.50f),
                                MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                            )
                        )
                    )
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(if (compact) 16.dp else 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    RootStatusPill(
                        isRootedLikely = isRootedLikely,
                        onClick = onRootPillClick
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onToggleNightDim,
                            modifier = Modifier.testTag("toggle_night_dim_hero"),
                            shape = RoundedCornerShape(999.dp),
                            color = if (nightDimEnabled) {
                                MaterialTheme.colorScheme.tertiaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (nightDimEnabled) {
                                    MaterialTheme.colorScheme.tertiary.copy(alpha = 0.55f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                }
                            )
                        ) {
                            Box(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.NightsStay,
                                    contentDescription = stringResource(R.string.tool_night_dim),
                                    tint = if (nightDimEnabled) {
                                        MaterialTheme.colorScheme.tertiary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }

                        Surface(
                            onClick = onToggleKeepAwake,
                            modifier = Modifier.testTag("toggle_keep_awake_hero"),
                            shape = RoundedCornerShape(999.dp),
                            color = if (keepScreenOn) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            },
                            border = BorderStroke(
                                1.dp,
                                if (keepScreenOn) {
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                                } else {
                                    MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
                                }
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = if (keepScreenOn) {
                                        Icons.Rounded.BrightnessHigh
                                    } else {
                                        Icons.Rounded.Bedtime
                                    },
                                    contentDescription = stringResource(
                                        if (keepScreenOn) R.string.tool_awake_on else R.string.tool_awake_off
                                    ),
                                    tint = if (keepScreenOn) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = stringResource(
                                        if (keepScreenOn) R.string.tool_awake_on else R.string.tool_awake_off
                                    ),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (keepScreenOn) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(if (compact) 14.dp else 20.dp))

                Row(verticalAlignment = Alignment.Bottom) {
                    Text(
                        text = timeText,
                        style = if (compact) {
                            MaterialTheme.typography.displayMedium
                        } else {
                            MaterialTheme.typography.displayLarge
                        },
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = amPmText,
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 14.sp
                        ),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )
                }

                Text(
                    text = dateText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.background.copy(alpha = 0.55f))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = deviceTitle,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMonoFontFamily
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "UP $uptimeText • $androidBadge",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }
}

@Composable
private fun DefaultLauncherBanner(onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("default_launcher_banner"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.PushPin,
                contentDescription = stringResource(R.string.settings_set_default_title),
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.settings_set_default_title),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "হোম বাটন থেকে সরাসরি RootDesk ব্যবহার করুন",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
private fun EmptyPinnedCard(onOpenApps: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = R.drawable.img_empty_pinned),
                contentDescription = stringResource(R.string.cd_empty_pinned),
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(128.dp)
                    .clip(RoundedCornerShape(16.dp))
            )
            Spacer(modifier = Modifier.height(14.dp))
            Text(
                text = stringResource(R.string.empty_pinned_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = stringResource(R.string.empty_pinned_subtitle),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(14.dp))
            Button(
                onClick = onOpenApps,
                modifier = Modifier.testTag("empty_pinned_open_apps_btn"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                )
            ) {
                Icon(
                    imageVector = Icons.Rounded.Apps,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(text = stringResource(R.string.action_open_drawer))
            }
        }
    }
}

@Composable
private fun PinnedAppsGrid(
    apps: List<AppEntry>,
    customLabels: Map<String, String>,
    columns: Int,
    editing: Boolean,
    onLaunchApp: (AppEntry) -> Unit,
    onUnpinApp: (String) -> Unit,
    onMovePinnedApp: (String, Int) -> Unit,
    onRenameApp: (AppEntry) -> Unit
) {
    val safeColumns = if (editing) 2 else columns.coerceIn(3, 5)
    val indexed = remember(apps) { apps.withIndex().toList() }
    val rows = remember(indexed, safeColumns) { indexed.chunked(safeColumns) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { (idx, app) ->
                    PinnedAppTile(
                        app = app,
                        displayLabel = customLabels[app.packageName] ?: app.label,
                        editing = editing,
                        canMoveLeft = idx > 0,
                        canMoveRight = idx < apps.lastIndex,
                        onLaunch = { onLaunchApp(app) },
                        onUnpin = { onUnpinApp(app.packageName) },
                        onMoveLeft = { onMovePinnedApp(app.packageName, -1) },
                        onMoveRight = { onMovePinnedApp(app.packageName, 1) },
                        onRename = { onRenameApp(app) },
                        modifier = Modifier.weight(1f)
                    )
                }
                repeat(safeColumns - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PinnedAppTile(
    app: AppEntry,
    displayLabel: String,
    editing: Boolean,
    canMoveLeft: Boolean,
    canMoveRight: Boolean,
    onLaunch: () -> Unit,
    onUnpin: () -> Unit,
    onMoveLeft: () -> Unit,
    onMoveRight: () -> Unit,
    onRename: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(18.dp))
            .clickable(enabled = !editing, onClick = onLaunch)
            .testTag("pinned_app_${app.packageName}"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (editing) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
            } else {
                MaterialTheme.colorScheme.outline.copy(alpha = 0.5f)
            }
        )
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                if (app.icon != null) {
                    Image(
                        bitmap = app.icon,
                        contentDescription = displayLabel,
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                } else {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = displayLabel.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = displayLabel,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = TextAlign.Center
                )
                if (editing) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onMoveLeft,
                            enabled = canMoveLeft,
                            modifier = Modifier.testTag("move_left_${app.packageName}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                                contentDescription = stringResource(R.string.cd_move_left),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        IconButton(
                            onClick = onRename,
                            modifier = Modifier.testTag("rename_btn_${app.packageName}")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = stringResource(R.string.cd_rename_app),
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        IconButton(
                            onClick = onMoveRight,
                            enabled = canMoveRight,
                            modifier = Modifier.testTag("move_right_${app.packageName}")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                                contentDescription = stringResource(R.string.cd_move_right),
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }

            IconButton(
                onClick = onUnpin,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .testTag("unpin_btn_${app.packageName}")
            ) {
                Box(
                    modifier = Modifier
                        .size(20.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.9f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.action_unpin_home),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(12.dp)
                    )
                }
            }
        }
    }
}
