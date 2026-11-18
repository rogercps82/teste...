package com.example.domain.model

import com.example.database.entity.MaintenancePlanEntity
import java.util.Calendar
import kotlin.math.ceil

enum class MaintenanceCriterion(val id: String, val label: String) {
    NONE("NONE", "Não configurado"),
    KM("KM", "Por Quilometragem"),
    DATE("DATE", "Por Data"),
    BOTH("BOTH", "Quilometragem e Data");

    companion object {
        fun fromId(id: String?): MaintenanceCriterion {
            return entries.find { it.id.equals(id, ignoreCase = true) } ?: NONE
        }
    }
}

enum class MaintenanceDueStatus(val label: String) {
    NOT_CONFIGURED("Sem configuração"),
    UP_TO_DATE("Manutenção em dia"),
    UPCOMING("Manutenção próxima"),
    OVERDUE("Manutenção vencida")
}

data class MaintenancePlanStatusSnapshot(
    val plan: MaintenancePlanEntity,
    val criterion: MaintenanceCriterion,
    val status: MaintenanceDueStatus,
    val kmRemaining: Double?,
    val daysRemaining: Int?,
    val triggeredReasons: List<String>
)

data class MaintenanceCockpitSummary(
    val nextMaintenance: MaintenancePlanStatusSnapshot? = null,
    val alertItems: List<MaintenancePlanStatusSnapshot> = emptyList(),
    val overdueCount: Int = 0,
    val upcomingCount: Int = 0,
    val configuredCount: Int = 0
)

object DefaultMaintenanceCatalog {
    data class DefaultItem(val itemKey: String, val name: String)

    val standardItems: List<DefaultItem> = listOf(
        DefaultItem("ENGINE_OIL", "Troca de óleo do motor"),
        DefaultItem("OIL_FILTER", "Filtro de óleo"),
        DefaultItem("AIR_FILTER", "Filtro de ar do motor"),
        DefaultItem("FUEL_FILTER", "Filtro de combustível"),
        DefaultItem("AC_FILTER", "Filtro de ar-condicionado")
    )

    fun createUnconfiguredDefaultPlans(nowMillis: Long = System.currentTimeMillis()): List<MaintenancePlanEntity> {
        return standardItems.map { item ->
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = item.itemKey,
                name = item.name,
                isCustom = false,
                criterion = MaintenanceCriterion.NONE.id,
                createdAt = nowMillis,
                updatedAt = nowMillis
            )
        }
    }
}

object MaintenanceDomainUtils {

    const val DAY_MS = 24L * 60L * 60L * 1000L

    sealed class ValidationResult {
        object Success : ValidationResult()
        data class Error(val message: String) : ValidationResult()
    }

    fun parseDecimalInput(raw: String): Double? {
        val cleaned = raw.trim().replace(",", ".")
        if (cleaned.isEmpty()) return null
        return cleaned.toDoubleOrNull()?.takeIf { it.isFinite() }
    }

    fun calculateNextDueKm(
        baseKm: Double?,
        criterion: MaintenanceCriterion,
        intervalKm: Double?
    ): Double? {
        if (criterion != MaintenanceCriterion.KM && criterion != MaintenanceCriterion.BOTH) return null
        if (baseKm == null || intervalKm == null || intervalKm <= 0.0) return null
        return baseKm + intervalKm
    }

    fun calculateNextDueDate(
        baseDateMillis: Long?,
        criterion: MaintenanceCriterion,
        intervalDays: Int?
    ): Long? {
        if (criterion != MaintenanceCriterion.DATE && criterion != MaintenanceCriterion.BOTH) return null
        if (baseDateMillis == null || intervalDays == null || intervalDays <= 0) return null
        val cal = Calendar.getInstance()
        cal.timeInMillis = baseDateMillis
        cal.add(Calendar.DAY_OF_YEAR, intervalDays)
        return cal.timeInMillis
    }

