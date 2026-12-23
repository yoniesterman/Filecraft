package com.scriptedgenius.filemanager.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.scriptedgenius.filemanager.core.model.CategoryStat
import com.scriptedgenius.filemanager.core.model.FileCategory
import com.scriptedgenius.filemanager.core.model.StorageOverview
import com.scriptedgenius.filemanager.core.util.Formatters
import com.scriptedgenius.filemanager.ui.theme.OrigamiGold
import com.scriptedgenius.filemanager.ui.theme.OrigamiSapphire
import com.scriptedgenius.filemanager.ui.theme.OrigamiTeal
import com.scriptedgenius.filemanager.ui.theme.CatApk
import kotlin.math.roundToInt

data class StorageSegment(
    val key: String,
    val label: String,
    val bytes: Long,
    val color: Color,
    val isFree: Boolean = false
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StorageBreakdownCard(
    overview: StorageOverview,
    categoryStats: List<CategoryStat>,
    modifier: Modifier = Modifier
) {
    val statMap = remember(categoryStats) { categoryStats.associateBy { it.category } }
    val mediaBytes = remember(statMap) {
        (statMap[FileCategory.IMAGES]?.totalBytes ?: 0L) +
            (statMap[FileCategory.VIDEO]?.totalBytes ?: 0L) +
            (statMap[FileCategory.AUDIO]?.totalBytes ?: 0L)
    }
    val docsBytes = remember(statMap) {
        statMap[FileCategory.DOCUMENTS]?.totalBytes ?: 0L
    }
    val apkBytes = remember(statMap) {
        statMap[FileCategory.APKS]?.totalBytes ?: 0L
    }
    val systemAndOtherBytes = remember(overview, mediaBytes, docsBytes, apkBytes) {
        (overview.usedBytes - mediaBytes - docsBytes - apkBytes).coerceAtLeast(0L)
    }
    val freeBytes = overview.freeBytes.coerceAtLeast(0L)
    val totalBytes = overview.totalBytes.coerceAtLeast(
        mediaBytes + docsBytes + apkBytes + systemAndOtherBytes + freeBytes
    )

    val systemColor = MaterialTheme.colorScheme.outline
    val freeColor = MaterialTheme.colorScheme.surfaceContainerHighest

    val segments = remember(mediaBytes, docsBytes, apkBytes, systemAndOtherBytes, freeBytes, systemColor, freeColor) {
        listOf(
            StorageSegment("media", "Media", mediaBytes, OrigamiTeal),
            StorageSegment("docs", "Documents", docsBytes, OrigamiSapphire),
            StorageSegment("apks", "APKs", apkBytes, OrigamiGold),
            StorageSegment("system", "System & Other", systemAndOtherBytes, systemColor),
            StorageSegment("free", "Free", freeBytes, freeColor, isFree = true)
        )
    }

    var selectedKey by remember { mutableStateOf<String?>(null) }
    var animateTrigger by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { animateTrigger = true }

    val sweepProgress by animateFloatAsState(
        targetValue = if (animateTrigger) 1f else 0f,
        animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing),
        label = "storage_donut_sweep"
    )

    val activeSegment = segments.firstOrNull { it.key == selectedKey }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)),
        modifier = modifier
            .fillMaxWidth()
            .testTag("storage_breakdown_card")
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Storage breakdown",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = if (totalBytes > 0L) {
                            "${Formatters.formatBytes(overview.usedBytes)} used of ${Formatters.formatBytes(totalBytes)}"
                        } else {
                            "Calculating local storage usage..."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                val usedPct = if (totalBytes > 0L) {
                    ((overview.usedBytes.toFloat() / totalBytes.toFloat()) * 100f).roundToInt()
                } else 0
                Text(
                    text = "$usedPct%",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = OrigamiGold,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .background(OrigamiGold.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Native Compose Canvas Donut Chart
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
            ) {
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
                Canvas(
                    modifier = Modifier
                        .size(164.dp)
                        .testTag("storage_breakdown_canvas")
                ) {
                    val strokeWidth = 22.dp.toPx()
                    val inset = strokeWidth / 2f + 4.dp.toPx()
                    val arcSize = Size(size.width - inset * 2f, size.height - inset * 2f)
                    val topLeft = Offset(inset, inset)

                    // Base circular track
                    drawArc(
                        color = trackColor,
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = topLeft,
                        size = arcSize,
                        style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                    )

                    if (totalBytes > 0L) {
                        val visibleSegments = segments.filter { !it.isFree && it.bytes > 0L }
                        val gapDegrees = if (visibleSegments.size > 1) 4.5f else 0f
                        var currentAngle = -90f

                        visibleSegments.forEach { seg ->
                            val rawSweep = (seg.bytes.toFloat() / totalBytes.toFloat()) * 360f * sweepProgress
                            val effectiveSweep = (rawSweep - gapDegrees).coerceAtLeast(
                                if (seg.bytes > 0L && rawSweep > 0.5f) 2f else 0f
                            )
                            val isHighlighted = selectedKey == null || selectedKey == seg.key
                            val drawColor = if (isHighlighted) seg.color else seg.color.copy(alpha = 0.25f)
                            val segStroke = if (selectedKey == seg.key) strokeWidth + 5.dp.toPx() else strokeWidth

                            if (effectiveSweep > 0f) {
                                drawArc(
                                    color = drawColor,
                                    startAngle = currentAngle,
                                    sweepAngle = effectiveSweep,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = segStroke, cap = StrokeCap.Round)
                                )
                            }
                            currentAngle += rawSweep
                        }
                    }
                }

                // Center readout
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(horizontal = 24.dp)
                ) {
                    val centerBytes = activeSegment?.bytes ?: overview.usedBytes
                    val centerLabel = activeSegment?.label ?: "Used"
                    val centerPct = if (totalBytes > 0L) {
                        ((centerBytes.toFloat() / totalBytes.toFloat()) * 100f).roundToInt()
                    } else 0

                    Text(
                        text = Formatters.formatBytes(centerBytes),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "$centerLabel ($centerPct%)",
                        style = MaterialTheme.typography.labelSmall,
                        color = activeSegment?.takeIf { !it.isFree }?.color
                            ?: MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Horizontal stacked summary bar
            if (totalBytes > 0L) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(10.dp)
                        .clip(RoundedCornerShape(5.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    segments.forEach { seg ->
                        val frac = (seg.bytes.toFloat() / totalBytes.toFloat()).coerceAtLeast(0f)
                        if (frac > 0.005f) {
                            val highlighted = selectedKey == null || selectedKey == seg.key
                            Box(
                                modifier = Modifier
                                    .weight(frac)
                                    .height(10.dp)
                                    .background(if (highlighted) seg.color else seg.color.copy(alpha = 0.25f))
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Interactive legend chips
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                segments.forEach { seg ->
                    val isSelected = selectedKey == seg.key
                    val pct = if (totalBytes > 0L) {
                        ((seg.bytes.toFloat() / totalBytes.toFloat()) * 100f).roundToInt()
                    } else 0
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                selectedKey = if (isSelected) null else seg.key
                            }
                            .testTag("storage_legend_${seg.key}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(seg.color)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = seg.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${Formatters.formatBytes(seg.bytes)} · $pct%",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }
}
