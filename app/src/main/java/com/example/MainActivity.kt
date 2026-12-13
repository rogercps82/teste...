package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.features.adx.AdxSyncViewModel
import com.example.features.alerts.AlertsViewModel
import com.example.features.backup.BackupViewModel
import com.example.features.charts.ChartsViewModel
import com.example.features.dashboard.DashboardViewModel
import com.example.features.financial.FinancialViewModel
import com.example.features.fuel.FuelViewModel
import com.example.features.integrity.DataIntegrityViewModel
import com.example.features.intelligence.VehicleIntelligenceViewModel
import com.example.features.maintenance.MaintenanceViewModel
import com.example.features.obd.ObdConnectViewModel
import com.example.features.opening.SmartOpeningScreen
import com.example.features.opening.SmartOpeningViewModel
import com.example.features.performance.VehiclePerformanceViewModel
import com.example.features.report.GeneralPerformanceReportViewModel
import com.example.features.timeline.SmartTimelineViewModel
import com.example.features.tolls.TollManagementViewModel
import com.example.features.vehicle.VehicleProfileViewModel
import com.example.features.trips.TripViewModel
import com.example.features.revenue.RevenueViewModel
import com.example.maintenance.MaintenanceNotificationWorker
import com.example.navigation.AutovexNavHost
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.rememberAnimatedFuelTheme

class MainActivity : ComponentActivity() {

    private val autovexApp by lazy { application as AutovexApplication }

    private val dashboardViewModel: DashboardViewModel by viewModels {
        DashboardViewModel.Factory(
            repository = autovexApp.vehicleRepository,
            fuelRepository = autovexApp.fuelRepository,
            maintenanceRepository = autovexApp.maintenanceRepository,
            preferencesManager = autovexApp.preferencesManager,
            onMaintenanceUpdated = {
                MaintenanceNotificationWorker.triggerImmediateCheck(applicationContext)
            },
            financialRepository = autovexApp.financialRepository,
            alertDao = autovexApp.database.alertDao(),
            tripRepository = autovexApp.tripRepository,
            adxDao = autovexApp.database.adxDao()
        )
    }

    private val vehicleProfileViewModel: VehicleProfileViewModel by viewModels {
        VehicleProfileViewModel.Factory(autovexApp.vehicleRepository, autovexApp.preferencesManager)
    }

    private val fuelViewModel: FuelViewModel by viewModels {
        FuelViewModel.Factory(
            fuelRepository = autovexApp.fuelRepository,
            vehicleRepository = autovexApp.vehicleRepository,
            preferencesManager = autovexApp.preferencesManager,
            onFuelUpdated = {
                MaintenanceNotificationWorker.triggerImmediateCheck(applicationContext)
            }
        )
    }

    private val maintenanceViewModel: MaintenanceViewModel by viewModels {
        MaintenanceViewModel.Factory(
            maintenanceRepository = autovexApp.maintenanceRepository,
            vehicleRepository = autovexApp.vehicleRepository,
            onMaintenanceUpdated = {
                MaintenanceNotificationWorker.triggerImmediateCheck(applicationContext)
            },
            preferencesManager = autovexApp.preferencesManager
        )
    }

    private val chartsViewModel: ChartsViewModel by viewModels {
        ChartsViewModel.Factory(
            fuelRepository = autovexApp.fuelRepository,
            maintenanceRepository = autovexApp.maintenanceRepository,
            vehicleRepository = autovexApp.vehicleRepository
        )
    }

    private val backupViewModel: BackupViewModel by viewModels {
        BackupViewModel.Factory(
            context = applicationContext,
            database = autovexApp.database,
            preferencesManager = autovexApp.preferencesManager
        )
    }

    private val financialViewModel: FinancialViewModel by viewModels {
        FinancialViewModel.Factory(
            vehicleRepository = autovexApp.vehicleRepository,
            fuelRepository = autovexApp.fuelRepository,
            maintenanceRepository = autovexApp.maintenanceRepository,
            financialRepository = autovexApp.financialRepository,
            onFinancialUpdated = {
                MaintenanceNotificationWorker.triggerImmediateCheck(applicationContext)
            },
            tollRepository = autovexApp.tollRepository
        )
    }

