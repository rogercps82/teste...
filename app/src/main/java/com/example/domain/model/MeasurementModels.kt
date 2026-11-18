package com.example.domain.model

import com.example.database.entity.MeasurementEntity

/**
 * Categorias estruturadas para o Módulo de Medições do AUTOVEX 2.0.
 */
enum class MeasurementCategory(
    val id: String,
    val label: String,
    val shortLabel: String
) {
    TIRES("PNEUS", "Pneus", "Pneus"),
    ELECTRICAL("ELETRICA", "Sistema Elétrico", "Elétrica"),
    ENGINE("MOTOR", "Motor", "Motor"),
    GENERAL("GERAL", "Geral", "Geral");

    companion object {
        fun fromId(id: String): MeasurementCategory? {
            return entries.find { it.id.equals(id, ignoreCase = true) }
        }
    }
}

/**
 * Componentes identificáveis para medições do veículo.
 * Mantém identificadores padronizados (TIRE_FRONT_LEFT, BATTERY, ENGINE, etc.)
 * e compatibilidade com medições antigas.
 */
enum class MeasurementComponent(
    val id: String,
    val category: MeasurementCategory,
    val measurementType: String,
    val label: String,
    val shortLabel: String,
    val supportedUnits: List<String>,
    val defaultUnit: String,
    val allowsCustomUnit: Boolean = false
) {
    TIRE_FRONT_LEFT(
        id = "TIRE_FRONT_LEFT",
        category = MeasurementCategory.TIRES,
        measurementType = "TIRE_PRESSURE",
        label = "Dianteiro Esquerdo",
        shortLabel = "Diant. Esq.",
        supportedUnits = listOf("PSI", "bar"),
        defaultUnit = "PSI"
    ),
    TIRE_FRONT_RIGHT(
        id = "TIRE_FRONT_RIGHT",
        category = MeasurementCategory.TIRES,
        measurementType = "TIRE_PRESSURE",
        label = "Dianteiro Direito",
        shortLabel = "Diant. Dir.",
        supportedUnits = listOf("PSI", "bar"),
        defaultUnit = "PSI"
    ),
    TIRE_REAR_LEFT(
        id = "TIRE_REAR_LEFT",
        category = MeasurementCategory.TIRES,
        measurementType = "TIRE_PRESSURE",
        label = "Traseiro Esquerdo",
        shortLabel = "Tras. Esq.",
        supportedUnits = listOf("PSI", "bar"),
        defaultUnit = "PSI"
    ),
    TIRE_REAR_RIGHT(
        id = "TIRE_REAR_RIGHT",
        category = MeasurementCategory.TIRES,
        measurementType = "TIRE_PRESSURE",
        label = "Traseiro Direito",
        shortLabel = "Tras. Dir.",
        supportedUnits = listOf("PSI", "bar"),
        defaultUnit = "PSI"
    ),
    TIRE_SPARE(
        id = "TIRE_SPARE",
        category = MeasurementCategory.TIRES,
        measurementType = "TIRE_PRESSURE",
        label = "Estepe",
        shortLabel = "Estepe",
        supportedUnits = listOf("PSI", "bar"),
        defaultUnit = "PSI"
    ),
    BATTERY(
        id = "BATTERY",
        category = MeasurementCategory.ELECTRICAL,
        measurementType = "BATTERY_VOLTAGE",
        label = "Tensão da Bateria",
        shortLabel = "Bateria",
        supportedUnits = listOf("V"),
        defaultUnit = "V"
    ),
    ENGINE_TEMP(
        id = "ENGINE",
        category = MeasurementCategory.ENGINE,
        measurementType = "COOLANT_TEMP",
        label = "Temperatura do Motor",
        shortLabel = "Temp. Motor",
        supportedUnits = listOf("°C"),
        defaultUnit = "°C"
    ),
    OIL_LEVEL(
        id = "OIL_LEVEL",
        category = MeasurementCategory.ENGINE,
        measurementType = "OIL_LEVEL",
        label = "Nível de Óleo",
        shortLabel = "Nível Óleo",
        supportedUnits = listOf("%", "L"),
        defaultUnit = "%"
    ),
    GENERAL(
        id = "GENERAL",
        category = MeasurementCategory.GENERAL,
        measurementType = "GENERAL",
        label = "Medição Personalizada",
        shortLabel = "Geral",
        supportedUnits = listOf("UN", "%", "L", "mm", "PSI", "bar", "V", "°C"),
        defaultUnit = "UN",
        allowsCustomUnit = true
    );

    companion object {
        fun componentsForCategory(category: MeasurementCategory): List<MeasurementComponent> {
            return entries.filter { it.category == category }
        }

        fun fromComponentId(componentId: String): MeasurementComponent? {
            return when {
                componentId.equals("COOLANT", ignoreCase = true) -> ENGINE_TEMP
                else -> entries.find { it.id.equals(componentId, ignoreCase = true) }
            }
        }
    }
}

