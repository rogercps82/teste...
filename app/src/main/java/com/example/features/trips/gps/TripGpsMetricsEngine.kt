package com.example.features.trips.gps

import org.json.JSONObject
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

enum class TripGpsSignalStatus {
    INACTIVE,
    PERMISSION_REQUIRED,
    GPS_DISABLED,
    SEARCHING,
    ACTIVE,
    SIGNAL_LOST
}

data class TripGpsRoutePoint(
    val latitude: Double,
    val longitude: Double,
    val timestampMs: Long,
    val hasGapBefore: Boolean = false
)

data class TripGpsLiveSnapshot(
    val tripId: Long? = null,
    val status: TripGpsSignalStatus = TripGpsSignalStatus.INACTIVE,
    val hasLocationPermission: Boolean = true,
    val isGpsProviderEnabled: Boolean = true,
    val currentSpeedKmh: Double? = null,
    val distanceKm: Double = 0.0,
    val maxSpeedKmh: Double? = null,
    val movingTimeMs: Long = 0L,
    val stoppedTimeMs: Long = 0L,
    val lastLatitude: Double? = null,
    val lastLongitude: Double? = null,
    val lastAnchorLatitude: Double? = null,
    val lastAnchorLongitude: Double? = null,
    val lastFixTimestampMs: Long? = null,
    val trackingStartedAtMs: Long? = null,
    val distanceStartedAtMs: Long? = null,
    val hasUnmeasuredGpsGap: Boolean = false,
    val hasPendingRouteGap: Boolean = false,
    val gpsLossDetectedAtMs: Long? = null,
    val routePoints: List<TripGpsRoutePoint> = emptyList()
) {
    fun computeEffectiveStatus(nowMillis: Long): TripGpsSignalStatus {
        if (tripId == null) return TripGpsSignalStatus.INACTIVE
        if (!hasLocationPermission) return TripGpsSignalStatus.PERMISSION_REQUIRED
        if (!isGpsProviderEnabled) return TripGpsSignalStatus.GPS_DISABLED
        val lastFix = lastFixTimestampMs ?: return TripGpsSignalStatus.SEARCHING
        return if ((nowMillis - lastFix) > TripGpsMetricsEngine.SIGNAL_LOSS_TIMEOUT_MS) {
            TripGpsSignalStatus.SIGNAL_LOST
        } else {
            TripGpsSignalStatus.ACTIVE
        }
    }

    fun computeEffectiveMovingTimeMs(nowMillis: Long): Long {
        if (tripId == null) return 0L
        val lastFix = lastFixTimestampMs ?: return movingTimeMs
        val delta = (nowMillis - lastFix).coerceAtLeast(0L)
        if (computeEffectiveStatus(nowMillis) != TripGpsSignalStatus.ACTIVE) return movingTimeMs
        val isCurrentlyMoving = (currentSpeedKmh ?: 0.0) >= TripGpsMetricsEngine.MIN_MOVING_SPEED_KMH
        return if (isCurrentlyMoving && delta <= TripGpsMetricsEngine.SIGNAL_LOSS_TIMEOUT_MS) {
            movingTimeMs + delta
        } else {
            movingTimeMs
        }
    }

    fun computeEffectiveStoppedTimeMs(nowMillis: Long): Long {
        if (tripId == null) return 0L
        val lastFix = lastFixTimestampMs ?: return stoppedTimeMs
        val delta = (nowMillis - lastFix).coerceAtLeast(0L)
        if (computeEffectiveStatus(nowMillis) != TripGpsSignalStatus.ACTIVE) return stoppedTimeMs
        val isCurrentlyMoving = (currentSpeedKmh ?: 0.0) >= TripGpsMetricsEngine.MIN_MOVING_SPEED_KMH
        return if (!isCurrentlyMoving && delta <= TripGpsMetricsEngine.SIGNAL_LOSS_TIMEOUT_MS) {
            stoppedTimeMs + delta
        } else {
            stoppedTimeMs
        }
    }

    fun computeEffectiveSpeedKmh(nowMillis: Long): Double? {
        return when (computeEffectiveStatus(nowMillis)) {
            TripGpsSignalStatus.ACTIVE -> currentSpeedKmh?.takeIf { it.isFinite() && it >= 0.0 }
            else -> null
        }
    }

    fun computeAverageSpeedKmh(totalElapsedMs: Long): Double? {
        if (tripId == null || !distanceKm.isFinite() || distanceKm < 0.01) return null
        if (totalElapsedMs < 5_000L) return null
        val hours = totalElapsedMs / 3_600_000.0
        if (hours <= 0.0) return null
        return (distanceKm / hours).coerceIn(0.0, TripGpsMetricsEngine.MAX_VALID_SPEED_KMH)
    }
}

