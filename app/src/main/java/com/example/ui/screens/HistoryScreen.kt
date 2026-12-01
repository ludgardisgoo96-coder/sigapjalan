package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.FormatListBulleted
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintListItem
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import com.example.ui.components.DamageDistributionChartCard
import com.example.ui.components.EmptyComplaintsState
import com.example.ui.components.ErrorStateCard
import com.example.ui.components.RoadListItemCard
import com.example.ui.components.categoryIcon
import com.example.ui.state.UiState
import com.example.ui.theme.CivicAmber
import com.example.ui.theme.CivicGreen
import com.example.ui.theme.CivicRed
import com.example.ui.theme.GpsBlue
import com.example.ui.theme.PuprAmber
import com.example.ui.theme.PuprSlate
import com.example.ui.viewmodel.ComplaintChartStats
import com.example.ui.viewmodel.ComplaintSummaryStats

@Composable
fun HistoryScreen(
    stats: ComplaintSummaryStats,
    chartStats: ComplaintChartStats,
    complaintsState: UiState<List<ComplaintListItem>>,
    searchQuery: String,
    selectedCategory: ComplaintCategory?,
    selectedStatus: ComplaintStatus?,
    selectedSeverity: ComplaintSeverity?,
    isSyncing: Boolean,
    lastSyncError: String?,
    onSearchQueryChange: (String) -> Unit,
    onSelectCategory: (ComplaintCategory?) -> Unit,
    onSelectStatus: (ComplaintStatus?) -> Unit,
    onSelectSeverity: (ComplaintSeverity?) -> Unit,
    onClearAllFilters: () -> Unit,
    onRefreshServer: () -> Unit,
    onRetryPendingUploads: () -> Unit,
    onSwitchToForm: () -> Unit,
    onComplaintClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    // 0 = Pilihan Jalan (compact list), 1 = Menu Grafik (visual charts + road list)
    var historySubMenuIndex by rememberSaveable { mutableIntStateOf(0) }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 720.dp),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (!lastSyncError.isNullOrBlank()) {
                item {
                    ErrorStateCard(
                        message = lastSyncError,
                        onRetry = onRefreshServer
                    )
                }
            }

            if (stats.pendingSyncCount > 0) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.CloudUpload,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${stats.pendingSyncCount} laporan belum terkirim ke server PUPR.",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.weight(1f)
                            )
                            Button(
                                onClick = onRetryPendingUploads,
                                enabled = !isSyncing,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("retry_pending_uploads_button")
                            ) {
                                Text(if (isSyncing) "Kirim…" else "Kirim")
                            }
                        }
                    }
                }
            }

            // Sub-menu switch: Pilihan Jalan | Grafik
            item {
                HistorySubMenuSwitch(
                    selectedIndex = historySubMenuIndex,
                    onSelect = { historySubMenuIndex = it }
                )
            }

            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HistoryStatCard(
                            label = "Total Jalan",
                            count = stats.total,
                            icon = Icons.Filled.Engineering,
                            accent = CivicAmber,
                            selected = selectedStatus == null && selectedSeverity == null,
                            onClick = onClearAllFilters,
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatCard(
                            label = "Tingkat Kritis",
                            count = stats.critical,
                            icon = Icons.Filled.Warning,
                            accent = CivicRed,
                            selected = selectedSeverity == ComplaintSeverity.KRITIS,
                            onClick = { onSelectSeverity(ComplaintSeverity.KRITIS) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        HistoryStatCard(
                            label = "Penanganan",
                            count = stats.inProgress,
                            icon = Icons.Filled.Engineering,
                            accent = GpsBlue,
                            selected = selectedStatus == ComplaintStatus.PENANGANAN,
                            onClick = { onSelectStatus(ComplaintStatus.PENANGANAN) },
                            modifier = Modifier.weight(1f)
                        )
                        HistoryStatCard(
                            label = "Selesai",
                            count = stats.resolved,
                            icon = Icons.Filled.CheckCircle,
                            accent = CivicGreen,
                            selected = selectedStatus == ComplaintStatus.SELESAI,
                            onClick = { onSelectStatus(ComplaintStatus.SELESAI) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            if (historySubMenuIndex == 1) {
                item {
                    DamageDistributionChartCard(
                        chartStats = chartStats,
                        selectedCategory = selectedCategory,
                        onSelectCategory = { cat -> onSelectCategory(cat) }
                    )
                }
            }

            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Cari nama jalan, kecamatan, atau ID…") },
                    leadingIcon = {
                        Icon(imageVector = Icons.Filled.Search, contentDescription = null)
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(imageVector = Icons.Filled.Clear, contentDescription = "Hapus pencarian")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_complaints_input")
                )
            }

            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { onSelectCategory(null) },
                        label = { Text("Semua") }
                    )
                    ComplaintCategory.entries.forEach { category ->
                        FilterChip(
                            selected = selectedCategory == category,
                            onClick = { onSelectCategory(category) },
                            leadingIcon = {
                                Icon(
                                    imageVector = categoryIcon(category),
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = { Text(category.label) }
                        )
                    }
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Pilih Nama Jalan",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "Ketuk jalan untuk melihat detail & grafik kondisi",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val hasActiveFilters = selectedStatus != null ||
                            selectedSeverity != null ||
                            selectedCategory != null ||
                            searchQuery.isNotBlank()
                        if (hasActiveFilters) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(onClick = onClearAllFilters)
                                    .padding(horizontal = 6.dp, vertical = 4.dp)
                            )
                        }
                        OutlinedButton(
                            onClick = onRefreshServer,
                            enabled = !isSyncing,
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("sync_server_button")
                        ) {
                            if (isSyncing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Filled.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isSyncing) "Memuat…" else "Perbarui")
                        }
                    }
                }
            }

            when (complaintsState) {
                is UiState.Loading -> {
                    item {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 48.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        ErrorStateCard(
                            message = complaintsState.message,
                            onRetry = onRefreshServer
                        )
                    }
                }

                is UiState.Success -> {
                    val items = complaintsState.data
                    if (items.isEmpty()) {
                        item {
                            EmptyComplaintsState(
                                title = if (stats.total == 0) {
                                    stringResource(R.string.empty_complaints_title)
                                } else {
                                    "Tidak Ada Jalan Cocok"
                                },
                                subtitle = if (stats.total == 0) {
                                    stringResource(R.string.empty_complaints_subtitle)
                                } else {
                                    "Ubah kata kunci pencarian atau pilih kategori lain."
                                },
                                onCreateClick = if (stats.total == 0) onSwitchToForm else null
                            )
                        }
                    } else {
                        items(items, key = { it.id }) { roadItem ->
                            RoadListItemCard(
                                item = roadItem,
                                onClick = { onComplaintClick(roadItem.id) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistorySubMenuSwitch(
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceVariant,
        shape = RoundedCornerShape(14.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SubMenuPill(
                label = "Pilihan Jalan",
                icon = Icons.AutoMirrored.Filled.FormatListBulleted,
                selected = selectedIndex == 0,
                onClick = { onSelect(0) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("submenu_road_list")
            )
            SubMenuPill(
                label = "Grafik Laporan",
                icon = Icons.Filled.BarChart,
                selected = selectedIndex == 1,
                onClick = { onSelect(1) },
                modifier = Modifier
                    .weight(1f)
                    .testTag("submenu_charts")
            )
        }
    }
}

@Composable
private fun SubMenuPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val bgColor = if (selected) MaterialTheme.colorScheme.surface else Color.Transparent
    val fgColor = if (selected) PuprSlate else MaterialTheme.colorScheme.onSurfaceVariant

    Row(
        modifier = modifier
            .height(42.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = if (selected) PuprAmber else fgColor,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge.copy(
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            ),
            color = fgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HistoryStatCard(
    label: String,
    count: Int,
    icon: ImageVector,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) {
        accent.copy(alpha = 0.14f)
    } else {
        MaterialTheme.colorScheme.surface
    }
    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        elevation = CardDefaults.cardElevation(defaultElevation = if (selected) 2.dp else 1.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("stat_filter_${label.lowercase().replace(" ", "_")}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "$count",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = accent,
                modifier = Modifier.size(22.dp)
            )
        }
    }
}
