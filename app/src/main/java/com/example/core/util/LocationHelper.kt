package com.example.core.util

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
import android.os.Bundle
import android.os.CancellationSignal
import android.os.Looper
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale
import kotlin.coroutines.resume

data class LocationSearchResult(
    val title: String,
    val address: String,
    val latitude: Double,
    val longitude: Double
)

object LocationHelper {

    fun hasLocationPermission(context: Context): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    @SuppressLint("MissingPermission")
    suspend fun getCurrentLocation(context: Context): LocationSearchResult? {
        if (!hasLocationPermission(context)) return null
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return null

        val liveFix = withTimeoutOrNull(7500L) {
            val providers = listOf(
                LocationManager.GPS_PROVIDER,
                LocationManager.NETWORK_PROVIDER
            ).filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

            for (provider in providers) {
                val loc = requestSingleFix(context, lm, provider)
                if (loc != null) return@withTimeoutOrNull loc
            }
            null
        }

        val bestLocation = liveFix ?: listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        ).mapNotNull { provider ->
            runCatching { lm.getLastKnownLocation(provider) }.getOrNull()
        }.maxByOrNull { it.time }

        if (bestLocation == null) return null
        val resolvedAddress = reverseGeocode(context, bestLocation.latitude, bestLocation.longitude)
        return LocationSearchResult(
            title = resolvedAddress.first,
            address = resolvedAddress.second,
            latitude = bestLocation.latitude,
            longitude = bestLocation.longitude
        )
    }

    @SuppressLint("MissingPermission")
    private suspend fun requestSingleFix(
        context: Context,
        lm: LocationManager,
        provider: String
    ): Location? = suspendCancellableCoroutine { cont ->
        val cancelSignal = CancellationSignal()
        cont.invokeOnCancellation { cancelSignal.cancel() }
        try {
            LocationManagerCompat.getCurrentLocation(
                lm,
                provider,
                cancelSignal,
                ContextCompat.getMainExecutor(context)
            ) { location ->
                if (cont.isActive) cont.resume(location)
            }
        } catch (_: Exception) {
            if (cont.isActive) cont.resume(null)
        }
    }

    @SuppressLint("MissingPermission")
    fun observeLiveLocation(context: Context): Flow<Pair<Double, Double>> = callbackFlow {
        if (!hasLocationPermission(context)) {
            close()
            return@callbackFlow
        }
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager
        if (lm == null) {
            close()
            return@callbackFlow
        }

        val listener = object : LocationListener {
            override fun onLocationChanged(location: Location) {
                trySend(location.latitude to location.longitude)
            }

            @Deprecated("Deprecated in Android API")
            override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
            override fun onProviderEnabled(provider: String) {}
            override fun onProviderDisabled(provider: String) {}
        }

        val providers = listOf(
            LocationManager.GPS_PROVIDER,
            LocationManager.NETWORK_PROVIDER
        ).filter { runCatching { lm.isProviderEnabled(it) }.getOrDefault(false) }

        providers.forEach { provider ->
            runCatching {
                lm.requestLocationUpdates(
                    provider,
                    8000L,
                    12f,
                    listener,
                    Looper.getMainLooper()
                )
            }
        }

        awaitClose {
            runCatching { lm.removeUpdates(listener) }
        }
    }

    suspend fun reverseGeocode(context: Context, lat: Double, lng: Double): Pair<String, String> {
        val androidResult = withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext null
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val list = geocoder.getFromLocation(lat, lng, 1)
                val first = list?.firstOrNull() ?: return@withContext null
                formatAddressPair(first, lat, lng)
            } catch (_: Exception) {
                null
            }
        }
        if (androidResult != null) return androidResult

        val osmResult = withContext(Dispatchers.IO) {
            try {
                val url = URL("https://nominatim.openstreetmap.org/reverse?format=json&lat=$lat&lon=$lng&zoom=16")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "ImaChatAndroid/1.0")
                    connectTimeout = 5000
                    readTimeout = 5000
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val json = JSONObject(body)
                    val displayName = json.optString("display_name")
                    val name = json.optString("name").ifBlank {
                        displayName.split(",").firstOrNull()?.trim().orEmpty()
                    }
                    if (displayName.isNotBlank()) {
                        name.ifBlank { formatCoords(lat, lng) } to displayName.take(280)
                    } else null
                } else null
            } catch (_: Exception) {
                null
            }
        }
        return osmResult ?: ("Konum" to formatCoords(lat, lng))
    }

    suspend fun searchLocations(context: Context, query: String): List<LocationSearchResult> {
        val clean = query.trim()
        if (clean.length < 2) return emptyList()

        val osmResults = withContext(Dispatchers.IO) {
            try {
                val encoded = URLEncoder.encode(clean, "UTF-8")
                val url = URL("https://nominatim.openstreetmap.org/search?format=json&q=$encoded&limit=8&addressdetails=1")
                val conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("User-Agent", "ImaChatAndroid/1.0")
                    setRequestProperty("Accept-Language", Locale.getDefault().language)
                    connectTimeout = 6000
                    readTimeout = 6000
                }
                if (conn.responseCode in 200..299) {
                    val body = conn.inputStream.bufferedReader().use { it.readText() }
                    val arr = JSONArray(body)
                    buildList {
                        for (i in 0 until arr.length()) {
                            val obj = arr.getJSONObject(i)
                            val lat = obj.optString("lat").toDoubleOrNull() ?: continue
                            val lon = obj.optString("lon").toDoubleOrNull() ?: continue
                            val displayName = obj.optString("display_name")
                            val title = obj.optString("name")
                                .ifBlank { displayName.split(",").firstOrNull()?.trim().orEmpty() }
                                .ifBlank { clean }
                            add(
                                LocationSearchResult(
                                    title = title.take(120),
                                    address = displayName.ifBlank { formatCoords(lat, lng = lon) }.take(280),
                                    latitude = lat,
                                    longitude = lon
                                )
                            )
                        }
                    }
                } else {
                    emptyList()
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
        if (osmResults.isNotEmpty()) return osmResults

        return withContext(Dispatchers.IO) {
            try {
                if (!Geocoder.isPresent()) return@withContext emptyList()
                val geocoder = Geocoder(context, Locale.getDefault())
                @Suppress("DEPRECATION")
                val addresses = geocoder.getFromLocationName(clean, 8).orEmpty()
                addresses.map { addr ->
                    val pair = formatAddressPair(addr, addr.latitude, addr.longitude)
                    LocationSearchResult(
                        title = pair.first,
                        address = pair.second,
                        latitude = addr.latitude,
                        longitude = addr.longitude
                    )
                }
            } catch (_: Exception) {
                emptyList()
            }
        }
    }

    private fun formatAddressPair(addr: Address, lat: Double, lng: Double): Pair<String, String> {
        val title = addr.featureName
            ?.takeIf { it.isNotBlank() && it != addr.countryName }
            ?: addr.subLocality
            ?: addr.locality
            ?: addr.adminArea
            ?: "Konum"
        val parts = (0..addr.maxAddressLineIndex).mapNotNull { idx ->
            addr.getAddressLine(idx)?.takeIf { it.isNotBlank() }
        }
        val fullAddress = parts.joinToString(", ").ifBlank { formatCoords(lat, lng) }
        return title.take(120) to fullAddress.take(280)
    }

    fun formatCoords(lat: Double, lng: Double): String {
        return String.format(Locale.US, "%.5f, %.5f", lat, lng)
    }
}