object TripGpsMetricsEngine {
    const val MAX_ACCEPTED_ACCURACY_METERS = 45f
    const val MIN_SEGMENT_DISTANCE_METERS = 8.0
    const val MIN_MOVING_SPEED_KMH = 3.0
    const val MAX_VALID_SPEED_KMH = 260.0
    const val SIGNAL_LOSS_TIMEOUT_MS = 15_000L
    const val MAX_ROUTE_POINTS = 500
    const val MIN_ROUTE_POINT_DISTANCE_METERS = 4.0
    const val MIN_ROUTE_POINT_INTERVAL_MS = 5_000L
    const val MAX_ROUTE_SEGMENT_GAP_MS = SIGNAL_LOSS_TIMEOUT_MS
    private const val EARTH_RADIUS_METERS = 6_371_000.0

    fun processFix(
        current: TripGpsLiveSnapshot,
        latitude: Double,
        longitude: Double,
        accuracyMeters: Float?,
        reportedSpeedMps: Float?,
        timestampMs: Long
    ): TripGpsLiveSnapshot {
        if (current.tripId == null) return current
        if (!latitude.isFinite() || !longitude.isFinite()) return current
        if (latitude !in -90.0..90.0 || longitude !in -180.0..180.0) return current
        if (accuracyMeters != null && (!accuracyMeters.isFinite() || accuracyMeters < 0f || accuracyMeters > MAX_ACCEPTED_ACCURACY_METERS)) {
            return current
        }

        val lastFixTs = current.lastFixTimestampMs
        if (lastFixTs != null && timestampMs <= lastFixTs) {
            return current
        }

        val validReportedSpeedKmh = reportedSpeedMps
            ?.takeIf { it.isFinite() && it >= 0f }
            ?.let { it * 3.6 }
        if (validReportedSpeedKmh != null && validReportedSpeedKmh > MAX_VALID_SPEED_KMH) {
            return current
        }

        if (lastFixTs == null || current.lastLatitude == null || current.lastLongitude == null) {
            val initialSpeed = validReportedSpeedKmh?.takeIf { it >= MIN_MOVING_SPEED_KMH } ?: 0.0
            val initialMax = if (initialSpeed > 0.0) initialSpeed else (current.maxSpeedKmh ?: 0.0)
            return current.copy(
                status = TripGpsSignalStatus.ACTIVE,
                hasLocationPermission = true,
                isGpsProviderEnabled = true,
                currentSpeedKmh = initialSpeed,
                maxSpeedKmh = initialMax,
                lastLatitude = latitude,
                lastLongitude = longitude,
                lastAnchorLatitude = latitude,
                lastAnchorLongitude = longitude,
                lastFixTimestampMs = timestampMs,
                routePoints = appendBoundedRoutePoint(
                    current.routePoints,
                    TripGpsRoutePoint(latitude, longitude, timestampMs)
                ),
                trackingStartedAtMs = current.trackingStartedAtMs ?: timestampMs,
                distanceStartedAtMs = current.distanceStartedAtMs ?: timestampMs
            )
        }

        val deltaMs = (timestampMs - lastFixTs).coerceAtLeast(1L)
        val stepDistMeters = haversineMeters(
            lat1 = current.lastLatitude,
            lon1 = current.lastLongitude,
            lat2 = latitude,
            lon2 = longitude
        )
        val segmentSpeedKmh = (stepDistMeters / (deltaMs / 1000.0)) * 3.6
        if (segmentSpeedKmh > MAX_VALID_SPEED_KMH && deltaMs < 30_000L) {
            // Rejeita salto irreal / teleporte de GPS
            return current
        }

        val anchorLat = current.lastAnchorLatitude ?: current.lastLatitude
        val anchorLon = current.lastAnchorLongitude ?: current.lastLongitude
        val anchorDistMeters = haversineMeters(
            lat1 = anchorLat,
            lon1 = anchorLon,
            lat2 = latitude,
            lon2 = longitude
        )

        val anchorExceeded = anchorDistMeters >= MIN_SEGMENT_DISTANCE_METERS
        val speedIndicatesMovement = (validReportedSpeedKmh != null &&
            validReportedSpeedKmh >= MIN_MOVING_SPEED_KMH &&
            anchorDistMeters >= 2.0) ||
            (validReportedSpeedKmh == null && anchorExceeded && segmentSpeedKmh >= MIN_MOVING_SPEED_KMH)

        val isMoving = anchorExceeded || speedIndicatesMovement

        val addedDistanceKm = if (anchorExceeded && segmentSpeedKmh <= MAX_VALID_SPEED_KMH) {
            anchorDistMeters / 1000.0
        } else {
            0.0
        }
        val nextAnchorLat = if (anchorExceeded) latitude else anchorLat
        val nextAnchorLon = if (anchorExceeded) longitude else anchorLon

        val nextMovingMs: Long
        val nextStoppedMs: Long
        if (deltaMs <= SIGNAL_LOSS_TIMEOUT_MS) {
            if (isMoving) {
                nextMovingMs = current.movingTimeMs + deltaMs
                nextStoppedMs = current.stoppedTimeMs
            } else {
                nextMovingMs = current.movingTimeMs
                nextStoppedMs = current.stoppedTimeMs + deltaMs
            }
        } else {
            // Intervalo longo sem sinal GPS válido não deve ser contabilizado como parada confirmada
            nextMovingMs = current.movingTimeMs
            nextStoppedMs = current.stoppedTimeMs
        }

        val resolvedSpeedKmh = if (isMoving) {
            (validReportedSpeedKmh ?: segmentSpeedKmh).coerceIn(0.0, MAX_VALID_SPEED_KMH)
        } else {
            0.0
        }
        val nextMaxSpeed = maxOf(current.maxSpeedKmh ?: 0.0, resolvedSpeedKmh)
        val lastRoutePoint = current.routePoints.lastOrNull()
        val routePointDistanceMeters = lastRoutePoint?.let {
            haversineMeters(it.latitude, it.longitude, latitude, longitude)
        } ?: Double.POSITIVE_INFINITY
        // A trilha é amostrada separadamente do cálculo de distância:
        // registra curvas com mais detalhe sem alterar o filtro de odometria GPS.
        val shouldAppendRoutePoint = lastRoutePoint == null ||
            routePointDistanceMeters >= MIN_ROUTE_POINT_DISTANCE_METERS ||
            (
                timestampMs - lastRoutePoint.timestampMs >= MIN_ROUTE_POINT_INTERVAL_MS &&
                    routePointDistanceMeters >= 2.0 &&
                    isMoving
            )
        val pendingRouteGap = current.hasPendingRouteGap || deltaMs > SIGNAL_LOSS_TIMEOUT_MS
        val nextRoutePoints = if (shouldAppendRoutePoint) {
            appendBoundedRoutePoint(
                current.routePoints,
                TripGpsRoutePoint(
                    latitude = latitude,
                    longitude = longitude,
                    timestampMs = timestampMs,
                    hasGapBefore = pendingRouteGap
                )
            )
        } else {
            current.routePoints
        }

        return current.copy(
            status = TripGpsSignalStatus.ACTIVE,
            hasLocationPermission = true,
            isGpsProviderEnabled = true,
            currentSpeedKmh = resolvedSpeedKmh,
            distanceKm = current.distanceKm + addedDistanceKm,
            maxSpeedKmh = nextMaxSpeed,
            movingTimeMs = nextMovingMs,
            stoppedTimeMs = nextStoppedMs,
            lastLatitude = latitude,
            lastLongitude = longitude,
            lastAnchorLatitude = nextAnchorLat,
            lastAnchorLongitude = nextAnchorLon,
            lastFixTimestampMs = timestampMs,
            routePoints = nextRoutePoints,
            hasUnmeasuredGpsGap = current.hasUnmeasuredGpsGap || deltaMs > SIGNAL_LOSS_TIMEOUT_MS,
            hasPendingRouteGap = if (shouldAppendRoutePoint) false else pendingRouteGap,
            gpsLossDetectedAtMs = current.gpsLossDetectedAtMs
                ?: lastFixTs.takeIf { deltaMs > SIGNAL_LOSS_TIMEOUT_MS }?.plus(SIGNAL_LOSS_TIMEOUT_MS)
        )
    }

