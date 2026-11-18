package com.example.domain.model

import com.example.database.entity.MeasurementEntity
import kotlin.math.abs

/**
 * Estados oficiais de classificação telemétrica do AUTOVEX 2.0 (Etapa 3).
 * Ausência de medição nunca é classificada como NORMAL.
 * Ausência de limites configurados resulta em NO_CONFIG sem gerar alertas.
 */
enum class TelemetryStatus(val label: String) {
    NORMAL("Normal"),
    ATTENTION("Atenção"),
    CRITICAL("Crítico"),
    NO_CONFIG("Sem Configuração"),
    NO_MEASUREMENT("Sem Medição")
}

enum class EvolutionTrend {
    UP,
    DOWN,
    STABLE,
    INSUFFICIENT_DATA
}

enum class EvolutionPeriod(val label: String, val days: Int?) {
    DAYS_7("7 Dias", 7),
    DAYS_30("30 Dias", 30),
    DAYS_90("90 Dias", 90),
    ALL("Tudo", null)
}

enum class MonitoredTelemetryComponent(
    val component: MeasurementComponent,
    val title: String,
    val shortTitle: String,
    val isPressure: Boolean
) {
    TIRE_FRONT_LEFT(MeasurementComponent.TIRE_FRONT_LEFT, "Pneu Dianteiro Esquerdo", "Diant. Esq.", true),
    TIRE_FRONT_RIGHT(MeasurementComponent.TIRE_FRONT_RIGHT, "Pneu Dianteiro Direito", "Diant. Dir.", true),
    TIRE_REAR_LEFT(MeasurementComponent.TIRE_REAR_LEFT, "Pneu Traseiro Esquerdo", "Tras. Esq.", true),
    TIRE_REAR_RIGHT(MeasurementComponent.TIRE_REAR_RIGHT, "Pneu Traseiro Direito", "Tras. Dir.", true),
    TIRE_SPARE(MeasurementComponent.TIRE_SPARE, "Estepe", "Estepe", true),
    BATTERY(MeasurementComponent.BATTERY, "Tensão da Bateria", "Bateria", false),
    ENGINE_TEMP(MeasurementComponent.ENGINE_TEMP, "Temperatura do Motor", "Temp. Motor", false);

    val id: String get() = component.id
    val defaultUnit: String get() = component.defaultUnit

    companion object {
        val tireComponents: List<MonitoredTelemetryComponent> = listOf(
            TIRE_FRONT_LEFT,
            TIRE_FRONT_RIGHT,
            TIRE_REAR_LEFT,
            TIRE_REAR_RIGHT,
            TIRE_SPARE
        )

        fun fromComponentId(id: String): MonitoredTelemetryComponent? {
            return entries.find {
                it.id.equals(id, ignoreCase = true) ||
                    (id.equals("COOLANT", ignoreCase = true) && it == ENGINE_TEMP)
            }
        }
    }
}

/**
 * Configuração individual de limites personalizados para um componente.
 * Não possui valores universais arbitrários: inicia vazia (sem configuração).
 */
data class ComponentThresholdConfig(
    val componentId: String,
    val unit: String,
    val criticalMin: Double? = null,
    val attentionMin: Double? = null,
    val attentionMax: Double? = null,
    val criticalMax: Double? = null
) {
    fun hasAnyLimit(): Boolean {
        return criticalMin != null || attentionMin != null || attentionMax != null || criticalMax != null
    }
}

data class ComponentEvolutionPoint(
    val id: Long,
    val timestamp: Long,
    val value: Double,
    val unit: String,
    val odometer: Double,
    val notes: String
)

data class ComponentTelemetrySnapshot(
    val monitored: MonitoredTelemetryComponent,
    val latestMeasurement: MeasurementEntity?,
    val previousMeasurement: MeasurementEntity?,
    val displayValue: Double?,
    val displayUnit: String,
    val status: TelemetryStatus,
    val thresholdConfig: ComponentThresholdConfig?,
    val evolutionDelta: Double?,
    val evolutionTrend: EvolutionTrend,
    val historyCount: Int
)

data class TelemetryAlertOccurrence(
    val alertKey: String,
    val monitored: MonitoredTelemetryComponent,
    val measurement: MeasurementEntity,
    val status: TelemetryStatus,
    val evaluatedValue: Double,
    val evaluatedUnit: String,
    val thresholdConfig: ComponentThresholdConfig,
    val reasonMessage: String,
    val isAcknowledged: Boolean
)

