package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.data.model.Complaint
import com.example.data.model.ComplaintListItem

@Entity(tableName = "complaints")
data class ComplaintEntity(
    @PrimaryKey val id: String,
    val rowIndex: Int?,
    val timestampText: String,
    val category: String,
    val damageType: String,
    val severity: String,
    val roadName: String,
    val district: String,
    val lat: Double?,
    val lng: Double?,
    val accuracyMeters: Int?,
    val estimatedLength: String,
    val description: String,
    val imageUrl: String,
    val localPhotoName: String?,
    val reporterName: String,
    val reporterPhone: String,
    val status: String,
    val isSynced: Boolean,
    val syncError: String?,
    val createdAtMillis: Long
)

data class ComplaintListTuple(
    val id: String,
    val timestampText: String,
    val category: String,
    val severity: String,
    val roadName: String,
    val district: String,
    val status: String,
    val isSynced: Boolean,
    val createdAtMillis: Long
)

fun ComplaintListTuple.toListItem(): ComplaintListItem = ComplaintListItem(
    id = id,
    timestampText = timestampText,
    category = category,
    severity = severity,
    roadName = roadName,
    district = district,
    status = status,
    isSynced = isSynced,
    createdAtMillis = createdAtMillis
)

fun ComplaintEntity.toDomain(): Complaint = Complaint(
    id = id,
    rowIndex = rowIndex,
    timestampText = timestampText,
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
    imageUrl = imageUrl,
    localPhotoName = localPhotoName,
    reporterName = reporterName,
    reporterPhone = reporterPhone,
    status = status,
    isSynced = isSynced,
    syncError = syncError,
    createdAtMillis = createdAtMillis
)

fun Complaint.toEntity(): ComplaintEntity {
    val trimmedUrl = imageUrl.trim()
    val safeImageUrl = if (
        trimmedUrl.startsWith("http://", ignoreCase = true) ||
        trimmedUrl.startsWith("https://", ignoreCase = true)
    ) {
        trimmedUrl.take(1024)
    } else {
        ""
    }
    return ComplaintEntity(
        id = id.take(100),
        rowIndex = rowIndex,
        timestampText = timestampText.take(100),
        category = category.take(40),
        damageType = damageType.take(250),
        severity = severity.take(40),
        roadName = roadName.take(250),
        district = district.take(160),
        lat = lat,
        lng = lng,
        accuracyMeters = accuracyMeters,
        estimatedLength = estimatedLength.take(120),
        description = description.take(2000),
        imageUrl = safeImageUrl,
        localPhotoName = localPhotoName?.take(200),
        reporterName = reporterName.take(120),
        reporterPhone = reporterPhone.take(40),
        status = status.take(48),
        isSynced = isSynced,
        syncError = syncError?.take(400),
        createdAtMillis = createdAtMillis
    )
}
