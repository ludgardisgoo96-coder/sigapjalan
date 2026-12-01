package com.example.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalComplaintRepository
import com.example.data.model.Complaint
import com.example.ui.state.UiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class ComplaintDetailViewModel(
    private val complaintRepository: LocalComplaintRepository,
    private val complaintId: String
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedbackMessage = MutableStateFlow<String?>(null)
    val feedbackMessage: StateFlow<String?> = _feedbackMessage.asStateFlow()

    val complaintState: StateFlow<UiState<Complaint?>> =
        complaintRepository.observeComplaint(complaintId)
            .map<Complaint?, UiState<Complaint?>> { UiState.Success(it) }
            .catch { error ->
                if (error is CancellationException) throw error
                emit(UiState.Error(error.localizedMessage ?: "Gagal memuat detail pengaduan."))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    fun clearFeedback() {
        _feedbackMessage.value = null
    }

    fun retrySyncToServer() {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val res = complaintRepository.retryUnsyncedReports()
            _isBusy.value = false
            res.fold(
                onSuccess = {
                    _feedbackMessage.value = "Laporan berhasil dikirim ke server PUPR!"
                },
                onFailure = { err ->
                    _feedbackMessage.value = err.localizedMessage ?: "Gagal mengirim ke server PUPR."
                }
            )
        }
    }

    fun deleteLocalDraft(onDeleted: () -> Unit) {
        if (_isBusy.value) return
        viewModelScope.launch {
            _isBusy.value = true
            val result = complaintRepository.deleteLocalDraft(complaintId)
            _isBusy.value = false
            result.fold(
                onSuccess = { onDeleted() },
                onFailure = { error ->
                    _feedbackMessage.value = error.localizedMessage ?: "Gagal menghapus draf lokal."
                }
            )
        }
    }

    private companion object {
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
