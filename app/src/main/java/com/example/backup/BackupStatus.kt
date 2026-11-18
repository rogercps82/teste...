package com.example.backup

data class BackupStatus(
    val lastBackupTimestamp: Long = 0L,
    val isAutoBackupScheduled: Boolean = true,
    val lastBackupFileName: String = "",
    val backupSizeBytes: Long = 0L,
    val isOperating: Boolean = false,
    val message: String = ""
)

data class AutovexBackupPayload(
    val version: Int = 2,
    val exportTimestamp: Long = System.currentTimeMillis(),
    val appName: String = "AUTOVEX 2.0",
    val vehicleId: Long = 1L,
    val vehicleBrand: String,
    val vehicleModel: String,
    val vehiclePlate: String,
    val currentOdometer: Double,
    val initialOdometer: Double,
    val totalFuelEntries: Int,
    val totalMaintenanceEntries: Int,
    val totalFinancialEntries: Int
)
