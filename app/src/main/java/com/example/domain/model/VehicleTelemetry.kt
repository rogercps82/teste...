package com.example.domain.model

data class VehicleTelemetry(
    val currentOdometer: Double = 0.0,
    val totalDrivenKm: Double = 0.0,
    val fuelEntriesCount: Int = 0,
    val totalLitersSupplied: Double = 0.0,
    val totalFuelSpent: Double = 0.0,
    val monthFuelLiters: Double = 0.0,
    val monthFuelSpent: Double = 0.0,
    val realKmL: Double? = null,
    val costPerKm: Double? = null,
    val avgPricePerLiter: Double? = null,
    val measurementsCount: Int = 0,
    val pendingMaintenanceCount: Int = 0,
    val totalMaintenanceRecords: Int = 0,
    val financialEntriesCount: Int = 0,
    val totalExpensesSpent: Double = 0.0,
    val tripsCount: Int = 0,
    val lastOdometerUpdateTimestamp: Long = 0L,
    val lastBackupTimestamp: Long = 0L
)

data class ModuleReadiness(
    val id: String,
    val title: String,
    val subtitle: String,
    val iconName: String,
    val recordsCount: Int,
    val isReady: Boolean = true,
    val badgeText: String = "PRONTO (FASE 2)"
)
