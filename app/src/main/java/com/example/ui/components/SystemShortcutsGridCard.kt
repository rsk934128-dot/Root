package com.example.ui.components

import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatterySaver
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

private data class SystemShortcutItem(
    val label: String,
    val icon: ImageVector,
    val action: String,
    val testTag: String,
    val useSecondaryTint: Boolean = false
)

@Composable
fun SystemShortcutsGridCard(
    compact: Boolean,
    onOpenSystemAction: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val items = listOf(
        SystemShortcutItem("Wi-Fi", Icons.Rounded.Wifi, Settings.ACTION_WIFI_SETTINGS, "home_shortcut_wifi", true),
        SystemShortcutItem("ব্লুটুথ", Icons.Rounded.Bluetooth, Settings.ACTION_BLUETOOTH_SETTINGS, "home_shortcut_bt", true),
        SystemShortcutItem("ডিসপ্লে", Icons.Rounded.Brightness6, Settings.ACTION_DISPLAY_SETTINGS, "home_shortcut_display"),
        SystemShortcutItem("সাউন্ড", Icons.Rounded.VolumeUp, Settings.ACTION_SOUND_SETTINGS, "home_shortcut_sound"),
        SystemShortcutItem("ব্যাটারি", Icons.Rounded.BatterySaver, Settings.ACTION_BATTERY_SAVER_SETTINGS, "home_shortcut_battery"),
        SystemShortcutItem("অ্যাপস", Icons.Rounded.Apps, Settings.ACTION_APPLICATION_SETTINGS, "home_shortcut_apps", true),
        SystemShortcutItem("ডেভেলপার", Icons.Rounded.Code, Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS, "home_shortcut_dev"),
        SystemShortcutItem("ডিভাইস", Icons.Rounded.PhoneAndroid, Settings.ACTION_DEVICE_INFO_SETTINGS, "home_shortcut_device", true)
    )
    val rows = items.chunked(4)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 10.dp else 12.dp),
            verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
        ) {
            rows.forEach { rowItems ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)
                ) {
                    rowItems.forEach { item ->
                        val tint = if (item.useSecondaryTint) {
                            MaterialTheme.colorScheme.secondary
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                        Surface(
                            onClick = { onOpenSystemAction(item.action) },
                            modifier = Modifier
                                .weight(1f)
                                .testTag(item.testTag),
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 4.dp, vertical = if (compact) 9.dp else 11.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(tint.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = item.label,
                                        tint = tint,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = item.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = MaterialTheme.typography.labelMedium.fontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
