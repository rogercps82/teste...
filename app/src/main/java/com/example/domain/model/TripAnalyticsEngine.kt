package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import java.text.Normalizer
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

enum class TripPeriodFilter(val label: String) {
    ALL("Todo o período"),
    DAY("Hoje"),
    WEEK("Esta semana"),
    MONTH("Este mês"),
    YEAR("Este ano"),
    CUSTOM("Personalizado")
}

enum class TripPurposeFilter(val label: String) {
    ALL("Todas"),
    TRABALHO("Trabalho"),
    PESSOAL("Pessoal")
}

enum class TripFinancialStatusFilter(val label: String) {
    ALL("Todos status"),
    PENDENTE("Pendente"),
    PARCIALMENTE_RECEBIDA("Parcial"),
    RECEBIDA("Recebido"),
    NAO_REEMBOLSAVEL("Pessoal / Sem reembolso")
}

enum class TripTollFilter(val label: String) {
    ALL("Com e sem pedágio"),
    WITH_TOLLS("Com pedágio"),
    WITHOUT_TOLLS("Sem pedágio")
}

data class TripFilterState(
    val period: TripPeriodFilter = TripPeriodFilter.ALL,
    val customStartMs: Long? = null,
    val customEndMs: Long? = null,
    val purpose: TripPurposeFilter = TripPurposeFilter.ALL,
    val financialStatus: TripFinancialStatusFilter = TripFinancialStatusFilter.ALL,
    val tollFilter: TripTollFilter = TripTollFilter.ALL,
    val searchQuery: String = ""
) {
    val hasActiveFilters: Boolean
        get() = period != TripPeriodFilter.ALL ||
            purpose != TripPurposeFilter.ALL ||
            financialStatus != TripFinancialStatusFilter.ALL ||
            tollFilter != TripTollFilter.ALL ||
            searchQuery.isNotBlank()
}

data class TripEnrichedItem(
    val trip: TripEntryEntity,
    val isCompleted: Boolean,
    val distanceKm: Double,
    val durationMinutes: Long?,
    val originCity: String,
    val destinationCity: String,
    val originCityKey: String,
    val destinationCityKey: String,
    val associatedTolls: List<TollEntryEntity>,
    val reimbursableTollsTotal: Double,
    val allTollsTotal: Double,
    val kmExpectedReimbursement: Double,
    val tollExpectedReimbursement: Double,
    val totalExpectedReimbursement: Double,
    val receivedAmount: Double,
    val pendingAmount: Double,
    val financialStatus: String,
    val linkedRevenues: List<RevenueEntryEntity>
)

data class AmbiguousTollAlert(
    val toll: TollEntryEntity,
    val candidateTrips: List<TripEntryEntity>
)

data class TripChartBarItem(
    val key: String,
    val label: String,
    val value: Double,
    val secondaryValue: Double = 0.0,
    val count: Int = 0,
    val tripIds: List<Long> = emptyList(),
    val subtitle: String = ""
)

data class GeneralTripReport(
    val totalTrips: Int,
    val completedTrips: Int,
    val activeTrips: Int,
    val workTrips: Int,
    val personalTrips: Int,
    val totalKm: Double,
    val workKm: Double,
    val personalKm: Double,
    val totalDurationMinutes: Long,
    val avgDistanceKm: Double,
    val avgDurationMinutes: Double?,
    val avgRecordedSpeedKmh: Double?,
    val totalTollsCount: Int,
    val totalTollsAmount: Double,
    val topCities: List<TripChartBarItem>,
    val topRoutes: List<TripChartBarItem>
)

data class DetailedTripReportRow(
    val tripId: Long,
    val dateStartText: String,
    val timeStartText: String,
    val timeEndText: String,
    val durationText: String,
    val origin: String,
    val destination: String,
    val purposeLabel: String,
    val startOdometer: Double,
    val endOdometer: Double?,
    val distanceKm: Double,
    val ratePerKm: Double,
    val tollsCount: Int,
    val tollsAmount: Double,
    val expectedReimbursement: Double,
    val receivedAmount: Double,
    val pendingAmount: Double,
    val statusLabel: String,
    val notes: String
)

data class RateTierSummary(
    val ratePerKm: Double,
    val tripsCount: Int,
    val totalKm: Double,
    val expectedAmount: Double
)

data class ProfessionalFinanceReport(
    val workTripsCount: Int,
    val totalWorkKm: Double,
    val expectedKmTotal: Double,
    val expectedTollsTotal: Double,
    val totalExpected: Double,
    val totalReceived: Double,
    val totalPending: Double,
    val recoveryPercent: Double,
    val rateBreakdown: List<RateTierSummary>,
    val items: List<TripEnrichedItem>
)

data class TripPeriodComparisonItem(
    val title: String,
    val currentLabel: String,
    val previousLabel: String,
    val currentKm: Double,
    val previousKm: Double,
    val currentTrips: Int,
    val previousTrips: Int,
    val currentExpected: Double,
    val previousExpected: Double,
    val deltaKmPercent: Double?,
    val deltaExpectedPercent: Double?,
    val isCurrentPartial: Boolean = true,
    val emptyComparisonNote: String? = null
)

