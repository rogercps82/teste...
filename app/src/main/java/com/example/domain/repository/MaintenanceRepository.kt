package com.example.domain.repository

import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import kotlinx.coroutines.flow.Flow

interface MaintenanceRepository {
    fun getAllPlans(): Flow<List<MaintenancePlanEntity>>
    fun getAllHistory(): Flow<List<MaintenanceEntryEntity>>
    suspend fun ensureDefaultPlansExist()
    suspend fun getPlanById(id: Long): MaintenancePlanEntity?
    suspend fun savePlan(plan: MaintenancePlanEntity): Long
    suspend fun deleteCustomPlan(planId: Long)
    suspend fun confirmMaintenanceCompletion(
        planId: Long,
        completedDate: Long,
        completedKm: Double,
        paidValue: Double?,
        workshop: String,
        notes: String,
        isCorrective: Boolean = false
    ): Long
    suspend fun confirmBulkMaintenanceCompletion(
        planIds: List<Long>,
        completedDate: Long,
        completedKm: Double,
        totalPaidValue: Double?,
        workshop: String,
        notes: String,
        isCorrective: Boolean = false
    ): Int
    suspend fun addAdditionalMaintenanceEntry(
        title: String,
        completedDate: Long,
        completedKm: Double,
        paidValue: Double?,
        workshop: String,
        notes: String,
        isCorrective: Boolean = false
    ): Long
    suspend fun addTireInspectionEntries(
        entries: List<com.example.domain.model.TireInspectionInput>,
        completedDate: Long,
        completedKm: Double
    ): Int
    suspend fun addTireServiceEntry(input: com.example.domain.model.TireServiceInput, completedDate: Long, completedKm: Double): Long
    suspend fun addBatteryInspection(input: com.example.domain.model.BatteryInspectionInput, completedDate: Long, completedKm: Double): Long =
        throw UnsupportedOperationException("Inspeção da bateria não implementada por este repositório.")
    suspend fun updateMaintenanceEntry(entry: MaintenanceEntryEntity)
    suspend fun deleteMaintenanceEntry(id: Long)
    suspend fun copyPlanConfiguration(
        sourcePlanId: Long,
        targetPlanIds: List<Long>,
        criterion: com.example.domain.model.MaintenanceCriterion,
        intervalKm: Double?,
        intervalDays: Int?,
        warningKmBefore: Double?,
        warningDaysBefore: Int?
    ): Int
    suspend fun markPlanNotified(planId: Long, alertKey: String)
}