object MeasurementDomainUtils {

    fun resolveCategory(entry: MeasurementEntity): MeasurementCategory {
        MeasurementComponent.fromComponentId(entry.componentId)?.let { comp ->
            if (comp != MeasurementComponent.GENERAL) {
                return comp.category
            }
        }
        return when {
            entry.measurementType.equals("TIRE_PRESSURE", ignoreCase = true) ||
                entry.measurementType.contains("PNEU", ignoreCase = true) -> MeasurementCategory.TIRES
            entry.measurementType.equals("BATTERY_VOLTAGE", ignoreCase = true) ||
                entry.measurementType.contains("BATERIA", ignoreCase = true) -> MeasurementCategory.ELECTRICAL
            entry.measurementType.equals("COOLANT_TEMP", ignoreCase = true) ||
                entry.measurementType.equals("ENGINE_TEMP", ignoreCase = true) ||
                entry.measurementType.equals("OIL_LEVEL", ignoreCase = true) ||
                entry.measurementType.equals("OIL_TEMP", ignoreCase = true) -> MeasurementCategory.ENGINE
            else -> MeasurementCategory.GENERAL
        }
    }

    fun resolveComponent(entry: MeasurementEntity): MeasurementComponent {
        MeasurementComponent.fromComponentId(entry.componentId)?.let { comp ->
            if (comp != MeasurementComponent.GENERAL) {
                return comp
            }
        }
        return when {
            entry.measurementType.equals("BATTERY_VOLTAGE", ignoreCase = true) -> MeasurementComponent.BATTERY
            entry.measurementType.equals("COOLANT_TEMP", ignoreCase = true) ||
                entry.measurementType.equals("ENGINE_TEMP", ignoreCase = true) -> MeasurementComponent.ENGINE_TEMP
            entry.measurementType.equals("OIL_LEVEL", ignoreCase = true) -> MeasurementComponent.OIL_LEVEL
            else -> MeasurementComponent.GENERAL
        }
    }

    fun getComponentDisplayLabel(entry: MeasurementEntity): String {
        val comp = MeasurementComponent.fromComponentId(entry.componentId)
        if (comp != null && comp != MeasurementComponent.GENERAL) {
            return comp.label
        }
        return when {
            entry.measurementType.equals("TIRE_PRESSURE", ignoreCase = true) ||
                entry.measurementType.contains("PNEU", ignoreCase = true) -> "Pneus (Geral)"
            entry.measurementType.equals("BATTERY_VOLTAGE", ignoreCase = true) -> "Tensão da Bateria"
            entry.measurementType.equals("COOLANT_TEMP", ignoreCase = true) -> "Temperatura do Motor"
            entry.measurementType.equals("OIL_LEVEL", ignoreCase = true) -> "Nível de Óleo"
            entry.measurementType.equals("GENERAL", ignoreCase = true) -> "Medição Geral"
            else -> entry.measurementType
        }
    }

    fun getCategoryDisplayLabel(entry: MeasurementEntity): String {
        return resolveCategory(entry).label
    }