data class TripChartsBundle(
    // Grupo 1: Quilometragem e Deslocamentos
    val totalKm: Double,
    val workKm: Double,
    val personalKm: Double,
    val totalTrips: Int,
    val kmByDayOrMonthBars: List<TripChartBarItem>,
    // Grupo 2: Cidades Atendidas
    val citiesBars: List<TripChartBarItem>,
    // Grupo 3: Rotas e Trajetos
    val routesBars: List<TripChartBarItem>,
    val estimatedFuelCostPerKm: Double?,
    // Grupo 4: Desempenho Operacional
    val avgDurationMinutes: Double?,
    val shortestDurationMinutes: Long?,
    val longestDurationMinutes: Long?,
    val avgRecordedSpeedKmh: Double?,
    val timeWindowBars: List<TripChartBarItem>,
    // Grupo 5: Análise Financeira (pedágios explicitamente excluídos de custo/km)
    val expectedKmTotal: Double,
    val expectedTollsTotal: Double,
    val receivedTotal: Double,
    val pendingTotal: Double,
    val financialStatusBars: List<TripChartBarItem>,
    // Grupo 6: Comparativos e Evolução
    val comparisons: List<TripPeriodComparisonItem>,
    // Reconciliação automática (Etapa 2-C)
    val hasReconciledBaseline: Boolean = false,
    val reconciledTotalKm: Double? = null,
    val reconciledWorkKm: Double? = null,
    val reconciledPersonalKm: Double? = null,
    val reconciledWorkTripsCount: Int = 0,
    val reconciledExplicitPersonalTripsCount: Int = 0,
    val reconciledExplicitPersonalTripsKm: Double = 0.0,
    val gpsMeasuredDistanceKm: Double = 0.0,
    val odometerRecoveredDistanceKm: Double = 0.0,
    val gpsTelemetryTripsCount: Int = 0,
    val gpsGapTripsCount: Int = 0,
    val avgGpsMaxSpeedKmh: Double? = null,
    val totalGpsMovingTimeMs: Long = 0L,
    val totalGpsStoppedTimeMs: Long = 0L
)

data class TripReimbursementSummary(
    val expectedKmAmount: Double,
    val expectedTollsAmount: Double,
    val totalExpectedAmount: Double,
    val totalReceivedAmount: Double,
    val totalPendingAmount: Double,
    val recoveryPercent: Double,
    val pendingCount: Int,
    val partialCount: Int,
    val receivedCount: Int,
    val requestedCount: Int = 0
)

object TripAnalyticsEngine {

    private val localeBr = Locale("pt", "BR")

    fun normalizeKey(raw: String): String {
        val collapsed = raw.trim().replace(Regex("\\s+"), " ")
        val decomposed = Normalizer.normalize(collapsed, Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
            .lowercase(Locale.ROOT)
    }

    /**
     * Extrai e normaliza o nome da cidade a partir de strings livres de origem/destino,
     * evitando duplicidade por variações de capitalização, acentuação ou espaços.
     */
    fun extractCityDisplayAndKey(rawLocation: String): Pair<String, String> {
        val cleaned = rawLocation.trim().replace(Regex("\\s+"), " ")
        if (cleaned.isBlank()) return "Não informado" to "nao informado"

        // Tenta extrair trecho após "-" ou "/" (ex: "Av. Brasil, 200 - Campinas/SP" ou "Sorocaba - SP")
        val segments = cleaned.split("-", "/", "|").map { it.trim() }.filter { it.isNotBlank() }
        val candidate = when {
            segments.size >= 2 && segments.last().length <= 3 -> {
                // Ex: ["Av. Paulista", "São Paulo", "SP"] ou ["Campinas", "SP"]
                segments[segments.size - 2]
            }
            segments.size >= 2 -> {
                segments.last()
            }
            else -> cleaned
        }

        // Remove prefixos numéricos ou CEP isolado
        val stripped = candidate
            .replace(Regex(",\\s*\\d+.*$"), "")
            .trim()
            .ifBlank { cleaned }

        val key = normalizeKey(stripped)
        val display = stripped.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                val lower = word.lowercase(localeBr)
                if (lower in setOf("de", "da", "do", "das", "dos", "e") && stripped.indexOf(word) > 0) {
                    lower
                } else {
                    lower.replaceFirstChar { ch ->
                        if (ch.isLowerCase()) ch.titlecase(localeBr) else ch.toString()
                    }
                }
            }
            .ifBlank { cleaned }

        return display to key
    }

