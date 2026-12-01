package com.example.data.model

enum class ComplaintCategory(
    val wireValue: String,
    val label: String,
    val quickDamageOptions: List<String>
) {
    JALAN(
        wireValue = "jalan",
        label = "Jalan Rusak",
        quickDamageOptions = listOf(
            "Jalan Berlubang / Aspal Mengelupas",
            "Jalan Ambles / Retak Parah",
            "Bahu Jalan Rusak / Tergerus",
            "Genangan & Permukaan Bergelombang"
        )
    ),
    LONGSOR(
        wireValue = "longsor",
        label = "Tanah Longsor",
        quickDamageOptions = listOf(
            "Longsor Menutup Badan Jalan",
            "Tebing Jalan Rawan Longsor",
            "Talud Penahan Jalan Jebol"
        )
    ),
    JEMBATAN(
        wireValue = "jembatan",
        label = "Jembatan",
        quickDamageOptions = listOf(
            "Lantai Jembatan Rusak / Berlubang",
            "Oprit Jembatan Ambles",
            "Pagar / Railing Jembatan Rusak",
            "Jembatan Putus / Tidak Bisa Dilalui"
        )
    ),
    DRAINASE(
        wireValue = "drainase",
        label = "Drainase",
        quickDamageOptions = listOf(
            "Drainase Tersumbat / Air Meluap",
            "Gorong-Gorong Ambles / Pecah",
            "Saluran Air Jebol"
        )
    );

    companion object {
        fun fromRaw(raw: String?): ComplaintCategory {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull {
                it.wireValue == normalized || it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: JALAN
        }
    }
}

enum class ComplaintSeverity(
    val wireValue: String,
    val shortLabel: String,
    val descriptiveLabel: String,
    val levelIndex: Int
) {
    RINGAN("ringan", "Ringan", "RINGAN - Kerusakan Awal", 1),
    SEDANG("sedang", "Sedang", "SEDANG - Perlu Perbaikan", 2),
    BERAT("berat", "Berat", "BERAT - Rawan Kecelakaan", 3),
    KRITIS("kritis", "Kritis", "KRITIS - Darurat / Putus", 4);

    companion object {
        fun fromRaw(raw: String?): ComplaintSeverity {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull {
                it.wireValue == normalized || it.name.equals(raw?.trim(), ignoreCase = true)
            } ?: SEDANG
        }
    }
}

enum class ComplaintStatus(
    val wireValue: String,
    val label: String,
    val stepIndex: Int
) {
    TERKIRIM_KE_PETUGAS("TERKIRIM KE PETUGAS", "Lap. Masuk", 0),
    DIVERIFIKASI("DIVERIFIKASI", "Diverifikasi", 1),
    PENANGANAN("PENANGANAN", "Penanganan", 2),
    SELESAI("SELESAI", "Selesai", 3);

    companion object {
        fun fromRaw(raw: String?): ComplaintStatus {
            val normalized = raw?.trim()?.uppercase().orEmpty()
            return entries.firstOrNull {
                it.wireValue == normalized || it.name.equals(normalized, ignoreCase = true)
            } ?: TERKIRIM_KE_PETUGAS
        }
    }
}

data class LocalUserPreferences(
    val reporterName: String = "",
    val phone: String = ""
)

/**
 * Lightweight projection for the road-name selection list so SQLite CursorWindow stays tiny.
 */
data class ComplaintListItem(
    val id: String,
    val timestampText: String,
    val category: String,
    val severity: String,
    val roadName: String,
    val district: String,
    val status: String,
    val isSynced: Boolean,
    val createdAtMillis: Long
) {
    val parsedCategory: ComplaintCategory
        get() = ComplaintCategory.fromRaw(category)

    val parsedSeverity: ComplaintSeverity
        get() = ComplaintSeverity.fromRaw(severity)

    val parsedStatus: ComplaintStatus
        get() = ComplaintStatus.fromRaw(status)
}

data class Complaint(
    val id: String = "",
    val rowIndex: Int? = null,
    val timestampText: String = "",
    val category: String = ComplaintCategory.JALAN.wireValue,
    val damageType: String = "",
    val severity: String = ComplaintSeverity.BERAT.wireValue,
    val roadName: String = "",
    val district: String = "",
    val lat: Double? = null,
    val lng: Double? = null,
    val accuracyMeters: Int? = null,
    val estimatedLength: String = "",
    val description: String = "",
    val imageUrl: String = "",
    val localPhotoName: String? = null,
    val reporterName: String = "",
    val reporterPhone: String = "",
    val status: String = ComplaintStatus.TERKIRIM_KE_PETUGAS.wireValue,
    val isSynced: Boolean = false,
    val syncError: String? = null,
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val parsedCategory: ComplaintCategory
        get() = ComplaintCategory.fromRaw(category)

    val parsedSeverity: ComplaintSeverity
        get() = ComplaintSeverity.fromRaw(severity)

    val parsedStatus: ComplaintStatus
        get() = ComplaintStatus.fromRaw(status)

    val hasCoordinates: Boolean
        get() = lat != null && lng != null
}
