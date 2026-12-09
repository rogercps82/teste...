package com.example

import android.app.Application
import com.example.backup.BackupWorker
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.domain.repository.VehicleRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class AutovexApplication : Application() {

    lateinit var database: AutovexDatabase
        private set

    lateinit var preferencesManager: PreferencesManager
        private set

    lateinit var vehicleRepository: VehicleRepository
        private set

    lateinit var fuelRepository: com.example.domain.repository.FuelRepository
        private set

    lateinit var measurementRepository: com.example.domain.repository.MeasurementRepository
        private set

    lateinit var maintenanceRepository: com.example.domain.repository.MaintenanceRepository
        private set

    lateinit var financialRepository: com.example.domain.repository.FinancialRepository
        private set

    lateinit var tollRepository: com.example.domain.repository.TollRepository
        private set

    lateinit var tripRepository: com.example.domain.repository.TripRepository
        private set

    lateinit var revenueRepository: com.example.domain.repository.RevenueRepository
        private set

    lateinit var kmRateConfigRepository: com.example.domain.repository.KmRateConfigRepository
        private set

    val tripOperationalCoordinator: com.example.features.trips.TripOperationalCoordinator by lazy {
        com.example.features.trips.TripOperationalCoordinator()
    }

    val tripGpsTrackingCoordinator: com.example.features.trips.gps.TripGpsTrackingCoordinator by lazy {
        com.example.features.trips.gps.TripGpsTrackingCoordinator(
            context = this,
            preferencesManager = preferencesManager
        )
    }

    val obdConnectionCoordinator: com.example.features.obd.ObdConnectionCoordinator by lazy {
        com.example.features.obd.ObdConnectionCoordinator(
            gateway = com.example.features.obd.AndroidBluetoothObdManager(this),
            preferencesManager = preferencesManager
        )
    }

    val tripPerformanceTelemetryRecorder: com.example.features.trips.TripPerformanceTelemetryRecorder by lazy {
        com.example.features.trips.TripPerformanceTelemetryRecorder()
    }

    val adxPairingManager: com.example.adx.AdxPairingManager by lazy {
        com.example.adx.AdxPairingManager(database = database)
    }

    val adxPackageExporter: com.example.adx.AdxPackageExporter by lazy {
        com.example.adx.AdxPackageExporter(
            context = this,
            database = database,
            pairingManager = adxPairingManager
        )
    }

    val adxReceiptProcessor: com.example.adx.AdxReceiptProcessor by lazy {
        com.example.adx.AdxReceiptProcessor(
            context = this,
            database = database,
            pairingManager = adxPairingManager
        )
    }

    val historicalAdxImportManager: com.example.adx.HistoricalAdxImportManager by lazy {
        com.example.adx.HistoricalAdxImportManager(
            context = this,
            database = database,
            preferencesManager = preferencesManager
        )
    }

    val adxSelectiveRecoveryManager: com.example.adx.AdxSelectiveRecoveryManager by lazy {
        com.example.adx.AdxSelectiveRecoveryManager(
            context = this,
            database = database
        )
    }

    override fun onCreate() {
        super.onCreate()
        com.example.core.diagnostics.CrashDiagnosticManager.install(this)

        database = AutovexDatabase.getInstance(this)
        preferencesManager = PreferencesManager(this)
        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
        fuelRepository = com.example.data.repository.FuelRepositoryImpl(database, preferencesManager)
        measurementRepository = com.example.data.repository.MeasurementRepositoryImpl(database, preferencesManager)
        maintenanceRepository = com.example.data.repository.MaintenanceRepositoryImpl(database, preferencesManager)
        financialRepository = com.example.data.repository.FinancialRepositoryImpl(database)
        tollRepository = com.example.data.repository.TollRepositoryImpl(this, database, preferencesManager)
        tripRepository = com.example.data.repository.TripRepositoryImpl(database, preferencesManager)
        revenueRepository = com.example.data.repository.RevenueRepositoryImpl(database)
        kmRateConfigRepository = com.example.data.repository.KmRateConfigRepositoryImpl(database)

        val appScope = CoroutineScope(Dispatchers.IO)
        appScope.launch {
            tripRepository.getActiveTrip()
                .distinctUntilChanged { old, new -> old?.id == new?.id }
                .collect { activeTrip ->
                    obdConnectionCoordinator.setActiveTripInProgress(activeTrip != null)
                    tripGpsTrackingCoordinator.handleActiveTripChanged(activeTrip)
                }
        }
        appScope.launch {
            kotlinx.coroutines.flow.combine(
                tripRepository.getActiveTrip(),
                tripGpsTrackingCoordinator.snapshot,
                obdConnectionCoordinator.snapshot
            ) { activeTrip, gpsSnap, obdSnap ->
                Triple(activeTrip, gpsSnap, obdSnap)
            }.collect { (activeTrip, gpsSnap, obdSnap) ->
                tripPerformanceTelemetryRecorder.recordObservation(
                    activeTrip = activeTrip,
                    gpsSnapshot = gpsSnap,
                    obdSnapshot = obdSnap
                )
            }
        }
        appScope.launch {
            fuelRepository.getAllEntries()
                .collect { fuels ->
                    val latestFuel = fuels.maxByOrNull { it.timestamp }?.fuelType
                    obdConnectionCoordinator.updateActiveFuelType(latestFuel)
                }
        }
        appScope.launch {
            vehicleRepository.ensureDefaultVehicleCreated()
            maintenanceRepository.ensureDefaultPlansExist()
            val isAutoBackup = preferencesManager.isAutoBackupEnabled.first()
            if (isAutoBackup) {
                BackupWorker.schedulePeriodicBackup(this@AutovexApplication)
            }
            com.example.maintenance.MaintenanceNotificationWorker.schedulePeriodicCheck(this@AutovexApplication)
        }
    }
}