    fun enrichTrips(
        trips: List<TripEntryEntity>,
        tolls: List<TollEntryEntity>,
        revenues: List<RevenueEntryEntity>
    ): List<TripEnrichedItem> {
        val tollsByTrip = tolls.filter { it.deletedAt == null && it.tripId != null }.groupBy { it.tripId!! }
        val revenuesByTrip = revenues.filter { it.deletedAt == null && it.tripId != null }.groupBy { it.tripId!! }

        return trips.asSequence()
            .filter { it.deletedAt == null }
            .sortedByDescending { it.startTimestamp }
            .map { trip ->
            val rawDurationMs = trip.endTimestamp?.let { end ->
                try {
                    Math.subtractExact(end, trip.startTimestamp).takeIf { it >= 0L }
                } catch (_: ArithmeticException) {
                    null
                }
            }
            val endOdometer = trip.endOdometer
            val isCompleted = rawDurationMs != null &&
                trip.startOdometer.isFinite() && trip.startOdometer >= 0.0 &&
                endOdometer != null && endOdometer.isFinite() && endOdometer >= trip.startOdometer
            val distance = if (isCompleted) {
                (endOdometer!! - trip.startOdometer).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            } else 0.0
            val durationMin = rawDurationMs?.div(60_000L)?.takeIf { isCompleted }

            val (orgCity, orgKey) = extractCityDisplayAndKey(trip.origin)
            val (destCity, destKey) = extractCityDisplayAndKey(trip.destination)

            val linkedTolls = tollsByTrip[trip.id].orEmpty()
                .filter { it.amount.isFinite() && it.amount >= 0.0 }
            val reimbTollsTotal = linkedTolls.filter { it.isReimbursable }.fold(0.0) { total, toll ->
                val next = total + toll.amount
                if (next.isFinite()) next else Double.MAX_VALUE
            }
            val allTollsTotal = linkedTolls.fold(0.0) { total, toll ->
                val next = total + toll.amount
                if (next.isFinite()) next else Double.MAX_VALUE
            }

            val linkedRevs = revenuesByTrip[trip.id].orEmpty()
            val isWork = trip.purpose == "TRABALHO"

            val kmRev = linkedRevs.find { it.category == "KM_REIMBURSEMENT" }
            val tollRev = linkedRevs.find { it.category == "TOLL_REIMBURSEMENT" }

            val rawKmExpected = if (
                isWork && isCompleted && kmRev?.status != "CANCELADA" &&
                trip.ratePerKm.isFinite() && trip.ratePerKm >= 0.0
            ) distance * trip.ratePerKm else 0.0
            val kmExpected = rawKmExpected.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0

            val tollExpected = if (isWork && isCompleted && tollRev?.status != "CANCELADA") {
                // Usa receita de pedágio sincronizada se existir ou soma dos pedágios reembolsáveis vinculados.
                tollRev?.totalAmount?.takeIf { it.isFinite() && it >= 0.0 } ?: reimbTollsTotal
            } else 0.0

            val rawTotalExpected = kmExpected + tollExpected
            val totalExpected = rawTotalExpected.takeIf { it.isFinite() && it >= 0.0 } ?: Double.MAX_VALUE
            val received = if (isWork) {
                linkedRevs.fold(0.0) { total, revenue ->
                    val amount = revenue.receivedAmount.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
                    val next = total + amount
                    if (next.isFinite()) next else Double.MAX_VALUE
                }
            } else 0.0

            val pending = (totalExpected - received).takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val hasRequested = linkedRevs.any { it.status == "SOLICITADO" }
            val status = when {
                !isWork || !isCompleted -> "NAO_REEMBOLSAVEL"
                totalExpected <= 0.001 && received <= 0.001 -> "NAO_REEMBOLSAVEL"
                received >= totalExpected - 0.01 && totalExpected > 0.001 -> "RECEBIDA"
                received > 0.001 -> "PARCIALMENTE_RECEBIDA"
                hasRequested -> "SOLICITADO"
                else -> "PENDENTE"
            }

            TripEnrichedItem(
                trip = trip,
                isCompleted = isCompleted,
                distanceKm = distance,
                durationMinutes = durationMin,
                originCity = orgCity,
                destinationCity = destCity,
                originCityKey = orgKey,
                destinationCityKey = destKey,
                associatedTolls = linkedTolls,
                reimbursableTollsTotal = reimbTollsTotal,
                allTollsTotal = allTollsTotal,
                kmExpectedReimbursement = kmExpected,
                tollExpectedReimbursement = tollExpected,
                totalExpectedReimbursement = totalExpected,
                receivedAmount = received,
                pendingAmount = pending,
                financialStatus = status,
                linkedRevenues = linkedRevs
            )
            }
            .toList()
    }

    fun findAmbiguousTolls(
        trips: List<TripEntryEntity>,
        tolls: List<TollEntryEntity>
    ): List<AmbiguousTollAlert> {
        val workTrips = trips.filter {
            it.deletedAt == null && it.purpose == "TRABALHO" &&
                it.endTimestamp != null && it.endOdometer != null
        }
        return tolls.filter { it.deletedAt == null && it.tripId == null }.mapNotNull { toll ->
            val candidates = workTrips.filter { trip ->
                val endTs = trip.endTimestamp ?: return@filter false
                toll.passageTimestamp in trip.startTimestamp..endTs
            }
            if (candidates.size > 1) AmbiguousTollAlert(toll, candidates) else null
        }
    }

