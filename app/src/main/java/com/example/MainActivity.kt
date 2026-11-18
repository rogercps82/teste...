package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.features.alerts.AlertsViewModel
import com.example.features.backup.BackupViewModel
import com.example.features.charts.ChartsViewModel
import com.example.features.dashboard.DashboardViewModel
import com.example.features.financial.FinancialViewModel
import com.example.features.fuel.FuelViewModel
import com.example.features.integrity.DataIntegrityViewModel
import com.example.features.intelligence.VehicleIntelligenceViewModel
import com.example.features.maintenance.MaintenanceViewModel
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
            alertDao = autovexApp.database.alertDao()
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
            }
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
            alertDao = autovexApp.database.alertDao()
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
            operationalCoordinator = autovexApp.tripOperationalCoordinator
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
            operationalCoordinator = autovexApp.tripOperationalCoordinator
        )
    }

    private val revenueViewModel: RevenueViewModel by viewModels {
        RevenueViewModel.Factory(
            revenueRepository = autovexApp.revenueRepository
        )
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val accentColorId by autovexApp.preferencesManager.vehicleAccentColor
                .collectAsStateWithLifecycle(initialValue = "ORANGE")
            val currentThemeColor = com.example.ui.theme.VehicleThemeColor.fromId(accentColorId)
            val cardBorderAnimEnabled by autovexApp.preferencesManager.cardBorderAnimationEnabled
                .collectAsStateWithLifecycle(initialValue = true)

            AutovexTheme(
                accentColor = currentThemeColor,
                cardBorderAnimationEnabled = cardBorderAnimEnabled
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0xFF090B0E))
                ) {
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
                        revenueViewModel = revenueViewModel
                    )
                }
            }
        }
    }
}
