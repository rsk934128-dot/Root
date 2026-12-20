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
import androidx.compose.material.icons.rounded.GppBad
import androidx.compose.material.icons.rounded.GppGood
import androidx.compose.material.icons.rounded.GppMaybe
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SeLinuxMode
import com.example.model.SeLinuxUiState
import com.example.ui.theme.JetBrainsMonoFontFamily

@Composable
fun SeLinuxCard(
    state: SeLinuxUiState,
    onRefresh: () -> Unit,
    onSetEnforcing: () -> Unit,
    onSetPermissive: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showConfirmPermissive by remember { mutableStateOf(false) }

    val accent = when (state.mode) {
        SeLinuxMode.ENFORCING -> MaterialTheme.colorScheme.primary
        SeLinuxMode.PERMISSIVE -> MaterialTheme.colorScheme.tertiary
        SeLinuxMode.DISABLED -> MaterialTheme.colorScheme.error
        SeLinuxMode.UNKNOWN -> MaterialTheme.colorScheme.secondary
    }

    val statusIcon = when (state.mode) {
        SeLinuxMode.ENFORCING -> Icons.Rounded.GppGood
        SeLinuxMode.PERMISSIVE -> Icons.Rounded.GppMaybe
        SeLinuxMode.DISABLED -> Icons.Rounded.GppBad
        SeLinuxMode.UNKNOWN -> Icons.Rounded.Policy
    }

    val isEnforcing = state.mode == SeLinuxMode.ENFORCING
    val isPermissive = state.mode == SeLinuxMode.PERMISSIVE

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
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
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = statusIcon,
                        contentDescription = state.mode.labelBn,
                        tint = accent,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = state.mode.labelEn,
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold
                            ),
                            color = accent
                        )
                        if (state.policyVersion.isNotBlank()) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .padding(horizontal = 6.dp, vertical = 2.dp)
                            ) {
                                Text(
                                    text = "v${state.policyVersion}",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontFamily = JetBrainsMonoFontFamily
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Text(
                        text = when (state.mode) {
                            SeLinuxMode.ENFORCING -> stringResource(R.string.selinux_desc_enforcing)
                            SeLinuxMode.PERMISSIVE -> stringResource(R.string.selinux_desc_permissive)
                            SeLinuxMode.DISABLED -> stringResource(R.string.selinux_desc_disabled)
                            SeLinuxMode.UNKNOWN -> state.statusNoteBn.ifBlank {
                                stringResource(R.string.selinux_desc_unknown)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    enabled = !state.isLoading && !state.isApplying,
                    modifier = Modifier.testTag("selinux_refresh_btn")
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

            if (state.statusNoteBn.isNotBlank() && state.mode != SeLinuxMode.UNKNOWN) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.statusNoteBn,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (state.isKernelLocked) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Mode switcher buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (isEnforcing) {
                    Button(
                        onClick = onSetEnforcing,
                        enabled = false,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("selinux_btn_enforcing"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                            disabledContentColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GppGood,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Enforcing ✓", maxLines = 1)
                    }
                } else {
                    Button(
                        onClick = onSetEnforcing,
                        enabled = !state.isApplying,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("selinux_btn_enforcing"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GppGood,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Enforcing", maxLines = 1)
                    }
                }

                if (isPermissive) {
                    Button(
                        onClick = { },
                        enabled = false,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("selinux_btn_permissive"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        colors = ButtonDefaults.buttonColors(
                            disabledContainerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f),
                            disabledContentColor = MaterialTheme.colorScheme.tertiary
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GppMaybe,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(text = "Permissive ✓", maxLines = 1)
                    }
                } else {
                    OutlinedButton(
                        onClick = { showConfirmPermissive = true },
                        enabled = !state.isApplying,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("selinux_btn_permissive"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.tertiary.copy(alpha = 0.7f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GppMaybe,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Permissive",
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1
                        )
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
                        text = "SELinux নীতি পরিবর্তন হচ্ছে… Root অনুমতি পপআপ এলে Grant চাপুন।",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary
                    )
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
                    text = stringResource(R.string.selinux_safety_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    if (showConfirmPermissive) {
        AlertDialog(
            onDismissRequest = { showConfirmPermissive = false },
            title = { Text("Permissive মোডে পরিবর্তন করবেন?") },
            text = {
                Text(stringResource(R.string.selinux_confirm_permissive_body))
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmPermissive = false
                        onSetPermissive()
                    },
                    modifier = Modifier.testTag("selinux_confirm_permissive_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    )
                ) {
                    Text("হ্যাঁ, Permissive করুন")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmPermissive = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