    fun validatePlanInput(
        name: String,
        criterion: MaintenanceCriterion,
        intervalKm: Double?,
        intervalDays: Int?,
        lastKm: Double?,
        nextDueKm: Double?,
        lastDate: Long?,
        nextDueDate: Long?,
        warningKmBefore: Double? = null,
        warningDaysBefore: Int? = null
    ): ValidationResult {
        if (name.trim().isEmpty()) {
            return ValidationResult.Error("Informe o nome do serviço ou componente.")
        }
        if (lastKm != null && lastKm < 0.0) {
            return ValidationResult.Error("A quilometragem da última manutenção não pode ser negativa.")
        }
        if (warningKmBefore != null && warningKmBefore <= 0.0) {
            return ValidationResult.Error("A antecedência de aviso por km deve ser maior que zero.")
        }
        if (warningDaysBefore != null && warningDaysBefore <= 0) {
            return ValidationResult.Error("A antecedência de aviso por dias deve ser maior que zero.")
        }

        val tracksKm = criterion == MaintenanceCriterion.KM || criterion == MaintenanceCriterion.BOTH
        val tracksDate = criterion == MaintenanceCriterion.DATE || criterion == MaintenanceCriterion.BOTH

        if (tracksKm) {
            val hasIntervalKm = intervalKm != null && intervalKm > 0.0
            val hasNextKm = nextDueKm != null && nextDueKm > 0.0
            if (!hasIntervalKm && !hasNextKm) {
                return ValidationResult.Error("Informe o intervalo em km ou a próxima quilometragem prevista.")
            }
            if (intervalKm != null && intervalKm <= 0.0) {
                return ValidationResult.Error("O intervalo por quilometragem deve ser maior que zero.")
            }
            if (lastKm != null && nextDueKm != null && nextDueKm <= lastKm) {
                return ValidationResult.Error("A próxima quilometragem prevista deve ser maior que a da última manutenção.")
            }
        }

        if (tracksDate) {
            val hasIntervalDays = intervalDays != null && intervalDays > 0
            val hasNextDate = nextDueDate != null && nextDueDate > 0L
            if (!hasIntervalDays && !hasNextDate) {
                return ValidationResult.Error("Informe o intervalo em dias ou a próxima data prevista.")
            }
            if (intervalDays != null && intervalDays <= 0) {
                return ValidationResult.Error("O intervalo em dias deve ser maior que zero.")
            }
            if (lastDate != null && nextDueDate != null && nextDueDate <= lastDate) {
                return ValidationResult.Error("A próxima data prevista deve ser posterior à última manutenção.")
            }
        }

        return ValidationResult.Success
    }

