package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.TripEntryEntity
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

enum class MileageCheckpointSource {
    VEHICLE_INITIAL,
    FUEL_FULL,
    FUEL_PARTIAL,
    MAINTENANCE_ANCHOR,
    VEHICLE_CURRENT
}

data class MileageCheckpoint(
    val odometerKm: Double,
    val timestampMs: Long,
    val source: MileageCheckpointSource,
    val sourceRecordId: Long? = null
)

enum class MileageAnomalyType {
    INVALID_TRIP_ODOMETER,
    INVALID_TRIP_TIMESTAMP,
    OVERLAPPING_TRIPS,
    DUPLICATE_TRIP,
    OUT_OF_RANGE_TRIP,
    TRIP_IN_PROGRESS,
    NO_RELIABLE_BASELINE,
    INCONSISTENT_INTERVAL,
    INVALID_ODOMETER
}

enum class MileageAnomalySeverity {
    INFO,
    WARNING,
    ERROR
}

data class MileageReconciliationAnomaly(
    val type: MileageAnomalyType,
    val severity: MileageAnomalySeverity,
    val title: String,
    val description: String,
    val tripIds: List<Long> = emptyList(),
    val fuelEntryIds: List<Long> = emptyList(),
    val maintenanceEntryIds: List<Long> = emptyList()
)

data class WorkMileageSegment(
    val tripIds: List<Long>,
    val startOdometer: Double,
    val endOdometer: Double,
    val clippedKm: Double
)

data class ReconciledMileageInterval(
    val index: Int,
    val startCheckpoint: MileageCheckpoint,
    val endCheckpoint: MileageCheckpoint,
    val startOdometer: Double,
    val endOdometer: Double,
    val startTimestampMs: Long,
    val endTimestampMs: Long,
    val totalKm: Double,
    val workKm: Double,
    val personalKm: Double,
    val explicitPersonalTripsKm: Double,
    val workSegments: List<WorkMileageSegment>,
    val isOpenCurrentInterval: Boolean
)

data class MileageReconciliationResult(
    val hasReliableBaseline: Boolean = false,
    val baselineStartOdometer: Double? = null,
    val baselineEndOdometer: Double? = null,
    val checkpoints: List<MileageCheckpoint> = emptyList(),
    val intervals: List<ReconciledMileageInterval> = emptyList(),
    val totalKm: Double = 0.0,
    val workKm: Double = 0.0,
    val personalKm: Double = 0.0,
    val workPercentage: Double = 0.0,
    val personalPercentage: Double = 0.0,
    val validWorkTripsCount: Int = 0,
    val explicitPersonalTripsCount: Int = 0,
    val explicitPersonalTripsKm: Double = 0.0,
    val inProgressTripsCount: Int = 0,
    val ignoredInvalidTripsCount: Int = 0,
    val anomalies: List<MileageReconciliationAnomaly> = emptyList()
) {
    val hasAnomalies: Boolean
        get() = anomalies.isNotEmpty()
}

/**
 * Motor determinístico, puro e offline de reconciliação automática de quilometragem.
 *
 * Regras estruturais:
 * - Todo quilômetro percorrido é PESSOAL por padrão.
 * - Somente deslocamentos explicitamente iniciados e finalizados com `purpose == "TRABALHO"`,
 *   `deletedAt == null`, `endTimestamp != null`, `endOdometer != null`,
 *   `endOdometer > startOdometer` e `endTimestamp >= startTimestamp` contam como Trabalho.
 * - A quilometragem não coberta por intervalos válidos de Trabalho é classificada automaticamente como Pessoal.
 * - Utiliza união matemática de intervalos de Trabalho e clipping nos limites de cada intervalo de odômetro,
 *   garantindo: workKm >= 0, personalKm >= 0, workKm <= totalKm e workKm + personalKm == totalKm.
 * - Não modifica registros originais, não inventa quilômetros e não gera lançamentos financeiros/reembolsos.
 */
object MileageReconciliationEngine {

    private const val EPS = 1e-6
    private const val PURPOSE_WORK = "TRABALHO"
    private const val PURPOSE_PERSONAL = "PESSOAL"

    private data class WorkInterval(
        val tripIds: List<Long>,
        val startOdometer: Double,
        val endOdometer: Double
    )

    private data class ValidTripRecord(
        val trip: TripEntryEntity,
        val startOdometer: Double,
        val endOdometer: Double,
        val startTimestamp: Long,
        val endTimestamp: Long,
        val isWork: Boolean,
        val isPersonal: Boolean
    )

