package com.example.ui.viewmodel

import android.database.sqlite.SQLiteBlobTooBigException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalComplaintRepository
import com.example.data.local.LocalPreferencesRepository
import com.example.data.local.SubmitOutcome
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintListItem
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import com.example.data.model.LocalUserPreferences
import com.example.ui.state.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class ComplaintSummaryStats(
    val total: Int = 0,
    val critical: Int = 0,
    val inProgress: Int = 0,
    val resolved: Int = 0,
    val pendingSyncCount: Int = 0
)

data class ComplaintChartStats(
    val total: Int = 0,
    val categoryCounts: Map<ComplaintCategory, Int> = emptyMap(),
    val severityCounts: Map<ComplaintSeverity, Int> = emptyMap(),
    val statusCounts: Map<ComplaintStatus, Int> = emptyMap()
)

class ComplaintsViewModel(
    private val complaintRepository: LocalComplaintRepository,
    private val preferencesRepository: LocalPreferencesRepository
) : ViewModel() {

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow<ComplaintCategory?>(null)
    val selectedCategory: StateFlow<ComplaintCategory?> = _selectedCategory.asStateFlow()

    private val _selectedStatusFilter = MutableStateFlow<ComplaintStatus?>(null)
    val selectedStatusFilter: StateFlow<ComplaintStatus?> = _selectedStatusFilter.asStateFlow()

    private val _selectedSeverityFilter = MutableStateFlow<ComplaintSeverity?>(null)
    val selectedSeverityFilter: StateFlow<ComplaintSeverity?> = _selectedSeverityFilter.asStateFlow()

    private val _actionMessage = MutableStateFlow<String?>(null)
    val actionMessage: StateFlow<String?> = _actionMessage.asStateFlow()

    private val _isSubmitting = MutableStateFlow(false)
    val isSubmitting: StateFlow<Boolean> = _isSubmitting.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _lastSyncError = MutableStateFlow<String?>(null)
    val lastSyncError: StateFlow<String?> = _lastSyncError.asStateFlow()

    private var didAttemptCacheRecovery = false

    val userPreferences: StateFlow<LocalUserPreferences> = preferencesRepository.preferencesFlow
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = LocalUserPreferences()
        )

    init {
        viewModelScope.launch {
            syncReportsInternal(showSuccessToast = false)
        }
    }

    private val allComplaintsRaw: StateFlow<UiState<List<ComplaintListItem>>> =
        complaintRepository.observeComplaintListItems()
            .map<List<ComplaintListItem>, UiState<List<ComplaintListItem>>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                if (isCursorWindowError(error) && !didAttemptCacheRecovery) {
                    didAttemptCacheRecovery = true
                    complaintRepository.clearAllCachedReports()
                    viewModelScope.launch {
                        syncReportsInternal(showSuccessToast = false)
                    }
                    emit(UiState.Loading)
                } else {
                    emit(UiState.Error(error.localizedMessage ?: "Gagal memuat daftar jalan."))
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val filteredComplaints: StateFlow<UiState<List<ComplaintListItem>>> = combine(
        allComplaintsRaw,
        _searchQuery,
        _selectedCategory,
        _selectedStatusFilter,
        _selectedSeverityFilter
    ) { state, query, category, status, severity ->
        when (state) {
            is UiState.Loading -> UiState.Loading
            is UiState.Error -> state
            is UiState.Success -> {
                val q = query.trim().lowercase()
                val filtered = state.data.filter { item ->
                    val matchesQuery = q.isEmpty() ||
                        item.id.lowercase().contains(q) ||
                        item.roadName.lowercase().contains(q) ||
                        item.district.lowercase().contains(q) ||
                        item.parsedCategory.label.lowercase().contains(q) ||
                        item.parsedStatus.label.lowercase().contains(q)
                    val matchesCategory = category == null || item.parsedCategory == category
                    val matchesStatus = status == null || item.parsedStatus == status
                    val matchesSeverity = severity == null || item.parsedSeverity == severity
                    matchesQuery && matchesCategory && matchesStatus && matchesSeverity
                }
                UiState.Success(filtered)
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    val summaryStats: StateFlow<ComplaintSummaryStats> = allComplaintsRaw.map { state ->
        if (state is UiState.Success) {
            val list = state.data
            ComplaintSummaryStats(
                total = list.size,
                critical = list.count { it.parsedSeverity == ComplaintSeverity.KRITIS },
                inProgress = list.count { it.parsedStatus == ComplaintStatus.PENANGANAN },
                resolved = list.count { it.parsedStatus == ComplaintStatus.SELESAI },
                pendingSyncCount = list.count { !it.isSynced }
            )
        } else {
            ComplaintSummaryStats()
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ComplaintSummaryStats()
    )

    val chartStats: StateFlow<ComplaintChartStats> = allComplaintsRaw.map { state ->
        if (state is UiState.Success) {
            val list = state.data
            ComplaintChartStats(
                total = list.size,
                categoryCounts = ComplaintCategory.entries.associateWith { cat ->
                    list.count { it.parsedCategory == cat }
                },
                severityCounts = ComplaintSeverity.entries.associateWith { sev ->
                    list.count { it.parsedSeverity == sev }
                },
                statusCounts = ComplaintStatus.entries.associateWith { st ->
                    list.count { it.parsedStatus == st }
                }
            )
        } else {
            ComplaintChartStats()
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = ComplaintChartStats()
    )

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: ComplaintCategory?) {
        _selectedCategory.value = if (_selectedCategory.value == category) null else category
    }

    fun selectStatusFilter(status: ComplaintStatus?) {
        _selectedStatusFilter.value = if (_selectedStatusFilter.value == status) null else status
    }

    fun selectSeverityFilter(severity: ComplaintSeverity?) {
        _selectedSeverityFilter.value = if (_selectedSeverityFilter.value == severity) null else severity
    }

    fun clearAllFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = null
        _selectedStatusFilter.value = null
        _selectedSeverityFilter.value = null
    }

    fun clearActionMessage() {
        _actionMessage.value = null
    }

    fun allocateReportId(): String = complaintRepository.generateReportId()

    fun submitNewComplaint(
        preAllocatedId: String,
        category: ComplaintCategory,
        damageType: String,
        severity: ComplaintSeverity,
        roadName: String,
        district: String,
        lat: Double?,
        lng: Double?,
        accuracyMeters: Int?,
        estimatedLength: String,
        description: String,
        localPhotoName: String?,
        reporterName: String,
        reporterPhone: String,
        onSuccess: (String) -> Unit
    ) {
        if (_isSubmitting.value) return
        viewModelScope.launch {
            _isSubmitting.value = true
            preferencesRepository.updateProfile(reporterName, reporterPhone)
            val result = complaintRepository.createAndSubmitComplaint(
                preAllocatedId = preAllocatedId,
                category = category,
                damageType = damageType,
                severity = severity,
                roadName = roadName,
                district = district,
                lat = lat,
                lng = lng,
                accuracyMeters = accuracyMeters,
                estimatedLength = estimatedLength,
                description = description,
                localPhotoName = localPhotoName,
                reporterName = reporterName,
                reporterPhone = reporterPhone
            )
            _isSubmitting.value = false
            result.fold(
                onSuccess = { outcome ->
                    when (outcome) {
                        is SubmitOutcome.SyncedToServer -> {
                            _lastSyncError.value = null
                            _actionMessage.value = "Laporan ${outcome.complaintId} berhasil masuk ke sistem Dinas PUPR!"
                            onSuccess(outcome.complaintId)
                        }
                        is SubmitOutcome.SavedLocallyPending -> {
                            _actionMessage.value = "Tersimpan di perangkat (${outcome.complaintId}). Akan dikirim ulang saat koneksi tersedia."
                            onSuccess(outcome.complaintId)
                        }
                    }
                },
                onFailure = { error ->
                    _actionMessage.value = error.localizedMessage ?: "Gagal mengirim pengaduan."
                }
            )
        }
    }

    fun refreshFromServer() {
        viewModelScope.launch {
            syncReportsInternal(showSuccessToast = true)
        }
    }

    fun retryPendingUploads() {
        if (_isSyncing.value) return
        viewModelScope.launch {
            _isSyncing.value = true
            val res = complaintRepository.retryUnsyncedReports()
            _isSyncing.value = false
            res.fold(
                onSuccess = { count ->
                    _lastSyncError.value = null
                    _actionMessage.value = if (count > 0) {
                        "$count laporan tertunda berhasil dikirim ke server PUPR."
                    } else {
                        "Semua laporan sudah tersinkron."
                    }
                },
                onFailure = { err ->
                    val msg = err.localizedMessage ?: "Gagal mengirim ulang laporan."
                    _lastSyncError.value = msg
                    _actionMessage.value = msg
                }
            )
        }
    }

    private suspend fun syncReportsInternal(showSuccessToast: Boolean) {
        if (_isSyncing.value) return
        _isSyncing.value = true
        val res = complaintRepository.syncFromServer()
        _isSyncing.value = false
        res.fold(
            onSuccess = { count ->
                _lastSyncError.value = null
                if (showSuccessToast) {
                    _actionMessage.value = "Data diperbarui ($count ruas jalan tercatat)."
                }
            },
            onFailure = { err ->
                val msg = err.localizedMessage ?: "Gagal memperbarui data dari server."
                _lastSyncError.value = msg
                if (showSuccessToast) {
                    _actionMessage.value = msg
                }
            }
        )
    }

    private fun isCursorWindowError(error: Throwable): Boolean {
        var current: Throwable? = error
        while (current != null) {
            if (current is SQLiteBlobTooBigException) return true
            val msg = current.message.orEmpty()
            if (msg.contains("CursorWindow", ignoreCase = true) ||
                msg.contains("Row too big", ignoreCase = true)
            ) {
                return true
            }
            current = current.cause
        }
        return false
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
