package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.TelemetryPoint
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.util.Locale

@Composable
fun LiveTrendChartCard(
    history: List<TelemetryPoint>,
    compact: Boolean,
    updateRateLabel: String = "4s",
    modifier: Modifier = Modifier
) {
    val ramColor = MaterialTheme.colorScheme.primary
    val storageColor = MaterialTheme.colorScheme.secondary
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)

    val latestRam = history.lastOrNull()?.ramPercent ?: 0f
    val latestStorage = history.lastOrNull()?.storagePercent ?: 0f
    val ramMin = history.minOfOrNull { it.ramPercent } ?: 0f
    val ramMax = history.maxOfOrNull { it.ramPercent } ?: 0f

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("live_trend_chart_card"),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.55f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(if (compact) 14.dp else 16.dp)
        ) {
            // Legend header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TrendLegendPill(
                        label = "RAM",
                        value = String.format(Locale.US, "%.0f%%", latestRam),
                        color = ramColor
                    )
                    TrendLegendPill(
                        label = "ROM",
                        value = String.format(Locale.US, "%.0f%%", latestStorage),
                        color = storageColor
                    )
                }

                Text(
                    text = "${history.size}/24",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Chart plot area
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Y-axis ticks
                Column(
                    modifier = Modifier
                        .height(if (compact) 104.dp else 124.dp)
                        .padding(end = 6.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                    horizontalAlignment = Alignment.End
                ) {
                    Text(
                        text = "100",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "50",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "0",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Canvas(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (compact) 104.dp else 124.dp)
                        .clip(RoundedCornerShape(10.dp))
                ) {
                    val width = size.width
                    val height = size.height
                    val padY = 6.dp.toPx()
                    val usableHeight = (height - padY * 2f).coerceAtLeast(1f)

                    val dashEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                    listOf(0f, 0.5f, 1f).forEach { level ->
                        val y = padY + usableHeight * level
                        drawLine(
                            color = gridColor,
                            start = Offset(0f, y),
                            end = Offset(width, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = if (level == 1f) null else dashEffect
                        )
                    }

                    if (history.isEmpty()) return@Canvas

                    fun pointY(percent: Float): Float {
                        val clamped = (percent / 100f).coerceIn(0f, 1f)
                        return padY + usableHeight * (1f - clamped)
                    }

                    val count = history.size
                    val stepX = if (count > 1) width / (count - 1).toFloat() else width

                    if (count == 1) {
                        val yRam = pointY(history.first().ramPercent)
                        val ySto = pointY(history.first().storagePercent)
                        drawLine(
                            color = storageColor.copy(alpha = 0.65f),
                            start = Offset(0f, ySto),
                            end = Offset(width, ySto),
                            strokeWidth = 2.dp.toPx(),
                            pathEffect = dashEffect
                        )
                        drawLine(
                            color = ramColor.copy(alpha = 0.7f),
                            start = Offset(0f, yRam),
                            end = Offset(width, yRam),
                            strokeWidth = 2.5.dp.toPx()
                        )
                        drawCircle(
                            color = storageColor,
                            radius = 4.dp.toPx(),
                            center = Offset(width, ySto)
                        )
                        drawCircle(
                            color = ramColor,
                            radius = 5.dp.toPx(),
                            center = Offset(width, yRam)
                        )
                        return@Canvas
                    }

                    // Storage line & subtle fill
                    val storagePath = Path()
                    val storageFill = Path()
                    history.forEachIndexed { index, pt ->
                        val x = index * stepX
                        val y = pointY(pt.storagePercent)
                        if (index == 0) {
                            storagePath.moveTo(x, y)
                            storageFill.moveTo(x, padY + usableHeight)
                            storageFill.lineTo(x, y)
                        } else {
                            storagePath.lineTo(x, y)
                            storageFill.lineTo(x, y)
                        }
                    }
                    storageFill.lineTo(width, padY + usableHeight)
                    storageFill.close()

                    drawPath(
                        path = storageFill,
                        brush = Brush.verticalGradient(
                            colors = listOf(storageColor.copy(alpha = 0.16f), Color.Transparent),
                            startY = padY,
                            endY = padY + usableHeight
                        )
                    )
                    drawPath(
                        path = storagePath,
                        color = storageColor,
                        style = Stroke(
                            width = 2.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // RAM line & area fill
                    val ramPath = Path()
                    val ramFill = Path()
                    history.forEachIndexed { index, pt ->
                        val x = index * stepX
                        val y = pointY(pt.ramPercent)
                        if (index == 0) {
                            ramPath.moveTo(x, y)
                            ramFill.moveTo(x, padY + usableHeight)
                            ramFill.lineTo(x, y)
                        } else {
                            ramPath.lineTo(x, y)
                            ramFill.lineTo(x, y)
                        }
                    }
                    ramFill.lineTo(width, padY + usableHeight)
                    ramFill.close()

                    drawPath(
                        path = ramFill,
                        brush = Brush.verticalGradient(
                            colors = listOf(ramColor.copy(alpha = 0.30f), Color.Transparent),
                            startY = padY,
                            endY = padY + usableHeight
                        )
                    )
                    drawPath(
                        path = ramPath,
                        color = ramColor,
                        style = Stroke(
                            width = 2.5.dp.toPx(),
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round
                        )
                    )

                    // Live endpoint dots
                    val lastStoY = pointY(history.last().storagePercent)
                    val lastRamY = pointY(history.last().ramPercent)
                    drawCircle(
                        color = storageColor,
                        radius = 4.dp.toPx(),
                        center = Offset(width, lastStoY)
                    )
                    drawCircle(
                        color = ramColor.copy(alpha = 0.25f),
                        radius = 9.dp.toPx(),
                        center = Offset(width, lastRamY)
                    )
                    drawCircle(
                        color = ramColor,
                        radius = 4.5.dp.toPx(),
                        center = Offset(width, lastRamY)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Footer stats strip
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (history.size < 2) {
                        stringResource(R.string.trend_collecting)
                    } else {
                        String.format(Locale.US, "RAM সর্বনিম্ন %.0f%% • সর্বোচ্চ %.0f%%", ramMin, ramMax)
                    },
                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "$updateRateLabel আপডেট",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun TrendLegendPill(
    label: String,
    value: String,
    color: Color
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            modifier = Modifier
                .size(8.dp)
                .clip(CircleShape)
                .background(color)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium.copy(
                fontFamily = JetBrainsMonoFontFamily,
                fontWeight = FontWeight.Bold
            ),
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}
