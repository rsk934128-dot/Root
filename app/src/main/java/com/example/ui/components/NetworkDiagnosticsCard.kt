package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CellTower
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.VpnKey
import androidx.compose.material.icons.rounded.Wifi
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.NetworkDiagnostics
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun NetworkDiagnosticsCard(
    diagnostics: NetworkDiagnostics,
    onOpenWifiSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accent = if (diagnostics.isConnected) {
        if (diagnostics.hasInternetValidated) MaterialTheme.colorScheme.secondary
        else MaterialTheme.colorScheme.tertiary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant
    }

    val connIcon = when {
        !diagnostics.isConnected -> Icons.Rounded.WifiOff
        diagnostics.connectionLabel == "Wi-Fi" -> Icons.Rounded.Wifi
        diagnostics.connectionLabel == "ইথারনেট" -> Icons.Rounded.SettingsEthernet
        else -> Icons.Rounded.CellTower
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = connIcon,
                        contentDescription = diagnostics.connectionLabel,
                        tint = accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = diagnostics.connectionLabel,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        if (diagnostics.isVpnActive) {
                            Icon(
                                imageVector = Icons.Rounded.VpnKey,
                                contentDescription = "VPN সক্রিয়",
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = when {
                            !diagnostics.isConnected -> "কোনো সক্রিয় নেটওয়ার্ক নেই"
                            diagnostics.hasInternetValidated -> "ইন্টারনেট যাচাইকৃত" +
                                if (!diagnostics.isMetered) " • আনমিটারড" else " • মিটারড"
                            else -> "সংযুক্ত (ইন্টারনেট যাচাই হয়নি)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = accent
                    )
                }
                diagnostics.signalRssiDbm?.let { rssi ->
                    Column(horizontalAlignment = Alignment.End) {
                        Text(
                            text = "$rssi dBm",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accent
                        )
                        Text(
                            text = rssiQualityLabel(rssi),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (diagnostics.isConnected) {
                val rows = buildList {
                    if (diagnostics.wifiLinkSpeedMbps > 0) {
                        add("লিংক স্পিড" to "${diagnostics.wifiLinkSpeedMbps} Mbps")
                    }
                    if (diagnostics.wifiFrequencyMhz > 0) {
                        val band = if (diagnostics.wifiFrequencyMhz >= 4900) "5 GHz" else "2.4 GHz"
                        add("ফ্রিকোয়েন্সি" to "${diagnostics.wifiFrequencyMhz} MHz ($band)")
                    }
                    if (diagnostics.downstreamKbps > 0 || diagnostics.upstreamKbps > 0) {
                        val down = formatBandwidth(diagnostics.downstreamKbps)
                        val up = formatBandwidth(diagnostics.upstreamKbps)
                        add("আনুমানিক ব্যান্ডউইথ" to "↓ $down  ↑ $up")
                    }
                    if (diagnostics.interfaceName.isNotBlank()) {
                        add("ইন্টারফেস" to diagnostics.interfaceName)
                    }
                    if (diagnostics.localIpAddresses.isNotEmpty()) {
                        add("IP ঠিকানা" to diagnostics.localIpAddresses.joinToString("\n"))
                    }
                    if (diagnostics.dnsServers.isNotEmpty()) {
                        add("DNS সার্ভার" to diagnostics.dnsServers.joinToString("\n"))
                    }
                }

                if (rows.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    rows.forEachIndexed { idx, (label, value) ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 9.dp),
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
                        if (idx < rows.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
            OutlinedButton(
                onClick = onOpenWifiSettings,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("open_wifi_settings_btn"),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {
                Icon(
                    imageVector = Icons.Rounded.Wifi,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(text = stringResource(R.string.action_open_wifi_settings))
            }
        }
    }
}

private fun rssiQualityLabel(rssi: Int): String = when {
    rssi >= -55 -> "চমৎকার"
    rssi >= -67 -> "ভালো"
    rssi >= -78 -> "মাঝারি"
    else -> "দুর্বল"
}

private fun formatBandwidth(kbps: Int): String = if (kbps >= 1000) {
    String.format(Locale.US, "%.1f Mbps", kbps / 1000f)
} else {
    "$kbps kbps"
}
