package com.example.core.constants

object AppConstants {
    const val DATABASE_NAME = "autovex_database.db"
    const val SINGLE_VEHICLE_ID = 1L
    const val DATASTORE_NAME = "autovex_preferences"

    // Default Vehicle Setup
    const val DEFAULT_VEHICLE_MODEL = "Sandero 1.0"
    const val DEFAULT_VEHICLE_BRAND = "Renault"
    const val DEFAULT_VEHICLE_YEAR = 2011
    const val DEFAULT_VEHICLE_PLATE = "AVX-2026"
    const val DEFAULT_VEHICLE_FUEL_TYPE = "Flex"
    const val SANDERO_USABLE_CAPACITY_BEFORE_RESERVE_LITERS = 45.0
    const val SANDERO_RESERVE_CAPACITY_LITERS = 5.0
    const val DEFAULT_VEHICLE_TANK_CAPACITY =
        SANDERO_USABLE_CAPACITY_BEFORE_RESERVE_LITERS + SANDERO_RESERVE_CAPACITY_LITERS
    const val DEFAULT_VEHICLE_INITIAL_KM = 231142.0

    // WorkManager & Notifications
    const val BACKUP_WORK_TAG = "autovex_offline_backup_work"
    const val MAINTENANCE_WORK_TAG = "autovex_offline_maintenance_work"
    const val MAINTENANCE_CHANNEL_ID = "autovex_maintenance_alerts"
}