data class CockpitTelemetrySummary(
    val tireSnapshots: List<ComponentTelemetrySnapshot> = emptyList(),
    val batterySnapshot: ComponentTelemetrySnapshot? = null,
    val engineTempSnapshot: ComponentTelemetrySnapshot? = null,
    val allMonitoredSnapshots: List<ComponentTelemetrySnapshot> = emptyList(),
    val lastMeasurement: MeasurementEntity? = null,
    val activeAlerts: List<TelemetryAlertOccurrence> = emptyList(),
    val unacknowledgedAlertCount: Int = 0
)

object TelemetryDomainUtils {

    const val PSI_PER_BAR = 14.5037738

    fun convertPressure(value: Double, fromUnit: String, toUnit: String): Double {
        if (fromUnit.equals(toUnit, ignoreCase = true)) return value
        return when {
            fromUnit.equals("bar", ignoreCase = true) && toUnit.equals("PSI", ignoreCase = true) ->
                value * PSI_PER_BAR
            fromUnit.equals("PSI", ignoreCase = true) && toUnit.equals("bar", ignoreCase = true) ->
                value / PSI_PER_BAR
            else -> value
        }
    }

    fun convertThresholdUnit(
        config: ComponentThresholdConfig,
        targetUnit: String
    ): ComponentThresholdConfig {
        if (config.unit.equals(targetUnit, ignoreCase = true)) return config
        val canConvert = (config.unit.equals("PSI", ignoreCase = true) || config.unit.equals("bar", ignoreCase = true)) &&
            (targetUnit.equals("PSI", ignoreCase = true) || targetUnit.equals("bar", ignoreCase = true))
        if (!canConvert) return config.copy(unit = targetUnit)

        return config.copy(
            unit = targetUnit,
            criticalMin = config.criticalMin?.let { convertPressure(it, config.unit, targetUnit) },
            attentionMin = config.attentionMin?.let { convertPressure(it, config.unit, targetUnit) },
            attentionMax = config.attentionMax?.let { convertPressure(it, config.unit, targetUnit) },
            criticalMax = config.criticalMax?.let { convertPressure(it, config.unit, targetUnit) }
        )
    }

    fun validateThresholdConfig(config: ComponentThresholdConfig): ValidationResult {
        val values = listOfNotNull(
            config.criticalMin,
            config.attentionMin,
            config.attentionMax,
            config.criticalMax
        )
        if (values.any { !it.isFinite() }) {
            return ValidationResult.Error("Os limites devem ser valores numéricos válidos.")
        }

        val cMin = config.criticalMin
        val aMin = config.attentionMin
        val aMax = config.attentionMax
        val cMax = config.criticalMax

        if (cMin != null && aMin != null && cMin > aMin) {
            return ValidationResult.Error("O mínimo crítico não pode ser maior que o mínimo de atenção.")
        }
        if (aMin != null && aMax != null && aMin > aMax) {
            return ValidationResult.Error("O mínimo de atenção não pode ser maior que o máximo de atenção.")
        }
        if (aMax != null && cMax != null && aMax > cMax) {
            return ValidationResult.Error("O máximo de atenção não pode ser maior que o máximo crítico.")
        }
        if (cMin != null && aMax != null && cMin > aMax) {
            return ValidationResult.Error("O mínimo crítico não pode ser maior que o máximo de atenção.")
        }
        if (cMin != null && cMax != null && cMin > cMax) {
            return ValidationResult.Error("O mínimo crítico não pode ser maior que o máximo crítico.")
        }
        if (aMin != null && cMax != null && aMin > cMax) {
            return ValidationResult.Error("O mínimo de atenção não pode ser maior que o máximo crítico.")
        }

        return ValidationResult.Success
    }

