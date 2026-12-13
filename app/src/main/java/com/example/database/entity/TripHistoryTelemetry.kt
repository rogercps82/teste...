package com.example.database.entity

/**
 * Métricas de GPS capturadas ao finalizar um deslocamento.
 * Campos nulos indicam que a informação não estava disponível.
 */
data class TripHistoryTelemetry(
    val gpsDistanceKm: Double? = null,
    val gpsMaxSpeedKmh: Double? = null,
    val gpsMovingTimeMs: Long? = null,
    val gpsStoppedTimeMs: Long? = null,
    val odometerRecoveredDistanceKm: Double? = null,
    val gpsLastFixTimestampMs: Long? = null,
    val gpsLossDetectedAtMs: Long? = null,
    val hasUnmeasuredGpsGap: Boolean? = null,
    val distanceSource: String? = null,
    val performanceReportJson: String? = null
)
