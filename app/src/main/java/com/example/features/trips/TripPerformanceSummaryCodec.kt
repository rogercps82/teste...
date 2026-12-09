package com.example.features.trips

import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.zip.GZIPInputStream
import java.util.zip.GZIPOutputStream

/**
 * Serializa o relatório completo no próprio registro da viagem.
 * O JSON é versionado para permitir evolução sem invalidar relatórios antigos.
 */
object TripPerformanceSummaryCodec {
    private const val VERSION = 1

    fun encode(summary: CompletedTripPerformanceSummary): String {
        val json = JSONObject().apply {
        put("version", VERSION)
        put("tripId", summary.tripId)
        put("origin", summary.origin)
        put("destination", summary.destination)
        put("purpose", summary.purpose)
        put("startTimestamp", summary.startTimestamp)
        put("endTimestamp", summary.endTimestamp)
        put("startOdometerKm", summary.startOdometerKm)
        put("endOdometerKm", summary.endOdometerKm)
        put("odometerDistanceKm", summary.odometerDistanceKm)
        putNullable("gpsDistanceKm", summary.gpsDistanceKm)
        putNullable("gpsLastFixTimestampMs", summary.gpsLastFixTimestampMs)
        putNullable("gpsLossDetectedAtMs", summary.gpsLossDetectedAtMs)
        putNullable("hasUnmeasuredGpsGap", summary.hasUnmeasuredGpsGap)
        putNullable("distanceSource", summary.distanceSource)
        put("ratePerKm", summary.ratePerKm)
        putNullable("estimatedReimbursement", summary.estimatedReimbursement)
        put("notes", summary.notes)
        put("totalDurationMs", summary.totalDurationMs)
        putNullable("movingTimeMs", summary.movingTimeMs)
        putNullable("stoppedTimeMs", summary.stoppedTimeMs)
        putNullable("avgSpeedKmh", summary.avgSpeedKmh)
        putNullable("maxSpeedKmh", summary.maxSpeedKmh)
        putNullable("avgConsumptionKmL", summary.avgConsumptionKmL)
        putNullable("avgInstantConsumptionKmL", summary.avgInstantConsumptionKmL)
        putNullable("bestInstantConsumptionKmL", summary.bestInstantConsumptionKmL)
        putNullable("avgEngineLoadPct", summary.avgEngineLoadPct)
        putNullable("maxEngineLoadPct", summary.maxEngineLoadPct)
        putNullable("minEngineLoadPct", summary.minEngineLoadPct)
        put("engineLoadChangesCount", summary.engineLoadChangesCount)
        put("engineLoadDistribution", JSONObject().apply {
            put("lightPct", summary.engineLoadDistribution.lightPct)
            put("moderatePct", summary.engineLoadDistribution.moderatePct)
            put("highPct", summary.engineLoadDistribution.highPct)
        })
        putNullable("avgRpm", summary.avgRpm)
        putNullable("maxRpm", summary.maxRpm?.toDouble())
        put("rpmDistribution", JSONObject().apply {
            put("ecoPct", summary.rpmDistribution.ecoPct)
            put("cruisePct", summary.rpmDistribution.cruisePct)
            put("sportPct", summary.rpmDistribution.sportPct)
        })
        putNullable("maxCoolantTempC", summary.maxCoolantTempC)
        putNullable("avgCoolantTempC", summary.avgCoolantTempC)
        put("tankCapacityLiters", summary.tankCapacityLiters)
        putNullable("estimatedFuelLiters", summary.estimatedFuelLiters)
        putNullable("fuelBlocksLit", summary.fuelBlocksLit)
        putNullable("estimatedAutonomyKm", summary.estimatedAutonomyKm)
        putNullable("activeFuelLabel", summary.activeFuelLabel)
        putNullable("avgBatteryVoltageV", summary.avgBatteryVoltageV)
        putNullable("minBatteryVoltageV", summary.minBatteryVoltageV)
        putNullable("maxBatteryVoltageV", summary.maxBatteryVoltageV)
        put("scoreBreakdown", JSONObject().apply {
            putNullable("overallScore", summary.scoreBreakdown.overallScore)
            put("ratingLabel", summary.scoreBreakdown.ratingLabel)
            put("dimensions", JSONArray().apply {
                summary.scoreBreakdown.dimensions.forEach { dimension ->
                    put(JSONObject().apply {
                        put("key", dimension.key)
                        put("label", dimension.label)
                        put("score", dimension.score)
                        put("caption", dimension.caption)
                    })
                }
            })
        })
        put("samples", JSONArray().apply {
            summary.samples.forEach { sample ->
                put(JSONObject().apply {
                    put("timestampMs", sample.timestampMs)
                    put("elapsedSec", sample.elapsedSec)
                    putNullable("speedKmh", sample.speedKmh)
                    putNullable("rpm", sample.rpm?.toDouble())
                    putNullable("engineLoadPct", sample.engineLoadPct)
                    putNullable("coolantTempC", sample.coolantTempC)
                    putNullable("instantConsumptionKmL", sample.instantConsumptionKmL)
                    putNullable("batteryVoltageV", sample.batteryVoltageV)
                })
            }
        })
        put("usedObdTelemetry", summary.usedObdTelemetry)
        put("usedGpsTelemetry", summary.usedGpsTelemetry)
        put("vehicleDisplayName", summary.vehicleDisplayName)
        }.toString()
        val compressed = ByteArrayOutputStream().use { output ->
            GZIPOutputStream(output).use { gzip ->
                gzip.write(json.toByteArray(StandardCharsets.UTF_8))
            }
            output.toByteArray()
        }
        return "gzip1:" + Base64.getEncoder().encodeToString(compressed)
    }