    fun filterMeasurements(
        entries: List<MeasurementEntity>,
        categoryFilter: String,
        componentFilter: String
    ): List<MeasurementEntity> {
        return entries.filter { item ->
            val matchesCategory = if (categoryFilter.equals("TODOS", ignoreCase = true)) {
                true
            } else {
                resolveCategory(item).id.equals(categoryFilter, ignoreCase = true)
            }

            val matchesComponent = if (componentFilter.equals("TODOS", ignoreCase = true)) {
                true
            } else {
                val resolved = resolveComponent(item)
                item.componentId.equals(componentFilter, ignoreCase = true) ||
                    resolved.id.equals(componentFilter, ignoreCase = true)
            }

            matchesCategory && matchesComponent
        }.sortedWith(compareByDescending<MeasurementEntity> { it.timestamp }.thenByDescending { it.id })
    }

    fun parseDecimalInput(raw: String): Double? {
        val normalized = raw.trim().replace(',', '.')
        if (normalized.isEmpty()) return null
        val parsed = normalized.toDoubleOrNull() ?: return null
        return if (parsed.isFinite()) parsed else null
    }

    fun validateMeasurementInput(
        component: MeasurementComponent,
        value: Double?,
        unit: String,
        odometer: Double?,
        timestamp: Long
    ): ValidationResult {
        if (value == null || !value.isFinite()) {
            return ValidationResult.Error("Informe um valor numérico válido para a medição.")
        }

        val trimmedUnit = unit.trim()
        if (trimmedUnit.isEmpty()) {
            return ValidationResult.Error("Selecione ou informe uma unidade válida.")
        }

        when (component.measurementType) {
            "TIRE_PRESSURE" -> {
                if (trimmedUnit !in listOf("PSI", "bar")) {
                    return ValidationResult.Error("Unidade de pressão inválida. Utilize PSI ou bar.")
                }
                if (value <= 0.0) {
                    return ValidationResult.Error("A pressão do pneu deve ser maior que zero.")
                }
                val maxPlausible = if (trimmedUnit == "bar") 20.0 else 300.0
                if (value > maxPlausible) {
                    return ValidationResult.Error("Valor de pressão fora da faixa física aceitável (0 a ${maxPlausible.toInt()} $trimmedUnit).")
                }
            }
            "BATTERY_VOLTAGE" -> {
                if (trimmedUnit != "V") {
                    return ValidationResult.Error("A tensão da bateria deve ser registrada em Volts (V).")
                }
                if (value <= 0.0 || value > 100.0) {
                    return ValidationResult.Error("Informe uma tensão válida em Volts (maior que 0 e até 100 V).")
                }
            }
            "COOLANT_TEMP" -> {
                if (trimmedUnit != "°C") {
                    return ValidationResult.Error("A temperatura do motor deve ser registrada em graus Celsius (°C).")
                }
                if (value < -50.0 || value > 300.0) {
                    return ValidationResult.Error("Temperatura fora da faixa física plausível (-50 °C a 300 °C).")
                }
            }
            "OIL_LEVEL" -> {
                if (trimmedUnit !in listOf("%", "L")) {
                    return ValidationResult.Error("Unidade inválida para nível de óleo. Utilize % ou L.")
                }
                if (trimmedUnit == "%" && (value < 0.0 || value > 100.0)) {
                    return ValidationResult.Error("O nível de óleo em porcentagem deve estar entre 0% e 100%.")
                }
                if (trimmedUnit == "L" && (value < 0.0 || value > 30.0)) {
                    return ValidationResult.Error("Informe um volume de óleo válido em litros.")
                }
            }
            else -> {
                if (value < 0.0) {
                    return ValidationResult.Error("O valor da medição geral não pode ser negativo.")
                }
            }
        }

        if (odometer == null || !odometer.isFinite() || odometer < 0.0) {
            return ValidationResult.Error("Informe uma quilometragem (odômetro) válida.")
        }

        if (timestamp <= 0L) {
            return ValidationResult.Error("Data e horário da medição inválidos.")
        }

        return ValidationResult.Success
    }

    sealed class ValidationResult {
        object Success : ValidationResult()
        data class Error(val message: String) : ValidationResult()
    }
}
