package com.example.domain.model

import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import java.text.Normalizer
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

data class TollTripCandidate(
    val trip: TripEntryEntity,
    val isSuggested: Boolean,
    val score: Int,
    val timeDistanceMs: Long,
    val reasons: List<String>
)

data class TollTripCandidatesBundle(
    val suggestions: List<TollTripCandidate>,
    val allTrips: List<TollTripCandidate>
)

/**
 * Motor determinístico de sugestão inteligente para associação manual de pedágios a viagens.
 *
 * Prioriza viagens compatíveis por data, proximidade/sobreposição de horário e correspondência
 * de rota (origem/destino vs município/rodovia/praça), sem restringir a seleção às sugestões
 * e sem exigir que a passagem esteja estritamente dentro do intervalo [início, término] da viagem.
 */
object TollTripSuggestionEngine {

    private const val MINUTE_MS = 60_000L
    private const val HOUR_MS = 3_600_000L
    private const val DAY_MS = 24L * HOUR_MS

    private val genericPlaceTokens = setOf(
        "nao informado",
        "nao informada",
        "local atual",
        "rodovia",
        "praca",
        "pedagio",
        "sp",
        "br",
        "mg",
        "rj",
        "pr",
        "sc",
        "rs"
    )

    fun rankTripsForToll(
        toll: TollEntryEntity,
        trips: List<TripEntryEntity>
    ): TollTripCandidatesBundle {
        val activeTrips = trips.filter { it.deletedAt == null }
        if (activeTrips.isEmpty()) {
            return TollTripCandidatesBundle(emptyList(), emptyList())
        }

        val tollDayKey = dayKey(toll.passageTimestamp)
        val tollTokens = extractLocationTokens(
            toll.municipality,
            toll.plaza,
            toll.highway,
            toll.concessionaire
        )

        val evaluated = activeTrips.map { trip ->
            val startTs = trip.startTimestamp
            val endTs = trip.endTimestamp
            val inExactWindow = endTs != null && toll.passageTimestamp in startTs..endTs
            val timeDistanceMs = when {
                inExactWindow -> 0L
                toll.passageTimestamp < startTs -> startTs - toll.passageTimestamp
                endTs != null -> toll.passageTimestamp - endTs
                else -> abs(toll.passageTimestamp - startTs)
            }

            val tripStartDayKey = dayKey(startTs)
            val tripEndDayKey = endTs?.let { dayKey(it) }
            val isSameDay = tollDayKey == tripStartDayKey || (tripEndDayKey != null && tollDayKey == tripEndDayKey)

            val tripTokens = extractLocationTokens(trip.origin, trip.destination, trip.notes)
            val routeMatched = hasRouteMatch(tollTokens, tripTokens, toll, trip)

            val reasons = mutableListOf<String>()
            when {
                inExactWindow -> reasons.add("Dentro do horário da viagem")
                toll.passageTimestamp < startTs && timeDistanceMs <= 2 * HOUR_MS -> {
                    reasons.add("${formatProximity(timeDistanceMs)} antes do início")
                }
                endTs != null && toll.passageTimestamp > endTs && timeDistanceMs <= 2 * HOUR_MS -> {
                    reasons.add("${formatProximity(timeDistanceMs)} após o término")
                }
                timeDistanceMs <= 6 * HOUR_MS -> {
                    reasons.add("Horário próximo (${formatProximity(timeDistanceMs)})")
                }
            }

            if (isSameDay) {
                reasons.add("Mesma data")
            } else if (timeDistanceMs <= 36 * HOUR_MS) {
                reasons.add("Data próxima")
            }

            if (routeMatched) {
                reasons.add("Rota/município compatível")
            }

            val isSuggested = inExactWindow ||
                isSameDay ||
                timeDistanceMs <= 4 * HOUR_MS ||
                (routeMatched && timeDistanceMs <= 36 * HOUR_MS)

            var score = 0
            score += when {
                inExactWindow -> 500
                timeDistanceMs <= 15 * MINUTE_MS -> 440
                timeDistanceMs <= HOUR_MS -> 360
                timeDistanceMs <= 4 * HOUR_MS -> 260
                timeDistanceMs <= 12 * HOUR_MS -> 140
                timeDistanceMs <= 36 * HOUR_MS -> 70
                timeDistanceMs <= 7 * DAY_MS -> 20
                else -> 0
            }
            if (isSameDay) score += 180
            if (routeMatched) score += 160
            if (trip.purpose.equals("TRABALHO", ignoreCase = true)) score += 50
            if (trip.endTimestamp != null && trip.endOdometer != null) score += 30

            TollTripCandidate(
                trip = trip,
                isSuggested = isSuggested,
                score = score,
                timeDistanceMs = timeDistanceMs,
                reasons = reasons.distinct()
            )
        }

        val suggestions = evaluated
            .filter { it.isSuggested }
            .sortedWith(
                compareByDescending<TollTripCandidate> { it.score }
                    .thenBy { it.timeDistanceMs }
                    .thenByDescending { it.trip.startTimestamp }
            )

        val allSorted = evaluated.sortedWith(
            compareByDescending<TollTripCandidate> { it.isSuggested }
                .thenBy { it.timeDistanceMs }
                .thenByDescending { it.trip.startTimestamp }
        )

        return TollTripCandidatesBundle(
            suggestions = suggestions,
            allTrips = allSorted
        )
    }

    private fun formatProximity(diffMs: Long): String {
        val totalMinutes = (diffMs / MINUTE_MS).coerceAtLeast(1L)
        if (totalMinutes < 60L) {
            return "$totalMinutes min"
        }
        val hours = totalMinutes / 60L
        val mins = totalMinutes % 60L
        return if (mins == 0L) "${hours}h" else "${hours}h ${mins}min"
    }

    private fun dayKey(timestampMillis: Long): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMillis }
        return cal.get(Calendar.YEAR) * 1000L + cal.get(Calendar.DAY_OF_YEAR)
    }

    private fun normalizeText(raw: String): String {
        val decomposed = Normalizer.normalize(raw.trim().lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed
            .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .replace(Regex("[^a-z0-9\\s-]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun extractLocationTokens(vararg fields: String): Set<String> {
        val tokens = mutableSetOf<String>()
        fields.forEach { raw ->
            val norm = normalizeText(raw)
            if (norm.isBlank() || norm in genericPlaceTokens) return@forEach
            if (norm.length >= 4) tokens.add(norm)
            norm.split(' ', '-', '/')
                .map { it.trim() }
                .filter { it.length >= 4 && it !in genericPlaceTokens }
                .forEach { tokens.add(it) }
        }
        return tokens
    }

    private fun hasRouteMatch(
        tollTokens: Set<String>,
        tripTokens: Set<String>,
        toll: TollEntryEntity,
        trip: TripEntryEntity
    ): Boolean {
        if (tollTokens.isEmpty() || tripTokens.isEmpty()) return false
        if (tollTokens.any { it in tripTokens }) return true
        val normTripRoute = normalizeText("${trip.origin} ${trip.destination} ${trip.notes}")
        val normTollMuni = normalizeText(toll.municipality)
        if (normTollMuni.length >= 4 && normTollMuni !in genericPlaceTokens && normTripRoute.contains(normTollMuni)) {
            return true
        }
        val normTollPlaza = normalizeText(toll.plaza)
        if (normTollPlaza.length >= 4 && normTollPlaza !in genericPlaceTokens && normTripRoute.contains(normTollPlaza)) {
            return true
        }
        return false
    }
}
