package com.example.data.local

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Compresses user-picked evidence photos (via zero-permission Photo Picker or Camera) into
 * app-private storage (`filesDir/evidence`), encodes them as `data:image/jpeg;base64,...` for
 * Google Apps Script `simpanFotoKeDrive_`, and safely caches any remote base64 images on disk
 * so SQLite CursorWindow limits are never exceeded.
 */
object EvidencePhotoStorage {
    private const val EVIDENCE_DIR = "evidence"
    private const val MAX_DIMENSION_PX = 1024
    private const val JPEG_QUALITY = 76

    suspend fun saveEvidencePhoto(
        context: Context,
        complaintId: String,
        sourceUri: Uri
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            val appContext = context.applicationContext
            val bitmap = decodeScaledBitmap(appContext, sourceUri)
                ?: return@withContext Result.failure(IllegalStateException("Gagal membaca gambar yang dipilih."))

            val dir = File(appContext.filesDir, EVIDENCE_DIR)
            if (!dir.exists()) {
                dir.mkdirs()
            }
            val safeName = "bukti_${complaintId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}.jpg"
            val targetFile = File(dir, safeName)

            targetFile.outputStream().use { output ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            }
            bitmap.recycle()
            Result.success(safeName)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun saveBase64DataUrl(
        context: Context,
        complaintId: String,
        dataUrl: String
    ): String? {
        return try {
            val commaIndex = dataUrl.indexOf(',')
            if (commaIndex == -1) return null
            val b64 = dataUrl.substring(commaIndex + 1).trim()
            if (b64.isEmpty()) return null

            val rawBytes = Base64.decode(b64, Base64.DEFAULT)
            if (rawBytes.isEmpty()) return null

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, boundsOptions)

            var sampleSize = 1
            val maxSide = max(boundsOptions.outWidth, boundsOptions.outHeight)
            if (maxSide > MAX_DIMENSION_PX) {
                var half = maxSide / 2
                while (half / sampleSize >= MAX_DIMENSION_PX) {
                    sampleSize *= 2
                }
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(rawBytes, 0, rawBytes.size, decodeOptions)
                ?: return null

            val rawMax = max(decoded.width, decoded.height)
            val finalBitmap = if (rawMax <= MAX_DIMENSION_PX) {
                decoded
            } else {
                val scale = MAX_DIMENSION_PX.toFloat() / rawMax.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    decoded,
                    (decoded.width * scale).roundToInt().coerceAtLeast(1),
                    (decoded.height * scale).roundToInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== decoded) decoded.recycle()
                scaled
            }

            val dir = File(context.applicationContext.filesDir, EVIDENCE_DIR)
            if (!dir.exists()) dir.mkdirs()

            val safeName = "remote_${complaintId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_")}.jpg"
            val targetFile = File(dir, safeName)
            targetFile.outputStream().use { output ->
                finalBitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, output)
            }
            finalBitmap.recycle()
            safeName
        } catch (_: Exception) {
            null
        }
    }

    suspend fun encodePhotoToDataUrl(
        context: Context,
        attachmentName: String?
    ): String? = withContext(Dispatchers.IO) {
        val file = resolveEvidenceFile(context, attachmentName) ?: return@withContext null
        try {
            val bytes = file.readBytes()
            val b64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            "data:image/jpeg;base64,$b64"
        } catch (_: Exception) {
            null
        }
    }

    fun resolveEvidenceFile(context: Context, attachmentName: String?): File? {
        if (attachmentName.isNullOrBlank()) return null
        val dir = File(context.applicationContext.filesDir, EVIDENCE_DIR)
        val file = File(dir, attachmentName)
        return if (file.exists() && file.isFile) file else null
    }

    fun deleteEvidenceFile(context: Context, attachmentName: String?) {
        if (attachmentName.isNullOrBlank()) return
        val dir = File(context.applicationContext.filesDir, EVIDENCE_DIR)
        val file = File(dir, attachmentName)
        if (file.exists()) {
            file.delete()
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val source = ImageDecoder.createSource(context.contentResolver, uri)
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val width = info.size.width
                val height = info.size.height
                val maxSide = max(width, height)
                if (maxSide > MAX_DIMENSION_PX) {
                    val scale = MAX_DIMENSION_PX.toFloat() / maxSide.toFloat()
                    decoder.setTargetSize(
                        (width * scale).roundToInt().coerceAtLeast(1),
                        (height * scale).roundToInt().coerceAtLeast(1)
                    )
                }
            }
        } else {
            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            }
            var sampleSize = 1
            val maxSide = max(boundsOptions.outWidth, boundsOptions.outHeight)
            if (maxSide > MAX_DIMENSION_PX) {
                var half = maxSide / 2
                while (half / sampleSize >= MAX_DIMENSION_PX) {
                    sampleSize *= 2
                }
            }
            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: return null

            val rawMax = max(raw.width, raw.height)
            if (rawMax <= MAX_DIMENSION_PX) {
                raw
            } else {
                val scale = MAX_DIMENSION_PX.toFloat() / rawMax.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).roundToInt().coerceAtLeast(1),
                    (raw.height * scale).roundToInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== raw) raw.recycle()
                scaled
            }
        }
    }
}
