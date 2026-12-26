package com.example.data.weather

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.util.Locale
import kotlin.coroutines.resume

data class ResolvedDeviceLocation(
    val latitude: Double,
    val longitude: Double,
    val placeName: String,
)

object DeviceLocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.ACCESS_FINE_LOCATION,
            ) == PackageManager.PERMISSION_GRANTED
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentDeviceLocation(context: Context): ResolvedDeviceLocation? {
        if (!hasLocationPermission(context)) return null
        val manager = context.getSystemService(LocationManager::class.java) ?: return null

        val lastKnown = getBestLastKnown(manager)
        val freshEnoughLastKnown = lastKnown?.takeIf {
            (System.currentTimeMillis() - it.time) <= 120_000L
        }
        val liveFix = requestFreshFix(context, manager) ?: freshEnoughLastKnown ?: lastKnown ?: return null
        val placeName = reverseGeocodeName(context, liveFix.latitude, liveFix.longitude)
        return ResolvedDeviceLocation(
            latitude = liveFix.latitude,
            longitude = liveFix.longitude,
            placeName = placeName,
        )
    }

    @SuppressLint("MissingPermission")
    fun registerLocationUpdates(
        context: Context,
        onLocationChanged: (Location) -> Unit,
    ): (() -> Unit) {
        if (!hasLocationPermission(context)) return {}
        val manager = context.getSystemService(LocationManager::class.java) ?: return {}

        val listener = LocationListener { location ->
            onLocationChanged(location)
        }

        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }

        providers.forEach { provider ->
            try {
                if (manager.isProviderEnabled(provider)) {
                    manager.requestLocationUpdates(
                        provider,
                        120_000L, // 2 minutes
                        800f,     // 800 m change triggers auto-refresh
                        listener,
                        Looper.getMainLooper(),
                    )
                }
            } catch (_: SecurityException) {
            } catch (_: IllegalArgumentException) {
            }
        }

        return {
            try {
                manager.removeUpdates(listener)
            } catch (_: Exception) {
            }
        }
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestFreshFix(
        context: Context,
        manager: LocationManager,
    ): Location? {
        val candidateProviders = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val executor = ContextCompat.getMainExecutor(context)
            for (provider in candidateProviders) {
                val enabled = try {
                    manager.isProviderEnabled(provider)
                } catch (_: Exception) {
                    false
                }
                if (!enabled) continue

                val location = withTimeoutOrNull(4_500L) {
                    suspendCancellableCoroutine<Location?> { cont ->
                        val signal = CancellationSignal()
                        cont.invokeOnCancellation { signal.cancel() }
                        try {
                            manager.getCurrentLocation(provider, signal, executor) { loc ->
                                if (cont.isActive) cont.resume(loc)
                            }
                        } catch (_: SecurityException) {
                            if (cont.isActive) cont.resume(null)
                        } catch (_: IllegalArgumentException) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
                if (location != null) return location
            }
        }
        return null
    }

    @SuppressLint("MissingPermission")
    private fun getBestLastKnown(manager: LocationManager): Location? {
        val providers = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(LocationManager.FUSED_PROVIDER)
            }
            add(LocationManager.NETWORK_PROVIDER)
            add(LocationManager.GPS_PROVIDER)
            add(LocationManager.PASSIVE_PROVIDER)
        }
        var best: Location? = null
        for (provider in providers) {
            val loc = try {
                manager.getLastKnownLocation(provider)
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            }
            if (loc != null && (best == null || loc.time > best.time)) {
                best = loc
            }
        }
        return best
    }

    suspend fun reverseGeocodeName(
        context: Context,
        latitude: Double,
        longitude: Double,
    ): String {
        if (!Geocoder.isPresent()) return "বর্তমান অবস্থান"
        val locales = listOf(Locale.forLanguageTag("bn"), Locale.getDefault()).distinct()
        for (locale in locales) {
            val geocoder = Geocoder(context, locale)
            val addresses: List<Address>? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                withTimeoutOrNull(3_000L) {
                    suspendCancellableCoroutine { cont ->
                        try {
                            geocoder.getFromLocation(latitude, longitude, 1) { list ->
                                if (cont.isActive) cont.resume(list)
                            }
                        } catch (_: Exception) {
                            if (cont.isActive) cont.resume(null)
                        }
                    }
                }
            } else {
                withContext(Dispatchers.IO) {
                    runCatching {
                        @Suppress("DEPRECATION")
                        geocoder.getFromLocation(latitude, longitude, 1)
                    }.getOrNull()
                }
            }

            val address = addresses?.firstOrNull()
            val subLocality = address?.subLocality?.trim()?.takeIf { it.isNotEmpty() }
            val locality = address?.locality?.trim()?.takeIf { it.isNotEmpty() }
                ?: address?.subAdminArea?.trim()?.takeIf { it.isNotEmpty() }
            val rawName = when {
                subLocality != null && locality != null && !subLocality.equals(locality, ignoreCase = true) ->
                    "$subLocality, $locality"
                locality != null -> locality
                subLocality != null -> subLocality
                else -> address?.adminArea ?: address?.countryName
            }
            if (!rawName.isNullOrBlank()) return rawName
        }
        return "বর্তমান অবস্থান"
    }
}