    private val vehiclePerformanceViewModel: VehiclePerformanceViewModel by viewModels {
        VehiclePerformanceViewModel.Factory(
            vehicleRepository = autovexApp.vehicleRepository,
            fuelRepository = autovexApp.fuelRepository
        )
    }

    private val vehicleIntelligenceViewModel: VehicleIntelligenceViewModel by viewModels {
        VehicleIntelligenceViewModel.Factory(
            vehicleRepository = autovexApp.vehicleRepository,
            fuelRepository = autovexApp.fuelRepository,
            maintenanceRepository = autovexApp.maintenanceRepository,
            financialRepository = autovexApp.financialRepository,
            alertDao = autovexApp.database.alertDao(),
            tripRepository = autovexApp.tripRepository
        )
    }

    private val alertsViewModel: AlertsViewModel by viewModels {
        AlertsViewModel.Factory(
            database = autovexApp.database,
            preferencesManager = autovexApp.preferencesManager
        )
    }

    private val tollManagementViewModel: TollManagementViewModel by viewModels {
        TollManagementViewModel.Factory(
            tollRepository = autovexApp.tollRepository,
            tripRepository = autovexApp.tripRepository
        )
    }

    private val smartOpeningViewModel: SmartOpeningViewModel by viewModels {
        SmartOpeningViewModel.Factory(
            vehicleRepository = autovexApp.vehicleRepository,
            fuelRepository = autovexApp.fuelRepository,
            tripRepository = autovexApp.tripRepository,
            preferencesManager = autovexApp.preferencesManager,
            operationalCoordinator = autovexApp.tripOperationalCoordinator,
            gpsTrackingCoordinator = autovexApp.tripGpsTrackingCoordinator
        )
    }

    private val dataIntegrityViewModel: DataIntegrityViewModel by viewModels {
        DataIntegrityViewModel.Factory(
            vehicleRepository = autovexApp.vehicleRepository,
            fuelRepository = autovexApp.fuelRepository,
            maintenanceRepository = autovexApp.maintenanceRepository,
            financialRepository = autovexApp.financialRepository,
            measurementRepository = autovexApp.measurementRepository,
            tollRepository = autovexApp.tollRepository
        )
    }

    private val smartTimelineViewModel: SmartTimelineViewModel by viewModels {
        SmartTimelineViewModel.Factory(
            vehicleRepository = autovexApp.vehicleRepository,
            fuelRepository = autovexApp.fuelRepository,
            maintenanceRepository = autovexApp.maintenanceRepository,
            financialRepository = autovexApp.financialRepository,
            tollRepository = autovexApp.tollRepository,
            preferencesManager = autovexApp.preferencesManager
        )
    }

    private val generalPerformanceReportViewModel: GeneralPerformanceReportViewModel by viewModels {
        GeneralPerformanceReportViewModel.Factory(
            vehicleRepository = autovexApp.vehicleRepository,
            fuelRepository = autovexApp.fuelRepository,
            maintenanceRepository = autovexApp.maintenanceRepository,
            financialRepository = autovexApp.financialRepository,
            tollRepository = autovexApp.tollRepository
        )
    }

    private val tripViewModel: TripViewModel by viewModels {
        TripViewModel.Factory(
            tripRepository = autovexApp.tripRepository,
            vehicleRepository = autovexApp.vehicleRepository,
            preferencesManager = autovexApp.preferencesManager,
            tollRepository = autovexApp.tollRepository,
            revenueRepository = autovexApp.revenueRepository,
            fuelRepository = autovexApp.fuelRepository,
            operationalCoordinator = autovexApp.tripOperationalCoordinator,
            maintenanceRepository = autovexApp.maintenanceRepository,
            gpsTrackingCoordinator = autovexApp.tripGpsTrackingCoordinator,
            obdConnectionCoordinator = autovexApp.obdConnectionCoordinator,
            telemetryRecorder = autovexApp.tripPerformanceTelemetryRecorder
        )
    }

    private val obdConnectViewModel: ObdConnectViewModel by viewModels {
        ObdConnectViewModel.Factory(
            coordinator = autovexApp.obdConnectionCoordinator
        )
    }

