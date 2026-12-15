package com.example.navigation

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.domain.model.FuelPeriodFilter
import com.example.domain.model.FuelRefuelStatsEngine
import com.example.features.adx.AdxSyncScreen
import com.example.features.adx.AdxSyncViewModel
import com.example.features.alerts.AlertsCenterScreen
import com.example.features.alerts.AlertsViewModel
import com.example.features.backup.BackupScreen
import com.example.features.backup.BackupViewModel
import com.example.features.charts.ChartsScreen
import com.example.features.charts.ChartsViewModel
import com.example.features.dashboard.DashboardScreen
import com.example.features.dashboard.DashboardViewModel
import com.example.features.financial.FinancialExpensesScreen
import com.example.features.financial.FinancialViewModel
import com.example.features.fuel.FuelScreen
import com.example.features.fuel.FuelViewModel
import com.example.features.integrity.DataIntegrityScreen
import com.example.features.integrity.DataIntegrityViewModel
import com.example.features.intelligence.VehicleIntelligenceScreen
import com.example.features.intelligence.VehicleIntelligenceViewModel
import com.example.features.maintenance.MaintenanceScreen
import com.example.features.maintenance.MaintenanceViewModel
import com.example.features.obd.AutovexObdConnectScreen
import com.example.features.obd.ObdConnectViewModel
import com.example.features.opening.SmartOpeningScreen
import com.example.features.opening.SmartOpeningViewModel
import com.example.features.performance.VehiclePerformanceScreen
import com.example.features.performance.VehiclePerformanceViewModel
import com.example.features.report.GeneralPerformanceReportScreen
import com.example.features.report.GeneralPerformanceReportViewModel
import com.example.features.timeline.SmartTimelineScreen
import com.example.features.timeline.SmartTimelineViewModel
import com.example.features.tolls.TollManagementScreen
import com.example.features.tolls.TollManagementViewModel
import com.example.features.vehicle.VehicleProfileScreen
import com.example.features.vehicle.VehicleProfileViewModel
import com.example.features.trips.TripManagementScreen
import com.example.features.trips.TripViewModel
import com.example.features.revenue.RevenueScreen
import com.example.features.revenue.RevenueViewModel
import com.example.ui.animations.AutovexDecelEasing
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexMetallicNavigation
import com.example.ui.components.AutovexNavItem
import com.example.ui.theme.AutovexMotionTokens
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.rememberAnimatedFuelTheme
import com.example.ui.theme.toStaticAnimated