    fun applyFilters(
        items: List<TripEnrichedItem>,
        filter: TripFilterState,
        nowMillis: Long = System.currentTimeMillis()
    ): List<TripEnrichedItem> {
        val (rangeStart, rangeEnd) = resolvePeriodBounds(filter.period, filter.customStartMs, filter.customEndMs, nowMillis)
        val q = normalizeKey(filter.searchQuery)

        return items.filter { item ->
            if (rangeStart != null && item.trip.startTimestamp < rangeStart) return@filter false
            if (rangeEnd != null && item.trip.startTimestamp > rangeEnd) return@filter false

            when (filter.purpose) {
                TripPurposeFilter.ALL -> Unit
                TripPurposeFilter.TRABALHO -> if (item.trip.purpose != "TRABALHO") return@filter false
                TripPurposeFilter.PESSOAL -> if (item.trip.purpose != "PESSOAL") return@filter false
            }

            when (filter.financialStatus) {
                TripFinancialStatusFilter.ALL -> Unit
                TripFinancialStatusFilter.PENDENTE -> if (item.financialStatus != "PENDENTE") return@filter false
                TripFinancialStatusFilter.PARCIALMENTE_RECEBIDA -> if (item.financialStatus != "PARCIALMENTE_RECEBIDA") return@filter false
                TripFinancialStatusFilter.RECEBIDA -> if (item.financialStatus != "RECEBIDA") return@filter false
                TripFinancialStatusFilter.NAO_REEMBOLSAVEL -> if (item.financialStatus != "NAO_REEMBOLSAVEL") return@filter false
            }

            when (filter.tollFilter) {
                TripTollFilter.ALL -> Unit
                TripTollFilter.WITH_TOLLS -> if (item.associatedTolls.isEmpty()) return@filter false
                TripTollFilter.WITHOUT_TOLLS -> if (item.associatedTolls.isNotEmpty()) return@filter false
            }

            if (q.isNotBlank()) {
                val haystack = normalizeKey(
                    "${item.trip.origin} ${item.trip.destination} ${item.originCity} ${item.destinationCity} ${item.trip.notes}"
                )
                if (!haystack.contains(q)) return@filter false
            }

            true
        }
    }

