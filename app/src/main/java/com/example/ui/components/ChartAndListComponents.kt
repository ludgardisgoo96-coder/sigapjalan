package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Timeline
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.Complaint
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintListItem
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import com.example.ui.theme.CivicAmber
import com.example.ui.theme.CivicBlue
import com.example.ui.theme.CivicGreen
import com.example.ui.theme.CivicRed
import com.example.ui.theme.CivicTeal
import com.example.ui.theme.GpsBlue
import com.example.ui.theme.PuprAmber
import com.example.ui.theme.PuprAmberHover
import com.example.ui.theme.PuprSlate
import com.example.ui.viewmodel.ComplaintChartStats
import kotlin.math.max

/**
 * Compact, lightweight road-name row so scrolling large datasets stays smooth
 * and tapping a road name opens its full detail + charts.
 */
@Composable
fun RoadListItemCard(
    item: ComplaintListItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val category = item.parsedCategory
    val severity = item.parsedSeverity
    val status = item.parsedStatus
    val (catBg, catFg) = categoryAccentColors(category)
    val sevTint = severityColor(severity)

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outline.copy(alpha = 0.38f),
                shape = RoundedCornerShape(16.dp)
            )
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("road_item_card_${item.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(catBg),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = categoryIcon(category),
                    contentDescription = category.label,
                    tint = catFg,
                    modifier = Modifier.size(21.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = item.roadName.ifBlank { "Ruas Jalan (${item.id})" },
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                val metaText = buildString {
                    append(category.label)
                    if (item.district.isNotBlank()) append(" • Kec. ${item.district}")
                    val timeLabel = item.timestampText.ifBlank { formatTimestampIndonesian(item.createdAtMillis) }
                    if (timeLabel.isNotBlank()) append(" • $timeLabel")
                }
                Text(
                    text = metaText,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    StatusBadge(status = status)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(sevTint.copy(alpha = 0.12f))
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(sevTint)
                        )
                        Text(
                            text = severity.shortLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = sevTint
                        )
                    }
                    if (!item.isSynced) {
                        SyncBadge(isSynced = false)
                    }
                }
            }

            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = "Lihat detail & grafik",
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

/**
 * Interactive charts overview for the History "Grafik" menu.
 */