@Composable
fun AutovexNavHost(
    dashboardViewModel: DashboardViewModel,
    fuelViewModel: FuelViewModel,
    maintenanceViewModel: MaintenanceViewModel,
    chartsViewModel: ChartsViewModel,
    vehicleProfileViewModel: VehicleProfileViewModel,
    backupViewModel: BackupViewModel,
    financialViewModel: FinancialViewModel,
    vehiclePerformanceViewModel: VehiclePerformanceViewModel,
    vehicleIntelligenceViewModel: VehicleIntelligenceViewModel,
    alertsViewModel: AlertsViewModel,
    modifier: Modifier = Modifier,
    tollManagementViewModel: TollManagementViewModel? = null,
    smartOpeningViewModel: SmartOpeningViewModel? = null,
    dataIntegrityViewModel: DataIntegrityViewModel? = null,
    smartTimelineViewModel: SmartTimelineViewModel? = null,
    generalPerformanceReportViewModel: GeneralPerformanceReportViewModel? = null,
    tripViewModel: TripViewModel? = null,
    revenueViewModel: RevenueViewModel? = null,
    adxSyncViewModel: AdxSyncViewModel? = null,
    obdConnectViewModel: ObdConnectViewModel? = null,
    navController: NavHostController = rememberNavController(),
    initialOpenTrips: Boolean = false
) {
    var pendingOpenTripsAfterOpening by remember { mutableStateOf(initialOpenTrips) }

    if (smartOpeningViewModel != null) {
        val hasEnteredCockpit by smartOpeningViewModel.hasEnteredCockpit.collectAsStateWithLifecycle()
        if (!hasEnteredCockpit) {
            val openingUiState by smartOpeningViewModel.uiState.collectAsStateWithLifecycle()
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
                onRetryEstimate = { smartOpeningViewModel.retryLoad() },
                modifier = modifier
            )
            return
        }
    }

    LaunchedEffect(pendingOpenTripsAfterOpening) {
        if (pendingOpenTripsAfterOpening) {
            pendingOpenTripsAfterOpening = false
            navController.navigate(AutovexDestination.TripManagement.route) {
                launchSingleTop = true
            }
        }
    }

    val rootDashboardState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
    val unifiedFuelTheme = rememberAnimatedFuelTheme(
        targetTheme = FuelVisualTheme.fromFuelName(
            fuelName = rootDashboardState.automaticMeasurement.activeFuelType
                .takeIf { rootDashboardState.automaticMeasurement.isActive },
            isActive = rootDashboardState.automaticMeasurement.isActive
        )
    )

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val rawCurrentRoute = navBackStackEntry?.destination?.route ?: AutovexDestination.Dashboard.route
    val currentRoute = if (rawCurrentRoute.startsWith(AutovexDestination.FuelModule.route)) {
        AutovexDestination.FuelModule.route
    } else {
        rawCurrentRoute
    }

    val isFinancialRoute = currentRoute == AutovexDestination.FinancialModule.route ||
        currentRoute == AutovexDestination.TollManagement.route ||
        currentRoute == AutovexDestination.RevenueModule.route
    val neutralFinancialTheme = FuelVisualTheme.Neutral.toStaticAnimated()
    val effectiveFuelTheme = if (isFinancialRoute) neutralFinancialTheme else unifiedFuelTheme

    CompositionLocalProvider(LocalFuelVisualTheme provides effectiveFuelTheme) {
    AutovexHudBackground(modifier = modifier.fillMaxSize()) {
        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = Color.Transparent,
            bottomBar = {
            AutovexMetallicNavigation(
                selectedRoute = currentRoute,
                onItemSelected = { navItem ->
                    if (currentRoute == AutovexDestination.FuelModule.route && navItem != AutovexNavItem.ABASTECER) {
                        fuelViewModel.clearTransientCockpitTransfer(resetUneditedForm = true)
                    }
                    if (navItem == AutovexNavItem.INICIO) {
                        if (currentRoute != AutovexDestination.Dashboard.route) {
                            val poppedToCockpit = navController.popBackStack(
                                route = AutovexDestination.Dashboard.route,
                                inclusive = false
                            )
                            if (!poppedToCockpit) {
                                navController.navigate(AutovexDestination.Dashboard.route) {
                                    popUpTo(navController.graph.findStartDestination().id) {
                                        inclusive = true
                                    }
                                    launchSingleTop = true
                                }
                            }
                        }
                    } else {
                        val targetRoute = when (navItem) {
                            AutovexNavItem.INICIO -> AutovexDestination.Dashboard.route
                            AutovexNavItem.ABASTECER -> AutovexDestination.FuelModule.route
                            AutovexNavItem.MANUTENCAO -> AutovexDestination.MaintenanceModule.route
                            AutovexNavItem.GRAFICOS -> AutovexDestination.ChartsModule.route
                            AutovexNavItem.VEICULO -> AutovexDestination.VehicleProfile.route
                        }

                        if (currentRoute != targetRoute) {
                            navController.navigate(targetRoute) {
                                popUpTo(navController.graph.findStartDestination().id) {
                                    saveState = true
                                }
                                launchSingleTop = true
                                restoreState = true
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        val navDuration = AutovexMotionTokens.NAV_TRANSITION_MS
        NavHost(
            navController = navController,
            startDestination = AutovexDestination.Dashboard.route,
            modifier = Modifier.padding(innerPadding),
            enterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = tween(navDuration, easing = AutovexDecelEasing),
                    initialOffset = { it / 2 }
                ) + scaleIn(
                    initialScale = 0.90f,
                    animationSpec = tween(navDuration, easing = AutovexDecelEasing)
                ) + fadeIn(tween(navDuration))
            },
            exitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Left,
                    animationSpec = tween(navDuration, easing = AutovexDecelEasing),
                    targetOffset = { it / 4 }
                ) + scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(navDuration, easing = AutovexDecelEasing)
                ) + fadeOut(tween((navDuration * 0.75f).toInt()))
            },
            popEnterTransition = {
                slideIntoContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = tween(navDuration, easing = AutovexDecelEasing),
                    initialOffset = { it / 2 }
                ) + scaleIn(
                    initialScale = 0.90f,
                    animationSpec = tween(navDuration, easing = AutovexDecelEasing)
                ) + fadeIn(tween(navDuration))
            },
            popExitTransition = {
                slideOutOfContainer(
                    towards = AnimatedContentTransitionScope.SlideDirection.Right,
                    animationSpec = tween(navDuration, easing = AutovexDecelEasing),
                    targetOffset = { it / 3 }
                ) + scaleOut(
                    targetScale = 0.94f,
                    animationSpec = tween(navDuration, easing = AutovexDecelEasing)
                ) + fadeOut(tween((navDuration * 0.75f).toInt()))
            }
        ) {
            composable(AutovexDestination.Dashboard.route) {
                val uiState by dashboardViewModel.uiState.collectAsStateWithLifecycle()
                val obdUiState = obdConnectViewModel?.uiState?.collectAsStateWithLifecycle()?.value
                DashboardScreen(
                    uiState = uiState,
                    obdState = obdUiState,
                    onUpdateOdometer = { newKm -> dashboardViewModel.updateOdometer(newKm) },
                    onQuickFuel = { odometer, liters, price, type, isFullTank ->
                        dashboardViewModel.quickFuel(odometer, liters, price, type, isFullTank)
                    },
                    onConfirmMaintenance = { planId, km, paid, workshop, notes ->
                        dashboardViewModel.confirmMaintenanceFromCockpit(planId, km, paid, workshop, notes)
                    },
                    onNavigateToVehicle = {
                        navController.navigate(AutovexDestination.VehicleProfile.route)
                    },
                    onNavigateToMaintenance = {
                        navController.navigate(AutovexDestination.MaintenanceModule.route)
                    },
                    onNavigateToBackup = {
                        navController.navigate(AutovexDestination.BackupSystem.route)
                    },
                    onNavigateToFinancial = {
                        navController.navigate(AutovexDestination.FinancialModule.route)
                    },
                    onNavigateToPerformance = {
                        navController.navigate(AutovexDestination.PerformanceModule.route)
                    },
                    onNavigateToIntelligence = {
                        navController.navigate(AutovexDestination.IntelligenceModule.route)
                    },
                    onNavigateToAlerts = {
                        navController.navigate(AutovexDestination.AlertsCenter.route)
                    },
                    onNavigateToTolls = {
                        navController.navigate(AutovexDestination.TollManagement.route)
                    },
                    onNavigateToSmartTimeline = {
                        navController.navigate(AutovexDestination.SmartTimeline.route)
                    },
                    onNavigateToGeneralReport = {
                        navController.navigate(AutovexDestination.GeneralPerformanceReport.route)
                    },
                    onNavigateToTrips = {
                        navController.navigate(AutovexDestination.TripManagement.route)
                    },
                    onNavigateToObdConnect = {
                        navController.navigate(AutovexDestination.ObdConnect.route)
                    },
                    onNavigateToRevenues = {
                        navController.navigate(AutovexDestination.RevenueModule.route)
                    },
                    onSelectIntelligenceComparisonMode = { mode ->
                        dashboardViewModel.selectIntelligenceComparisonMode(mode)
                    },
                    onSelectIntelligenceFuelScope = { scope ->
                        dashboardViewModel.selectIntelligenceFuelScope(scope)
                    },
                    onDismissMessage = { dashboardViewModel.clearMessages() }
                )
            }

            composable(
                route = AutovexDestination.FuelModule.ROUTE_PATTERN,
                arguments = listOf(
                    navArgument(AutovexDestination.FuelModule.ARG_TAB) {
                        type = NavType.IntType
                        defaultValue = -1
                    },
                    navArgument(AutovexDestination.FuelModule.ARG_FUEL_FILTER) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(AutovexDestination.FuelModule.ARG_PERIOD_FILTER) {
                        type = NavType.StringType
                        defaultValue = ""
                    },
                    navArgument(AutovexDestination.FuelModule.ARG_CUSTOM_START_MS) {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument(AutovexDestination.FuelModule.ARG_CUSTOM_END_MS) {
                        type = NavType.LongType
                        defaultValue = -1L
                    },
                    navArgument(AutovexDestination.FuelModule.ARG_PERIOD_LABEL) {
                        type = NavType.StringType
                        defaultValue = ""
                    }
                )
            ) { backStackEntry ->
                val tabArg = backStackEntry.arguments?.getInt(AutovexDestination.FuelModule.ARG_TAB) ?: -1
                val fuelFilterArg = AutovexDestination.FuelModule.decodeNavArg(
                    backStackEntry.arguments?.getString(AutovexDestination.FuelModule.ARG_FUEL_FILTER)
                )
                val periodFilterArg = AutovexDestination.FuelModule.decodeNavArg(
                    backStackEntry.arguments?.getString(AutovexDestination.FuelModule.ARG_PERIOD_FILTER)
                )
                val customStartArg = backStackEntry.arguments?.getLong(AutovexDestination.FuelModule.ARG_CUSTOM_START_MS) ?: -1L
                val customEndArg = backStackEntry.arguments?.getLong(AutovexDestination.FuelModule.ARG_CUSTOM_END_MS) ?: -1L
                val periodLabelArg = AutovexDestination.FuelModule.decodeNavArg(
                    backStackEntry.arguments?.getString(AutovexDestination.FuelModule.ARG_PERIOD_LABEL)
                )

                LaunchedEffect(backStackEntry.id, tabArg, fuelFilterArg, periodFilterArg, customStartArg, customEndArg) {
                    if (tabArg == 1 || fuelFilterArg.isNotBlank()) {
                        val parsedPeriod = FuelPeriodFilter.entries.firstOrNull { it.name == periodFilterArg }
                            ?: FuelPeriodFilter.ALL
                        fuelViewModel.openFilteredHistory(
                            fuelFilter = fuelFilterArg.ifBlank { FuelRefuelStatsEngine.FILTER_ALL },
                            periodFilter = parsedPeriod,
                            customStartMs = customStartArg.takeIf { it > 0L },
                            customEndMs = customEndArg.takeIf { it > 0L },
                            customPeriodLabel = periodLabelArg.takeIf { it.isNotBlank() }
                        )
                    }
                }

                val fuelUiState by fuelViewModel.uiState.collectAsStateWithLifecycle()
                FuelScreen(
                    uiState = fuelUiState,
                    onSelectTab = { tabIndex -> fuelViewModel.selectTab(tabIndex) },
                    onFormDateTimeChanged = { timestampMs -> fuelViewModel.onFormDateTimeChanged(timestampMs) },
                    onFormFuelTypeChanged = { type -> fuelViewModel.onFormFuelTypeChanged(type) },
                    onFormCustomFuelTypeChanged = { custom -> fuelViewModel.onFormCustomFuelTypeChanged(custom) },
                    onFormGasStationChanged = { station -> fuelViewModel.onFormGasStationChanged(station) },
                    onFormOdometerChanged = { km -> fuelViewModel.onFormOdometerChanged(km) },
                    onFormLitersChanged = { liters -> fuelViewModel.onFormLitersChanged(liters) },
                    onFormPricePerLiterChanged = { price -> fuelViewModel.onFormPricePerLiterChanged(price) },
                    onFormTotalPriceChanged = { total -> fuelViewModel.onFormTotalPriceChanged(total) },
                    onFormIsFullTankChanged = { isFull -> fuelViewModel.onFormIsFullTankChanged(isFull) },
                    onFormNotesChanged = { notes -> fuelViewModel.onFormNotesChanged(notes) },
                    onSaveEntry = { fuelViewModel.saveFuelEntry() },
                    onResetForm = { fuelViewModel.resetForm() },
                    onEditEntry = { entry -> fuelViewModel.editEntry(entry) },
                    onConfirmDelete = { entry -> fuelViewModel.confirmDelete(entry) },
                    onCancelDelete = { fuelViewModel.cancelDelete() },
                    onExecuteDelete = { fuelViewModel.executeDelete() },
                    onShowDetail = { entry -> fuelViewModel.showDetail(entry) },
                    onDismissDetail = { fuelViewModel.dismissDetail() },
                    onSetPeriodFilter = { period -> fuelViewModel.setPeriodFilter(period) },
                    onSetFuelTypeFilter = { fuelType -> fuelViewModel.setFuelTypeFilter(fuelType) },
                    onNavigateBack = {
                        fuelViewModel.clearTransientCockpitTransfer(resetUneditedForm = true)
                        navController.popBackStack()
                    },
                    onDismissUserMessage = { fuelViewModel.clearUserMessage() },
                    onSimulatorPriceChanged = { fuel, price -> fuelViewModel.onSimulatorPriceChanged(fuel, price) },
                    onSimulatorDesiredLitersChanged = { liters -> fuelViewModel.onSimulatorDesiredLitersChanged(liters) },
                    onSimulatorDesiredDistanceChanged = { dist -> fuelViewModel.onSimulatorDesiredDistanceChanged(dist) },
                    onSimulatorIntendedFuelChanged = { fuel -> fuelViewModel.onSimulatorIntendedFuelChanged(fuel) },
                    onToggleSimulatorAdditionalFuels = { fuelViewModel.onToggleSimulatorAdditionalFuels() },
                    onResetSimulator = { fuelViewModel.resetSimulator() },
                    onSelectSimulatorSubTab = { subTab -> fuelViewModel.onSelectSimulatorSubTab(subTab) },
                    onSelectBarLevel = { bars -> fuelViewModel.onSelectBarLevel(bars) },
                    onSelectBarFuel = { fuel -> fuelViewModel.onSelectBarFuel(fuel) },
                    onSelectCalibrationChartFuel = { fuel -> fuelViewModel.onSelectCalibrationChartFuel(fuel) },
                    onSaveBarSimulation = { fuelViewModel.onSaveBarSimulation() },
                    onDeleteBarSimulation = { id -> fuelViewModel.onDeleteBarSimulation(id) },
                    onInspectBarSimulation = { id -> fuelViewModel.onInspectBarSimulation(id) },
                    onManuallyAssociateBarSimulation = { simId, refuelId, justification ->
                        fuelViewModel.onManuallyAssociateBarSimulation(simId, refuelId, justification)
                    },
                    onDissociateBarSimulation = { simId, justification ->
                        fuelViewModel.onDissociateBarSimulation(simId, justification)
                    },
                    onStartGuidedFullTankRefuel = { fuelViewModel.onStartGuidedFullTankRefuel() },
                    onNavigateToSmartTimeline = {
                        navController.navigate(AutovexDestination.SmartTimeline.route)
                    },
                    onConsumeCockpitOdometerTransfer = { transferId ->
                        fuelViewModel.consumeCockpitOdometerTransfer(transferId)
                    },
                    onOpenFilteredHistory = { fuelFilter ->
                        fuelViewModel.openFilteredHistory(
                            fuelFilter = fuelFilter,
                            periodFilter = fuelUiState.selectedPeriodFilter,
                            customStartMs = fuelUiState.customPeriodStartMs,
                            customEndMs = fuelUiState.customPeriodEndMs,
                            customPeriodLabel = fuelUiState.customPeriodLabel
                        )
                    },
                    onClearHistoryFilters = { fuelViewModel.clearHistoryFilters() }
                )
            }

            composable(AutovexDestination.MaintenanceModule.route) {
                val maintenanceUiState by maintenanceViewModel.uiState.collectAsStateWithLifecycle()
                MaintenanceScreen(
                    uiState = maintenanceUiState,
                    viewModel = maintenanceViewModel,
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(AutovexDestination.ChartsModule.route) {
                val chartsUiState by chartsViewModel.uiState.collectAsStateWithLifecycle()
                ChartsScreen(
                    uiState = chartsUiState,
                    onSelectPeriodFilter = { filter -> chartsViewModel.setPeriodFilter(filter) },
                    onSelectCustomRange = { startMs, endMs ->
                        chartsViewModel.setCustomDateRange(startMs, endMs)
                    },
                    onNavigateBack = { navController.popBackStack() },
                    onSelectSection = { section -> chartsViewModel.selectSection(section) },
                    onSelectFuelFilter = { fuel -> chartsViewModel.setFuelFilter(fuel) },
                    onSelectStationFilter = { station -> chartsViewModel.setStationFilter(station) },
                    onClearCombinedFilters = { chartsViewModel.clearCombinedFilters() },
                    onToggleComparisonFuel = { fuel -> chartsViewModel.toggleComparisonFuel(fuel) },
                    onSelectIndividualFuel = { fuel -> chartsViewModel.setIndividualFuel(fuel) },
                    onSelectStationSectionFuel = { fuel -> chartsViewModel.setStationSectionFuel(fuel) },
                    onSelectPeriodSectionFuel = { fuel -> chartsViewModel.setPeriodSectionFuel(fuel) },
                    onSelectPeriodCompareTargets = { periodA, periodB ->
                        chartsViewModel.setPeriodCompareTargets(periodA, periodB)
                    },
                    onNavigateToGeneralReport = {
                        navController.navigate(AutovexDestination.GeneralPerformanceReport.route)
                    },
                    onOpenFilteredFuelHistory = { fuelFilter, periodFilter, customStartMs, customEndMs, periodLabel ->
                        fuelViewModel.openFilteredHistory(
                            fuelFilter = fuelFilter,
                            periodFilter = periodFilter,
                            customStartMs = customStartMs,
                            customEndMs = customEndMs,
                            customPeriodLabel = periodLabel
                        )
                        navController.navigate(
                            AutovexDestination.FuelModule.createFilteredHistoryRoute(
                                fuelFilter = fuelFilter,
                                periodFilter = periodFilter,
                                customStartMs = customStartMs,
                                customEndMs = customEndMs,
                                periodLabel = periodLabel
                            )
                        ) {
                            launchSingleTop = true
                        }
                    }
                )
            }

            composable(AutovexDestination.VehicleProfile.route) {
                val uiState by vehicleProfileViewModel.uiState.collectAsStateWithLifecycle()
                VehicleProfileScreen(
                    uiState = uiState,
                    onSaveVehicle = { brand, model, year, plate, vin, fuelType, tank, initialKm, currentKm, notes ->
                        vehicleProfileViewModel.saveVehicle(
                            brand, model, year, plate, vin, fuelType, tank, initialKm, currentKm, notes
                        )
                    },
                    onConfirmOdometerUpdate = { vehicleProfileViewModel.confirmOdometerUpdate() },
                    onCancelOdometerUpdate = { vehicleProfileViewModel.cancelOdometerUpdate() },
                    onNavigateBack = {
                        navController.popBackStack()
                    },
                    onDismissMessage = { vehicleProfileViewModel.clearMessage() },
                    onNavigateToDataIntegrity = {
                        navController.navigate(AutovexDestination.DataIntegrity.route)
                    }
                )
            }

            composable(AutovexDestination.AdxSync.route) {
                val context = LocalContext.current
                adxSyncViewModel?.let { vm ->
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    AdxSyncScreen(
                        uiState = uiState,
                        onGenerateFullPackage = { vm.generateFullPackage() },
                        onGenerateIncrementalPackage = { vm.generateIncrementalPackage() },
                        onGenerateIncrementalPackageWithErrors = { vm.generateIncrementalPackageWithErrors() },
                        onSharePackage = { pkg -> vm.prepareSharePackage(pkg) },
                        onConsumePendingShare = { vm.consumePendingShare() },
                        onImportReceiptUri = { uri -> vm.importReceiptFromUri(uri) },
                        onRegisterVexFinKey = { spki, fp -> vm.requestRegisterVexFinKey(spki, fp) },
                        onConfirmReplaceVexFinKey = { vm.confirmReplaceVexFinKey() },
                        onCancelReplaceVexFinKey = { vm.cancelReplaceVexFinKey() },
                        onRevokeVexFinKey = { vm.revokeTrustedVexFinKey() },
                        onRequeueProblematicItems = { vm.requeueProblematicItems() },
                        onExportErrorReport = { vm.exportErrorDiagnosticReport() },
                        onExportForensicAudit = { vm.exportForensicAudit(context) },
                        onOpenHistoricalImport = { vm.openHistoricalImportPanel() },
                        onDismissHistoricalImport = { vm.dismissHistoricalImportPanel() },
                        onSelectHistoricalBackupUri = { uri, name -> vm.selectHistoricalBackupUri(uri, name) },
                        onResimulateHistoricalImport = { vm.resimulateHistoricalImport() },
                        onConfirmHistoricalImport = { vm.confirmHistoricalImport() },
                        onOpenSelectiveRecovery = { vm.openSelectiveRecoveryPanel() },
                        onDismissSelectiveRecovery = { vm.dismissSelectiveRecoveryPanel() },
                        onSelectSelectiveRecoveryUri = { uri, name -> vm.selectSelectiveRecoveryUri(uri, name) },
                        onReanalyzeSelectiveRecovery = { vm.reanalyzeSelectiveRecovery() },
                        onConfirmSelectiveRecovery = { vm.confirmSelectiveRecovery() },
                        onNotifyInfo = { msg -> vm.notifyInfo(msg) },
                        onDismissMessage = { vm.clearMessages() },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            composable(AutovexDestination.FinancialModule.route) {
                CompositionLocalProvider(LocalFuelVisualTheme provides neutralFinancialTheme) {
                val uiState by financialViewModel.uiState.collectAsStateWithLifecycle()
                FinancialExpensesScreen(
                    uiState = uiState,
                    onSetPeriodFilter = { period -> financialViewModel.setPeriodFilter(period) },
                    onSetCustomDateRange = { startMs, endMs -> financialViewModel.setCustomDateRange(startMs, endMs) },
                    onSetFilterMode = { mode -> financialViewModel.setFilterMode(mode) },
                    onSetCategoryFilter = { category -> financialViewModel.setCategoryFilter(category) },
                    onSaveManualExpense = { editingEntry, category, description, amountRaw, timestampMs, isPaid, dueDateMs, notes ->
                        financialViewModel.saveManualExpense(
                            editingEntry = editingEntry,
                            category = category,
                            description = description,
                            amountRaw = amountRaw,
                            timestampMs = timestampMs,
                            isPaid = isPaid,
                            dueDateMs = dueDateMs,
                            notes = notes
                        )
                    },
                    onDeleteManualExpense = { id -> financialViewModel.deleteManualExpense(id) },
                    onTogglePaidStatus = { entry -> financialViewModel.togglePaidStatus(entry) },
                    onNavigateBack = { navController.popBackStack() },
                    onDismissMessage = { financialViewModel.clearMessages() },
                    onNavigateToTolls = {
                        navController.navigate(AutovexDestination.TollManagement.route)
                    },
                    onToggleTollReimbursed = { entry ->
                        financialViewModel.toggleTollReimbursed(entry)
                    }
                )
                }
            }

            composable(AutovexDestination.PerformanceModule.route) {
                val uiState by vehiclePerformanceViewModel.uiState.collectAsStateWithLifecycle()
                VehiclePerformanceScreen(
                    uiState = uiState,
                    onSelectFuelFilter = { filter -> vehiclePerformanceViewModel.selectFuelFilter(filter) },
                    onNavigateBack = { navController.popBackStack() },
                    onNavigateToIntelligence = {
                        navController.navigate(AutovexDestination.IntelligenceModule.route)
                    },
                    onNavigateToGeneralReport = {
                        navController.navigate(AutovexDestination.GeneralPerformanceReport.route)
                    }
                )
            }

            composable(AutovexDestination.IntelligenceModule.route) {
                val uiState by vehicleIntelligenceViewModel.uiState.collectAsStateWithLifecycle()
                VehicleIntelligenceScreen(
                    uiState = uiState,
                    onSelectTab = { tab -> vehicleIntelligenceViewModel.selectTab(tab) },
                    onSelectHubPeriod = { period -> vehicleIntelligenceViewModel.selectHubPeriod(period) },
                    onSelectHubFuel = { fuel -> vehicleIntelligenceViewModel.selectHubFuel(fuel) },
                    onSelectHubCategory = { cat -> vehicleIntelligenceViewModel.selectHubCategory(cat) },
                    onSelectDiagnosticFuel = { fuel -> vehicleIntelligenceViewModel.selectDiagnosticFuel(fuel) },
                    onSelectDiagnosticPeriod = { period -> vehicleIntelligenceViewModel.selectDiagnosticPeriod(period) },
                    onSelectAutonomyFuel = { fuel -> vehicleIntelligenceViewModel.selectAutonomyFuel(fuel) },
                    onSelectAutonomyPeriod = { period -> vehicleIntelligenceViewModel.selectAutonomyPeriod(period) },
                    onSimulationLitersChanged = { liters -> vehicleIntelligenceViewModel.setSimulationLitersInput(liters) },
                    onTripDistanceChanged = { dist -> vehicleIntelligenceViewModel.setTripDistanceInput(dist) },
                    onSelectEvolutionCategory = { cat -> vehicleIntelligenceViewModel.setEvolutionCategoryFilter(cat) },
                    onSelectEvolutionPeriod = { period -> vehicleIntelligenceViewModel.selectEvolutionPeriod(period) },
                    onSetEvolutionCustomRange = { start, end -> vehicleIntelligenceViewModel.setEvolutionCustomRange(start, end) },
                    onSelectEvolutionFuel = { fuel -> vehicleIntelligenceViewModel.selectEvolutionFuel(fuel) },
                    onSelectEvolutionCompareMode = { mode -> vehicleIntelligenceViewModel.selectEvolutionCompareMode(mode) },
                    onSelectEvolutionPeriodB = { periodB -> vehicleIntelligenceViewModel.selectEvolutionPeriodB(periodB) },
                    onSetEvolutionCompareBRange = { start, end -> vehicleIntelligenceViewModel.setEvolutionCompareBRange(start, end) },
                    onSelectEvolutionHistoryFilter = { filter -> vehicleIntelligenceViewModel.selectEvolutionHistoryFilter(filter) },
                    onNavigateToAlerts = {
                        navController.navigate(AutovexDestination.AlertsCenter.route)
                    },
                    onNavigateToSmartTimeline = {
                        navController.navigate(AutovexDestination.SmartTimeline.route)
                    },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(AutovexDestination.AlertsCenter.route) {
                val uiState by alertsViewModel.uiState.collectAsStateWithLifecycle()
                AlertsCenterScreen(
                    uiState = uiState,
                    onSelectStatusTab = { tab -> alertsViewModel.setStatusTab(tab) },
                    onSelectResolvedTab = { resolved -> alertsViewModel.setShowResolvedTab(resolved) },
                    onSelectCategory = { cat -> alertsViewModel.setSelectedCategory(cat) },
                    onSelectAlertForDetail = { alert -> alertsViewModel.selectAlertForDetail(alert) },
                    onMarkResolved = { id -> alertsViewModel.markResolved(id) },
                    onReopenAlert = { id -> alertsViewModel.reopenAlert(id) },
                    onToggleMaintenanceAlerts = { enabled -> alertsViewModel.setMaintenanceAlertsEnabled(enabled) },
                    onToggleConsumptionAlerts = { enabled -> alertsViewModel.setConsumptionAlertsEnabled(enabled) },
                    onToggleCostAlerts = { enabled -> alertsViewModel.setCostAlertsEnabled(enabled) },
                    onSyncNow = { alertsViewModel.syncNow() },
                    onNavigateToDestination = { route -> navController.navigate(route) },
                    onNavigateBack = { navController.popBackStack() }
                )
            }

            composable(AutovexDestination.BackupSystem.route) {
                val uiState by backupViewModel.uiState.collectAsStateWithLifecycle()
                BackupScreen(
                    uiState = uiState,
                    onTriggerBackup = { backupViewModel.triggerManualBackup() },
                    onToggleAutoBackup = { enabled -> backupViewModel.toggleAutoBackup(enabled) },
                    onRefreshList = { backupViewModel.refreshBackupList() },
                    onConfirmRestore = { file -> backupViewModel.confirmRestore(file) },
                    onCancelRestore = { backupViewModel.cancelRestore() },
                    onExecuteRestore = { backupViewModel.executeRestore() },
                    onNavigateBack = {
                        navController.popBackStack()
                    },
                    onDismissMessage = { backupViewModel.clearMessages() },
                    onExportToUri = { uri -> backupViewModel.exportBackupToUri(uri) },
                    onPrepareRestoreFromUri = { uri, name -> backupViewModel.prepareRestoreFromUri(uri, name) },
                    onToggleSafetyBackupBeforeRestore = { enabled ->
                        backupViewModel.setCreateSafetyBackupBeforeRestore(enabled)
                    },
                    onNavigateToDataIntegrity = {
                        navController.navigate(AutovexDestination.DataIntegrity.route)
                    },
                    onNavigateToAdxSync = {
                        navController.navigate(AutovexDestination.AdxSync.route)
                    }
                )
            }

            composable(AutovexDestination.TollManagement.route) {
                CompositionLocalProvider(LocalFuelVisualTheme provides neutralFinancialTheme) {
                tollManagementViewModel?.let { vm ->
                    val tollContext = LocalContext.current
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    TollManagementScreen(
                        uiState = uiState,
                        onProcessPdfUris = { uris -> vm.processSelectedPdfUris(uris) },
                        onSelectPreviewDraft = { draftId -> vm.selectPreviewDraft(draftId) },
                        onRemovePreviewDraft = { draftId -> vm.removeDraftFromPreview(draftId) },
                        onToggleDraftPassage = { draftId, itemId -> vm.togglePassageSelection(draftId, itemId) },
                        onEditDraftPassage = { draftId, itemId, date, time, conc, hw, mun, amount, paid, reimb ->
                            vm.editDraftPassage(draftId, itemId, date, time, conc, hw, mun, amount, paid, reimb)
                        },
                        onRecoverUnparsedLine = { draftId, lineId, date, time, conc, hw, mun, amount ->
                            vm.recoverUnparsedLine(draftId, lineId, date, time, conc, hw, mun, amount)
                        },
                        onDismissUnparsedLine = { draftId, lineId -> vm.dismissUnparsedLine(draftId, lineId) },
                        onSaveSingleDraft = { draftId -> vm.saveSingleDraft(draftId) },
                        onSaveAllDrafts = { vm.saveAllReadyDrafts() },
                        onCancelImport = { vm.cancelImportPreview() },
                        onSetViewMode = { mode -> vm.setViewMode(mode) },
                        onSelectWeeklyBatch = { batchId -> vm.selectWeeklyBatch(batchId) },
                        onSelectChartCategory = { category -> vm.setChartCategory(category) },
                        onSearchQueryChange = { query -> vm.setSearchQuery(query) },
                        onSelectPeriodFilter = { period -> vm.setPeriodFilter(period) },
                        onSetCustomDateRange = { start, end -> vm.setCustomDateRange(start, end) },
                        onSelectConcessionaire = { conc -> vm.setConcessionaireFilter(conc) },
                        onSelectHighway = { hw -> vm.setHighwayFilter(hw) },
                        onSelectMunicipality = { mun -> vm.setMunicipalityFilter(mun) },
                        onApplyAmountRange = { minRaw, maxRaw -> vm.setAmountRangeFilter(minRaw, maxRaw) },
                        onClearFilters = { vm.clearFilters() },
                        onUpdateSavedEntry = { entry, date, time, conc, hw, mun, amount, paid, reimbursable, reimbursed ->
                            vm.updateSavedEntry(entry, date, time, conc, hw, mun, amount, paid, reimbursable, reimbursed)
                        },
                        onToggleReimbursed = { entry -> vm.toggleReimbursed(entry) },
                        onDeleteSavedEntry = { id -> vm.deleteSavedEntry(id) },
                        onDeleteBatch = { batchId -> vm.deleteBatch(batchId) },
                        onResolveStoredPdfUri = { batch -> vm.resolveStoredPdfUri(batch) },
                        onNotifyMessage = { status, error -> vm.notifyMessage(status, error) },
                        onDismissMessage = { vm.clearMessages() },
                        onNavigateBack = { navController.popBackStack() },
                        onMarkBatchReimbursed = { batchId -> vm.markBatchAsReimbursed(batchId) },
                        onSelectCompareMonths = { a, b -> vm.selectCompareMonths(a, b) },
                        onCancelDuplicatePdf = { draftId -> vm.cancelDuplicatePdfImport(draftId) },
                        onProceedDuplicatePdf = { draftId -> vm.proceedWithDuplicatePdfImport(draftId) },
                        onResolvePassageOrigin = { entry -> vm.resolvePassageOrigin(entry) },
                        onOpenManualTollDialog = { vm.openManualTollDialog() },
                        onDismissManualTollDialog = { vm.dismissManualTollDialog() },
                        onManualDateChanged = { vm.onManualDateChanged(it) },
                        onManualTimeChanged = { vm.onManualTimeChanged(it) },
                        onManualHighwayChanged = { vm.onManualHighwayChanged(it) },
                        onManualPlazaChanged = { vm.onManualPlazaChanged(it) },
                        onManualConcessionaireChanged = { vm.onManualConcessionaireChanged(it) },
                        onManualAmountChanged = { vm.onManualAmountChanged(it) },
                        onManualPaymentMethodChanged = { vm.onManualPaymentMethodChanged(it) },
                        onManualTripSelected = { vm.onManualTripSelected(it) },
                        onManualReimbursableChanged = { vm.onManualReimbursableChanged(it) },
                        onProcessManualTicketOcr = { uri, tempFile ->
                            vm.processManualTicketOcr(tollContext, uri, tempFile)
                        },
                        onSubmitManualToll = { vm.submitManualTollEntry() },
                        onDismissManualDuplicateDialog = { vm.dismissManualDuplicateDialog() },
                        onConfirmSaveManualDespiteDuplicate = { vm.confirmSaveManualDespiteDuplicate() },
                        onUpdateSavedManualEntry = { entry, date, time, conc, hw, mun, plaza, payment, amount, paid, reimbursable, reimbursed, tripId ->
                            vm.updateSavedEntry(
                                entry = entry,
                                dateText = date,
                                timeText = time,
                                concessionaire = conc,
                                highway = hw,
                                municipality = mun,
                                amountRaw = amount,
                                isPaid = paid,
                                isReimbursable = reimbursable,
                                isReimbursed = reimbursed,
                                plaza = plaza,
                                paymentMethod = payment,
                                tripId = tripId
                            )
                        },
                        onShowOcrDetails = { vm.showOcrDetailsDialog() },
                        onDismissOcrDetails = { vm.dismissOcrDetailsDialog() },
                        onOpenAssociateTripDialog = { vm.openAssociateTripDialog(it) },
                        onDismissAssociateTripDialog = { vm.dismissAssociateTripDialog() },
                        onAssociationSearchQueryChanged = { vm.onAssociationSearchQueryChanged(it) },
                        onToggleShowOnlySuggestionsInAssociation = { vm.toggleShowOnlySuggestionsInAssociation(it) },
                        onSelectTripForAssociation = { vm.selectTripForAssociation(it) },
                        onRequestConfirmTripAssociation = { vm.requestConfirmTripAssociation() },
                        onCancelConfirmTripAssociation = { vm.cancelConfirmTripAssociation() },
                        onConfirmTripAssociation = { vm.confirmTripAssociation() }
                    )
                }
                }
            }

            composable(AutovexDestination.DataIntegrity.route) {
                dataIntegrityViewModel?.let { vm ->
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    DataIntegrityScreen(
                        uiState = uiState,
                        onSelectCategoryFilter = { cat -> vm.selectCategoryFilter(cat) },
                        onSelectStatusFilter = { status -> vm.selectStatusFilter(status) },
                        onClearFilters = { vm.clearFilters() },
                        onOpenFindingDetail = { finding -> vm.openFindingDetail(finding) },
                        onDismissFindingDetail = { vm.dismissFindingDetail() },
                        onRefreshAudit = { vm.refreshAudit() },
                        onNavigateToModule = { route ->
                            navController.navigate(route) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            composable(AutovexDestination.SmartTimeline.route) {
                smartTimelineViewModel?.let { vm ->
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    SmartTimelineScreen(
                        uiState = uiState,
                        onToggleSortOrder = { vm.toggleSortOrder() },
                        onToggleTypeFilter = { type -> vm.toggleTypeFilter(type) },
                        onClearTypeFilters = { vm.clearTypeFilters() },
                        onSelectPeriodFilter = { period -> vm.selectPeriodFilter(period) },
                        onSetCustomDateRange = { start, end -> vm.setCustomDateRange(start, end) },
                        onSelectFuelFilter = { fuel -> vm.selectFuelFilter(fuel) },
                        onSelectFinancialCategoryFilter = { cat -> vm.selectFinancialCategoryFilter(cat) },
                        onSearchQueryChanged = { q -> vm.setSearchQuery(q) },
                        onToggleAdvancedFilters = { vm.toggleAdvancedFilters() },
                        onClearAllFilters = { vm.clearAllFilters() },
                        onLoadMore = { vm.loadMoreEvents() },
                        onOpenEventDetail = { ev -> vm.openEventDetail(ev) },
                        onDismissEventDetail = { vm.dismissEventDetail() },
                        onNavigateToModule = { route ->
                            navController.navigate(route) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            composable(AutovexDestination.GeneralPerformanceReport.route) {
                generalPerformanceReportViewModel?.let { vm ->
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    GeneralPerformanceReportScreen(
                        uiState = uiState,
                        onSelectPeriod = { period -> vm.selectPeriod(period) },
                        onSetCustomARange = { start, end -> vm.setCustomARange(start, end) },
                        onSelectFuelFilter = { fuel -> vm.selectFuelFilter(fuel) },
                        onSelectComparisonMode = { mode -> vm.selectComparisonMode(mode) },
                        onSelectPeriodB = { periodB -> vm.selectPeriodB(periodB) },
                        onSetCustomBRange = { start, end -> vm.setCustomBRange(start, end) },
                        onNavigateToModule = { route ->
                            navController.navigate(route) {
                                launchSingleTop = true
                            }
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            composable(AutovexDestination.TripManagement.route) {
                tripViewModel?.let { vm ->
                    val context = LocalContext.current
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    TripManagementScreen(
                        uiState = uiState,
                        onSelectTab = { tab -> vm.selectTab(tab) },
                        onSelectReportCategory = { cat -> vm.selectReportCategory(cat) },
                        onStartTrip = { org, dest, odo, pur, rate, isRes, notes ->
                            vm.startTrip(org, dest, odo, pur, rate, isRes, notes)
                        },
                        onRequestFinishTrip = { trip -> vm.requestFinishTrip(trip) },
                        onDismissFinishTrip = { vm.dismissConfirmLastTrip() },
                        onFinishTripWithDayCheck = { id, odo, closeDay ->
                            vm.finishActiveTrip(id, odo, closeDay)
                        },
                        onBeginEditingTrip = { trip -> vm.beginEditingTrip(trip) },
                        onCancelEditingTrip = { vm.cancelEditingTrip() },
                        onUpdateTrip = { edited -> vm.updateTrip(edited) },
                        onSetHomeAddress = { addr -> vm.setHomeAddress(addr) },
                        onMarkDayClosed = { vm.markTodayClosed() },
                        onUnmarkDayClosed = { vm.unmarkTodayClosed() },
                        onSetShowDayClosedSummary = { show -> vm.setShowDayClosedSummary(show) },
                        onDeleteTrip = { id -> vm.deleteTrip(id) },
                        onSearchQueryChange = { q -> vm.setSearchQuery(q) },
                        onSelectPeriodFilter = { period -> vm.setPeriodFilter(period) },
                        onSelectPurposeFilter = { purpose -> vm.setPurposeFilter(purpose) },
                        onSelectFinancialStatusFilter = { status -> vm.setFinancialStatusFilter(status) },
                        onSelectTollFilter = { tollFilter -> vm.setTollFilter(tollFilter) },
                        onClearFilters = { vm.clearAllFilters() },
                        onRecordReimbursementPayment = { revId, amount, notes ->
                            vm.recordReimbursementPayment(revId, amount, notes)
                        },
                        onToggleReimbursementSelection = { revId ->
                            vm.toggleReimbursementSelection(revId)
                        },
                        onToggleSelectAllReimbursements = {
                            vm.toggleSelectAllEligibleReimbursements()
                        },
                        onConfirmBatchReimbursementPayment = { notes ->
                            vm.confirmBatchReimbursementPayment(notes)
                        },
                        onDeleteReimbursementPayment = { paymentId ->
                            vm.deleteReimbursementPayment(paymentId)
                        },
                        onAssignTollToTrip = { tollId, tripId ->
                            vm.assignTollToTrip(tollId, tripId)
                        },
                        onReassociateTolls = { vm.reassociateTollsRetroactively() },
                        onSelectChartBar = { bar -> vm.selectChartBarForDetail(bar) },
                        onGeneratePdf = { modality -> vm.generatePdf(context, modality) },
                        onSavePdfToUri = { pdf, uri -> vm.savePdfToUri(context, pdf.file, uri) },
                        onDismissGeneratedPdf = { vm.dismissGeneratedPdfPreview() },
                        onClearMessages = { vm.clearMessages() },
                        onRefreshGpsStatus = { vm.refreshGpsStatus() },
                        onOpenObdConnect = {
                            navController.navigate(AutovexDestination.ObdConnect.route)
                        },
                        onRequestFinishTripFromPerformance = { trip ->
                            vm.requestFinishTripFromPerformance(trip)
                        },
                        onConsumePendingTripSummary = {
                            vm.consumePendingTripSummaryNavigation()
                        },
                        onOpenTripSummary = {
                            navController.navigate(AutovexDestination.TripPerformanceSummary.route)
                        },
                        onSetCurrentFuelBars = { bars -> vm.setCurrentFuelBars(bars) },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            composable(AutovexDestination.TripPerformanceSummary.route) {
                tripViewModel?.let { vm ->
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    com.example.features.trips.TripPerformanceSummaryScreen(
                        summary = uiState.completedTripSummary,
                        onClose = { navController.popBackStack() }
                    )
                }
            }

            composable(AutovexDestination.ObdConnect.route) {
                obdConnectViewModel?.let { vm ->
                    val obdState by vm.uiState.collectAsStateWithLifecycle()
                    AutovexObdConnectScreen(
                        uiState = obdState,
                        onRefreshDevices = { vm.refreshDevicesAndPermissions() },
                        onStartSearch = { vm.startSearch() },
                        onStopSearch = { vm.stopSearch() },
                        onSelectDevice = { dev -> vm.selectDevice(dev) },
                        onConnect = { dev -> vm.connect(dev) },
                        onDisconnect = { vm.disconnect() },
                        onReconnect = { vm.reconnect() },
                        onRefreshDiagnostics = { vm.refreshDiagnosticsReadOnly() },
                        onClearDtcCodes = { vm.clearDtcCodes() },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
            }

            composable(AutovexDestination.RevenueModule.route) {
                CompositionLocalProvider(LocalFuelVisualTheme provides neutralFinancialTheme) {
                revenueViewModel?.let { vm ->
                    val uiState by vm.uiState.collectAsStateWithLifecycle()
                    RevenueScreen(
                        uiState = uiState,
                        onSaveManualRevenue = { id, cat, desc, amount, date, payer, notes ->
                            vm.saveManualRevenue(id, cat, desc, amount, date, payer, notes)
                        },
                        onRecordPayment = { revId, amount, date, notes ->
                            vm.recordPayment(revId, amount, date, notes)
                        },
                        onDeleteRevenue = { id ->
                            vm.deleteRevenue(id)
                        },
                        onToggleReimbursementSelection = { revId ->
                            vm.toggleReimbursementSelection(revId)
                        },
                        onToggleSelectAllReimbursements = {
                            vm.toggleSelectAllEligibleReimbursements()
                        },
                        onConfirmBatchPayment = { notes ->
                            vm.confirmBatchReimbursementPayment(notes)
                        },
                        onClearMessages = {
                            vm.clearMessages()
                        },
                        onNavigateBack = { navController.popBackStack() }
                    )
                }
                }
            }
        }
        }
    }
    }
}
