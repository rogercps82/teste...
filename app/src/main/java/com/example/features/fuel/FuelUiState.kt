package com.example.features.fuel

import com.example.database.entity.FuelEntryEntity
import com.example.domain.model.ActiveFuelCycleProgress
import com.example.domain.model.AutomaticMeasurementStatus
import com.example.domain.model.BarAutonomyCalculationResult
import com.example.domain.model.BarAutonomySimulationRecord
import com.example.domain.model.BarCalibrationGuidance
import com.example.domain.model.CalibrationConfidenceStatus
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.CockpitMiniChartsData
import com.example.domain.model.EnrichedBarSimulationItem
import com.example.domain.model.FuelCalibrationSummary
import com.example.domain.model.FuelConsumptionCycle
import com.example.domain.model.FuelPeriodFilter
import com.example.domain.model.FuelRefuelStatsReport
import com.example.domain.model.FuelSmartSimulationReport
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.RefuelAssociationCandidate
import com.example.domain.model.RefuelFrequencyReport
import com.example.domain.model.Vehicle

enum class FuelSimulatorSubTab(val label: String, val testTag: String) {
    COST_COMPARISON("CUSTO / POSTO", "fuel_simulator_subtab_cost"),
    BAR_AUTONOMY("AUTONOMIA POR BARRAS", "fuel_simulator_subtab_bars")
}

data class BarAutonomySimulatorUiState(
    val selectedBars: Int = 4,
    val selectedFuelName: String = FuelTypeCatalog.GASOLINA_COMUM,
    val selectedChartFuelName: String = FuelTypeCatalog.GASOLINA_COMUM,
    val calculation: BarAutonomyCalculationResult = BarAutonomyCalculationResult(
        selectedBars = 4,
        fuelName = FuelTypeCatalog.GASOLINA_COMUM,
        fuelKey = ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM),
        tankCapacityLiters = 0.0,
        isTankCapacityValid = false,
        initialEstimatedLiters = 0.0,
        learnedEstimatedLiters = null,
        activeEstimatedLiters = 0.0,
        isUsingCalibratedVolume = false,
        levelObservationsCount = 0,
        historicalAvgKmPerLiter = null,
        validCyclesCount = 0,
        isAverageAvailable = false,
        estimatedAutonomyKm = null,
        isReserveAlert = false,
        availableFuels = listOf(FuelTypeCatalog.GASOLINA_COMUM, FuelTypeCatalog.ETANOL)
    ),
    val calibrationSummary: FuelCalibrationSummary = FuelCalibrationSummary(
        fuelName = FuelTypeCatalog.GASOLINA_COMUM,
        fuelKey = ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM),
        tankCapacityLiters = 0.0,
        confidenceStatus = CalibrationConfidenceStatus.INICIAL,
        totalValidObservations = 0,
        calibratedLevelsCount = 0,
        levels = emptyList(),
        statusExplanation = ""
    ),
    val chartCalibrationSummary: FuelCalibrationSummary = FuelCalibrationSummary(
        fuelName = FuelTypeCatalog.GASOLINA_COMUM,
        fuelKey = ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM),
        tankCapacityLiters = 0.0,
        confidenceStatus = CalibrationConfidenceStatus.INICIAL,
        totalValidObservations = 0,
        calibratedLevelsCount = 0,
        levels = emptyList(),
        statusExplanation = ""
    ),
    val allSavedSimulations: List<BarAutonomySimulationRecord> = emptyList(),
    val historyForSelectedFuel: List<EnrichedBarSimulationItem> = emptyList(),
    val guidance: BarCalibrationGuidance = BarCalibrationGuidance(),
    val inspectedSimulationId: String? = null,
    val manualCandidatesForInspected: List<RefuelAssociationCandidate> = emptyList()
)

data class FuelSimulatorUiState(
    val activeSubTab: FuelSimulatorSubTab = FuelSimulatorSubTab.COST_COMPARISON,
    val fuelPricesRawByKey: Map<String, String> = mapOf(
        ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM) to "",
        ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_ADITIVADA) to "",
        ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.ETANOL) to "",
        ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.DIESEL_S10) to "",
        ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GNV) to ""
    ),
    val desiredLitersRaw: String = "",
    val desiredDistanceRaw: String = "100",
    val intendedFuelName: String = FuelTypeCatalog.GASOLINA_COMUM,
    val showAdditionalFuels: Boolean = false,
    val report: FuelSmartSimulationReport = FuelSmartSimulationReport(),
    val barAutonomy: BarAutonomySimulatorUiState = BarAutonomySimulatorUiState()
)

data class PendingCockpitOdometerTransfer(
    val transferId: Long,
    val odometerValue: Double,
    val displayText: String
)

data class FuelUiState(
    val vehicle: Vehicle? = null,
    val allEntries: List<FuelEntryEntity> = emptyList(),
    val filteredEntries: List<FuelEntryEntity> = emptyList(),
    val cycleKmLMap: Map<Long, Double?> = emptyMap(),
    val completedCycles: List<FuelConsumptionCycle> = emptyList(),
    val activeCycle: ActiveFuelCycleProgress? = null,
    val automaticMeasurement: AutomaticMeasurementStatus = AutomaticMeasurementStatus(),
    val miniCharts: CockpitMiniChartsData = CockpitMiniChartsData(),

    // Computed Telemetry Stats
    val totalSpent: Double = 0.0,
    val monthSpent: Double = 0.0,
    val monthLiters: Double = 0.0,
    val realKmL: Double? = null,
    val costPerKm: Double? = null,
    val cycleCostPerKm: Double? = null,
    val totalDistanceKm: Double = 0.0,
    val avgPricePerLiter: Double? = null,
    val lastEntry: FuelEntryEntity? = null,
    val refuelStats: FuelRefuelStatsReport = FuelRefuelStatsReport(),
    val refuelFrequency: RefuelFrequencyReport = RefuelFrequencyReport(),

    // Filters
    val selectedPeriodFilter: FuelPeriodFilter = FuelPeriodFilter.ALL,
    val selectedFuelTypeFilter: String = "TODOS",
    val customPeriodStartMs: Long? = null,
    val customPeriodEndMs: Long? = null,
    val customPeriodLabel: String? = null,

    // Active Tab in FuelScreen: 0 = Abastecer (Form), 1 = Histórico, 2 = Simulador
    val selectedTab: Int = 0,

    // Simulador Inteligente de Abastecimento (100% temporário, sem gravação no banco)
    val simulator: FuelSimulatorUiState = FuelSimulatorUiState(),

    // Form State (New or Edit)
    val isEditing: Boolean = false,
    val editingEntryId: Long = 0L,
    val formDateTimeMs: Long = System.currentTimeMillis(),
    val formFuelType: String = FuelTypeCatalog.GASOLINA_COMUM,
    val formCustomFuelType: String = "",
    val formGasStation: String = "",
    val formOdometerStr: String = "",
    val formLitersStr: String = "",
    val formPricePerLiterStr: String = "",
    val formTotalPriceStr: String = "",
    val formIsFullTank: Boolean = true,
    val formNotes: String = "",
    val formErrorMessage: String? = null,
    val pendingCockpitOdometerTransfer: PendingCockpitOdometerTransfer? = null,

    // Modals & UI Actions
    val entryToDelete: FuelEntryEntity? = null,
    val entryToDetail: FuelEntryEntity? = null,
    val userMessage: String? = null,
    val isSubmitting: Boolean = false,
    val isDeleting: Boolean = false
)
