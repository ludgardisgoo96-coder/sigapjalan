package com.example.data.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import androidx.core.content.ContextCompat
import com.google.android.gms.location.CurrentLocationRequest
import com.google.android.gms.location.LocationServices
import com.google.android.gms.location.Priority
import com.google.android.gms.tasks.CancellationTokenSource
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.math.round
import kotlin.math.roundToInt

data class CapturedCoordinate(
    val lat: Double,
    val lng: Double,
    val accuracyMeters: Int?
)

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return fine || coarse
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentCoordinate(context: Context): Result<CapturedCoordinate> {
        if (!hasLocationPermission(context)) {
            return Result.failure(SecurityException("Izin lokasi belum diberikan."))
        }

        val client = LocationServices.getFusedLocationProviderClient(context.applicationContext)
        val priority = if (ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            Priority.PRIORITY_HIGH_ACCURACY
        } else {
            Priority.PRIORITY_BALANCED_POWER_ACCURACY
        }

        val current = awaitCurrentLocation(client, priority)
        val location = current ?: awaitLastLocation(client)
            ?: return Result.failure(
                IllegalStateException("GPS belum mendapatkan titik lokasi. Pastikan GPS aktif dan berada di area terbuka.")
            )

        return Result.success(
            CapturedCoordinate(
                lat = round7(location.latitude),
                lng = round7(location.longitude),
                accuracyMeters = if (location.hasAccuracy()) location.accuracy.roundToInt() else null
            )
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitCurrentLocation(
        client: com.google.android.gms.location.FusedLocationProviderClient,
        priority: Int
    ): Location? = suspendCancellableCoroutine { cont ->
        val cts = CancellationTokenSource()
        val request = CurrentLocationRequest.Builder()
            .setPriority(priority)
            .setMaxUpdateAgeMillis(15_000L)
            .build()

        cont.invokeOnCancellation { cts.cancel() }

        client.getCurrentLocation(request, cts.token)
            .addOnSuccessListener { location ->
                if (cont.isActive) cont.resume(location)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }
    }

    @SuppressLint("MissingPermission")
    private suspend fun awaitLastLocation(
        client: com.google.android.gms.location.FusedLocationProviderClient
    ): Location? = suspendCancellableCoroutine { cont ->
        client.lastLocation
            .addOnSuccessListener { location ->
                if (cont.isActive) cont.resume(location)
            }
            .addOnFailureListener {
                if (cont.isActive) cont.resume(null)
            }
    }

    fun round7(value: Double): Double = round(value * 10_000_000.0) / 10_000_000.0

    fun format7(value: Double): String = String.format(java.util.Locale.US, "%.7f", value)
}