    fun evaluateStatus(
        monitored: MonitoredTelemetryComponent,
        measurement: MeasurementEntity?,
        config: ComponentThresholdConfig?
    ): TelemetryStatus {
        if (measurement == null) {
            return TelemetryStatus.NO_MEASUREMENT
        }
        if (config == null || !config.hasAnyLimit()) {
            return TelemetryStatus.NO_CONFIG
        }

        val valueInConfigUnit = if (monitored.isPressure) {
            convertPressure(measurement.value, measurement.unit, config.unit)
        } else {
            measurement.value
        }

        val isCriticalLow = config.criticalMin != null && valueInConfigUnit <= config.criticalMin
        val isCriticalHigh = config.criticalMax != null && valueInConfigUnit >= config.criticalMax
        if (isCriticalLow || isCriticalHigh) {
            return TelemetryStatus.CRITICAL
        }

        val isAttentionLow = config.attentionMin != null && valueInConfigUnit < config.attentionMin
        val isAttentionHigh = config.attentionMax != null && valueInConfigUnit > config.attentionMax
        if (isAttentionLow || isAttentionHigh) {
            return TelemetryStatus.ATTENTION
        }

        return TelemetryStatus.NORMAL
    }

    fun buildAlertKey(
        monitored: MonitoredTelemetryComponent,
        measurement: MeasurementEntity,
        status: TelemetryStatus
    ): String {
        return "${monitored.id}_${measurement.id}_${measurement.timestamp}_${measurement.value}_${measurement.unit}_${status.name}"
    }

    fun buildCockpitTelemetry(
        measurements: List<MeasurementEntity>,
        limitsByComponentId: Map<String, ComponentThresholdConfig>,
        acknowledgedAlertKeys: Set<String>
    ): CockpitTelemetrySummary {
        val sortedAll = measurements.sortedWith(
            compareByDescending<MeasurementEntity> { it.timestamp }.thenByDescending { it.id }
        )

        val snapshots = MonitoredTelemetryComponent.entries.map { monitored ->
            val componentMeasurements = sortedAll.filter { entry ->
                MeasurementDomainUtils.resolveComponent(entry) == monitored.component
            }
            val latest = componentMeasurements.firstOrNull()
            val previous = componentMeasurements.getOrNull(1)
            val config = limitsByComponentId[monitored.id]
            val status = evaluateStatus(monitored, latest, config)

            val preferredUnit = config?.takeIf { it.hasAnyLimit() }?.unit
                ?: latest?.unit
                ?: monitored.defaultUnit

            val displayVal = latest?.let {
                if (monitored.isPressure) convertPressure(it.value, it.unit, preferredUnit) else it.value
            }

            val (delta, trend) = if (latest != null && previous != null) {
                val latestVal = if (monitored.isPressure) {
                    convertPressure(latest.value, latest.unit, preferredUnit)
                } else {
                    latest.value
                }
                val prevVal = if (monitored.isPressure) {
                    convertPressure(previous.value, previous.unit, preferredUnit)
                } else {
                    previous.value
                }
                val diff = latestVal - prevVal
                val tolerance = if (monitored.isPressure && preferredUnit.equals("bar", ignoreCase = true)) 0.02 else 0.05
                val resolvedTrend = when {
                    abs(diff) < tolerance -> EvolutionTrend.STABLE
                    diff > 0 -> EvolutionTrend.UP
                    else -> EvolutionTrend.DOWN
                }
                diff to resolvedTrend
            } else {
                null to EvolutionTrend.INSUFFICIENT_DATA
            }

            ComponentTelemetrySnapshot(
                monitored = monitored,
                latestMeasurement = latest,
                previousMeasurement = previous,
                displayValue = displayVal,
                displayUnit = preferredUnit,
                status = status,
                thresholdConfig = config,
                evolutionDelta = delta,
                evolutionTrend = trend,
                historyCount = componentMeasurements.size
            )
        }

        val alertsMap = linkedMapOf<String, TelemetryAlertOccurrence>()
        for (snapshot in snapshots) {
            val latest = snapshot.latestMeasurement ?: continue
            val config = snapshot.thresholdConfig ?: continue
            if (snapshot.status == TelemetryStatus.ATTENTION || snapshot.status == TelemetryStatus.CRITICAL) {
                val evaluatedVal = if (snapshot.monitored.isPressure) {
                    convertPressure(latest.value, latest.unit, config.unit)
                } else {
                    latest.value
                }
                val alertKey = buildAlertKey(snapshot.monitored, latest, snapshot.status)
                if (!alertsMap.containsKey(alertKey)) {
                    alertsMap[alertKey] = TelemetryAlertOccurrence(
                        alertKey = alertKey,
                        monitored = snapshot.monitored,
                        measurement = latest,
                        status = snapshot.status,
                        evaluatedValue = evaluatedVal,
                        evaluatedUnit = config.unit,
                        thresholdConfig = config,
                        reasonMessage = buildAlertReason(evaluatedVal, config, snapshot.status),
                        isAcknowledged = alertKey in acknowledgedAlertKeys
                    )
                }
            }
        }

        val activeAlerts = alertsMap.values.sortedWith(
            compareBy<TelemetryAlertOccurrence> { it.isAcknowledged }
                .thenByDescending { it.status == TelemetryStatus.CRITICAL }
                .thenByDescending { it.measurement.timestamp }
        )

        val tireIds = MonitoredTelemetryComponent.tireComponents.map { it.id }.toSet()
        return CockpitTelemetrySummary(
            tireSnapshots = snapshots.filter { it.monitored.id in tireIds },
            batterySnapshot = snapshots.find { it.monitored == MonitoredTelemetryComponent.BATTERY },
            engineTempSnapshot = snapshots.find { it.monitored == MonitoredTelemetryComponent.ENGINE_TEMP },
            allMonitoredSnapshots = snapshots,
            lastMeasurement = sortedAll.firstOrNull(),
            activeAlerts = activeAlerts,
            unacknowledgedAlertCount = activeAlerts.count { !it.isAcknowledged }
        )
    }

