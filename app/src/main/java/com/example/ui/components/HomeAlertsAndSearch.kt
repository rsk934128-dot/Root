package com.example.ui.components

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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.BatteryAlert
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeviceThermostat
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AppEntry
import com.example.model.DeviceTelemetry

private data class HealthAlert(
    val title: String,
    val detail: String,
    val icon: ImageVector,
    val isCritical: Boolean
)

@Composable
fun SystemHealthAlertBanner(
    telemetry: DeviceTelemetry,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val alerts = remember(
        telemetry.ramLowMemory,
        telemetry.ramRatio,
        telemetry.batteryPercent,
        telemetry.batteryCharging,
        telemetry.batteryTempCelsius,
        telemetry.storageRatio
    ) {
        buildList {
            if (telemetry.ramLowMemory || telemetry.ramRatio >= 0.85f) {
                add(
                    HealthAlert(
                        title = "RAM ব্যবহার খুব বেশি (${(telemetry.ramRatio * 100).toInt()}%)",
                        detail = "মাত্র ${telemetry.ramAvailableMb} MB ফ্রি আছে — অপ্রয়োজনীয় অ্যাপ বন্ধ করুন।",
                        icon = Icons.Rounded.Memory,
                        isCritical = telemetry.ramLowMemory || telemetry.ramRatio >= 0.92f
                    )
                )
            }
            if (telemetry.batteryPercent in 1..20 && !telemetry.batteryCharging) {
                add(
                    HealthAlert(
                        title = "ব্যাটারি কম (${telemetry.batteryPercent}%)",
                        detail = "ফোনটি চার্জারে যুক্ত করুন অথবা ব্যাটারি সেভার চালু করুন।",
                        icon = Icons.Rounded.BatteryAlert,
                        isCritical = telemetry.batteryPercent <= 12
                    )
                )
            }
            if (telemetry.batteryTempCelsius >= 43f) {
                add(
                    HealthAlert(
                        title = "ব্যাটারির তাপমাত্রা বেশি (${telemetry.batteryTempCelsius}°C)",
                        detail = "ডিভাইস কিছুক্ষণ ঠাণ্ডা হতে দিন।",
                        icon = Icons.Rounded.DeviceThermostat,
                        isCritical = telemetry.batteryTempCelsius >= 46f
                    )
                )
            }
            if (telemetry.storageRatio >= 0.90f) {
                add(
                    HealthAlert(
                        title = "স্টোরেজ প্রায় পূর্ণ (${(telemetry.storageRatio * 100).toInt()}%)",
                        detail = "মাত্র ${formatBytesShort(telemetry.storageFreeBytes)} ফাঁকা আছে।",
                        icon = Icons.Rounded.Storage,
                        isCritical = telemetry.storageRatio >= 0.95f
                    )
                )
            }
        }
    }

    if (alerts.isEmpty()) return

    val topAlert = alerts.first()
    val accent = if (topAlert.isCritical) {
        MaterialTheme.colorScheme.error
    } else {
        MaterialTheme.colorScheme.tertiary
    }

    Surface(
        onClick = onClick,
        modifier = modifier
            .fillMaxWidth()
            .testTag("health_alert_banner"),
        shape = RoundedCornerShape(18.dp),
        color = accent.copy(alpha = 0.14f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = topAlert.icon,
                contentDescription = topAlert.title,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (alerts.size > 1) {
                        "${topAlert.title} (+${alerts.size - 1})"
                    } else {
                        topAlert.title
                    },
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = topAlert.detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = null,
                tint = accent,
                modifier = Modifier.size(18.dp)
            )
        }
    }
}

@Composable
fun HomeQuickSearchCard(
    query: String,
    allApps: List<AppEntry>,
    hiddenPackages: Set<String>,
    customLabels: Map<String, String>,
    onQueryChange: (String) -> Unit,
    onLaunchApp: (AppEntry) -> Unit,
    onOpenDrawer: () -> Unit,
    modifier: Modifier = Modifier
) {
    val quickMatches = remember(query, allApps, hiddenPackages, customLabels) {
        val norm = query.trim().lowercase()
        if (norm.isEmpty()) emptyList()
        else {
            allApps.filter { app ->
                app.packageName !in hiddenPackages && (
                    app.label.lowercase().contains(norm) ||
                        customLabels[app.packageName]?.lowercase()?.contains(norm) == true ||
                        app.packageName.lowercase().contains(norm)
                    )
            }.take(8)
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("home_quick_search_input"),
            placeholder = {
                Text(
                    text = stringResource(R.string.home_search_hint),
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
            },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = { onQueryChange("") },
                            modifier = Modifier.testTag("home_search_clear_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_clear_search)
                            )
                        }
                        IconButton(
                            onClick = onOpenDrawer,
                            modifier = Modifier.testTag("home_search_open_drawer_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                contentDescription = stringResource(R.string.action_open_drawer),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = MaterialTheme.colorScheme.primary,
                unfocusedBorderColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.6f),
                focusedContainerColor = MaterialTheme.colorScheme.surface,
                unfocusedContainerColor = MaterialTheme.colorScheme.surface
            )
        )

        if (query.isNotBlank()) {
            if (quickMatches.isEmpty()) {
                Text(
                    text = stringResource(R.string.empty_apps_search),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(horizontal = 6.dp)
                )
            } else {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(end = 4.dp)
                ) {
                    items(quickMatches, key = { "hq_${it.packageName}" }) { app ->
                        val displayLabel = customLabels[app.packageName] ?: app.label
                        Surface(
                            modifier = Modifier
                                .width(76.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onLaunchApp(app) }
                                .testTag("home_search_result_${app.packageName}"),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 6.dp, vertical = 10.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                if (app.icon != null) {
                                    Image(
                                        bitmap = app.icon,
                                        contentDescription = displayLabel,
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                    )
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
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

@Composable
fun RenameAppLabelDialog(
    app: AppEntry,
    currentCustomLabel: String?,
    onDismiss: () -> Unit,
    onSave: (String?) -> Unit
) {
    var text by remember(app.packageName, currentCustomLabel) {
        mutableStateOf(currentCustomLabel ?: app.label)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface,
        title = {
            Text(
                text = stringResource(R.string.dialog_rename_title),
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = app.label,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { if (it.length <= 24) text = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rename_app_input"),
                    singleLine = true,
                    placeholder = { Text(text = stringResource(R.string.dialog_rename_hint)) }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(text.trim().ifEmpty { null }) },
                modifier = Modifier.testTag("rename_app_save_btn")
            ) {
                Text(text = stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row {
                if (!currentCustomLabel.isNullOrBlank()) {
                    TextButton(
                        onClick = { onSave(null) },
                        modifier = Modifier.testTag("rename_app_reset_btn")
                    ) {
                        Text(text = stringResource(R.string.action_reset_name))
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(text = stringResource(R.string.action_cancel))
                }
            }
        }
    )
}