    fun resolvePeriodBounds(
        period: TripPeriodFilter,
        customStartMs: Long?,
        customEndMs: Long?,
        nowMillis: Long = System.currentTimeMillis()
    ): Pair<Long?, Long?> {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        return when (period) {
            TripPeriodFilter.ALL -> null to null
            TripPeriodFilter.DAY -> {
                val start = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }.timeInMillis
                val end = (cal.clone() as Calendar).apply {
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }.timeInMillis
                start to end
            }
            TripPeriodFilter.WEEK -> {
                val startCal = (cal.clone() as Calendar).apply {
                    firstDayOfWeek = Calendar.MONDAY
                    set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val endCal = (startCal.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, 6)
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }
                startCal.timeInMillis to endCal.timeInMillis
            }
            TripPeriodFilter.MONTH -> {
                val startCal = (cal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val endCal = (startCal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }
                startCal.timeInMillis to endCal.timeInMillis
            }
            TripPeriodFilter.YEAR -> {
                val startCal = (cal.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.JANUARY)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
                }
                val endCal = (cal.clone() as Calendar).apply {
                    set(Calendar.MONTH, Calendar.DECEMBER)
                    set(Calendar.DAY_OF_MONTH, 31)
                    set(Calendar.HOUR_OF_DAY, 23); set(Calendar.MINUTE, 59); set(Calendar.SECOND, 59); set(Calendar.MILLISECOND, 999)
                }
                startCal.timeInMillis to endCal.timeInMillis
            }
            TripPeriodFilter.CUSTOM -> customStartMs to customEndMs
        }
    }

    fun buildGeneralReport(items: List<TripEnrichedItem>): GeneralTripReport {
        val completed = items.filter { it.isCompleted }
        val active = items.count { !it.isCompleted }
        val work = completed.filter { it.trip.purpose == "TRABALHO" }
        val personal = completed.filter { it.trip.purpose == "PESSOAL" }

        val totalKm = completed.sumOf { it.distanceKm }
        val workKm = work.sumOf { it.distanceKm }
        val personalKm = personal.sumOf { it.distanceKm }

        val durations = completed.mapNotNull { it.durationMinutes }
        val totalDurationMin = durations.sum()
        val avgDuration = if (durations.isNotEmpty()) durations.average() else null
        val avgDistance = if (completed.isNotEmpty()) totalKm / completed.size else 0.0

        // Velocidade média somente quando distância > 0 e duração real > 0
        val tripsWithSpeed = completed.filter { it.distanceKm > 0.0 && (it.durationMinutes ?: 0L) > 0L }
        val avgSpeed = if (tripsWithSpeed.isNotEmpty()) {
            val sumKm = tripsWithSpeed.sumOf { it.distanceKm }
            val sumHours = tripsWithSpeed.sumOf { it.durationMinutes!! } / 60.0
            if (sumHours > 0.0) sumKm / sumHours else null
        } else null

        val allTolls = items.flatMap { it.associatedTolls }

        return GeneralTripReport(
            totalTrips = items.size,
            completedTrips = completed.size,
            activeTrips = active,
            workTrips = work.size,
            personalTrips = personal.size,
            totalKm = totalKm,
            workKm = workKm,
            personalKm = personalKm,
            totalDurationMinutes = totalDurationMin,
            avgDistanceKm = avgDistance,
            avgDurationMinutes = avgDuration,
            avgRecordedSpeedKmh = avgSpeed,
            totalTollsCount = allTolls.size,
            totalTollsAmount = allTolls.sumOf { it.amount },
            topCities = computeCitiesBars(completed).take(5),
            topRoutes = computeRoutesBars(completed, estimatedFuelCostPerKm = null).take(5)
        )
    }

    fun buildDetailedRows(items: List<TripEnrichedItem>): List<DetailedTripReportRow> {
        val dateFmt = SimpleDateFormat("dd/MM/yyyy", localeBr)
        val timeFmt = SimpleDateFormat("HH:mm", localeBr)

        return items.map { item ->
            val t = item.trip
            val durationStr = item.durationMinutes?.let { formatDuration(it) }
                ?: if (t.endTimestamp == null) "Em andamento" else "Não registrado"

            val statusLabel = when (item.financialStatus) {
                "RECEBIDA" -> "Recebido"
                "PARCIALMENTE_RECEBIDA" -> "Parcial"
                "SOLICITADO" -> "Solicitado"
                "PENDENTE" -> "Pendente"
                else -> if (t.purpose == "PESSOAL") "Pessoal" else if (!item.isCompleted) "Ativo" else "Sem valor"
            }

            DetailedTripReportRow(
                tripId = t.id,
                dateStartText = dateFmt.format(Date(t.startTimestamp)),
                timeStartText = timeFmt.format(Date(t.startTimestamp)),
                timeEndText = t.endTimestamp?.let { timeFmt.format(Date(it)) } ?: "—",
                durationText = durationStr,
                origin = t.origin,
                destination = t.destination,
                purposeLabel = if (t.purpose == "TRABALHO") "Trabalho" else "Pessoal",
                startOdometer = t.startOdometer,
                endOdometer = t.endOdometer,
                distanceKm = item.distanceKm,
                ratePerKm = t.ratePerKm,
                tollsCount = item.associatedTolls.size,
                tollsAmount = item.allTollsTotal,
                expectedReimbursement = item.totalExpectedReimbursement,
                receivedAmount = item.receivedAmount,
                pendingAmount = item.pendingAmount,
                statusLabel = statusLabel,
                notes = t.notes
            )
        }
    }

    fun buildProfessionalFinanceReport(items: List<TripEnrichedItem>): ProfessionalFinanceReport {
        val workCompleted = items.filter { it.trip.purpose == "TRABALHO" && it.isCompleted }
        val totalKm = workCompleted.sumOf { it.distanceKm }
        val expectedKm = workCompleted.sumOf { it.kmExpectedReimbursement }
        val expectedTolls = workCompleted.sumOf { it.tollExpectedReimbursement }
        val totalExpected = expectedKm + expectedTolls
        val totalReceived = workCompleted.sumOf { it.receivedAmount }
        val totalPending = workCompleted.sumOf { it.pendingAmount }
        val recoveryPct = if (totalExpected > 0.001) (totalReceived / totalExpected * 100.0).coerceIn(0.0, 100.0) else 0.0

        val rateBreakdown = workCompleted.groupBy { ((it.trip.ratePerKm * 100.0).roundToInt() / 100.0) }
            .entries
            .sortedByDescending { it.key }
            .map { (rate, group) ->
                RateTierSummary(
                    ratePerKm = rate,
                    tripsCount = group.size,
                    totalKm = group.sumOf { it.distanceKm },
                    expectedAmount = group.sumOf { it.kmExpectedReimbursement }
                )
            }

        return ProfessionalFinanceReport(
            workTripsCount = workCompleted.size,
            totalWorkKm = totalKm,
            expectedKmTotal = expectedKm,
            expectedTollsTotal = expectedTolls,
            totalExpected = totalExpected,
            totalReceived = totalReceived,
            totalPending = totalPending,
            recoveryPercent = recoveryPct,
            rateBreakdown = rateBreakdown,
            items = workCompleted
        )
    }

    fun buildReimbursementSummary(
        revenues: List<RevenueEntryEntity>
    ): TripReimbursementSummary {
        val kmRevs = revenues.filter { it.category == "KM_REIMBURSEMENT" }
        val tollRevs = revenues.filter { it.category == "TOLL_REIMBURSEMENT" }
        val tripRevs = kmRevs + tollRevs
        val activeKmRevs = kmRevs.filter { it.status != "CANCELADA" }
        val activeTollRevs = tollRevs.filter { it.status != "CANCELADA" }
        val activeTripRevs = tripRevs.filter { it.status != "CANCELADA" }

        val expectedKm = activeKmRevs.sumOf { it.totalAmount }
        val expectedTolls = activeTollRevs.sumOf { it.totalAmount }
        val totalExpected = activeTripRevs.sumOf { it.totalAmount }
        val totalReceived = tripRevs.sumOf { it.receivedAmount.coerceAtLeast(0.0) }
        val totalPending = activeTripRevs.sumOf { max(0.0, it.totalAmount - it.receivedAmount) }
        val pct = if (totalExpected > 0.001) (totalReceived / totalExpected * 100.0).coerceIn(0.0, 100.0) else 0.0

        return TripReimbursementSummary(
            expectedKmAmount = expectedKm,
            expectedTollsAmount = expectedTolls,
            totalExpectedAmount = totalExpected,
            totalReceivedAmount = totalReceived,
            totalPendingAmount = totalPending,
            recoveryPercent = pct,
            pendingCount = tripRevs.count { it.status == "PENDENTE" },
            partialCount = tripRevs.count { it.status == "PARCIALMENTE_RECEBIDA" },
            receivedCount = tripRevs.count { it.status == "RECEBIDA" },
            requestedCount = tripRevs.count { it.status == "SOLICITADO" }
        )
    }

    /**
     * Calcula custo médio de combustível por km EXCLUSIVAMENTE a partir dos abastecimentos,
     * nunca incluindo pedágios no custo por km.
     */
    fun estimateFuelCostPerKm(fuelEntries: List<FuelEntryEntity>): Double? {
        val sorted = fuelEntries
            .filter {
                it.deletedAt == null && it.odometer.isFinite() && it.odometer >= 0.0 &&
                    it.totalPrice.isFinite() && it.totalPrice >= 0.0
            }
            .sortedBy { it.odometer }
        if (sorted.size < 2) return null
        val minKm = sorted.first().odometer
        val maxKm = sorted.last().odometer
        val deltaKm = maxKm - minKm
        if (!deltaKm.isFinite() || deltaKm <= 1.0) return null
        // Soma abastecimentos posteriores ao marco inicial (ou total proporcional do intervalo).
        var totalFuelCost = 0.0
        for (entry in sorted.drop(1)) {
            val next = totalFuelCost + entry.totalPrice
            if (!next.isFinite()) return null
            totalFuelCost = next
        }
        return if (totalFuelCost.isFinite() && totalFuelCost > 0.0) {
            (totalFuelCost / deltaKm).takeIf { it.isFinite() && it > 0.0 }
        } else null
    }

    fun buildChartsBundle(
        filteredItems: List<TripEnrichedItem>,
        allEnrichedItems: List<TripEnrichedItem>,
        fuelEntries: List<FuelEntryEntity>,
        nowMillis: Long = System.currentTimeMillis(),
        reconciliation: MileageReconciliationResult? = null
    ): TripChartsBundle {
        val completed = filteredItems.filter { it.isCompleted }
        val totalKm = completed.sumOf { it.distanceKm }
        val workKm = completed.filter { it.trip.purpose == "TRABALHO" }.sumOf { it.distanceKm }
        val personalKm = completed.filter { it.trip.purpose == "PESSOAL" }.sumOf { it.distanceKm }

        val dayFmt = SimpleDateFormat("dd/MM", localeBr)
        val dayKeyFmt = SimpleDateFormat("yyyy-MM-dd", localeBr)
        val dailyBars = completed
            .groupBy { dayKeyFmt.format(Date(it.trip.startTimestamp)) }
            .entries
            .sortedBy { it.key }
            .takeLast(14)
            .map { (dayKey, group) ->
                val ts = group.first().trip.startTimestamp
                TripChartBarItem(
                    key = dayKey,
                    label = dayFmt.format(Date(ts)),
                    value = group.sumOf { it.distanceKm },
                    secondaryValue = group.sumOf { it.totalExpectedReimbursement },
                    count = group.size,
                    tripIds = group.map { it.trip.id },
                    subtitle = "${group.size} deslocamento(s)"
                )
            }

        val fuelCostPerKm = estimateFuelCostPerKm(fuelEntries)
        val citiesBars = computeCitiesBars(completed)
        val routesBars = computeRoutesBars(completed, fuelCostPerKm)

        // Grupo 4: Desempenho Operacional (somente duração real gravada, sem tempo ocioso simulado)
        val withDuration = completed.filter { (it.durationMinutes ?: -1L) >= 0L }
        val durations = withDuration.mapNotNull { it.durationMinutes }
        val avgDur = if (durations.isNotEmpty()) durations.average() else null
        val shortestDur = durations.minOrNull()
        val longestDur = durations.maxOrNull()

        val withSpeed = completed.filter { it.distanceKm > 0.0 && (it.durationMinutes ?: 0L) > 0L }
        val avgSpeed = if (withSpeed.isNotEmpty()) {
            val sumKm = withSpeed.sumOf { it.distanceKm }
            val sumHrs = withSpeed.sumOf { it.durationMinutes!! } / 60.0
            if (sumHrs > 0.0) sumKm / sumHrs else null
        } else null

        val timeWindowBuckets = listOf(
            "00-05h" to (0..5),
            "06-11h" to (6..11),
            "12-17h" to (12..17),
            "18-23h" to (18..23)
        )
        val timeWindowBars = timeWindowBuckets.map { (label, range) ->
            val matching = completed.filter {
                val cal = Calendar.getInstance().apply { timeInMillis = it.trip.startTimestamp }
                cal.get(Calendar.HOUR_OF_DAY) in range
            }
            TripChartBarItem(
                key = label,
                label = label,
                value = matching.size.toDouble(),
                secondaryValue = matching.sumOf { it.distanceKm },
                count = matching.size,
                tripIds = matching.map { it.trip.id },
                subtitle = "${FormattersSafe.km(matching.sumOf { it.distanceKm })}"
            )
        }

        // Grupo 5: Análise Financeira
        val workCompleted = completed.filter { it.trip.purpose == "TRABALHO" }
        val expectedKm = workCompleted.sumOf { it.kmExpectedReimbursement }
        val expectedTolls = workCompleted.sumOf { it.tollExpectedReimbursement }
        val receivedTotal = workCompleted.sumOf { it.receivedAmount }
        val pendingTotal = workCompleted.sumOf { it.pendingAmount }

        val finStatusBars = listOf(
            "RECEBIDA" to "Recebido",
            "PARCIALMENTE_RECEBIDA" to "Parcial",
            "PENDENTE" to "Pendente"
        ).map { (statusKey, label) ->
            val matching = workCompleted.filter { it.financialStatus == statusKey }
            val amount = when (statusKey) {
                "RECEBIDA" -> matching.sumOf { it.receivedAmount }
                "PARCIALMENTE_RECEBIDA" -> matching.sumOf { it.totalExpectedReimbursement }
                else -> matching.sumOf { it.pendingAmount }
            }
            TripChartBarItem(
                key = statusKey,
                label = label,
                value = amount,
                count = matching.size,
                tripIds = matching.map { it.trip.id },
                subtitle = "${matching.size} viagem(ns)"
            )
        }

        // Grupo 6: Comparativos e Evolução (Mês atual vs anterior, Ano atual vs anterior, Semana atual vs anterior)
        val comparisons = buildPeriodComparisons(allEnrichedItems, nowMillis)

        // Grupo 7: Métricas GPS preservadas no histórico (somente viagens com dados reais gravados)
        val gpsTrips = completed.filter { it.trip.gpsDistanceKm != null }
        val gpsMaxSpeeds = completed.mapNotNull { it.trip.gpsMaxSpeedKmh?.takeIf { v -> v.isFinite() && v >= 0.0 } }
        val gpsMovingMs = completed.mapNotNull { it.trip.gpsMovingTimeMs }.sum()
        val gpsStoppedMs = completed.mapNotNull { it.trip.gpsStoppedTimeMs }.sum()

        return TripChartsBundle(
            totalKm = totalKm,
            workKm = workKm,
            personalKm = personalKm,
            totalTrips = filteredItems.size,
            kmByDayOrMonthBars = dailyBars,
            citiesBars = citiesBars,
            routesBars = routesBars,
            estimatedFuelCostPerKm = fuelCostPerKm,
            avgDurationMinutes = avgDur,
            shortestDurationMinutes = shortestDur,
            longestDurationMinutes = longestDur,
            avgRecordedSpeedKmh = avgSpeed,
            timeWindowBars = timeWindowBars,
            expectedKmTotal = expectedKm,
            expectedTollsTotal = expectedTolls,
            receivedTotal = receivedTotal,
            pendingTotal = pendingTotal,
            financialStatusBars = finStatusBars,
            comparisons = comparisons,
            hasReconciledBaseline = reconciliation?.hasReliableBaseline == true,
            reconciledTotalKm = reconciliation?.takeIf { it.hasReliableBaseline }?.totalKm,
            reconciledWorkKm = reconciliation?.takeIf { it.hasReliableBaseline }?.workKm,
            reconciledPersonalKm = reconciliation?.takeIf { it.hasReliableBaseline }?.personalKm,
            reconciledWorkTripsCount = reconciliation?.validWorkTripsCount ?: 0,
            reconciledExplicitPersonalTripsCount = reconciliation?.explicitPersonalTripsCount ?: 0,
            reconciledExplicitPersonalTripsKm = reconciliation?.explicitPersonalTripsKm ?: 0.0,
            gpsMeasuredDistanceKm = gpsTrips.sumOf { it.trip.gpsDistanceKm ?: 0.0 },
            odometerRecoveredDistanceKm = completed.sumOf { it.trip.odometerRecoveredDistanceKm ?: 0.0 },
            gpsTelemetryTripsCount = gpsTrips.size,
            gpsGapTripsCount = completed.count { it.trip.hasUnmeasuredGpsGap == true },
            avgGpsMaxSpeedKmh = gpsMaxSpeeds.takeIf { it.isNotEmpty() }?.average(),
            totalGpsMovingTimeMs = gpsMovingMs,
            totalGpsStoppedTimeMs = gpsStoppedMs
        )
    }

    private fun computeCitiesBars(completed: List<TripEnrichedItem>): List<TripChartBarItem> {
        val byCity = linkedMapOf<String, MutableList<TripEnrichedItem>>()
        val displayNames = mutableMapOf<String, String>()

        completed.forEach { item ->
            displayNames.putIfAbsent(item.destinationCityKey, item.destinationCity)
            byCity.getOrPut(item.destinationCityKey) { mutableListOf() }.add(item)
        }

        return byCity.entries.map { (cityKey, list) ->
            TripChartBarItem(
                key = cityKey,
                label = displayNames[cityKey] ?: cityKey,
                value = list.sumOf { it.distanceKm },
                secondaryValue = list.sumOf { it.totalExpectedReimbursement },
                count = list.size,
                tripIds = list.map { it.trip.id },
                subtitle = "${list.size} atendimento(s)"
            )
        }.sortedByDescending { it.count * 1000.0 + it.value }
    }

    private fun computeRoutesBars(
        completed: List<TripEnrichedItem>,
        estimatedFuelCostPerKm: Double?
    ): List<TripChartBarItem> {
        val byRoute = linkedMapOf<String, MutableList<TripEnrichedItem>>()
        val labels = mutableMapOf<String, String>()

        completed.forEach { item ->
            val routeKey = "${item.originCityKey}->${item.destinationCityKey}"
            labels.putIfAbsent(routeKey, "${item.originCity} ➔ ${item.destinationCity}")
            byRoute.getOrPut(routeKey) { mutableListOf() }.add(item)
        }

        return byRoute.entries.map { (routeKey, list) ->
            val km = list.sumOf { it.distanceKm }
            val tolls = list.sumOf { it.allTollsTotal }
            val estFuelCost = if (estimatedFuelCostPerKm != null) km * estimatedFuelCostPerKm else 0.0
            val subtitle = buildString {
                append("${list.size}x • Pedágios: R$ ${String.format(localeBr, "%.2f", tolls)}")
                if (estimatedFuelCostPerKm != null && km > 0.0) {
                    append(" • Comb. est.: R$ ${String.format(localeBr, "%.2f", estFuelCost)}")
                }
            }
            TripChartBarItem(
                key = routeKey,
                label = labels[routeKey] ?: routeKey,
                value = km,
                secondaryValue = estFuelCost,
                count = list.size,
                tripIds = list.map { it.trip.id },
                subtitle = subtitle
            )
        }.sortedByDescending { it.value }
    }

    private fun buildPeriodComparisons(
        allItems: List<TripEnrichedItem>,
        nowMillis: Long
    ): List<TripPeriodComparisonItem> {
        val completed = allItems.filter { it.isCompleted }
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        // 1. Mês atual vs Mês anterior
        val curMonthStart = (cal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val prevMonthStart = (curMonthStart.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
        val prevMonthEnd = (curMonthStart.clone() as Calendar).apply { add(Calendar.MILLISECOND, -1) }
        val monthFmt = SimpleDateFormat("MMM/yy", localeBr)

        val monthComp = buildSingleComparison(
            title = "Mês Atual vs Mês Anterior",
            currentLabel = monthFmt.format(curMonthStart.time).uppercase(localeBr),
            previousLabel = monthFmt.format(prevMonthStart.time).uppercase(localeBr),
            currentItems = completed.filter { it.trip.startTimestamp in curMonthStart.timeInMillis..nowMillis },
            previousItems = completed.filter { it.trip.startTimestamp in prevMonthStart.timeInMillis..prevMonthEnd.timeInMillis },
            isCurrentPartial = true
        )

        // 2. Semana atual vs Semana anterior
        val curWeekStart = (cal.clone() as Calendar).apply {
            firstDayOfWeek = Calendar.MONDAY
            set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val prevWeekStart = (curWeekStart.clone() as Calendar).apply { add(Calendar.WEEK_OF_YEAR, -1) }
        val prevWeekEnd = (curWeekStart.clone() as Calendar).apply { add(Calendar.MILLISECOND, -1) }

        val weekComp = buildSingleComparison(
            title = "Semana Atual vs Anterior",
            currentLabel = "Semana Atual",
            previousLabel = "Semana Anterior",
            currentItems = completed.filter { it.trip.startTimestamp in curWeekStart.timeInMillis..nowMillis },
            previousItems = completed.filter { it.trip.startTimestamp in prevWeekStart.timeInMillis..prevWeekEnd.timeInMillis },
            isCurrentPartial = true
        )

        // 3. Ano atual vs Ano anterior
        val curYearStart = (cal.clone() as Calendar).apply {
            set(Calendar.MONTH, Calendar.JANUARY); set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0); set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
        }
        val prevYearStart = (curYearStart.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
        val prevYearEnd = (curYearStart.clone() as Calendar).apply { add(Calendar.MILLISECOND, -1) }

        val yearComp = buildSingleComparison(
            title = "Ano Atual vs Ano Anterior",
            currentLabel = "${cal.get(Calendar.YEAR)}",
            previousLabel = "${cal.get(Calendar.YEAR) - 1}",
            currentItems = completed.filter { it.trip.startTimestamp in curYearStart.timeInMillis..nowMillis },
            previousItems = completed.filter { it.trip.startTimestamp in prevYearStart.timeInMillis..prevYearEnd.timeInMillis },
            isCurrentPartial = true
        )

        return listOf(monthComp, weekComp, yearComp)
    }

    private fun buildSingleComparison(
        title: String,
        currentLabel: String,
        previousLabel: String,
        currentItems: List<TripEnrichedItem>,
        previousItems: List<TripEnrichedItem>,
        isCurrentPartial: Boolean
    ): TripPeriodComparisonItem {
        val curKm = currentItems.sumOf { it.distanceKm }
        val prevKm = previousItems.sumOf { it.distanceKm }
        val curExp = currentItems.sumOf { it.totalExpectedReimbursement }
        val prevExp = previousItems.sumOf { it.totalExpectedReimbursement }

        val deltaKm = if (prevKm > 0.01) ((curKm - prevKm) / prevKm) * 100.0 else null
        val deltaExp = if (prevExp > 0.01) ((curExp - prevExp) / prevExp) * 100.0 else null

        val emptyNote = if (previousItems.isEmpty() && currentItems.isEmpty()) {
            "Sem deslocamentos registrados nos dois períodos."
        } else if (previousItems.isEmpty()) {
            "Sem base histórica em $previousLabel para calcular variação percentual."
        } else null

        return TripPeriodComparisonItem(
            title = title,
            currentLabel = currentLabel,
            previousLabel = previousLabel,
            currentKm = curKm,
            previousKm = prevKm,
            currentTrips = currentItems.size,
            previousTrips = previousItems.size,
            currentExpected = curExp,
            previousExpected = prevExp,
            deltaKmPercent = deltaKm,
            deltaExpectedPercent = deltaExp,
            isCurrentPartial = isCurrentPartial,
            emptyComparisonNote = emptyNote
        )
    }

    fun formatDuration(minutes: Long): String {
        val safe = max(0L, minutes)
        val hours = safe / 60L
        val mins = safe % 60L
        return if (hours > 0L) "${hours}h ${mins}min" else "${mins}min"
    }

    private object FormattersSafe {
        fun km(value: Double): String = "${String.format(localeBr, "%.1f", value)} km"
    }
}