    fun reconcile(
        vehicle: Vehicle?,
        fuelEntries: List<FuelEntryEntity>,
        tripEntries: List<TripEntryEntity>,
        maintenanceEntries: List<MaintenanceEntryEntity> = emptyList(),
        includeMaintenanceCheckpoints: Boolean = false
    ): MileageReconciliationResult {
        val anomalies = mutableListOf<MileageReconciliationAnomaly>()

        // 1. Filtra registros ativos (exclui removidos logicamente) e valida odômetros básicos
        val activeFuelEntries = fuelEntries.filter { it.deletedAt == null }
        val validFuelEntries = mutableListOf<FuelEntryEntity>()
        for (entry in activeFuelEntries) {
            if (!entry.odometer.isFinite() || entry.odometer < 0.0 || entry.timestamp <= 0L) {
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.INVALID_ODOMETER,
                        severity = MileageAnomalySeverity.ERROR,
                        title = "Abastecimento com odômetro ou data inválidos",
                        description = "Abastecimento #${entry.id} ignorado por conter odômetro (${entry.odometer}) ou timestamp (${entry.timestamp}) inválido.",
                        fuelEntryIds = listOf(entry.id)
                    )
                )
            } else {
                validFuelEntries.add(entry)
            }
        }
        val sortedFuel = validFuelEntries.sortedWith(
            compareBy<FuelEntryEntity>({ it.timestamp }, { it.odometer }, { it.id })
        )

        val activeMaintenances = maintenanceEntries
            .filter { it.deletedAt == null && it.isCompleted }
        val validMaintenances = mutableListOf<MaintenanceEntryEntity>()
        for (maint in activeMaintenances) {
            if (!maint.odometer.isFinite() || maint.odometer < 0.0 || maint.timestamp <= 0L) {
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.INVALID_ODOMETER,
                        severity = MileageAnomalySeverity.ERROR,
                        title = "Manutenção com odômetro ou data inválidos",
                        description = "Manutenção #${maint.id} (${maint.title}) ignorada na validação por conter odômetro (${maint.odometer}) ou timestamp (${maint.timestamp}) inválido.",
                        maintenanceEntryIds = listOf(maint.id)
                    )
                )
            } else {
                validMaintenances.add(maint)
            }
        }
        val sortedMaintenances = validMaintenances.sortedWith(
            compareBy<MaintenanceEntryEntity>({ it.timestamp }, { it.odometer }, { it.id })
        )

        // Valida campos de odômetro do veículo
        val hasValidInitialOdo = vehicle != null &&
            vehicle.initialOdometer.isFinite() &&
            vehicle.initialOdometer > 0.0
        if (vehicle != null && (!vehicle.initialOdometer.isFinite() || vehicle.initialOdometer < 0.0)) {
            anomalies.add(
                MileageReconciliationAnomaly(
                    type = MileageAnomalyType.INVALID_ODOMETER,
                    severity = MileageAnomalySeverity.ERROR,
                    title = "Odômetro inicial do veículo inválido",
                    description = "O odômetro inicial cadastrado (${vehicle.initialOdometer}) é inválido e foi desconsiderado como baseline."
                )
            )
        }
        val hasValidCurrentOdo = vehicle != null &&
            vehicle.currentOdometer.isFinite() &&
            vehicle.currentOdometer >= 0.0
        if (vehicle != null && (!vehicle.currentOdometer.isFinite() || vehicle.currentOdometer < 0.0)) {
            anomalies.add(
                MileageReconciliationAnomaly(
                    type = MileageAnomalyType.INVALID_ODOMETER,
                    severity = MileageAnomalySeverity.ERROR,
                    title = "Odômetro atual do veículo inválido",
                    description = "O odômetro atual cadastrado (${vehicle.currentOdometer}) é inválido e foi desconsiderado."
                )
            )
        }

        // 2. Constrói linha cronológica de checkpoints válidos sem inventar intervalos negativos
        val rawCheckpoints = mutableListOf<MileageCheckpoint>()
        sortedFuel.forEach { fuel ->
            rawCheckpoints.add(
                MileageCheckpoint(
                    odometerKm = fuel.odometer,
                    timestampMs = fuel.timestamp,
                    source = if (fuel.isFullTank) MileageCheckpointSource.FUEL_FULL else MileageCheckpointSource.FUEL_PARTIAL,
                    sourceRecordId = fuel.id
                )
            )
        }
        if (includeMaintenanceCheckpoints) {
            sortedMaintenances.forEach { maint ->
                rawCheckpoints.add(
                    MileageCheckpoint(
                        odometerKm = maint.odometer,
                        timestampMs = maint.timestamp,
                        source = MileageCheckpointSource.MAINTENANCE_ANCHOR,
                        sourceRecordId = maint.id
                    )
                )
            }
        }
        rawCheckpoints.sortWith(
            compareBy<MileageCheckpoint>(
                { it.timestampMs },
                { it.odometerKm },
                { it.source.ordinal },
                { it.sourceRecordId ?: 0L }
            )
        )

        // Valida coerência do odômetro inicial em relação ao primeiro marco
        val orderedCheckpoints = mutableListOf<MileageCheckpoint>()
        if (hasValidInitialOdo && vehicle != null) {
            val firstAnchor = rawCheckpoints.firstOrNull()
            if (firstAnchor != null && vehicle.initialOdometer > firstAnchor.odometerKm + EPS) {
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.INCONSISTENT_INTERVAL,
                        severity = MileageAnomalySeverity.WARNING,
                        title = "Odômetro inicial superior ao primeiro registro",
                        description = "O odômetro inicial do veículo (${vehicle.initialOdometer} km) é maior que o primeiro marco histórico (${firstAnchor.odometerKm} km).",
                        fuelEntryIds = if (firstAnchor.source == MileageCheckpointSource.FUEL_FULL || firstAnchor.source == MileageCheckpointSource.FUEL_PARTIAL) {
                            listOfNotNull(firstAnchor.sourceRecordId)
                        } else emptyList(),
                        maintenanceEntryIds = if (firstAnchor.source == MileageCheckpointSource.MAINTENANCE_ANCHOR) {
                            listOfNotNull(firstAnchor.sourceRecordId)
                        } else emptyList()
                    )
                )
            } else {
                orderedCheckpoints.add(
                    MileageCheckpoint(
                        odometerKm = vehicle.initialOdometer,
                        timestampMs = if (vehicle.createdAt > 0L) vehicle.createdAt else (firstAnchor?.timestampMs ?: 0L),
                        source = MileageCheckpointSource.VEHICLE_INITIAL,
                        sourceRecordId = vehicle.id
                    )
                )
            }
        }

        // Consolida checkpoints garantindo monotonicidade e sinalizando inversões sem criar km negativos
        var highWaterOdometer = orderedCheckpoints.lastOrNull()?.odometerKm
        for (cp in rawCheckpoints) {
            val prevHigh = highWaterOdometer
            if (prevHigh != null && cp.odometerKm < prevHigh - EPS) {
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.INCONSISTENT_INTERVAL,
                        severity = MileageAnomalySeverity.ERROR,
                        title = "Inversão cronológica de odômetro entre marcos",
                        description = "O marco em ${cp.odometerKm} km (${cp.source}) possui odômetro inferior ao marco anterior (${prevHigh} km).",
                        fuelEntryIds = if (cp.source == MileageCheckpointSource.FUEL_FULL || cp.source == MileageCheckpointSource.FUEL_PARTIAL) {
                            listOfNotNull(cp.sourceRecordId)
                        } else emptyList(),
                        maintenanceEntryIds = if (cp.source == MileageCheckpointSource.MAINTENANCE_ANCHOR) {
                            listOfNotNull(cp.sourceRecordId)
                        } else emptyList()
                    )
                )
                continue
            }
            orderedCheckpoints.add(cp)
            highWaterOdometer = cp.odometerKm
        }

        // Valida âncoras de manutenção contra a linha cronológica de abastecimentos quando não usadas como checkpoint
        if (!includeMaintenanceCheckpoints && sortedMaintenances.isNotEmpty() && sortedFuel.isNotEmpty()) {
            validateMaintenanceAnchorsAgainstFuel(sortedMaintenances, sortedFuel, anomalies)
        }

        // Adiciona odômetro atual do veículo quando estritamente superior ao último marco disponível
        if (hasValidCurrentOdo && vehicle != null && vehicle.currentOdometer > 0.0) {
            val lastOdo = orderedCheckpoints.lastOrNull()?.odometerKm
            when {
                lastOdo == null -> {
                    if (hasValidInitialOdo) {
                        orderedCheckpoints.add(
                            MileageCheckpoint(
                                odometerKm = vehicle.currentOdometer,
                                timestampMs = max(vehicle.updatedAt, orderedCheckpoints.firstOrNull()?.timestampMs ?: 0L),
                                source = MileageCheckpointSource.VEHICLE_CURRENT,
                                sourceRecordId = vehicle.id
                            )
                        )
                    }
                }
                vehicle.currentOdometer > lastOdo + EPS -> {
                    val lastTs = orderedCheckpoints.last().timestampMs
                    orderedCheckpoints.add(
                        MileageCheckpoint(
                            odometerKm = vehicle.currentOdometer,
                            timestampMs = max(vehicle.updatedAt, lastTs),
                            source = MileageCheckpointSource.VEHICLE_CURRENT,
                            sourceRecordId = vehicle.id
                        )
                    )
                }
                vehicle.currentOdometer < lastOdo - EPS -> {
                    anomalies.add(
                        MileageReconciliationAnomaly(
                            type = MileageAnomalyType.INCONSISTENT_INTERVAL,
                            severity = MileageAnomalySeverity.WARNING,
                            title = "Odômetro atual do veículo inferior ao último marco",
                            description = "O odômetro atual do veículo (${vehicle.currentOdometer} km) está abaixo do último marco registrado (${lastOdo} km)."
                        )
                    )
                }
            }
        }

        // Constrói intervalos positivos consecutivos
        val rawIntervals = mutableListOf<Pair<MileageCheckpoint, MileageCheckpoint>>()
        for (i in 0 until orderedCheckpoints.size - 1) {
            val start = orderedCheckpoints[i]
            val end = orderedCheckpoints[i + 1]
            if (end.odometerKm > start.odometerKm + EPS) {
                rawIntervals.add(start to end)
            }
        }

        val hasReliableBaseline = rawIntervals.isNotEmpty()
        if (!hasReliableBaseline) {
            anomalies.add(
                MileageReconciliationAnomaly(
                    type = MileageAnomalyType.NO_RELIABLE_BASELINE,
                    severity = MileageAnomalySeverity.INFO,
                    title = "Ausência de baseline confiável de odômetro",
                    description = "São necessários ao menos dois marcos válidos e crescentes de odômetro (inicial, abastecimentos ou leitura atual) para reconciliar quilometragem."
                )
            )
        }

        val baselineStart = if (hasReliableBaseline) rawIntervals.first().first.odometerKm else null
        val baselineEnd = if (hasReliableBaseline) rawIntervals.last().second.odometerKm else null
        val rangeEndWithMaintenance = listOfNotNull(
            baselineEnd,
            sortedMaintenances.maxOfOrNull { it.odometer }
        ).maxOrNull()
        val rangeStartWithMaintenance = listOfNotNull(
            baselineStart,
            sortedMaintenances.minOfOrNull { it.odometer }
        ).minOrNull()

        // 3. Classifica e valida os deslocamentos ativos (deletedAt == null)
        val activeTrips = tripEntries.filter { it.deletedAt == null }
        val validCompletedTrips = mutableListOf<ValidTripRecord>()
        val inProgressTrips = mutableListOf<TripEntryEntity>()
        var ignoredInvalidTripsCount = 0

        for (trip in activeTrips) {
            val startOdoValid = trip.startOdometer.isFinite() && trip.startOdometer >= 0.0
            val startTsValid = trip.startTimestamp > 0L

            if (!startOdoValid) {
                ignoredInvalidTripsCount++
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.INVALID_TRIP_ODOMETER,
                        severity = MileageAnomalySeverity.ERROR,
                        title = "Odômetro inicial inválido no deslocamento",
                        description = "Deslocamento #${trip.id} (${trip.origin} → ${trip.destination}) possui odômetro inicial inválido (${trip.startOdometer}).",
                        tripIds = listOf(trip.id)
                    )
                )
                continue
            }

            if (trip.endTimestamp == null || trip.endOdometer == null) {
                inProgressTrips.add(trip)
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.TRIP_IN_PROGRESS,
                        severity = MileageAnomalySeverity.INFO,
                        title = "Deslocamento em andamento não contabilizado",
                        description = "Deslocamento #${trip.id} (${trip.origin} → ${trip.destination}, ${trip.purpose}) ainda não foi finalizado e não entrou na soma definitiva de trabalho.",
                        tripIds = listOf(trip.id)
                    )
                )
                continue
            }

            var tripInvalid = false
            val endOdo = trip.endOdometer
            val endTs = trip.endTimestamp

            if (!endOdo.isFinite() || endOdo < 0.0 || endOdo < trip.startOdometer - EPS) {
                tripInvalid = true
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.INVALID_TRIP_ODOMETER,
                        severity = MileageAnomalySeverity.ERROR,
                        title = "Odômetro final inferior ao inicial",
                        description = "Deslocamento #${trip.id} (${trip.origin} → ${trip.destination}) possui odômetro final ($endOdo km) menor que o inicial (${trip.startOdometer} km).",
                        tripIds = listOf(trip.id)
                    )
                )
            }

            if (!startTsValid || endTs <= 0L || endTs < trip.startTimestamp) {
                tripInvalid = true
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.INVALID_TRIP_TIMESTAMP,
                        severity = MileageAnomalySeverity.ERROR,
                        title = "Data/hora final anterior à inicial",
                        description = "Deslocamento #${trip.id} (${trip.origin} → ${trip.destination}) possui data final anterior ou inválida em relação ao início.",
                        tripIds = listOf(trip.id)
                    )
                )
            }

            if (tripInvalid) {
                ignoredInvalidTripsCount++
                continue
            }

            val normalizedPurpose = trip.purpose.trim().uppercase()
            val isWork = normalizedPurpose == PURPOSE_WORK
            val isPersonal = normalizedPurpose == PURPOSE_PERSONAL

            if (hasReliableBaseline && baselineStart != null && baselineEnd != null) {
                val effectiveMin = rangeStartWithMaintenance ?: baselineStart
                val effectiveMax = rangeEndWithMaintenance ?: baselineEnd
                if (trip.startOdometer < effectiveMin - EPS || endOdo > effectiveMax + EPS) {
                    anomalies.add(
                        MileageReconciliationAnomaly(
                            type = MileageAnomalyType.OUT_OF_RANGE_TRIP,
                            severity = MileageAnomalySeverity.WARNING,
                            title = "Deslocamento fora da faixa de odômetro conhecida",
                            description = "Deslocamento #${trip.id} (${trip.startOdometer}–$endOdo km) excede a faixa reconciliada ($effectiveMin–$effectiveMax km).",
                            tripIds = listOf(trip.id)
                        )
                    )
                }
            }

            validCompletedTrips.add(
                ValidTripRecord(
                    trip = trip,
                    startOdometer = trip.startOdometer,
                    endOdometer = endOdo,
                    startTimestamp = trip.startTimestamp,
                    endTimestamp = endTs,
                    isWork = isWork,
                    isPersonal = isPersonal
                )
            )
        }

        // Valida deslocamentos em andamento fora da faixa conhecida
        if (hasReliableBaseline && baselineStart != null && baselineEnd != null) {
            val effectiveMin = rangeStartWithMaintenance ?: baselineStart
            val effectiveMax = rangeEndWithMaintenance ?: baselineEnd
            inProgressTrips.forEach { activeTrip ->
                if (activeTrip.startOdometer < effectiveMin - EPS || activeTrip.startOdometer > effectiveMax + EPS) {
                    anomalies.add(
                        MileageReconciliationAnomaly(
                            type = MileageAnomalyType.OUT_OF_RANGE_TRIP,
                            severity = MileageAnomalySeverity.WARNING,
                            title = "Deslocamento em andamento fora da faixa conhecida",
                            description = "Deslocamento em andamento #${activeTrip.id} inicia em ${activeTrip.startOdometer} km, fora da faixa conhecida ($effectiveMin–$effectiveMax km).",
                            tripIds = listOf(activeTrip.id)
                        )
                    )
                }
            }
        }

        // 4. Detecta duplicidades e sobreposições entre deslocamentos sem alterar registros originais
        val duplicatePairKeys = detectDuplicateAndOverlappingTrips(
            validCompletedTrips = validCompletedTrips,
            inProgressTrips = inProgressTrips,
            anomalies = anomalies
        )
        // `duplicatePairKeys` é mantido caso seja útil futuramente; união de intervalos já impede dupla contagem
        @Suppress("UNUSED_VARIABLE")
        val unusedPairs = duplicatePairKeys

        // 5. Constrói união matemática apenas dos deslocamentos de TRABALHO estritamente positivos
        val rawWorkIntervals = validCompletedTrips
            .filter { it.isWork && it.endOdometer > it.startOdometer + EPS }
            .map {
                WorkInterval(
                    tripIds = listOf(it.trip.id),
                    startOdometer = it.startOdometer,
                    endOdometer = it.endOdometer
                )
            }
        val mergedWorkIntervals = mergeWorkIntervals(rawWorkIntervals)

        val validWorkTripsCount = validCompletedTrips.count { it.isWork && it.endOdometer > it.startOdometer + EPS }
        val explicitPersonalTrips = validCompletedTrips.filter { it.isPersonal && it.endOdometer > it.startOdometer + EPS }
        val explicitPersonalTripsCount = explicitPersonalTrips.size
        val explicitPersonalTripsKm = sanitizeNonNegative(
            explicitPersonalTrips.sumOf { (it.endOdometer - it.startOdometer).coerceAtLeast(0.0) }
        )

        // 6. Reconcilia cada intervalo consecutivo com clipping exato
        val reconciledIntervals = rawIntervals.mapIndexed { index, (startCp, endCp) ->
            val ckStart = startCp.odometerKm
            val ckEnd = endCp.odometerKm
            val intervalTotal = sanitizeNonNegative(ckEnd - ckStart)

            val segments = mutableListOf<WorkMileageSegment>()
            var rawWorkSum = 0.0
            for (work in mergedWorkIntervals) {
                val overlapStart = max(ckStart, work.startOdometer)
                val overlapEnd = min(ckEnd, work.endOdometer)
                if (overlapEnd > overlapStart + EPS) {
                    val clipped = sanitizeNonNegative(overlapEnd - overlapStart)
                    rawWorkSum += clipped
                    segments.add(
                        WorkMileageSegment(
                            tripIds = work.tripIds,
                            startOdometer = overlapStart,
                            endOdometer = overlapEnd,
                            clippedKm = clipped
                        )
                    )
                }
            }

            val intervalWork = clampWorkToTotal(rawWorkSum, intervalTotal)
            val intervalPersonal = sanitizeNonNegative(intervalTotal - intervalWork)

            val intervalExplicitPersonalKm = sanitizeNonNegative(
                explicitPersonalTrips.sumOf { p ->
                    val oStart = max(ckStart, p.startOdometer)
                    val oEnd = min(ckEnd, p.endOdometer)
                    if (oEnd > oStart + EPS) oEnd - oStart else 0.0
                }
            )

            ReconciledMileageInterval(
                index = index + 1,
                startCheckpoint = startCp,
                endCheckpoint = endCp,
                startOdometer = ckStart,
                endOdometer = ckEnd,
                startTimestampMs = startCp.timestampMs,
                endTimestampMs = endCp.timestampMs,
                totalKm = intervalTotal,
                workKm = intervalWork,
                personalKm = intervalPersonal,
                explicitPersonalTripsKm = intervalExplicitPersonalKm,
                workSegments = segments,
                isOpenCurrentInterval = endCp.source == MileageCheckpointSource.VEHICLE_CURRENT
            )
        }

        val totalKm = sanitizeNonNegative(reconciledIntervals.sumOf { it.totalKm })
        val rawTotalWorkKm = reconciledIntervals.sumOf { it.workKm }
        val totalWorkKm = clampWorkToTotal(rawTotalWorkKm, totalKm)
        val totalPersonalKm = sanitizeNonNegative(totalKm - totalWorkKm)

        val workPct = if (totalKm > EPS) ((totalWorkKm / totalKm) * 100.0).coerceIn(0.0, 100.0) else 0.0
        val personalPct = if (totalKm > EPS) (100.0 - workPct).coerceIn(0.0, 100.0) else 0.0

        return MileageReconciliationResult(
            hasReliableBaseline = hasReliableBaseline,
            baselineStartOdometer = baselineStart,
            baselineEndOdometer = baselineEnd,
            checkpoints = orderedCheckpoints,
            intervals = reconciledIntervals,
            totalKm = totalKm,
            workKm = totalWorkKm,
            personalKm = totalPersonalKm,
            workPercentage = workPct,
            personalPercentage = personalPct,
            validWorkTripsCount = validWorkTripsCount,
            explicitPersonalTripsCount = explicitPersonalTripsCount,
            explicitPersonalTripsKm = explicitPersonalTripsKm,
            inProgressTripsCount = inProgressTrips.size,
            ignoredInvalidTripsCount = ignoredInvalidTripsCount,
            anomalies = anomalies
        )
    }

    /**
     * Projeta a reconciliação para um recorte de período `[rangeStartMs, rangeEndMs]` reutilizando
     * integralmente os checkpoints validados e as regras determinísticas do motor principal:
     * - Se o período não tiver >= 2 marcos crescentes próprios, preserva o último checkpoint
     *   confiável anterior a `rangeStartMs` para evitar falsos "sem baseline".
     * - Considera apenas deslocamentos que intersectam `[rangeStartMs, rangeEndMs]`, aplicando
     *   clipping temporal proporcional seguido de clipping por odômetro nos intervalos.
     * - Nunca soma intervalos duas vezes e sinaliza `NO_RELIABLE_BASELINE` quando não há base.
     */
    fun reconcileForPeriod(
        fullResult: MileageReconciliationResult,
        tripEntries: List<TripEntryEntity>,
        rangeStartMs: Long?,
        rangeEndMs: Long?
    ): MileageReconciliationResult {
        if (rangeStartMs == null && rangeEndMs == null) {
            return fullResult
        }

        val allCheckpoints = fullResult.checkpoints
        if (allCheckpoints.isEmpty()) {
            return MileageReconciliationResult(
                hasReliableBaseline = false,
                anomalies = fullResult.anomalies.filter {
                    it.type == MileageAnomalyType.NO_RELIABLE_BASELINE ||
                        it.type == MileageAnomalyType.TRIP_IN_PROGRESS
                }.ifEmpty {
                    listOf(
                        MileageReconciliationAnomaly(
                            type = MileageAnomalyType.NO_RELIABLE_BASELINE,
                            severity = MileageAnomalySeverity.INFO,
                            title = "Sem baseline confiável no período",
                            description = "Não há marcos de odômetro suficientes no período selecionado para reconciliar a quilometragem."
                        )
                    )
                }
            )
        }

        // Corrige apenas para matching temporal caso VEHICLE_INITIAL tenha createdAt posterior ao primeiro marco
        val timelineCheckpoints: List<Pair<MileageCheckpoint, Long>> = allCheckpoints.mapIndexed { idx, cp ->
            val effectiveTs = if (cp.source == MileageCheckpointSource.VEHICLE_INITIAL) {
                val nextNonInitialTs = allCheckpoints.drop(idx + 1)
                    .firstOrNull { it.source != MileageCheckpointSource.VEHICLE_CURRENT }
                    ?.timestampMs
                if (nextNonInitialTs != null && nextNonInitialTs > 0L) {
                    min(cp.timestampMs, nextNonInitialTs)
                } else {
                    cp.timestampMs
                }
            } else {
                cp.timestampMs
            }
            cp to effectiveTs
        }

        val inPeriodPairs = timelineCheckpoints.filter { (_, ts) ->
            (rangeStartMs == null || ts >= rangeStartMs) &&
                (rangeEndMs == null || ts <= rangeEndMs)
        }
        val inPeriodCheckpoints = inPeriodPairs.map { it.first }
        val hasInPeriodPositiveSpan = inPeriodCheckpoints.size >= 2 &&
            inPeriodCheckpoints.last().odometerKm > inPeriodCheckpoints.first().odometerKm + EPS

        val scopedCheckpoints: List<MileageCheckpoint> = when {
            hasInPeriodPositiveSpan -> inPeriodCheckpoints
            inPeriodCheckpoints.isNotEmpty() && rangeStartMs != null -> {
                val prior = timelineCheckpoints.lastOrNull { (_, ts) -> ts < rangeStartMs }?.first
                if (prior != null && inPeriodCheckpoints.last().odometerKm > prior.odometerKm + EPS) {
                    listOf(prior) + inPeriodCheckpoints
                } else {
                    emptyList()
                }
            }
            else -> emptyList()
        }

        val rawIntervals = mutableListOf<Pair<MileageCheckpoint, MileageCheckpoint>>()
        for (i in 0 until scopedCheckpoints.size - 1) {
            val start = scopedCheckpoints[i]
            val end = scopedCheckpoints[i + 1]
            if (end.odometerKm > start.odometerKm + EPS) {
                rawIntervals.add(start to end)
            }
        }

        val hasReliableBaseline = rawIntervals.isNotEmpty()
        val baselineStart = if (hasReliableBaseline) rawIntervals.first().first.odometerKm else null
        val baselineEnd = if (hasReliableBaseline) rawIntervals.last().second.odometerKm else null

        val periodAnomalies = mutableListOf<MileageReconciliationAnomaly>()
        if (!hasReliableBaseline) {
            periodAnomalies.add(
                MileageReconciliationAnomaly(
                    type = MileageAnomalyType.NO_RELIABLE_BASELINE,
                    severity = MileageAnomalySeverity.INFO,
                    title = "Ausência de baseline confiável no período",
                    description = "São necessários ao menos dois marcos válidos e crescentes de odômetro no período (ou um marco anterior preservado) para calcular trabalho e uso pessoal definitivos."
                )
            )
        }

        val activeTrips = tripEntries.filter { it.deletedAt == null }
        val scopedWorkIntervals = mutableListOf<WorkInterval>()
        val scopedExplicitPersonalIntervals = mutableListOf<Triple<Long, Double, Double>>()
        val scopedTripIds = mutableSetOf<Long>()
        var inProgressTripsCount = 0

        for (trip in activeTrips) {
            if (!trip.startOdometer.isFinite() || trip.startOdometer < 0.0 || trip.startTimestamp <= 0L) {
                continue
            }
            val endOdo = trip.endOdometer
            val endTs = trip.endTimestamp
            if (endOdo == null || endTs == null) {
                if (rangeEndMs == null || trip.startTimestamp <= rangeEndMs) {
                    inProgressTripsCount++
                    scopedTripIds.add(trip.id)
                }
                continue
            }
            if (!endOdo.isFinite() || endOdo <= trip.startOdometer + EPS || endTs < trip.startTimestamp) {
                continue
            }

            if (rangeEndMs != null && trip.startTimestamp > rangeEndMs) continue
            if (rangeStartMs != null && endTs < rangeStartMs) continue

            val clippedStartOdo: Double
            val clippedEndOdo: Double
            if (endTs > trip.startTimestamp) {
                val effStartTs = max(trip.startTimestamp, rangeStartMs ?: trip.startTimestamp)
                val effEndTs = min(endTs, rangeEndMs ?: endTs)
                if (effEndTs <= effStartTs) continue
                val totalDur = (endTs - trip.startTimestamp).toDouble()
                val startRatio = ((effStartTs - trip.startTimestamp).toDouble() / totalDur).coerceIn(0.0, 1.0)
                val endRatio = ((effEndTs - trip.startTimestamp).toDouble() / totalDur).coerceIn(0.0, 1.0)
                val span = endOdo - trip.startOdometer
                clippedStartOdo = trip.startOdometer + span * startRatio
                clippedEndOdo = trip.startOdometer + span * endRatio
            } else {
                clippedStartOdo = trip.startOdometer
                clippedEndOdo = endOdo
            }

            if (clippedEndOdo <= clippedStartOdo + EPS) continue

            val normalizedPurpose = trip.purpose.trim().uppercase()
            if (normalizedPurpose == PURPOSE_WORK) {
                scopedWorkIntervals.add(
                    WorkInterval(
                        tripIds = listOf(trip.id),
                        startOdometer = clippedStartOdo,
                        endOdometer = clippedEndOdo
                    )
                )
                scopedTripIds.add(trip.id)
            } else if (normalizedPurpose == PURPOSE_PERSONAL) {
                scopedExplicitPersonalIntervals.add(Triple(trip.id, clippedStartOdo, clippedEndOdo))
                scopedTripIds.add(trip.id)
            }
        }

        val mergedWorkIntervals = mergeWorkIntervals(scopedWorkIntervals)

        val reconciledIntervals = rawIntervals.mapIndexed { index, (startCp, endCp) ->
            val ckStart = startCp.odometerKm
            val ckEnd = endCp.odometerKm
            val intervalTotal = sanitizeNonNegative(ckEnd - ckStart)

            val segments = mutableListOf<WorkMileageSegment>()
            var rawWorkSum = 0.0
            for (work in mergedWorkIntervals) {
                val overlapStart = max(ckStart, work.startOdometer)
                val overlapEnd = min(ckEnd, work.endOdometer)
                if (overlapEnd > overlapStart + EPS) {
                    val clipped = sanitizeNonNegative(overlapEnd - overlapStart)
                    rawWorkSum += clipped
                    segments.add(
                        WorkMileageSegment(
                            tripIds = work.tripIds,
                            startOdometer = overlapStart,
                            endOdometer = overlapEnd,
                            clippedKm = clipped
                        )
                    )
                }
            }

            val intervalWork = clampWorkToTotal(rawWorkSum, intervalTotal)
            val intervalPersonal = sanitizeNonNegative(intervalTotal - intervalWork)

            val intervalExplicitPersonalKm = sanitizeNonNegative(
                scopedExplicitPersonalIntervals.sumOf { (_, pStart, pEnd) ->
                    val oStart = max(ckStart, pStart)
                    val oEnd = min(ckEnd, pEnd)
                    if (oEnd > oStart + EPS) oEnd - oStart else 0.0
                }
            )

            ReconciledMileageInterval(
                index = index + 1,
                startCheckpoint = startCp,
                endCheckpoint = endCp,
                startOdometer = ckStart,
                endOdometer = ckEnd,
                startTimestampMs = startCp.timestampMs,
                endTimestampMs = endCp.timestampMs,
                totalKm = intervalTotal,
                workKm = intervalWork,
                personalKm = intervalPersonal,
                explicitPersonalTripsKm = intervalExplicitPersonalKm,
                workSegments = segments,
                isOpenCurrentInterval = endCp.source == MileageCheckpointSource.VEHICLE_CURRENT
            )
        }

        val totalKm = sanitizeNonNegative(reconciledIntervals.sumOf { it.totalKm })
        val rawTotalWorkKm = reconciledIntervals.sumOf { it.workKm }
        val totalWorkKm = clampWorkToTotal(rawTotalWorkKm, totalKm)
        val totalPersonalKm = sanitizeNonNegative(totalKm - totalWorkKm)

        val workPct = if (totalKm > EPS) ((totalWorkKm / totalKm) * 100.0).coerceIn(0.0, 100.0) else 0.0
        val personalPct = if (totalKm > EPS) (100.0 - workPct).coerceIn(0.0, 100.0) else 0.0

        val validWorkTripsCount = if (hasReliableBaseline) {
            reconciledIntervals.flatMap { it.workSegments }.flatMap { it.tripIds }.distinct().size
        } else {
            0
        }
        val explicitPersonalInBaseline = if (hasReliableBaseline) {
            scopedExplicitPersonalIntervals.filter { (_, pStart, pEnd) ->
                rawIntervals.any { (s, e) -> min(e.odometerKm, pEnd) > max(s.odometerKm, pStart) + EPS }
            }
        } else {
            emptyList()
        }
        val explicitPersonalTripsCount = explicitPersonalInBaseline.size
        val explicitPersonalTripsKm = sanitizeNonNegative(
            reconciledIntervals.sumOf { it.explicitPersonalTripsKm }
        )

        val scopedFuelIds = scopedCheckpoints
            .filter { it.source == MileageCheckpointSource.FUEL_FULL || it.source == MileageCheckpointSource.FUEL_PARTIAL }
            .mapNotNull { it.sourceRecordId }
            .toSet()

        fullResult.anomalies.forEach { anomaly ->
            if (anomaly.type == MileageAnomalyType.NO_RELIABLE_BASELINE) return@forEach
            val matchesTrip = anomaly.tripIds.any { it in scopedTripIds }
            val matchesFuel = anomaly.fuelEntryIds.any { it in scopedFuelIds }
            if (matchesTrip || matchesFuel) {
                periodAnomalies.add(anomaly)
            }
        }

        return MileageReconciliationResult(
            hasReliableBaseline = hasReliableBaseline,
            baselineStartOdometer = baselineStart,
            baselineEndOdometer = baselineEnd,
            checkpoints = scopedCheckpoints,
            intervals = reconciledIntervals,
            totalKm = totalKm,
            workKm = totalWorkKm,
            personalKm = totalPersonalKm,
            workPercentage = workPct,
            personalPercentage = personalPct,
            validWorkTripsCount = validWorkTripsCount,
            explicitPersonalTripsCount = explicitPersonalTripsCount,
            explicitPersonalTripsKm = explicitPersonalTripsKm,
            inProgressTripsCount = inProgressTripsCount,
            ignoredInvalidTripsCount = fullResult.ignoredInvalidTripsCount,
            anomalies = periodAnomalies
        )
    }

    private fun validateMaintenanceAnchorsAgainstFuel(
        sortedMaintenances: List<MaintenanceEntryEntity>,
        sortedFuel: List<FuelEntryEntity>,
        anomalies: MutableList<MileageReconciliationAnomaly>
    ) {
        for (maint in sortedMaintenances) {
            val priorFuel = sortedFuel.lastOrNull { it.timestamp < maint.timestamp }
            val nextFuel = sortedFuel.firstOrNull { it.timestamp > maint.timestamp }
            if (priorFuel != null && maint.odometer < priorFuel.odometer - EPS) {
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.INCONSISTENT_INTERVAL,
                        severity = MileageAnomalySeverity.WARNING,
                        title = "Âncora de manutenção abaixo do abastecimento anterior",
                        description = "Manutenção #${maint.id} (${maint.odometer} km) é posterior ao abastecimento #${priorFuel.id} (${priorFuel.odometer} km), mas possui odômetro inferior.",
                        fuelEntryIds = listOf(priorFuel.id),
                        maintenanceEntryIds = listOf(maint.id)
                    )
                )
            } else if (nextFuel != null && maint.odometer > nextFuel.odometer + EPS) {
                anomalies.add(
                    MileageReconciliationAnomaly(
                        type = MileageAnomalyType.INCONSISTENT_INTERVAL,
                        severity = MileageAnomalySeverity.WARNING,
                        title = "Âncora de manutenção acima do abastecimento posterior",
                        description = "Manutenção #${maint.id} (${maint.odometer} km) é anterior ao abastecimento #${nextFuel.id} (${nextFuel.odometer} km), mas possui odômetro superior.",
                        fuelEntryIds = listOf(nextFuel.id),
                        maintenanceEntryIds = listOf(maint.id)
                    )
                )
            }
        }
    }

    private fun detectDuplicateAndOverlappingTrips(
        validCompletedTrips: List<ValidTripRecord>,
        inProgressTrips: List<TripEntryEntity>,
        anomalies: MutableList<MileageReconciliationAnomaly>
    ): Set<Pair<Long, Long>> {
        val duplicatePairs = mutableSetOf<Pair<Long, Long>>()

        for (i in validCompletedTrips.indices) {
            val a = validCompletedTrips[i]
            for (j in i + 1 until validCompletedTrips.size) {
                val b = validCompletedTrips[j]

                val sameStartOdo = abs(a.startOdometer - b.startOdometer) <= EPS
                val sameEndOdo = abs(a.endOdometer - b.endOdometer) <= EPS
                val samePurpose = a.trip.purpose.trim().equals(b.trip.purpose.trim(), ignoreCase = true)
                val sameStartTs = a.startTimestamp == b.startTimestamp && a.endTimestamp == b.endTimestamp

                val isDuplicate = (sameStartOdo && sameEndOdo && samePurpose && (a.endOdometer > a.startOdometer + EPS || sameStartTs)) ||
                    (sameStartOdo && sameEndOdo && sameStartTs)

                if (isDuplicate) {
                    val key = min(a.trip.id, b.trip.id) to max(a.trip.id, b.trip.id)
                    duplicatePairs.add(key)
                    anomalies.add(
                        MileageReconciliationAnomaly(
                            type = MileageAnomalyType.DUPLICATE_TRIP,
                            severity = MileageAnomalySeverity.WARNING,
                            title = "Deslocamentos duplicados detectados",
                            description = "Os deslocamentos #${a.trip.id} e #${b.trip.id} possuem o mesmo trecho (${a.startOdometer}–${a.endOdometer} km). A quilometragem não será duplicada.",
                            tripIds = listOf(a.trip.id, b.trip.id)
                        )
                    )
                    continue
                }

                val odoOverlap = min(a.endOdometer, b.endOdometer) - max(a.startOdometer, b.startOdometer) > EPS
                val timeOverlap = (a.endTimestamp > a.startTimestamp && b.endTimestamp > b.startTimestamp) &&
                    (min(a.endTimestamp, b.endTimestamp) > max(a.startTimestamp, b.startTimestamp))

                if (odoOverlap || timeOverlap) {
                    val detail = when {
                        odoOverlap && timeOverlap -> "odômetro e janela de horário"
                        odoOverlap -> "faixa de odômetro"
                        else -> "janela de horário"
                    }
                    anomalies.add(
                        MileageReconciliationAnomaly(
                            type = MileageAnomalyType.OVERLAPPING_TRIPS,
                            severity = MileageAnomalySeverity.WARNING,
                            title = "Sobreposição entre deslocamentos",
                            description = "Os deslocamentos #${a.trip.id} (${a.startOdometer}–${a.endOdometer} km) e #${b.trip.id} (${b.startOdometer}–${b.endOdometer} km) se sobrepõem em $detail.",
                            tripIds = listOf(a.trip.id, b.trip.id)
                        )
                    )
                }
            }
        }

        // Verifica duplicidade/sobreposição envolvendo múltiplos deslocamentos em andamento (caso existam em histórico)
        for (i in inProgressTrips.indices) {
            val a = inProgressTrips[i]
            for (j in i + 1 until inProgressTrips.size) {
                val b = inProgressTrips[j]
                val sameStart = abs(a.startOdometer - b.startOdometer) <= EPS && a.startTimestamp == b.startTimestamp
                if (sameStart) {
                    anomalies.add(
                        MileageReconciliationAnomaly(
                            type = MileageAnomalyType.DUPLICATE_TRIP,
                            severity = MileageAnomalySeverity.WARNING,
                            title = "Deslocamentos em andamento duplicados",
                            description = "Os deslocamentos em andamento #${a.id} e #${b.id} possuem mesmo odômetro e horário inicial.",
                            tripIds = listOf(a.id, b.id)
                        )
                    )
                } else {
                    anomalies.add(
                        MileageReconciliationAnomaly(
                            type = MileageAnomalyType.OVERLAPPING_TRIPS,
                            severity = MileageAnomalySeverity.WARNING,
                            title = "Múltiplos deslocamentos em andamento simultâneos",
                            description = "Os deslocamentos #${a.id} e #${b.id} estão simultaneamente em andamento.",
                            tripIds = listOf(a.id, b.id)
                        )
                    )
                }
            }
        }

        return duplicatePairs
    }

    private fun mergeWorkIntervals(intervals: List<WorkInterval>): List<WorkInterval> {
        if (intervals.isEmpty()) return emptyList()
        val sorted = intervals.sortedWith(
            compareBy<WorkInterval>({ it.startOdometer }, { it.endOdometer })
        )
        val merged = mutableListOf<WorkInterval>()
        var current = sorted.first()
        for (i in 1 until sorted.size) {
            val next = sorted[i]
            if (next.startOdometer <= current.endOdometer + EPS) {
                current = WorkInterval(
                    tripIds = (current.tripIds + next.tripIds).distinct(),
                    startOdometer = current.startOdometer,
                    endOdometer = max(current.endOdometer, next.endOdometer)
                )
            } else {
                merged.add(current)
                current = next
            }
        }
        merged.add(current)
        return merged
    }

    private fun clampWorkToTotal(rawWork: Double, total: Double): Double {
        if (total <= EPS || rawWork <= EPS) return 0.0
        if (rawWork >= total - EPS) return total
        return sanitizeNonNegative(rawWork.coerceIn(0.0, total))
    }

    private fun sanitizeNonNegative(value: Double): Double {
        if (!value.isFinite() || value <= EPS) return 0.0
        return value
    }
}