    fun decode(raw: String?): CompletedTripPerformanceSummary? {
        if (raw.isNullOrBlank()) return null
        return runCatching {
        val jsonText = if (raw.startsWith("gzip1:")) {
            val compressed = Base64.getDecoder().decode(raw.removePrefix("gzip1:"))
            GZIPInputStream(ByteArrayInputStream(compressed)).bufferedReader(StandardCharsets.UTF_8).use { it.readText() }
        } else {
            raw
        }
        val json = JSONObject(jsonText)
        if (json.optInt("version", 0) !in 1..VERSION) return@runCatching null
        val load = json.optJSONObject("engineLoadDistribution") ?: JSONObject()
        val rpm = json.optJSONObject("rpmDistribution") ?: JSONObject()
        val score = json.optJSONObject("scoreBreakdown") ?: JSONObject()
        val dimensions = score.optJSONArray("dimensions") ?: JSONArray()
        val samplesJson = json.optJSONArray("samples") ?: JSONArray()
        val samples = (0 until samplesJson.length()).mapNotNull { index ->
            val item = samplesJson.optJSONObject(index) ?: return@mapNotNull null
            TripTelemetrySample(
                timestampMs = item.optLong("timestampMs"),
                elapsedSec = item.optInt("elapsedSec"),
                speedKmh = item.doubleOrNull("speedKmh"),
                rpm = item.doubleOrNull("rpm")?.toFloat(),
                engineLoadPct = item.doubleOrNull("engineLoadPct"),
                coolantTempC = item.intOrNull("coolantTempC"),
                instantConsumptionKmL = item.doubleOrNull("instantConsumptionKmL"),
                batteryVoltageV = item.doubleOrNull("batteryVoltageV")
            )
        }
        CompletedTripPerformanceSummary(
            tripId = json.optLong("tripId"),
            origin = json.optString("origin"),
            destination = json.optString("destination"),
            purpose = json.optString("purpose", "PESSOAL"),
            startTimestamp = json.optLong("startTimestamp"),
            endTimestamp = json.optLong("endTimestamp"),
            startOdometerKm = json.optDouble("startOdometerKm"),
            endOdometerKm = json.optDouble("endOdometerKm"),
            odometerDistanceKm = json.optDouble("odometerDistanceKm"),
            gpsDistanceKm = json.doubleOrNull("gpsDistanceKm"),
            gpsLastFixTimestampMs = json.longOrNull("gpsLastFixTimestampMs"),
            gpsLossDetectedAtMs = json.longOrNull("gpsLossDetectedAtMs"),
            hasUnmeasuredGpsGap = if (json.has("hasUnmeasuredGpsGap") && !json.isNull("hasUnmeasuredGpsGap")) json.optBoolean("hasUnmeasuredGpsGap") else null,
            distanceSource = json.optString("distanceSource").takeIf { it.isNotBlank() },
            ratePerKm = json.optDouble("ratePerKm", 0.99),
            estimatedReimbursement = json.doubleOrNull("estimatedReimbursement"),
            notes = json.optString("notes"),
            totalDurationMs = json.optLong("totalDurationMs"),
            movingTimeMs = json.longOrNull("movingTimeMs"),
            stoppedTimeMs = json.longOrNull("stoppedTimeMs"),
            avgSpeedKmh = json.doubleOrNull("avgSpeedKmh"),
            maxSpeedKmh = json.doubleOrNull("maxSpeedKmh"),
            avgConsumptionKmL = json.doubleOrNull("avgConsumptionKmL"),
            avgInstantConsumptionKmL = json.doubleOrNull("avgInstantConsumptionKmL"),
            bestInstantConsumptionKmL = json.doubleOrNull("bestInstantConsumptionKmL"),
            avgEngineLoadPct = json.doubleOrNull("avgEngineLoadPct"),
            maxEngineLoadPct = json.doubleOrNull("maxEngineLoadPct"),
            minEngineLoadPct = json.doubleOrNull("minEngineLoadPct"),
            engineLoadChangesCount = json.optInt("engineLoadChangesCount"),
            engineLoadDistribution = EngineLoadDistribution(
                lightPct = load.optDouble("lightPct"),
                moderatePct = load.optDouble("moderatePct"),
                highPct = load.optDouble("highPct")
            ),
            avgRpm = json.doubleOrNull("avgRpm"),
            maxRpm = json.doubleOrNull("maxRpm")?.toFloat(),
            rpmDistribution = RpmBandDistribution(
                ecoPct = rpm.optDouble("ecoPct"),
                cruisePct = rpm.optDouble("cruisePct"),
                sportPct = rpm.optDouble("sportPct")
            ),
            maxCoolantTempC = json.intOrNull("maxCoolantTempC"),
            avgCoolantTempC = json.doubleOrNull("avgCoolantTempC"),
            tankCapacityLiters = json.optDouble("tankCapacityLiters", 45.0),
            estimatedFuelLiters = json.doubleOrNull("estimatedFuelLiters"),
            fuelBlocksLit = json.intOrNull("fuelBlocksLit"),
            estimatedAutonomyKm = json.doubleOrNull("estimatedAutonomyKm"),
            activeFuelLabel = json.optString("activeFuelLabel").takeIf { it.isNotBlank() },
            avgBatteryVoltageV = json.doubleOrNull("avgBatteryVoltageV"),
            minBatteryVoltageV = json.doubleOrNull("minBatteryVoltageV"),
            maxBatteryVoltageV = json.doubleOrNull("maxBatteryVoltageV"),
            scoreBreakdown = TripPerformanceScoreBreakdown(
                overallScore = score.intOrNull("overallScore"),
                ratingLabel = score.optString("ratingLabel", "DADOS INSUFICIENTES"),
                dimensions = (0 until dimensions.length()).mapNotNull { i ->
                    dimensions.optJSONObject(i)?.let { d ->
                        PerformanceDimensionMetric(
                            key = d.optString("key"),
                            label = d.optString("label"),
                            score = d.optInt("score"),
                            caption = d.optString("caption")
                        )
                    }
                }
            ),
            samples = samples,
            usedObdTelemetry = json.optBoolean("usedObdTelemetry"),
            usedGpsTelemetry = json.optBoolean("usedGpsTelemetry"),
            vehicleDisplayName = json.optString("vehicleDisplayName", "Veículo")
        )
        }.getOrNull()
    }

    private fun JSONObject.putNullable(key: String, value: Any?) {
        put(key, value ?: JSONObject.NULL)
    }

    private fun JSONObject.doubleOrNull(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key).takeIf { it.isFinite() } else null

    private fun JSONObject.intOrNull(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.longOrNull(key: String): Long? =
        if (has(key) && !isNull(key)) optLong(key) else null
}