    private val revenueViewModel: RevenueViewModel by viewModels {
        RevenueViewModel.Factory(
            revenueRepository = autovexApp.revenueRepository,
            tripRepository = autovexApp.tripRepository
        )
    }

    private val adxSyncViewModel: AdxSyncViewModel by viewModels {
        AdxSyncViewModel.Factory(
            database = autovexApp.database,
            pairingManager = autovexApp.adxPairingManager,
            packageExporter = autovexApp.adxPackageExporter,
            receiptProcessor = autovexApp.adxReceiptProcessor,
            historicalImportManager = autovexApp.historicalAdxImportManager,
            selectiveRecoveryManager = autovexApp.adxSelectiveRecoveryManager
        )
    }

    override fun onStart() {
        super.onStart()
        autovexApp.obdConnectionCoordinator.setAppInForeground(true)
        autovexApp.tripGpsTrackingCoordinator.refreshStatus()
    }

    override fun onStop() {
        autovexApp.obdConnectionCoordinator.setAppInForeground(false)
        super.onStop()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val hasEnteredCockpit by smartOpeningViewModel.hasEnteredCockpit.collectAsStateWithLifecycle()
            val openingUiState by smartOpeningViewModel.uiState.collectAsStateWithLifecycle()
            val activeFuelTheme = rememberAnimatedFuelTheme(
                targetTheme = openingUiState.telemetry.activeFuelType
                    ?.takeIf { it.isNotBlank() }
                    ?.let {
                        FuelVisualTheme.fromFuelName(
                            fuelName = it,
                            isActive = openingUiState.telemetry.isMeasurementActive
                        )
                    }
                    ?: FuelVisualTheme.fromOpeningTheme(
                        theme = openingUiState.telemetry.visualTheme,
                        isActive = openingUiState.telemetry.isMeasurementActive
                    )
            )
            var pendingOpenTripsAfterOpening by remember { mutableStateOf(false) }

            AutovexTheme(
                cardBorderAnimationEnabled = false
            ) {
                CompositionLocalProvider(LocalFuelVisualTheme provides activeFuelTheme) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(0xFF0A0C0F))
                    ) {
                        if (!hasEnteredCockpit) {
                            SmartOpeningScreen(
                                uiState = openingUiState,
                                onEnterCockpit = { smartOpeningViewModel.enterCockpit() },
                                onRequestFinishTrip = { trip -> smartOpeningViewModel.requestFinishTrip(trip) },
                                onConfirmFinishTrip = { tripId, endOdo, closeDay ->
                                    smartOpeningViewModel.confirmFinishTrip(tripId, endOdo, closeDay)
                                },
                                onDismissFinishTrip = { smartOpeningViewModel.dismissFinishTripDialog() },
                                onOpenTripsFromOpening = {
                                    pendingOpenTripsAfterOpening = true
                                    smartOpeningViewModel.enterCockpit()
                                },
                                onRetryEstimate = { smartOpeningViewModel.retryLoad() }
                            )
                        } else {
                            AutovexNavHost(
                                dashboardViewModel = dashboardViewModel,
                                fuelViewModel = fuelViewModel,
                                maintenanceViewModel = maintenanceViewModel,
                                chartsViewModel = chartsViewModel,
                                vehicleProfileViewModel = vehicleProfileViewModel,
                                backupViewModel = backupViewModel,
                                financialViewModel = financialViewModel,
                                vehiclePerformanceViewModel = vehiclePerformanceViewModel,
                                vehicleIntelligenceViewModel = vehicleIntelligenceViewModel,
                                alertsViewModel = alertsViewModel,
                                tollManagementViewModel = tollManagementViewModel,
                                smartOpeningViewModel = smartOpeningViewModel,
                                dataIntegrityViewModel = dataIntegrityViewModel,
                                smartTimelineViewModel = smartTimelineViewModel,
                                generalPerformanceReportViewModel = generalPerformanceReportViewModel,
                                tripViewModel = tripViewModel,
                                revenueViewModel = revenueViewModel,
                                adxSyncViewModel = adxSyncViewModel,
                                obdConnectViewModel = obdConnectViewModel,
                                initialOpenTrips = pendingOpenTripsAfterOpening
                            )
                        }
                    }
                }
            }
        }
    }
}
