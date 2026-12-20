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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cancel
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.RootAccessStatus
import com.example.model.RootBinaryCheckResult
import com.example.model.RootCheckItem
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun RootAccessCheckerCard(
    result: RootBinaryCheckResult?,
    isChecking: Boolean,
    onVerifyClick: () -> Unit,
    onCopyReportClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val status = when {
        isChecking -> RootAccessStatus.CHECKING
        result != null -> result.status
        else -> RootAccessStatus.NOT_CHECKED
    }

    val accent = when (status) {
        RootAccessStatus.ROOTED_GRANTED -> MaterialTheme.colorScheme.primary
        RootAccessStatus.SU_FOUND_DENIED -> MaterialTheme.colorScheme.tertiary
        RootAccessStatus.NOT_ROOTED -> MaterialTheme.colorScheme.error
        RootAccessStatus.CHECKING -> MaterialTheme.colorScheme.secondary
        RootAccessStatus.NOT_CHECKED -> MaterialTheme.colorScheme.secondary
    }

    val headline = when (status) {
        RootAccessStatus.ROOTED_GRANTED -> stringResource(R.string.root_checker_granted_title)
        RootAccessStatus.SU_FOUND_DENIED -> stringResource(R.string.root_checker_denied_title)
        RootAccessStatus.NOT_ROOTED -> stringResource(R.string.root_checker_not_rooted_title)
        RootAccessStatus.CHECKING -> stringResource(R.string.root_checker_checking_title)
        RootAccessStatus.NOT_CHECKED -> stringResource(R.string.root_checker_idle_title)
    }

    val subtitle = when (status) {
        RootAccessStatus.ROOTED_GRANTED -> stringResource(R.string.root_checker_granted_desc)
        RootAccessStatus.SU_FOUND_DENIED -> stringResource(R.string.root_checker_denied_desc)
        RootAccessStatus.NOT_ROOTED -> stringResource(R.string.root_checker_not_rooted_desc)
        RootAccessStatus.CHECKING -> stringResource(R.string.root_checker_checking_desc)
        RootAccessStatus.NOT_CHECKED -> stringResource(R.string.root_checker_idle_desc)
    }

    val statusIcon = when (status) {
        RootAccessStatus.ROOTED_GRANTED -> Icons.Rounded.VerifiedUser
        RootAccessStatus.SU_FOUND_DENIED -> Icons.Rounded.WarningAmber
        RootAccessStatus.NOT_ROOTED -> Icons.Rounded.Cancel
        RootAccessStatus.CHECKING -> Icons.Rounded.Security
        RootAccessStatus.NOT_CHECKED -> Icons.Rounded.Shield
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Verdict header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(accent.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    if (isChecking) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(24.dp),
                            color = accent,
                            strokeWidth = 2.5.dp
                        )
                    } else {
                        Icon(
                            imageVector = statusIcon,
                            contentDescription = headline,
                            tint = accent,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = headline,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = accent
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Primary action buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onVerifyClick,
                    enabled = !isChecking,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("verify_root_btn"),
                    shape = RoundedCornerShape(14.dp),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = accent,
                        contentColor = MaterialTheme.colorScheme.background
                    )
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Security,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when {
                            isChecking -> stringResource(R.string.root_checker_btn_checking)
                            result != null -> stringResource(R.string.root_checker_btn_recheck)
                            else -> stringResource(R.string.root_checker_btn_verify)
                        },
                        maxLines = 1
                    )
                }
                if (result != null && !isChecking) {
                    OutlinedButton(
                        onClick = onCopyReportClick,
                        modifier = Modifier.testTag("copy_root_result_btn"),
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 12.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = stringResource(R.string.root_checker_btn_copy),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            // Monospace live summary pills when a check has been completed
            if (result != null) {
                Spacer(modifier = Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ResultMetricPill(
                        label = "SU পাথ",
                        value = result.suPath ?: "নেই",
                        highlighted = result.suPath != null,
                        modifier = Modifier.weight(1f)
                    )
                    ResultMetricPill(
                        label = "SELinux",
                        value = result.seLinuxMode,
                        highlighted = result.seLinuxMode.startsWith("Permissive"),
                        modifier = Modifier.weight(1f)
                    )
                }
                if (result.idOutput.isNotBlank() || result.suVersion.isNotBlank()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        if (result.idOutput.isNotBlank()) {
                            Text(
                                text = "$ su -c id → ${result.idOutput}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = if (result.status == RootAccessStatus.ROOTED_GRANTED) {
                                    MaterialTheme.colorScheme.primary
                                } else {
                                    MaterialTheme.colorScheme.onSurface
                                }
                            )
                        }
                        if (result.suVersion.isNotBlank()) {
                            Text(
                                text = "$ su -v → ${result.suVersion}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontFamily = JetBrainsMonoFontFamily
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                // Detailed verification checklist
                if (result.checks.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
                    Spacer(modifier = Modifier.height(10.dp))
                    result.checks.forEachIndexed { index, item ->
                        CheckerDetailRow(item = item)
                        if (index < result.checks.lastIndex) {
                            Spacer(modifier = Modifier.height(8.dp))
                        }
                    }
                }

                if (result.checkedAtMs > 0L) {
                    Spacer(modifier = Modifier.height(10.dp))
                    val formattedTime = SimpleDateFormat("hh:mm:ss a", Locale.getDefault())
                        .format(Date(result.checkedAtMs))
                    Text(
                        text = "সর্বশেষ যাচাই: $formattedTime • সময় লেগেছে ${result.durationMs} ms",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                    )
                }
            }

            // Honest safety note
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
                    text = stringResource(R.string.root_checker_safety_note),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
private fun ResultMetricPill(
    label: String,
    value: String,
    highlighted: Boolean,
    modifier: Modifier = Modifier
) {
    val bg = if (highlighted) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
    }
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.SemiBold
            ),
            color = if (highlighted) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurface
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun CheckerDetailRow(item: RootCheckItem) {
    val color = if (item.detected) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.55f)
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (item.detected) {
            Icon(
                imageVector = Icons.Rounded.CheckCircle,
                contentDescription = "শনাক্ত",
                tint = color,
                modifier = Modifier.size(16.dp)
            )
        } else {
            Box(
                modifier = Modifier
                    .padding(horizontal = 4.dp)
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(color)
            )
        }
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = item.detail,
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
