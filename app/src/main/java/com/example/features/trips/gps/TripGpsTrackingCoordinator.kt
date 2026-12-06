package com.example.features.trips.gps

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationManager
import androidx.core.content.ContextCompat
import com.example.core.datastore.PreferencesManager
import com.example.database.entity.TripEntryEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class TripGpsTrackingCoordinator(
    private val context: Context,
    private val preferencesManager: PreferencesManager,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val nowProvider: () -> Long = { System.currentTimeMillis() },
    private val serviceStarter: (Context) -> Unit = { ctx -> TripGpsTrackingService.start(ctx) },
    private val serviceStopper: (Context) -> Unit = { ctx -> TripGpsTrackingService.stop(ctx) }
) {
    private val stateMutex = Mutex()
    private val _snapshot = MutableStateFlow(TripGpsLiveSnapshot())
    val snapshot: StateFlow<TripGpsLiveSnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var currentActiveTripId: Long? = null

    fun hasLocationPermission(): Boolean {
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

    fun isGpsProviderEnabled(): Boolean {
        val lm = context.getSystemService(Context.LOCATION_SERVICE) as? LocationManager ?: return false
        return runCatching { lm.isProviderEnabled(LocationManager.GPS_PROVIDER) }.getOrDefault(false)
    }

    fun onActiveTripChanged(activeTrip: TripEntryEntity?) {
        scope.launch {
            handleActiveTripChanged(activeTrip)
        }
    }

    suspend fun handleActiveTripChanged(activeTrip: TripEntryEntity?) {
        var jsonToSave: String? = null
        var shouldClearSnapshot = false
        var shouldStartService = false
        var shouldStopService = false

        stateMutex.withLock {
            if (activeTrip == null) {
                currentActiveTripId = null
                _snapshot.value = TripGpsLiveSnapshot(
                    tripId = null,
                    status = TripGpsSignalStatus.INACTIVE,
                    hasLocationPermission = hasLocationPermission(),
                    isGpsProviderEnabled = isGpsProviderEnabled()
                )
                shouldClearSnapshot = true
                shouldStopService = true
            } else {
                val hasPerm = hasLocationPermission()
                val gpsEnabled = isGpsProviderEnabled()
                if (currentActiveTripId != activeTrip.id || _snapshot.value.tripId != activeTrip.id) {
                    currentActiveTripId = activeTrip.id
                    val restored = TripGpsMetricsEngine.decodeSnapshotJson(
                        preferencesManager.readActiveTripGpsSnapshotJson()
                    )?.takeIf { it.tripId == activeTrip.id }

                    val initial = (restored ?: TripGpsLiveSnapshot(
                        tripId = activeTrip.id,
                        trackingStartedAtMs = nowProvider()
                    )).copy(
                        hasLocationPermission = hasPerm,
                        isGpsProviderEnabled = gpsEnabled
                    )
                    val resolved = initial.copy(status = initial.computeEffectiveStatus(nowProvider()))
                    _snapshot.value = resolved
                    jsonToSave = TripGpsMetricsEngine.encodeSnapshotJson(resolved)
                } else {
                    val updated = _snapshot.value.copy(
                        hasLocationPermission = hasPerm,
                        isGpsProviderEnabled = gpsEnabled
                    )
                    _snapshot.value = updated.copy(status = updated.computeEffectiveStatus(nowProvider()))
                }

                if (hasPerm && gpsEnabled) {
                    shouldStartService = true
                } else {
                    shouldStopService = true
                }
            }
        }

        if (shouldClearSnapshot) {
            preferencesManager.saveActiveTripGpsSnapshotJson(null)
        } else if (jsonToSave != null) {
            preferencesManager.saveActiveTripGpsSnapshotJson(jsonToSave)
        }

        if (shouldStartService) {
            runCatching { serviceStarter(context) }
        } else if (shouldStopService) {
            runCatching { serviceStopper(context) }
        }
    }

    fun refreshStatus() {
        scope.launch {
            refreshStatusSync()
        }
    }

    suspend fun refreshStatusSync() {
        var shouldStartService = false
        var shouldStopService = false
        stateMutex.withLock {
            val activeId = currentActiveTripId ?: return@withLock
            val hasPerm = hasLocationPermission()
            val gpsEnabled = isGpsProviderEnabled()
            val updated = _snapshot.value.copy(
                tripId = activeId,
                hasLocationPermission = hasPerm,
                isGpsProviderEnabled = gpsEnabled
            )
            _snapshot.value = updated.copy(status = updated.computeEffectiveStatus(nowProvider()))
            if (hasPerm && gpsEnabled) {
                shouldStartService = true
            } else {
                shouldStopService = true
            }
        }
        if (shouldStartService) {
            runCatching { serviceStarter(context) }
        } else if (shouldStopService) {
            runCatching { serviceStopper(context) }
        }
    }

    fun onLocationUpdate(location: Location) {
        scope.launch {
            onLocationUpdateSync(location)
        }
    }

    suspend fun onLocationUpdateSync(location: Location) {
        var encodedToSave: String? = null
        stateMutex.withLock {
            if (currentActiveTripId == null || _snapshot.value.tripId == null) return@withLock
            val fixTime = if (location.time > 0L) location.time else nowProvider()
            val updated = TripGpsMetricsEngine.processFix(
                current = _snapshot.value,
                latitude = location.latitude,
                longitude = location.longitude,
                accuracyMeters = if (location.hasAccuracy()) location.accuracy else null,
                reportedSpeedMps = if (location.hasSpeed()) location.speed else null,
                timestampMs = fixTime
            )
            if (updated != _snapshot.value) {
                _snapshot.value = updated
                encodedToSave = TripGpsMetricsEngine.encodeSnapshotJson(updated)
            }
        }
        if (encodedToSave != null) {
            preferencesManager.saveActiveTripGpsSnapshotJson(encodedToSave)
        }
    }

    fun onProviderStateChanged() {
        refreshStatus()
    }
}