    fun evaluatePlanStatus(
        plan: MaintenancePlanEntity,
        currentVehicleKm: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): MaintenancePlanStatusSnapshot {
        val criterion = MaintenanceCriterion.fromId(plan.criterion)
        val reasons = mutableListOf<String>()

        val tracksKm = (criterion == MaintenanceCriterion.KM || criterion == MaintenanceCriterion.BOTH) &&
            plan.nextDueKm != null
        val tracksDate = (criterion == MaintenanceCriterion.DATE || criterion == MaintenanceCriterion.BOTH) &&
            plan.nextDueDate != null

        var kmStatus: MaintenanceDueStatus? = null
        var kmRemaining: Double? = null
        if (tracksKm) {
            val dueKm = plan.nextDueKm!!
            val remaining = dueKm - currentVehicleKm
            kmRemaining = remaining
            val warningKm = plan.warningKmBefore?.takeIf { it > 0.0 }
                ?: plan.intervalKm?.let { (it * 0.10).coerceIn(100.0, 1000.0) }
                ?: 500.0
            kmStatus = when {
                remaining <= 0.0 -> {
                    reasons.add("Quilometragem vencida")
                    MaintenanceDueStatus.OVERDUE
                }
                remaining <= warningKm -> {
                    reasons.add("Quilometragem próxima do vencimento")
                    MaintenanceDueStatus.UPCOMING
                }
                else -> MaintenanceDueStatus.UP_TO_DATE
            }
        }

        var dateStatus: MaintenanceDueStatus? = null
        var daysRemaining: Int? = null
        if (tracksDate) {
            val dueDate = plan.nextDueDate!!
            val diffMs = dueDate - nowMillis
            val remainingDays = if (diffMs >= 0L) {
                ceil(diffMs.toDouble() / DAY_MS.toDouble()).toInt()
            } else {
                -ceil((-diffMs).toDouble() / DAY_MS.toDouble()).toInt()
            }
            daysRemaining = remainingDays
            val warningDays = plan.warningDaysBefore?.takeIf { it > 0 }
                ?: plan.intervalDays?.let { (it * 0.10).toInt().coerceIn(3, 30) }
                ?: 7
            dateStatus = when {
                diffMs <= 0L -> {
                    reasons.add("Data de manutenção vencida")
                    MaintenanceDueStatus.OVERDUE
                }
                remainingDays <= warningDays -> {
                    reasons.add("Data próxima do vencimento")
                    MaintenanceDueStatus.UPCOMING
                }
                else -> MaintenanceDueStatus.UP_TO_DATE
            }
        }

        val combinedStatus = when {
            kmStatus == null && dateStatus == null -> MaintenanceDueStatus.NOT_CONFIGURED
            kmStatus == MaintenanceDueStatus.OVERDUE || dateStatus == MaintenanceDueStatus.OVERDUE ->
                MaintenanceDueStatus.OVERDUE
            kmStatus == MaintenanceDueStatus.UPCOMING || dateStatus == MaintenanceDueStatus.UPCOMING ->
                MaintenanceDueStatus.UPCOMING
            else -> MaintenanceDueStatus.UP_TO_DATE
        }

        return MaintenancePlanStatusSnapshot(
            plan = plan,
            criterion = criterion,
            status = combinedStatus,
            kmRemaining = kmRemaining,
            daysRemaining = daysRemaining,
            triggeredReasons = reasons
        )
    }

    fun buildAlertKey(snapshot: MaintenancePlanStatusSnapshot): String {
        val plan = snapshot.plan
        return "${plan.itemKey}_${snapshot.status.name}_${plan.nextDueKm}_${plan.nextDueDate}"
    }

    fun buildCockpitSummary(
        plans: List<MaintenancePlanEntity>,
        currentVehicleKm: Double,
        nowMillis: Long = System.currentTimeMillis()
    ): MaintenanceCockpitSummary {
        val snapshots = plans.map { evaluatePlanStatus(it, currentVehicleKm, nowMillis) }
        val configured = snapshots.filter { it.status != MaintenanceDueStatus.NOT_CONFIGURED }
        val alerts = configured
            .filter { it.status == MaintenanceDueStatus.OVERDUE || it.status == MaintenanceDueStatus.UPCOMING }
            .sortedWith(
                compareBy<MaintenancePlanStatusSnapshot>(
                    { if (it.status == MaintenanceDueStatus.OVERDUE) 0 else 1 },
                    { it.kmRemaining ?: Double.MAX_VALUE },
                    { it.daysRemaining ?: Int.MAX_VALUE }
                )
            )

        val nextDue = configured.minWithOrNull(
            compareBy<MaintenancePlanStatusSnapshot>(
                {
                    when (it.status) {
                        MaintenanceDueStatus.OVERDUE -> 0
                        MaintenanceDueStatus.UPCOMING -> 1
                        MaintenanceDueStatus.UP_TO_DATE -> 2
                        MaintenanceDueStatus.NOT_CONFIGURED -> 3
                    }
                },
                { it.kmRemaining ?: Double.MAX_VALUE },
                { it.daysRemaining ?: Int.MAX_VALUE }
            )
        )

        return MaintenanceCockpitSummary(
            nextMaintenance = nextDue,
            alertItems = alerts,
            overdueCount = alerts.count { it.status == MaintenanceDueStatus.OVERDUE },
            upcomingCount = alerts.count { it.status == MaintenanceDueStatus.UPCOMING },
            configuredCount = configured.size
        )
    }
}
