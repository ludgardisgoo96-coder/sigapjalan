package com.example.data.remote

import com.example.data.model.Complaint
import com.example.data.model.ComplaintCategory
import com.example.data.model.ComplaintSeverity
import com.example.data.model.ComplaintStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.concurrent.TimeUnit

class AppsScriptApiService {

    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(25, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun isValidWebAppUrl(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("https://script.google.com/") ||
            trimmed.startsWith("https://")
    }

    suspend fun fetchReports(webAppUrl: String): Result<List<Complaint>> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = webAppUrl.trim()
            if (baseUrl.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("URL Web App Google Apps Script belum diatur.")
                )
            }
            val endpoint = if (baseUrl.contains("?")) {
                "$baseUrl&action=json"
            } else {
                "$baseUrl?action=json"
            }

            val request = Request.Builder()
                .url(endpoint)
                .get()
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Server merespons HTTP ${response.code}.")
                    )
                }
                if (bodyText.startsWith("<") || bodyText.contains("<!DOCTYPE", ignoreCase = true)) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Server mengembalikan halaman HTML/login. Pastikan Web App di-deploy dengan akses 'Siapa saja (Anyone)' dan URL berakhiran /exec."
                        )
                    )
                }
                if (bodyText.startsWith("{")) {
                    val obj = JSONObject(bodyText)
                    val err = obj.optString("error")
                    if (err.isNotBlank()) {
                        return@withContext Result.failure(IllegalStateException(err))
                    }
                }
                val jsonArray = JSONArray(bodyText)
                val list = buildList {
                    for (i in 0 until jsonArray.length()) {
                        val obj = jsonArray.optJSONObject(i) ?: continue
                        add(parseRemoteComplaint(obj))
                    }
                }
                Result.success(list)
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Gagal terhubung ke Google Apps Script.", e)
            )
        }
    }

    suspend fun submitReport(
        webAppUrl: String,
        complaint: Complaint,
        base64DataUrl: String?
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val baseUrl = webAppUrl.trim()
            if (baseUrl.isEmpty()) {
                return@withContext Result.failure(
                    IllegalStateException("URL Web App Google Apps Script belum diatur.")
                )
            }

            val payload = JSONObject().apply {
                put("id", complaint.id)
                put("timestamp", complaint.timestampText)
                put("category", complaint.parsedCategory.wireValue)
                put("damageType", complaint.damageType)
                put("severity", complaint.parsedSeverity.wireValue)
                put("roadName", complaint.roadName)
                put("district", complaint.district)
                if (complaint.lat != null && complaint.lng != null) {
                    put("coordinates", JSONObject().apply {
                        put("lat", complaint.lat)
                        put("lng", complaint.lng)
                    })
                    put("lat", complaint.lat)
                    put("lng", complaint.lng)
                }
                if (complaint.accuracyMeters != null) {
                    put("accuracy", complaint.accuracyMeters)
                } else {
                    put("accuracy", "")
                }
                put("estimatedLength", complaint.estimatedLength)
                put("description", complaint.description)
                put("imageUrl", base64DataUrl ?: "")
                put("reporterName", complaint.reporterName)
                put("reporterPhone", complaint.reporterPhone)
                put("status", complaint.parsedStatus.wireValue)
            }

            val body = payload.toString().toRequestBody(JSON_MEDIA_TYPE)
            val request = Request.Builder()
                .url(baseUrl)
                .post(body)
                .header("Accept", "application/json")
                .build()

            client.newCall(request).execute().use { response ->
                val bodyText = response.body?.string().orEmpty().trim()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Gagal mengirim (HTTP ${response.code}).")
                    )
                }
                if (bodyText.startsWith("<") || bodyText.contains("<!DOCTYPE", ignoreCase = true)) {
                    return@withContext Result.failure(
                        IllegalStateException(
                            "Web App meminta login/HTML. Pastikan akses deployment Apps Script diatur ke 'Anyone' (Siapa saja)."
                        )
                    )
                }
                val json = JSONObject(bodyText)
                val resultFlag = json.optString("result")
                if (resultFlag.equals("success", ignoreCase = true)) {
                    val returnedId = json.optString("id").ifBlank { complaint.id }
                    Result.success(returnedId)
                } else {
                    val errMsg = json.optString("error").ifBlank {
                        "Respon server tidak valid: $bodyText"
                    }
                    Result.failure(IllegalStateException(errMsg))
                }
            }
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(e.localizedMessage ?: "Gagal mengirim laporan ke server PUPR.", e)
            )
        }
    }

    private fun parseRemoteComplaint(obj: JSONObject): Complaint {
        val timestampText = obj.optString("timestamp")
        val rowIdx = obj.optInt("rowIndex", 0).takeIf { it > 0 }
        val lat = parseNullableDouble(obj.opt("lat"))
        val lng = parseNullableDouble(obj.opt("lng"))
        val accuracy = parseNullableInt(obj.opt("accuracy"))

        return Complaint(
            id = obj.optString("id"),
            rowIndex = rowIdx,
            timestampText = timestampText,
            category = ComplaintCategory.fromRaw(obj.optString("category")).wireValue,
            damageType = obj.optString("damageType"),
            severity = ComplaintSeverity.fromRaw(obj.optString("severity")).wireValue,
            roadName = obj.optString("roadName"),
            district = obj.optString("district"),
            lat = lat,
            lng = lng,
            accuracyMeters = accuracy,
            estimatedLength = obj.optString("length").ifBlank { obj.optString("estimatedLength") },
            description = obj.optString("description"),
            imageUrl = obj.optString("imageUrl"),
            localPhotoName = null,
            reporterName = obj.optString("reporterName").ifBlank { "Warga" },
            reporterPhone = obj.optString("reporterPhone"),
            status = ComplaintStatus.fromRaw(obj.optString("status")).wireValue,
            isSynced = true,
            syncError = null,
            createdAtMillis = parseTimestampMillis(timestampText, rowIdx)
        )
    }

    private fun parseNullableDouble(raw: Any?): Double? {
        if (raw == null || raw == JSONObject.NULL) return null
        return when (raw) {
            is Number -> raw.toDouble()
            is String -> raw.trim().replace(',', '.').toDoubleOrNull()
            else -> null
        }
    }

    private fun parseNullableInt(raw: Any?): Int? {
        if (raw == null || raw == JSONObject.NULL) return null
        return when (raw) {
            is Number -> raw.toInt()
            is String -> raw.trim().replace(',', '.').toDoubleOrNull()?.toInt()
            else -> null
        }
    }

    private fun parseTimestampMillis(raw: String, rowIndex: Int?): Long {
        if (raw.isBlank()) return (rowIndex ?: 0).toLong()
        val cleaned = raw.replace(" WIB", "").replace(" WITA", "").replace(" WIT", "").trim()
        val formats = listOf(
            SimpleDateFormat("dd MMM yyyy, HH:mm", Locale("id", "ID")),
            SimpleDateFormat("dd MMM yyyy, HH:mm", Locale.ENGLISH),
            SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        )
        for (fmt in formats) {
            try {
                val date = fmt.parse(cleaned)
                if (date != null) return date.time
            } catch (_: Exception) {
            }
        }
        return System.currentTimeMillis() - (rowIndex ?: 0).toLong()
    }

    private companion object {
        val JSON_MEDIA_TYPE = "application/json; charset=utf-8".toMediaType()
    }
}