    private fun buildAlertReason(
        value: Double,
        config: ComponentThresholdConfig,
        status: TelemetryStatus
    ): String {
        val decimals = if (config.unit.equals("bar", ignoreCase = true) || config.unit == "V") 2 else 1
        val formattedVal = "%.${decimals}f %s".format(value, config.unit)
        return when {
            status == TelemetryStatus.CRITICAL && config.criticalMin != null && value <= config.criticalMin ->
                "Leitura crítica abaixo do mínimo (${"%.${decimals}f".format(config.criticalMin)} ${config.unit}): $formattedVal"
            status == TelemetryStatus.CRITICAL && config.criticalMax != null && value >= config.criticalMax ->
                "Leitura crítica acima do máximo (${"%.${decimals}f".format(config.criticalMax)} ${config.unit}): $formattedVal"
            status == TelemetryStatus.ATTENTION && config.attentionMin != null && value < config.attentionMin ->
                "Abaixo do limite de atenção (${"%.${decimals}f".format(config.attentionMin)} ${config.unit}): $formattedVal"
            status == TelemetryStatus.ATTENTION && config.attentionMax != null && value > config.attentionMax ->
                "Acima do limite de atenção (${"%.${decimals}f".format(config.attentionMax)} ${config.unit}): $formattedVal"
            else -> "Leitura fora da faixa configurada: $formattedVal"
        }
    }

    fun buildEvolutionSeries(
        measurements: List<MeasurementEntity>,
        component: MeasurementComponent,
        period: EvolutionPeriod,
        targetUnit: String? = null,
        referenceTimeMs: Long = System.currentTimeMillis()
    ): List<ComponentEvolutionPoint> {
        val minTs = period.days?.let { days ->
            referenceTimeMs - days.toLong() * 24L * 60L * 60L * 1000L
        } ?: Long.MIN_VALUE

        val filtered = measurements.filter { entry ->
            MeasurementDomainUtils.resolveComponent(entry) == component &&
                entry.timestamp >= minTs
        }.sortedWith(compareBy<MeasurementEntity> { it.timestamp }.thenBy { it.id })

        if (filtered.isEmpty()) return emptyList()

        val resolvedUnit = targetUnit
            ?: filtered.last().unit

        val isPressureComponent = component.measurementType == "TIRE_PRESSURE"

        return filtered.map { entry ->
            val normalizedVal = if (isPressureComponent) {
                convertPressure(entry.value, entry.unit, resolvedUnit)
            } else {
                entry.value
            }
            val pointUnit = if (isPressureComponent) resolvedUnit else entry.unit
            ComponentEvolutionPoint(
                id = entry.id,
                timestamp = entry.timestamp,
                value = normalizedVal,
                unit = pointUnit,
                odometer = entry.odometer,
                notes = entry.notes
            )
        }
    }

    sealed class ValidationResult {
        object Success : ValidationResult()
        data class Error(val message: String) : ValidationResult()
    }
}