@Composable
fun DamageDistributionChartCard(
    chartStats: ComplaintChartStats,
    selectedCategory: ComplaintCategory?,
    onSelectCategory: (ComplaintCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val total = max(chartStats.total, 1)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(20.dp)
            )
            .testTag("damage_distribution_chart_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(PuprAmber.copy(alpha = 0.2f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.BarChart,
                        contentDescription = null,
                        tint = PuprAmberHover,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Grafik Kondisi Infrastruktur",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ringkasan ${chartStats.total} ruas jalan • Ketuk kategori untuk memfilter",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Sebaran Jenis Kerusakan",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                val maxCategoryCount = max(
                    chartStats.categoryCounts.values.maxOrNull() ?: 0,
                    1
                )
                ComplaintCategory.entries.forEach { category ->
                    val count = chartStats.categoryCounts[category] ?: 0
                    val ratio = count.toFloat() / maxCategoryCount.toFloat()
                    val pct = if (chartStats.total > 0) (count * 100 / chartStats.total) else 0
                    val barColor = when (category) {
                        ComplaintCategory.JALAN -> PuprAmberHover
                        ComplaintCategory.LONGSOR -> CivicRed
                        ComplaintCategory.JEMBATAN -> GpsBlue
                        ComplaintCategory.DRAINASE -> CivicTeal
                    }
                    val isSelected = selectedCategory == category

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(
                                if (isSelected) barColor.copy(alpha = 0.1f) else Color.Transparent
                            )
                            .clickable { onSelectCategory(category) }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = categoryIcon(category),
                                    contentDescription = null,
                                    tint = barColor,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = category.label,
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Text(
                                text = "$count ($pct%)",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }

                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(10.dp)
                        ) {
                            drawRoundRect(
                                color = trackColor,
                                cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                size = Size(size.width, size.height)
                            )
                            if (count > 0) {
                                val barW = (size.width * ratio).coerceAtLeast(size.height)
                                drawRoundRect(
                                    color = barColor,
                                    cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                                    size = Size(barW, size.height)
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Proporsi Tingkat Bahaya",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                val sevList = listOf(
                    ComplaintSeverity.KRITIS,
                    ComplaintSeverity.BERAT,
                    ComplaintSeverity.SEDANG,
                    ComplaintSeverity.RINGAN
                )

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                ) {
                    drawRoundRect(
                        color = trackColor,
                        cornerRadius = CornerRadius(size.height / 2f, size.height / 2f),
                        size = Size(size.width, size.height)
                    )
                    if (chartStats.total > 0) {
                        var startX = 0f
                        sevList.forEach { sev ->
                            val c = chartStats.severityCounts[sev] ?: 0
                            if (c > 0) {
                                val segW = size.width * (c.toFloat() / total.toFloat())
                                drawRect(
                                    color = severityColor(sev),
                                    topLeft = Offset(startX, 0f),
                                    size = Size(segW, size.height)
                                )
                                startX += segW
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    sevList.forEach { sev ->
                        val count = chartStats.severityCounts[sev] ?: 0
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(severityColor(sev))
                            )
                            Text(
                                text = "${sev.shortLabel}: $count",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Status Penanganan",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ComplaintStatus.entries.forEach { status ->
                        val count = chartStats.statusCounts[status] ?: 0
                        val tint = statusAccentColor(status)
                        Surface(
                            color = tint.copy(alpha = 0.12f),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 8.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "$count",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = tint
                                )
                                Text(
                                    text = status.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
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

/**
 * Per-road visual charts card shown when the user taps a road name to view details & graphics.
 */
@Composable
fun ReportConditionChartCard(
    complaint: Complaint,
    modifier: Modifier = Modifier
) {
    val activeStep = complaint.parsedStatus.stepIndex
    val severity = complaint.parsedSeverity
    val sevColor = severityColor(severity)
    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    val activePipelineColor = statusAccentColor(complaint.parsedStatus)

    Card(
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .border(
                1.dp,
                MaterialTheme.colorScheme.outline.copy(alpha = 0.35f),
                RoundedCornerShape(20.dp)
            )
            .testTag("report_condition_chart_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(9.dp))
                        .background(GpsBlue.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.Timeline,
                        contentDescription = null,
                        tint = GpsBlue,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column {
                    Text(
                        text = "Grafik Kondisi & Progres Ruas Jalan",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Visualisasi status, tingkat bahaya, dan sinyal lokasi",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. 4-Step Progress Pipeline
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Progres Penanganan (${complaint.parsedStatus.label})",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )

                val steps = ComplaintStatus.entries
                Box(modifier = Modifier.fillMaxWidth()) {
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .padding(horizontal = 20.dp)
                    ) {
                        val cy = size.height / 2f
                        val totalSpan = size.width
                        drawLine(
                            color = trackColor,
                            start = Offset(0f, cy),
                            end = Offset(totalSpan, cy),
                            strokeWidth = 5.dp.toPx()
                        )
                        val progressFraction = activeStep / (steps.size - 1).toFloat()
                        if (progressFraction > 0f) {
                            drawLine(
                                color = activePipelineColor,
                                start = Offset(0f, cy),
                                end = Offset(totalSpan * progressFraction, cy),
                                strokeWidth = 5.dp.toPx()
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        steps.forEach { step ->
                            val isDone = step.stepIndex <= activeStep
                            val isCurrent = step.stepIndex == activeStep
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(if (isDone) activePipelineColor else trackColor)
                                        .border(
                                            width = if (isCurrent) 2.dp else 0.dp,
                                            color = if (isCurrent) PuprSlate.copy(alpha = 0.25f) else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isDone) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = null,
                                            tint = Color.White,
                                            modifier = Modifier.size(14.dp)
                                        )
                                    } else {
                                        Text(
                                            text = "${step.stepIndex + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                                Text(
                                    text = step.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal
                                    ),
                                    color = if (isDone) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    textAlign = TextAlign.Center
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

            // 2. Severity Meter (4-segment Canvas bar)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Grafik Tingkat Bahaya",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${severity.shortLabel} (${severity.levelIndex}/4)",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = sevColor
                    )
                }

                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                ) {
                    val gap = 6.dp.toPx()
                    val segWidth = (size.width - gap * 3f) / 4f
                    val radius = CornerRadius(size.height / 2f, size.height / 2f)
                    for (i in 0 until 4) {
                        val isActive = i < severity.levelIndex
                        val x = i * (segWidth + gap)
                        drawRoundRect(
                            color = if (isActive) sevColor else trackColor,
                            topLeft = Offset(x, 0f),
                            size = Size(segWidth, size.height),
                            cornerRadius = radius
                        )
                    }
                }
            }

            // 3. GPS Accuracy Bar (if GPS accuracy recorded)
            if (complaint.accuracyMeters != null) {
                val acc = complaint.accuracyMeters
                val qualityFraction = (1f - (acc.coerceIn(0, 100) / 100f)).coerceIn(0.15f, 1f)
                val gpsColor = when {
                    acc <= 20 -> CivicGreen
                    acc <= 50 -> CivicAmber
                    else -> CivicRed
                }
                val gpsLabel = when {
                    acc <= 20 -> "Sangat Akurat (±${acc}m)"
                    acc <= 50 -> "Cukup Akurat (±${acc}m)"
                    else -> "Sinyal Lemah (±${acc}m)"
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.2f))

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.GpsFixed,
                                contentDescription = null,
                                tint = gpsColor,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Presisi Koordinat GPS",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = gpsLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = gpsColor
                        )
                    }

                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                    ) {
                        val radius = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(
                            color = trackColor,
                            size = Size(size.width, size.height),
                            cornerRadius = radius
                        )
                        drawRoundRect(
                            color = gpsColor,
                            size = Size(size.width * qualityFraction, size.height),
                            cornerRadius = radius
                        )
                    }
                }
            }
        }
    }
}

private fun statusAccentColor(status: ComplaintStatus): Color = when (status) {
    ComplaintStatus.TERKIRIM_KE_PETUGAS -> PuprAmberHover
    ComplaintStatus.DIVERIFIKASI -> CivicBlue
    ComplaintStatus.PENANGANAN -> GpsBlue
    ComplaintStatus.SELESAI -> CivicGreen
}
