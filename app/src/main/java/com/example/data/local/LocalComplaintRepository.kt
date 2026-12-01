package com.example.data.local

import android.content.Context
import com.example.data.model.Complaint
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintListItem
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import com.example.data.remote.AppsScriptApiService
import com.example.data.remote.AppsScriptConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.random.Random

sealed class SubmitOutcome {
    data class SyncedToServer(val complaintId: String) : SubmitOutcome()
    data class SavedLocallyPending(val complaintId: String, val reason: String) : SubmitOutcome()
}

class LocalComplaintRepository(
    private val context: Context,
    private val dao: ComplaintDao,
    private val apiService: AppsScriptApiService
) {

    fun observeComplaintListItems(): Flow<List<ComplaintListItem>> =
        dao.observeComplaintListItems().map { list -> list.map { it.toListItem() } }

    fun observeComplaint(complaintId: String): Flow<Complaint?> =
        dao.observeComplaintById(complaintId).map { it?.toDomain() }

    suspend fun clearAllCachedReports() {
        withContext(Dispatchers.IO) {
            dao.deleteAllComplaints()
        }
    }

    suspend fun createAndSubmitComplaint(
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
        reporterPhone: String
    ): Result<SubmitOutcome> {
        return try {
            val cleanRoad = roadName.trim()
            val cleanDistrict = district.trim().take(120)
            val cleanDamageType = damageType.trim()
            val cleanLength = estimatedLength.trim().take(60)
            val cleanDesc = description.trim().take(1500)
            val cleanReporter = reporterName.trim().take(80)
            val cleanPhone = reporterPhone.trim().take(25)

            require(cleanRoad.length in 3..200) {
                "Nama jalan / patokan lokasi minimal 3 karakter."
            }
            require(cleanDamageType.length in 3..120) {
                "Detail kerusakan minimal 3 karakter."
            }
            require(cleanReporter.length >= 2) {
                "Nama lengkap pelapor wajib diisi."
            }
            require(cleanPhone.length >= 8) {
                "Nomor WhatsApp aktif minimal 8 digit."
            }

            val now = System.currentTimeMillis()
            val formattedTime = formatWibTimestamp(now)
            val reportId = preAllocatedId.ifBlank { generateReportId(now) }

            val draft = Complaint(
                id = reportId,
                rowIndex = null,
                timestampText = formattedTime,
                category = category.wireValue,
                damageType = cleanDamageType,
                severity = severity.wireValue,
                roadName = cleanRoad,
                district = cleanDistrict,
                lat = lat,
                lng = lng,
                accuracyMeters = accuracyMeters,
                estimatedLength = cleanLength,
                description = cleanDesc,
                imageUrl = "",
                localPhotoName = localPhotoName,
                reporterName = cleanReporter,
                reporterPhone = cleanPhone,
                status = ComplaintStatus.TERKIRIM_KE_PETUGAS.wireValue,
                isSynced = false,
                syncError = null,
                createdAtMillis = now
            )

            dao.insertComplaint(draft.toEntity())

            val base64Photo = if (!localPhotoName.isNullOrBlank()) {
                EvidencePhotoStorage.encodePhotoToDataUrl(context, localPhotoName)
            } else {
                null
            }

            val postResult = apiService.submitReport(
                webAppUrl = AppsScriptConfig.WEB_APP_URL,
                complaint = draft,
                base64DataUrl = base64Photo
            )
            postResult.fold(
                onSuccess = { serverId ->
                    val synced = draft.copy(
                        id = serverId.ifBlank { reportId },
                        isSynced = true,
                        syncError = null
                    )
                    if (synced.id != reportId) {
                        dao.deleteComplaintById(reportId)
                    }
                    dao.insertComplaint(synced.toEntity())
                    syncFromServer()
                    Result.success(SubmitOutcome.SyncedToServer(synced.id))
                },
                onFailure = { err ->
                    val reason = err.localizedMessage ?: "Koneksi internet terganggu."
                    dao.updateComplaint(draft.copy(syncError = reason).toEntity())
                    Result.success(SubmitOutcome.SavedLocallyPending(reportId, reason))
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun syncFromServer(): Result<Int> {
        return try {
            val remoteResult = apiService.fetchReports(AppsScriptConfig.WEB_APP_URL)
            remoteResult.fold(
                onSuccess = { remoteList ->
                    val sanitizedEntities = withContext(Dispatchers.IO) {
                        remoteList.mapIndexed { idx, item ->
                            val reportId = item.id.ifBlank { "row_${item.rowIndex ?: idx}" }
                            val rawImg = item.imageUrl.trim()
                            val resolved = if (rawImg.startsWith("data:image", ignoreCase = true)) {
                                val cachedFileName = EvidencePhotoStorage.saveBase64DataUrl(
                                    context = context,
                                    complaintId = reportId,
                                    dataUrl = rawImg
                                )
                                item.copy(
                                    id = reportId,
                                    imageUrl = "",
                                    localPhotoName = cachedFileName
                                )
                            } else {
                                item.copy(
                                    id = reportId,
                                    imageUrl = rawImg
                                )
                            }
                            resolved.toEntity()
                        }
                    }
                    dao.replaceSyncedComplaints(sanitizedEntities)
                    Result.success(sanitizedEntities.size)
                },
                onFailure = { err ->
                    Result.failure(err)
                }
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun retryUnsyncedReports(): Result<Int> {
        return try {
            val pending = dao.getUnsyncedComplaints()
            if (pending.isEmpty()) return Result.success(0)

            var uploadedCount = 0
            var lastError: Throwable? = null
            for (entity in pending) {
                val domain = entity.toDomain()
                val base64Photo = if (!domain.localPhotoName.isNullOrBlank()) {
                    EvidencePhotoStorage.encodePhotoToDataUrl(context, domain.localPhotoName)
                } else {
                    null
                }
                val res = apiService.submitReport(AppsScriptConfig.WEB_APP_URL, domain, base64Photo)
                res.fold(
                    onSuccess = { serverId ->
                        uploadedCount++
                        val updated = domain.copy(
                            id = serverId.ifBlank { domain.id },
                            isSynced = true,
                            syncError = null
                        )
                        if (updated.id != domain.id) {
                            dao.deleteComplaintById(domain.id)
                        }
                        dao.insertComplaint(updated.toEntity())
                    },
                    onFailure = { err ->
                        lastError = err
                        dao.updateComplaint(entity.copy(syncError = err.localizedMessage?.take(400)))
                    }
                )
            }
            if (uploadedCount > 0) {
                syncFromServer()
                Result.success(uploadedCount)
            } else {
                Result.failure(lastError ?: IllegalStateException("Gagal mengirim laporan tertunda."))
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteLocalDraft(complaintId: String): Result<Unit> {
        return try {
            val entity = dao.getComplaintById(complaintId)
            if (entity != null && !entity.localPhotoName.isNullOrBlank()) {
                EvidencePhotoStorage.deleteEvidenceFile(context, entity.localPhotoName)
            }
            dao.deleteComplaintById(complaintId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun generateReportId(epochMillis: Long = System.currentTimeMillis()): String {
        val ym = SimpleDateFormat("yyyyMM", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }.format(Date(epochMillis))
        val rand = Random.nextInt(1000, 9999)
        return "LP-$ym-$rand"
    }

    private fun formatWibTimestamp(epochMillis: Long): String {
        val fmt = SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")).apply {
            timeZone = TimeZone.getTimeZone("Asia/Jakarta")
        }
        return "${fmt.format(Date(epochMillis))} WIB"
    }
}
