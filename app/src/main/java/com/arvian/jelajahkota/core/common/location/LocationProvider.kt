package com.arvian.jelajahkota.core.common.location

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Address
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import android.os.Build
import android.os.CancellationSignal
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import com.arvian.jelajahkota.core.domain.model.Place
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Locale

data class UserCoordinates(
    val latitude: Double,
    val longitude: Double
)

/**
 * Privacy-friendly, optional coarse location provider using Android framework [LocationManager]
 * and built-in [Geocoder] for on-device city name resolution (zero external API keys, never
 * transmits user coordinates to JelajahKota servers).
 * Never requests permissions automatically; callers trigger [refreshLocation] only after explicit
 * user consent (Just-in-Time in Settings or "Terdekat" sort).
 */
interface LocationProvider {
    val userLocation: StateFlow<UserCoordinates?>
    val detectedCityName: StateFlow<String?>
    fun hasLocationPermission(): Boolean
    fun isDeviceLocationEnabled(): Boolean
    fun refreshLocation()
    fun clearLocation()
}

class NoOpLocationProvider(
    private val initialLocation: UserCoordinates? = null,
    private val initialCityName: String? = null,
    private val deviceLocationEnabled: Boolean = true
) : LocationProvider {
    private val _userLocation = MutableStateFlow(initialLocation)
    override val userLocation: StateFlow<UserCoordinates?> = _userLocation.asStateFlow()

    private val _detectedCityName = MutableStateFlow(initialCityName)
    override val detectedCityName: StateFlow<String?> = _detectedCityName.asStateFlow()

    override fun hasLocationPermission(): Boolean = initialLocation != null || initialCityName != null
    override fun isDeviceLocationEnabled(): Boolean = deviceLocationEnabled
    override fun refreshLocation() {
        _userLocation.value = initialLocation
        _detectedCityName.value = initialCityName
    }
    override fun clearLocation() {
        _userLocation.value = null
        _detectedCityName.value = null
    }
}