    private fun appendBoundedRoutePoint(
        existing: List<TripGpsRoutePoint>,
        point: TripGpsRoutePoint
    ): List<TripGpsRoutePoint> = sampleRoutePoints(existing + point, MAX_ROUTE_POINTS)

    private fun sampleRoutePoints(
        points: List<TripGpsRoutePoint>,
        limit: Int
    ): List<TripGpsRoutePoint> {
        if (points.size <= limit) return points
        if (limit < 2) return points.takeLast(limit)
        val lastIndex = points.lastIndex
        var previousSourceIndex = -1
        return (0 until limit).map { sampleIndex ->
            val sourceIndex = (sampleIndex.toDouble() * lastIndex / (limit - 1)).toInt()
            val gapBefore = if (previousSourceIndex < 0) {
                points[sourceIndex].hasGapBefore
            } else {
                (previousSourceIndex + 1..sourceIndex).any { points[it].hasGapBefore }
            }
            previousSourceIndex = sourceIndex
            points[sourceIndex].copy(hasGapBefore = gapBefore)
        }
    }

    fun haversineMeters(
        lat1: Double,
        lon1: Double,
        lat2: Double,
        lon2: Double
    ): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val rLat1 = Math.toRadians(lat1)
        val rLat2 = Math.toRadians(lat2)
        val a = sin(dLat / 2.0).pow(2.0) +
            cos(rLat1) * cos(rLat2) * sin(dLon / 2.0).pow(2.0)
        val c = 2.0 * asin(sqrt(a.coerceIn(0.0, 1.0)))
        return EARTH_RADIUS_METERS * c
    }

    fun encodeSnapshotJson(snapshot: TripGpsLiveSnapshot): String {
        val obj = JSONObject()
        snapshot.tripId?.let { obj.put("tripId", it) }
        obj.put("distanceKm", snapshot.distanceKm)
        snapshot.maxSpeedKmh?.let { obj.put("maxSpeedKmh", it) }
        obj.put("movingTimeMs", snapshot.movingTimeMs)
        obj.put("stoppedTimeMs", snapshot.stoppedTimeMs)
        snapshot.lastLatitude?.let { obj.put("lastLatitude", it) }
        snapshot.lastLongitude?.let { obj.put("lastLongitude", it) }
        snapshot.lastAnchorLatitude?.let { obj.put("lastAnchorLatitude", it) }
        snapshot.lastAnchorLongitude?.let { obj.put("lastAnchorLongitude", it) }
        snapshot.lastFixTimestampMs?.let { obj.put("lastFixTimestampMs", it) }
        snapshot.trackingStartedAtMs?.let { obj.put("trackingStartedAtMs", it) }
        snapshot.distanceStartedAtMs?.let { obj.put("distanceStartedAtMs", it) }
        obj.put("hasUnmeasuredGpsGap", snapshot.hasUnmeasuredGpsGap)
        obj.put("hasPendingRouteGap", snapshot.hasPendingRouteGap)
        val routeArray = org.json.JSONArray()
        sampleRoutePoints(snapshot.routePoints, MAX_ROUTE_POINTS).forEach { point ->
            routeArray.put(JSONObject().apply {
                put("lat", point.latitude)
                put("lon", point.longitude)
                put("ts", point.timestampMs)
                put("gapBefore", point.hasGapBefore)
            })
        }
        obj.put("routePoints", routeArray)
        snapshot.gpsLossDetectedAtMs?.let { obj.put("gpsLossDetectedAtMs", it) }
        return obj.toString()
    }

    fun decodeSnapshotJson(raw: String?): TripGpsLiveSnapshot? {
        if (raw.isNullOrBlank()) return null
        return try {
            val obj = JSONObject(raw)
            if (!obj.has("tripId")) return null
            val tripId = obj.getLong("tripId")
            TripGpsLiveSnapshot(
                tripId = tripId,
                status = TripGpsSignalStatus.SEARCHING,
                distanceKm = obj.optDouble("distanceKm", 0.0).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0,
                maxSpeedKmh = if (obj.has("maxSpeedKmh")) obj.optDouble("maxSpeedKmh").takeIf { it.isFinite() && it >= 0.0 } else null,
                movingTimeMs = obj.optLong("movingTimeMs", 0L).coerceAtLeast(0L),
                stoppedTimeMs = obj.optLong("stoppedTimeMs", 0L).coerceAtLeast(0L),
                lastLatitude = if (obj.has("lastLatitude")) obj.optDouble("lastLatitude").takeIf { it.isFinite() } else null,
                lastLongitude = if (obj.has("lastLongitude")) obj.optDouble("lastLongitude").takeIf { it.isFinite() } else null,
                lastAnchorLatitude = if (obj.has("lastAnchorLatitude")) obj.optDouble("lastAnchorLatitude").takeIf { it.isFinite() } else null,
                lastAnchorLongitude = if (obj.has("lastAnchorLongitude")) obj.optDouble("lastAnchorLongitude").takeIf { it.isFinite() } else null,
                lastFixTimestampMs = if (obj.has("lastFixTimestampMs")) obj.optLong("lastFixTimestampMs") else null,
                trackingStartedAtMs = if (obj.has("trackingStartedAtMs")) obj.optLong("trackingStartedAtMs") else null,
                distanceStartedAtMs = if (obj.has("distanceStartedAtMs")) obj.optLong("distanceStartedAtMs") else null,
                hasUnmeasuredGpsGap = obj.optBoolean("hasUnmeasuredGpsGap", false),
                hasPendingRouteGap = obj.optBoolean("hasPendingRouteGap", false),
                gpsLossDetectedAtMs = if (obj.has("gpsLossDetectedAtMs")) obj.optLong("gpsLossDetectedAtMs") else null,
                routePoints = obj.optJSONArray("routePoints")?.let { array ->
                    (0 until array.length()).mapNotNull { index ->
                        val point = array.optJSONObject(index) ?: return@mapNotNull null
                        val lat = point.optDouble("lat", Double.NaN)
                        val lon = point.optDouble("lon", Double.NaN)
                        val ts = point.optLong("ts", -1L)
                        if (lat.isFinite() && lat in -90.0..90.0 && lon.isFinite() && lon in -180.0..180.0 && ts > 0L) {
                            TripGpsRoutePoint(lat, lon, ts, point.optBoolean("gapBefore", false))
                        } else null
                    }.let { sampleRoutePoints(it, MAX_ROUTE_POINTS) }
                } ?: emptyList()
            )
        } catch (_: Exception) {
            null
        }
    }
}
