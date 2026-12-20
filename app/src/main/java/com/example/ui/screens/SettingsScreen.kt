package com.example.ui.screens

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccessTime
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DensitySmall
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.FileUpload
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.ScreenLockPortrait
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.StickyNote2
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AccentPreset
import com.example.model.AppIconSize
import com.example.model.LauncherSettingsState
import com.example.model.PollingRate
import com.example.ui.components.ConsoleSectionHeader
import com.example.ui.theme.CyberCyan
import com.example.ui.theme.SignalEmerald
import com.example.ui.theme.TacticalAmber

@Composable
fun SettingsScreen(
    settings: LauncherSettingsState,
    isDefaultLauncher: Boolean,
    onSetDefaultLauncher: () -> Unit,
    onDarkModeChange: (Boolean) -> Unit,
    onAmoledBlackChange: (Boolean) -> Unit,
    onKeepAwakeChange: (Boolean) -> Unit,
    on24HourClockChange: (Boolean) -> Unit,
    onCompactModeChange: (Boolean) -> Unit,
    onNightDimChange: (Boolean) -> Unit,
    onNightDimStrengthChange: (Float) -> Unit,
    onAccentSelect: (AccentPreset) -> Unit,
    onGridColumnsSelect: (Int) -> Unit,
    onDrawerColumnsSelect: (Int) -> Unit,
    onDrawerIconSizeSelect: (AppIconSize) -> Unit,
    onPollingRateSelect: (PollingRate) -> Unit,
    onShowTelemetryGaugesChange: (Boolean) -> Unit,
    onShowTrendChartChange: (Boolean) -> Unit,
    onShowQuickToolsChange: (Boolean) -> Unit,
    onShowSystemShortcutsChange: (Boolean) -> Unit,
    onShowPowerRamCardChange: (Boolean) -> Unit,
    onShowVolumeMediaChange: (Boolean) -> Unit,
    onShowQuickNoteChange: (Boolean) -> Unit,
    onClearRecent: () -> Unit,
    onClearHidden: () -> Unit,
    onExportBackup: () -> Unit,
    onImportBackup: () -> Unit,
    onResetAllSettings: () -> Unit,
    onOpenSystemAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    var confirmResetOpen by remember { mutableStateOf(false) }
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        // Default Home Launcher Card
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = if (isDefaultLauncher) {
                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                } else {
                    MaterialTheme.colorScheme.surface
                },
                border = BorderStroke(
                    1.dp,
                    if (isDefaultLauncher) {
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                    } else {
                        MaterialTheme.colorScheme.outline.copy(alpha = 0.55f)
                    }
                )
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
                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = if (isDefaultLauncher) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.Home
                                },
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = stringResource(
                                    if (isDefaultLauncher) {
                                        R.string.settings_default_active
                                    } else {
                                        R.string.settings_set_default_title
                                    }
                                ),
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = stringResource(R.string.settings_set_default_desc),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                    Button(
                        onClick = onSetDefaultLauncher,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_set_default_btn"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        )
                    ) {
                        Text(text = stringResource(R.string.settings_set_default_btn))
                    }
                }
            }
        }

        // Display & Console Toggles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_appearance))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        SettingSwitchRow(
                            label = stringResource(R.string.setting_dark_mode),
                            icon = Icons.Rounded.DarkMode,
                            checked = settings.darkMode,
                            testTag = "switch_dark_mode",
                            onCheckedChange = onDarkModeChange
                        )
                        if (settings.darkMode) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                            SettingSwitchRow(
                                label = stringResource(R.string.setting_amoled_black),
                                icon = Icons.Rounded.Contrast,
                                checked = settings.amoledBlack,
                                testTag = "switch_amoled_black",
                                onCheckedChange = onAmoledBlackChange
                            )
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.setting_keep_awake),
                            icon = Icons.Rounded.ScreenLockPortrait,
                            checked = settings.keepScreenOn,
                            testTag = "switch_keep_awake",
                            onCheckedChange = onKeepAwakeChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.setting_24h_clock),
                            icon = Icons.Rounded.AccessTime,
                            checked = settings.use24HourClock,
                            testTag = "switch_24h_clock",
                            onCheckedChange = on24HourClockChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.setting_compact_mode),
                            icon = Icons.Rounded.DensitySmall,
                            checked = settings.compactMode,
                            testTag = "switch_compact_mode",
                            onCheckedChange = onCompactModeChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.setting_night_dim),
                            icon = Icons.Rounded.NightsStay,
                            checked = settings.nightDimEnabled,
                            testTag = "switch_night_dim",
                            onCheckedChange = onNightDimChange
                        )
                        if (settings.nightDimEnabled) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = stringResource(R.string.setting_night_dim_strength),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "${(settings.nightDimStrength * 100).toInt()}%",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.tertiary
                                    )
                                }
                                Slider(
                                    value = settings.nightDimStrength.coerceIn(0.15f, 0.60f),
                                    onValueChange = onNightDimStrengthChange,
                                    valueRange = 0.15f..0.60f,
                                    modifier = Modifier.testTag("slider_night_dim_strength"),
                                    colors = SliderDefaults.colors(
                                        thumbColor = MaterialTheme.colorScheme.tertiary,
                                        activeTrackColor = MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Accent Color Selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setting_accent_color),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AccentPresetOption(
                                    preset = AccentPreset.EMERALD,
                                    swatch = SignalEmerald,
                                    selected = settings.accentPreset == AccentPreset.EMERALD,
                                    onClick = { onAccentSelect(AccentPreset.EMERALD) },
                                    modifier = Modifier.weight(1f)
                                )
                                AccentPresetOption(
                                    preset = AccentPreset.AMBER,
                                    swatch = TacticalAmber,
                                    selected = settings.accentPreset == AccentPreset.AMBER,
                                    onClick = { onAccentSelect(AccentPreset.AMBER) },
                                    modifier = Modifier.weight(1f)
                                )
                                AccentPresetOption(
                                    preset = AccentPreset.CYAN,
                                    swatch = CyberCyan,
                                    selected = settings.accentPreset == AccentPreset.CYAN,
                                    onClick = { onAccentSelect(AccentPreset.CYAN) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Grid Columns Selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setting_grid_columns),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOf(3, 4, 5).forEach { cols ->
                                    val selected = settings.gridColumns == cols
                                    Surface(
                                        onClick = { onGridColumnsSelect(cols) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("grid_col_$cols"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                            }
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$cols কলাম",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Drawer Columns Selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setting_drawer_columns),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                listOf(3, 4, 5).forEach { cols ->
                                    val selected = settings.drawerColumns == cols
                                    Surface(
                                        onClick = { onDrawerColumnsSelect(cols) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("drawer_col_$cols"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                            }
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "$cols কলাম",
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Drawer Icon Size Selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setting_drawer_icon_size),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                AppIconSize.entries.forEach { sizeOption ->
                                    val selected = settings.drawerIconSize == sizeOption
                                    Surface(
                                        onClick = { onDrawerIconSizeSelect(sizeOption) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("drawer_icon_size_${sizeOption.key}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                            }
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 12.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = sizeOption.labelBn,
                                                style = MaterialTheme.typography.labelLarge,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))

                        // Telemetry Polling Rate Selector
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 12.dp)
                        ) {
                            Text(
                                text = stringResource(R.string.setting_polling_rate),
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                PollingRate.entries.forEach { rate ->
                                    val selected = settings.pollingRate == rate
                                    Surface(
                                        onClick = { onPollingRateSelect(rate) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("polling_rate_${rate.key}"),
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        },
                                        border = BorderStroke(
                                            1.dp,
                                            if (selected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
                                            }
                                        )
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = rate.labelBn,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = if (selected) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.onSurface
                                                },
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Home Screen Cards Visibility Toggles
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_home_cards))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)) {
                        SettingSwitchRow(
                            label = stringResource(R.string.card_toggle_gauges),
                            icon = Icons.Rounded.Memory,
                            checked = settings.showTelemetryGauges,
                            testTag = "switch_show_gauges",
                            onCheckedChange = onShowTelemetryGaugesChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.card_toggle_trend),
                            icon = Icons.Rounded.ShowChart,
                            checked = settings.showTrendChart,
                            testTag = "switch_show_trend",
                            onCheckedChange = onShowTrendChartChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.card_toggle_quick_tools),
                            icon = Icons.Rounded.Tune,
                            checked = settings.showQuickTools,
                            testTag = "switch_show_quick_tools",
                            onCheckedChange = onShowQuickToolsChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.card_toggle_system_shortcuts),
                            icon = Icons.Rounded.GridView,
                            checked = settings.showSystemShortcuts,
                            testTag = "switch_show_system_shortcuts",
                            onCheckedChange = onShowSystemShortcutsChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.card_toggle_power_ram),
                            icon = Icons.Rounded.BatterySaver,
                            checked = settings.showPowerRamCard,
                            testTag = "switch_show_power_ram",
                            onCheckedChange = onShowPowerRamCardChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.card_toggle_volume_media),
                            icon = Icons.Rounded.VolumeUp,
                            checked = settings.showVolumeMedia,
                            testTag = "switch_show_volume_media",
                            onCheckedChange = onShowVolumeMediaChange
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        SettingSwitchRow(
                            label = stringResource(R.string.card_toggle_quick_note),
                            icon = Icons.Rounded.StickyNote2,
                            checked = settings.showQuickNote,
                            testTag = "switch_show_quick_note",
                            onCheckedChange = onShowQuickNoteChange
                        )
                    }
                }
            }
        }

        // App Drawer Management
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_drawer_mgmt))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        ShortcutRow(
                            label = "${stringResource(R.string.action_clear_recent)} (${settings.recentPackages.size})",
                            icon = Icons.Rounded.History,
                            testTag = "settings_clear_recent",
                            onClick = onClearRecent
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ShortcutRow(
                            label = "${stringResource(R.string.action_unhide_all)} (${settings.hiddenPackages.size})",
                            icon = Icons.Rounded.Visibility,
                            testTag = "settings_unhide_all",
                            onClick = onClearHidden
                        )
                    }
                }
            }
        }

        // JSON Backup & Restore
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_backup))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = stringResource(R.string.backup_desc),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Button(
                                onClick = onExportBackup,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_export_backup_btn"),
                                shape = RoundedCornerShape(14.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                )
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileUpload,
                                    contentDescription = stringResource(R.string.action_export_backup),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "ব্যাকআপ", maxLines = 1)
                            }
                            OutlinedButton(
                                onClick = onImportBackup,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_import_backup_btn"),
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FileDownload,
                                    contentDescription = stringResource(R.string.action_import_backup),
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(text = "রিস্টোর", maxLines = 1)
                            }
                        }
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        OutlinedButton(
                            onClick = { confirmResetOpen = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_reset_all_btn"),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.RestartAlt,
                                contentDescription = stringResource(R.string.action_reset_all),
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(text = stringResource(R.string.action_reset_all), maxLines = 1)
                        }
                    }
                }
            }
        }

        // System Shortcuts
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ConsoleSectionHeader(title = stringResource(R.string.section_system_shortcuts))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)) {
                        ShortcutRow(
                            label = stringResource(R.string.shortcut_developer),
                            icon = Icons.Rounded.Code,
                            testTag = "shortcut_developer",
                            onClick = {
                                onOpenSystemAction(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS)
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ShortcutRow(
                            label = stringResource(R.string.shortcut_about_phone),
                            icon = Icons.Rounded.PhoneAndroid,
                            testTag = "shortcut_about",
                            onClick = { onOpenSystemAction(Settings.ACTION_DEVICE_INFO_SETTINGS) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ShortcutRow(
                            label = stringResource(R.string.shortcut_display),
                            icon = Icons.Rounded.Brightness6,
                            testTag = "shortcut_display",
                            onClick = { onOpenSystemAction(Settings.ACTION_DISPLAY_SETTINGS) }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ShortcutRow(
                            label = stringResource(R.string.shortcut_battery),
                            icon = Icons.Rounded.BatterySaver,
                            testTag = "shortcut_battery",
                            onClick = {
                                onOpenSystemAction(Settings.ACTION_BATTERY_SAVER_SETTINGS)
                            }
                        )
                        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
                        ShortcutRow(
                            label = stringResource(R.string.shortcut_storage),
                            icon = Icons.Rounded.Storage,
                            testTag = "shortcut_storage",
                            onClick = {
                                onOpenSystemAction(Settings.ACTION_INTERNAL_STORAGE_SETTINGS)
                            }
                        )
                    }
                }
            }
        }

        // Footer Note
        item {
            Text(
                text = stringResource(R.string.settings_safety_footer),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 6.dp)
            )
        }
    }

    if (confirmResetOpen) {
        AlertDialog(
            onDismissRequest = { confirmResetOpen = false },
            containerColor = MaterialTheme.colorScheme.surface,
            title = {
                Text(
                    text = stringResource(R.string.dialog_reset_title),
                    style = MaterialTheme.typography.titleLarge
                )
            },
            text = {
                Text(
                    text = stringResource(R.string.dialog_reset_body),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmResetOpen = false
                        onResetAllSettings()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.testTag("confirm_reset_all_btn")
                ) {
                    Text(text = stringResource(R.string.action_confirm_reset))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmResetOpen = false }) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingSwitchRow(
    label: String,
    icon: ImageVector,
    checked: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            modifier = Modifier.testTag(testTag),
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary
            )
        )
    }
}

@Composable
private fun AccentPresetOption(
    preset: AccentPreset,
    swatch: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        modifier = modifier.testTag("accent_${preset.key}"),
        shape = RoundedCornerShape(14.dp),
        color = if (selected) {
            swatch.copy(alpha = 0.16f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) swatch else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f)
        )
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .clip(CircleShape)
                    .background(swatch)
                    .border(1.dp, Color.White.copy(alpha = 0.35f), CircleShape)
            )
            Spacer(modifier = Modifier.width(6.dp))
            Text(
                text = preset.labelBn,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun ShortcutRow(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(testTag),
        shape = RoundedCornerShape(12.dp),
        color = Color.Transparent
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