class AndroidLocationProvider(
    context: Context
) : LocationProvider {

    private val appContext = context.applicationContext
    private val geocodeScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _userLocation = MutableStateFlow<UserCoordinates?>(null)
    override val userLocation: StateFlow<UserCoordinates?> = _userLocation.asStateFlow()

    private val _detectedCityName = MutableStateFlow<String?>(null)
    override val detectedCityName: StateFlow<String?> = _detectedCityName.asStateFlow()

    @Volatile
    private var lastGeocodedCoords: UserCoordinates? = null

    override fun hasLocationPermission(): Boolean {
        val coarse = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        val fine = ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED
        return coarse || fine
    }

    override fun isDeviceLocationEnabled(): Boolean {
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching { LocationManagerCompat.isLocationEnabled(manager) }.getOrDefault(false)
    }

    @SuppressLint("MissingPermission")
    override fun refreshLocation() {
        if (!hasLocationPermission()) {
            clearLocation()
            return
        }
        val manager = appContext.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return

        val candidateProviders = listOf(
            LocationManager.NETWORK_PROVIDER,
            LocationManager.GPS_PROVIDER,
            LocationManager.PASSIVE_PROVIDER
        )

        var bestLastKnown: Location? = null
        for (provider in candidateProviders) {
            val loc = runCatching {
                if (manager.isProviderEnabled(provider)) manager.getLastKnownLocation(provider) else null
            }.getOrNull()
            if (loc != null && (bestLastKnown == null || loc.time > bestLastKnown.time)) {
                bestLastKnown = loc
            }
        }
        if (bestLastKnown != null) {
            onCoordinatesResolved(UserCoordinates(bestLastKnown.latitude, bestLastKnown.longitude))
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val activeProvider = candidateProviders.firstOrNull { provider ->
                runCatching { manager.isProviderEnabled(provider) }.getOrDefault(false)
            } ?: return

            runCatching {
                manager.getCurrentLocation(
                    activeProvider,
                    CancellationSignal(),
                    appContext.mainExecutor
                ) { fresh ->
                    if (fresh != null) {
                        onCoordinatesResolved(UserCoordinates(fresh.latitude, fresh.longitude))
                    }
                }
            }
        }
    }

    override fun clearLocation() {
        _userLocation.value = null
        _detectedCityName.value = null
        lastGeocodedCoords = null
    }

    private fun onCoordinatesResolved(coords: UserCoordinates) {
        _userLocation.value = coords
        val previous = lastGeocodedCoords
        val movedSignificantly = previous == null ||
            Place.haversineKm(previous.latitude, previous.longitude, coords.latitude, coords.longitude) >= 0.5
        if (movedSignificantly || _detectedCityName.value.isNullOrBlank()) {
            lastGeocodedCoords = coords
            resolveCityNameAsync(coords)
        }
    }

    private fun resolveCityNameAsync(coords: UserCoordinates) {
        if (!Geocoder.isPresent()) {
            _detectedCityName.value = fallbackNearestKnownCity(coords)
            return
        }

        val geocoder = Geocoder(appContext, Locale.forLanguageTag("id-ID"))
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            runCatching {
                geocoder.getFromLocation(coords.latitude, coords.longitude, 1) { addresses ->
                    val resolved = addresses.firstOrNull()?.let(::extractCityLabel)
                        ?: fallbackNearestKnownCity(coords)
                    if (_userLocation.value != null) {
                        _detectedCityName.value = resolved
                    }
                }
            }.onFailure {
                if (_userLocation.value != null) {
                    _detectedCityName.value = fallbackNearestKnownCity(coords)
                }
            }
        } else {
            geocodeScope.launch {
                val resolved = runCatching {
                    @Suppress("DEPRECATION")
                    geocoder.getFromLocation(coords.latitude, coords.longitude, 1)
                        ?.firstOrNull()
                        ?.let(::extractCityLabel)
                }.getOrNull() ?: fallbackNearestKnownCity(coords)
                if (_userLocation.value != null) {
                    _detectedCityName.value = resolved
                }
            }
        }
    }

    private fun extractCityLabel(address: Address): String? {
        val raw = listOf(
            address.subAdminArea,
            address.locality,
            address.adminArea
        ).firstOrNull { !it.isNullOrBlank() }?.trim() ?: return null

        return raw
            .replace(Regex("^Kabupaten\\s+", RegexOption.IGNORE_CASE), "Kab. ")
            .replace(Regex("\\s+Regency$", RegexOption.IGNORE_CASE), "")
            .replace(Regex("\\s+City$", RegexOption.IGNORE_CASE), "")
            .trim()
            .takeIf { it.isNotBlank() }
    }

    companion object {
        private data class KnownCityCenter(val name: String, val lat: Double, val lng: Double)

        private val knownCityCenters = listOf(
            KnownCityCenter("Kota Malang", -7.9839, 112.6214),
            KnownCityCenter("Kota Batu", -7.8712, 112.5269),
            KnownCityCenter("Kab. Malang", -8.1333, 112.5667),
            KnownCityCenter("Surabaya", -7.2575, 112.7521),
            KnownCityCenter("Yogyakarta", -7.7956, 110.3695),
            KnownCityCenter("Semarang", -6.9667, 110.4167),
            KnownCityCenter("Solo", -7.5755, 110.8243),
            KnownCityCenter("Bandung", -6.9175, 107.6191),
            KnownCityCenter("Jakarta", -6.2088, 106.8456),
            KnownCityCenter("Denpasar", -8.6705, 115.2126)
        )

        internal fun fallbackNearestKnownCity(coords: UserCoordinates): String? {
            val nearest = knownCityCenters
                .map { city -> city to Place.haversineKm(coords.latitude, coords.longitude, city.lat, city.lng) }
                .minByOrNull { it.second }
                ?: return null
            return if (nearest.second <= 35.0) nearest.first.name else null
        }
    }
}
