package com.example.features.trips

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.core.datastore.CompletedTripGpsRoute
import com.example.core.datastore.PreferencesManager
import com.example.core.datastore.TripFuelLevelReference
import com.example.core.pdf.GeneratedTripPdf
import com.example.core.pdf.TripPdfExporter
import com.example.core.pdf.TripPdfModality
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.TripHistoryTelemetry
import com.example.core.util.Formatters
import com.example.domain.model.AmbiguousTollAlert
import com.example.domain.model.BarAutonomySimulationRecord
import com.example.domain.model.BatchReimbursementPolicy
import com.example.domain.model.Vehicle
import com.example.domain.model.DetailedTripReportRow
import com.example.domain.model.GeneralTripReport
import com.example.domain.model.MileageReconciliationEngine
import com.example.domain.model.MileageReconciliationResult
import com.example.domain.model.ProfessionalFinanceReport
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripChartBarItem
import com.example.domain.model.TripChartsBundle
import com.example.domain.model.TripEnrichedItem
import com.example.domain.model.TripFilterState
import com.example.domain.model.TripFinancialStatusFilter
import com.example.domain.model.TripPeriodFilter
import com.example.domain.model.TripPurposeFilter
import com.example.domain.model.TripReimbursementSummary
import com.example.domain.model.TripTollFilter
import com.example.domain.repository.FuelRepository
import com.example.domain.repository.MaintenanceRepository
import com.example.domain.repository.RevenueRepository
import com.example.domain.repository.TollRepository
import com.example.domain.repository.TripRepository
import com.example.domain.repository.VehicleRepository
import com.example.features.obd.ObdConnectionCoordinator
import com.example.features.obd.ObdLiveSnapshot
import com.example.features.trips.gps.TripGpsLiveSnapshot
import com.example.features.trips.gps.TripGpsMetricsEngine
import com.example.features.trips.gps.TripHistoryTelemetryCalculator
import com.example.features.trips.gps.TripGpsTrackingCoordinator
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.atomic.AtomicBoolean

enum class TripModuleTab(val label: String, val testTag: String) {
    PAINEL("PAINEL", "tab_trips_painel"),
    TRIP_PERFORMANCE("TRIP PERFORMANCE", "tab_trips_performance"),
    DESLOCAMENTOS("DESLOCAMENTOS", "tab_trips_deslocamentos"),
    RELATORIOS("RELATÓRIOS", "tab_trips_relatorios"),
    REEMBOLSOS("REEMBOLSOS", "tab_trips_reembolsos"),
    GRAFICOS("GRÁFICOS", "tab_trips_graficos")
}

enum class TripReportCategory(val label: String) {
    GERAL("Relatório Geral"),
    HISTORICO_DETALHADO("Histórico Detalhado"),
    FINANCEIRO("Financeiro Profissional")
}

data class TripUiState(
    val selectedTab: TripModuleTab = TripModuleTab.PAINEL,
    val selectedReportCategory: TripReportCategory = TripReportCategory.GERAL,
    val vehicleDisplayLabel: String = "Veículo Único",
    val trips: List<TripEntryEntity> = emptyList(),
    val enrichedTrips: List<TripEnrichedItem> = emptyList(),
    val filteredTrips: List<TripEnrichedItem> = emptyList(),
    val filterState: TripFilterState = TripFilterState(),
    val operationalSnapshot: TripOperationalSnapshot = TripOperationalSnapshot(),
    val activeTrip: TripEntryEntity? = null,
    val currentVehicleOdometer: Double = 0.0,
    val suggestedOrigin: String = "Garagem / Base",
    val suggestedStartOdometer: Double = 0.0,
    val defaultRatePerKm: Double = 0.99,
    val homeAddress: String = "",
    val closedDays: Set<String> = emptySet(),
    val recentDestinations: List<String> = emptyList(),
    val isDayClosedToday: Boolean = false,
    val showDayClosedSummaryDialog: Boolean = false,
    val pendingFinishTrip: TripEntryEntity? = null,
    val editingTrip: TripEntryEntity? = null,
    val ambiguousTolls: List<AmbiguousTollAlert> = emptyList(),
    val generalReport: GeneralTripReport? = null,
    val mileageReconciliation: MileageReconciliationResult? = null,
    val filteredMileageReconciliation: MileageReconciliationResult? = null,
    val detailedRows: List<DetailedTripReportRow> = emptyList(),
    val professionalFinanceReport: ProfessionalFinanceReport? = null,
    val reimbursementSummary: TripReimbursementSummary? = null,
    val tripRevenues: List<RevenueEntryEntity> = emptyList(),
    val allPayments: List<RevenuePaymentEntity> = emptyList(),
    val eligibleBatchReimbursementIds: Set<Long> = emptySet(),
    val selectedReimbursementIds: Set<Long> = emptySet(),
    val selectedReimbursementsTotalAmount: Double = 0.0,
    val isProcessingBatchPayment: Boolean = false,
    val chartsBundle: TripChartsBundle? = null,
    val selectedChartDetailBar: TripChartBarItem? = null,
    val generatedPdf: GeneratedTripPdf? = null,
    val isGeneratingPdf: Boolean = false,
    val isLoading: Boolean = true,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val performanceTelemetry: TripPerformanceLiveTelemetry = TripPerformanceLiveTelemetry(),
    val performanceSessionAnalytics: TripPerformanceSessionAnalytics = TripPerformanceSessionAnalytics(),
    val generalPerformanceOverview: GeneralTripPerformanceOverview = GeneralTripPerformanceOverview(),
    val completedTripSummary: CompletedTripPerformanceSummary? = null,
    val pendingOpenTripSummary: Boolean = false,
    val fuelLevelReference: TripFuelLevelReference? = null,
    val completedTripGpsRoutes: List<CompletedTripGpsRoute> = emptyList()
)

private data class TripRawInputs(
    val trips: List<TripEntryEntity>,
    val activeTrip: TripEntryEntity?,
    val vehicle: Vehicle?,
    val homeAddress: String,
    val closedDays: Set<String>,
    val tolls: List<TollEntryEntity>,
    val revenues: List<RevenueEntryEntity>,
    val payments: List<RevenuePaymentEntity>,
    val fuels: List<FuelEntryEntity>,
    val maintenances: List<MaintenanceEntryEntity>,
    val barLastSelection: Pair<Int?, String?> = null to null,
    val barAutonomySimulations: List<BarAutonomySimulationRecord> = emptyList(),
    val gpsSnapshot: TripGpsLiveSnapshot = TripGpsLiveSnapshot(),
    val obdSnapshot: ObdLiveSnapshot = ObdLiveSnapshot(),
    val fuelLevelReference: TripFuelLevelReference? = null,
    val completedTripGpsRoutes: List<CompletedTripGpsRoute> = emptyList()
)

private data class TripUiControls(
    val selectedTab: TripModuleTab = TripModuleTab.PAINEL,
    val selectedReportCategory: TripReportCategory = TripReportCategory.GERAL,
    val filterState: TripFilterState = TripFilterState(),
    val showDayClosedSummaryDialog: Boolean = false,
    val editingTripId: Long? = null,
    val pendingFinishTripId: Long? = null,
    val selectedChartDetailBar: TripChartBarItem? = null,
    val generatedPdf: GeneratedTripPdf? = null,
    val isGeneratingPdf: Boolean = false,
    val selectedReimbursementIds: Set<Long> = emptySet(),
    val isProcessingBatchPayment: Boolean = false,
    val errorMessage: String? = null,
    val successMessage: String? = null,
    val completedTripSummary: CompletedTripPerformanceSummary? = null,
    val pendingOpenTripSummary: Boolean = false
)

class TripViewModel(
    private val tripRepository: TripRepository,
    private val vehicleRepository: VehicleRepository,
    private val preferencesManager: PreferencesManager,
    private val tollRepository: TollRepository? = null,
    private val revenueRepository: RevenueRepository? = null,
    private val fuelRepository: FuelRepository? = null,
    private val operationalCoordinator: TripOperationalCoordinator = TripOperationalCoordinator(),
    private val maintenanceRepository: MaintenanceRepository? = null,
    private val gpsTrackingCoordinator: TripGpsTrackingCoordinator? = null,
    private val obdConnectionCoordinator: ObdConnectionCoordinator? = null,
    private val telemetryRecorder: TripPerformanceTelemetryRecorder = TripPerformanceTelemetryRecorder()
) : ViewModel() {

    private val _selectedTab = MutableStateFlow(TripModuleTab.PAINEL)
    private val _selectedReportCategory = MutableStateFlow(TripReportCategory.GERAL)
    private val _filterState = MutableStateFlow(TripFilterState())
    private val _showDayClosedSummaryDialog = MutableStateFlow(false)
    private val _selectedChartDetailBar = MutableStateFlow<TripChartBarItem?>(null)
    private val _generatedPdf = MutableStateFlow<GeneratedTripPdf?>(null)
    private val _isGeneratingPdf = MutableStateFlow(false)
    private val _selectedReimbursementIds = MutableStateFlow<Set<Long>>(emptySet())
    private val _isProcessingBatchPayment = MutableStateFlow(false)
    private val batchPaymentLock = AtomicBoolean(false)
    private val _errorMessage = MutableStateFlow<String?>(null)
    private val _successMessage = MutableStateFlow<String?>(null)
    private val _defaultRatePerKm = MutableStateFlow(0.99)
    private val _completedTripSummary = MutableStateFlow<CompletedTripPerformanceSummary?>(null)
    private val _pendingOpenTripSummary = MutableStateFlow(false)
    @Volatile
    private var openSummaryAfterFinish = false

    init {
        viewModelScope.launch {
            try {
                val rate = tripRepository.getCurrentRatePerKm()
                _defaultRatePerKm.value = rate
            } catch (_: Exception) {}
        }
        gpsTrackingCoordinator?.let { coordinator ->
            viewModelScope.launch {
                tripRepository.getActiveTrip()
                    .distinctUntilChanged { old, new -> old?.id == new?.id }
                    .collect { activeTrip ->
                        coordinator.handleActiveTripChanged(activeTrip)
                    }
            }
        }
        viewModelScope.launch {
            combine(
                tripRepository.getActiveTrip(),
                gpsTrackingCoordinator?.snapshot ?: flowOf(TripGpsLiveSnapshot()),
                obdConnectionCoordinator?.snapshot ?: flowOf(ObdLiveSnapshot())
            ) { activeTrip, gpsSnap, obdSnap ->
                Triple(activeTrip, gpsSnap, obdSnap)
            }.collect { (activeTrip, gpsSnap, obdSnap) ->
                telemetryRecorder.recordObservation(
                    activeTrip = activeTrip,
                    gpsSnapshot = gpsSnap,
                    obdSnapshot = obdSnap
                )
            }
        }
    }

    @OptIn(FlowPreview::class)
    private val rawInputsFlow: Flow<TripRawInputs> = combine(
        combine(
            tripRepository.getAllTrips(),
            tripRepository.getActiveTrip(),
            vehicleRepository.getVehicleFlow(),
            preferencesManager.homeAddress,
            preferencesManager.closedDays
        ) { trips, active, vehicle, homeAddr, closedDays ->
            Triple(trips, active, Triple(vehicle, homeAddr, closedDays))
        },
        combine(
            tollRepository?.getAllEntries() ?: flowOf(emptyList()),
            revenueRepository?.getAllRevenues() ?: flowOf(emptyList()),
            revenueRepository?.getAllPayments() ?: flowOf(emptyList()),
            combine(
                fuelRepository?.getAllEntries() ?: flowOf(emptyList()),
                preferencesManager.barAutonomyLastSelection
            ) { fuels, barSelection -> fuels to barSelection },
            combine(
                maintenanceRepository?.getAllHistory() ?: flowOf(emptyList()),
                gpsTrackingCoordinator?.snapshot ?: flowOf(TripGpsLiveSnapshot()),
                obdConnectionCoordinator?.snapshot?.sample(500L) ?: flowOf(ObdLiveSnapshot())
            ) { maintenances, gpsSnap, obdSnap -> Triple(maintenances, gpsSnap, obdSnap) }
        ) { tolls, revenues, payments, fuelsAndBar, maintsGpsObd ->
            listOf(
                tolls,
                revenues,
                payments,
                fuelsAndBar.first,
                maintsGpsObd.first,
                fuelsAndBar.second,
                maintsGpsObd.second,
                maintsGpsObd.third
            )
        }
    ) { partA, partB ->
        @Suppress("UNCHECKED_CAST")
        TripRawInputs(
            trips = partA.first,
            activeTrip = partA.second,
            vehicle = partA.third.first,
            homeAddress = partA.third.second,
            closedDays = partA.third.third,
            tolls = partB[0] as List<TollEntryEntity>,
            revenues = partB[1] as List<RevenueEntryEntity>,
            payments = partB[2] as List<RevenuePaymentEntity>,
            fuels = partB[3] as List<FuelEntryEntity>,
            maintenances = partB[4] as List<MaintenanceEntryEntity>,
            barLastSelection = partB[5] as Pair<Int?, String?>,
            gpsSnapshot = partB[6] as TripGpsLiveSnapshot,
            obdSnapshot = partB[7] as ObdLiveSnapshot
        )
    }

    private val rawInputsWithBarCalibrationFlow: Flow<TripRawInputs> = combine(
        combine(rawInputsFlow, preferencesManager.barAutonomySimulations) { raw, calibrationRecords ->
            raw.copy(barAutonomySimulations = calibrationRecords)
        },
        combine(
            preferencesManager.tripFuelLevelReference,
            preferencesManager.completedTripGpsRoutes
        ) { reference, routes -> reference to routes }
    ) { raw, references ->
        raw.copy(
            fuelLevelReference = references.first,
            completedTripGpsRoutes = references.second
        )
    }

    private val controlsFlow: Flow<TripUiControls> = combine(
        combine(
            _selectedTab,
            _selectedReportCategory,
            _filterState,
            _showDayClosedSummaryDialog,
            operationalCoordinator.editingTripId
        ) { tab, reportCat, filter, showDaySummary, editingId ->
            TripUiControls(
                selectedTab = tab,
                selectedReportCategory = reportCat,
                filterState = filter,
                showDayClosedSummaryDialog = showDaySummary,
                editingTripId = editingId
            )
        },
        combine(
            operationalCoordinator.pendingFinalizationTripId,
            _selectedChartDetailBar,
            _generatedPdf,
            _isGeneratingPdf,
            combine(
                _errorMessage,
                _successMessage,
                _selectedReimbursementIds,
                _isProcessingBatchPayment,
                combine(_completedTripSummary, _pendingOpenTripSummary) { s, p -> s to p }
            ) { e, s, selIds, procBatch, summaryPair ->
                listOf(e, s, selIds, procBatch, summaryPair)
            }
        ) { pendingId, chartBar, pdf, isGenPdf, extra ->
            listOf(pendingId, chartBar, pdf, isGenPdf, extra)
        }
    ) { base, tail ->
        @Suppress("UNCHECKED_CAST")
        val extra = tail[4] as List<Any?>
        @Suppress("UNCHECKED_CAST")
        val summaryPair = extra[4] as Pair<CompletedTripPerformanceSummary?, Boolean>
        @Suppress("UNCHECKED_CAST")
        base.copy(
            pendingFinishTripId = tail[0] as Long?,
            selectedChartDetailBar = tail[1] as TripChartBarItem?,
            generatedPdf = tail[2] as GeneratedTripPdf?,
            isGeneratingPdf = tail[3] as Boolean,
            errorMessage = extra[0] as String?,
            successMessage = extra[1] as String?,
            selectedReimbursementIds = extra[2] as Set<Long>,
            isProcessingBatchPayment = extra[3] as Boolean,
            completedTripSummary = summaryPair.first,
            pendingOpenTripSummary = summaryPair.second
        )
    }

    val uiState: StateFlow<TripUiState> = combine(
        rawInputsWithBarCalibrationFlow,
        controlsFlow,
        telemetryRecorder.sessionAnalytics
    ) { raw, ctrl, sessionAnalytics ->
        val currentOdo = raw.vehicle?.currentOdometer ?: 0.0
        val vehicleLabel = raw.vehicle?.let { "${it.brand} ${it.model} • ${it.plate}" } ?: "Veículo Único"
        val lastTrip = raw.trips.maxByOrNull { it.startTimestamp }
        val suggestedOrg = lastTrip?.destination?.ifBlank { null }
            ?: raw.homeAddress.ifBlank { "Base / Garagem" }
        val suggestedOdo = lastTrip?.endOdometer ?: currentOdo
        val recentDests = raw.trips.map { it.destination }.filter { it.isNotBlank() }.distinct().take(8)
        val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val isClosed = raw.closedDays.contains(todayStr)

        val enriched = TripAnalyticsEngine.enrichTrips(
            trips = raw.trips,
            tolls = raw.tolls,
            revenues = raw.revenues
        )
        val filtered = TripAnalyticsEngine.applyFilters(enriched, ctrl.filterState)
        val operational = TripOperationalCoordinator.resolveSnapshot(
            trips = raw.trips,
            activeTrip = raw.activeTrip,
            closedDays = raw.closedDays,
            editingTripId = ctrl.editingTripId,
            pendingFinalizationTripId = ctrl.pendingFinishTripId
        )

        val editingTripObj = ctrl.editingTripId?.let { id -> raw.trips.find { it.id == id } }
        val pendingFinishObj = ctrl.pendingFinishTripId?.let { id -> raw.trips.find { it.id == id } }

        val tripRevenuesOnly = raw.revenues.filter {
            it.category == "KM_REIMBURSEMENT" || it.category == "TOLL_REIMBURSEMENT"
        }
        val tripsById = raw.trips.associateBy { it.id }
        val eligibleBatchIds = tripRevenuesOnly
            .filter { rev ->
                BatchReimbursementPolicy.isEligibleForBatchReceipt(
                    revenue = rev,
                    linkedTrip = rev.tripId?.let { tripsById[it] },
                    requireReimbursementCategory = true
                )
            }
            .map { it.id }
            .toSet()
        val effectiveSelectedIds = ctrl.selectedReimbursementIds.intersect(eligibleBatchIds)
        val selectedBatchTotal = BatchReimbursementPolicy.sumSelectedPendingAmount(
            revenues = tripRevenuesOnly,
            selectedIds = effectiveSelectedIds,
            tripsById = tripsById,
            requireReimbursementCategory = true
        )

        val mileageReconciliation = MileageReconciliationEngine.reconcile(
            vehicle = raw.vehicle,
            fuelEntries = raw.fuels,
            tripEntries = raw.trips,
            maintenanceEntries = raw.maintenances
        )
        val filteredMileageReconciliation = if (ctrl.filterState.period == TripPeriodFilter.ALL) {
            mileageReconciliation
        } else {
            val (rangeStart, rangeEnd) = TripAnalyticsEngine.resolvePeriodBounds(
                period = ctrl.filterState.period,
                customStartMs = ctrl.filterState.customStartMs,
                customEndMs = ctrl.filterState.customEndMs
            )
            MileageReconciliationEngine.reconcileForPeriod(
                fullResult = mileageReconciliation,
                tripEntries = raw.trips,
                rangeStartMs = rangeStart,
                rangeEndMs = rangeEnd
            )
        }

        val performanceTelemetry = TripPerformanceTelemetryBuilder.build(
            activeTrip = raw.activeTrip,
            vehicle = raw.vehicle,
            fuelEntries = raw.fuels,
            barLastSelection = raw.barLastSelection,
            barAutonomySimulations = raw.barAutonomySimulations,
            fuelLevelReference = raw.fuelLevelReference,
            sessionAnalytics = sessionAnalytics,
            gpsSnapshot = raw.gpsSnapshot,
            obdSnapshot = raw.obdSnapshot
        )
        val generalPerformanceOverview = TripPerformanceAnalyticsEngine.buildGeneralOverview(raw.trips)

        TripUiState(
            selectedTab = ctrl.selectedTab,
            selectedReportCategory = ctrl.selectedReportCategory,
            vehicleDisplayLabel = vehicleLabel,
            trips = raw.trips,
            enrichedTrips = enriched,
            filteredTrips = filtered,
            filterState = ctrl.filterState,
            operationalSnapshot = operational,
            activeTrip = raw.activeTrip,
            currentVehicleOdometer = currentOdo,
            suggestedOrigin = suggestedOrg,
            suggestedStartOdometer = suggestedOdo,
            defaultRatePerKm = _defaultRatePerKm.value,
            homeAddress = raw.homeAddress,
            closedDays = raw.closedDays,
            recentDestinations = recentDests,
            isDayClosedToday = isClosed,
            showDayClosedSummaryDialog = ctrl.showDayClosedSummaryDialog,
            pendingFinishTrip = pendingFinishObj,
            editingTrip = editingTripObj,
            ambiguousTolls = TripAnalyticsEngine.findAmbiguousTolls(raw.trips, raw.tolls),
            generalReport = TripAnalyticsEngine.buildGeneralReport(filtered),
            mileageReconciliation = mileageReconciliation,
            filteredMileageReconciliation = filteredMileageReconciliation,
            detailedRows = TripAnalyticsEngine.buildDetailedRows(filtered),
            professionalFinanceReport = TripAnalyticsEngine.buildProfessionalFinanceReport(filtered),
            reimbursementSummary = TripAnalyticsEngine.buildReimbursementSummary(raw.revenues),
            tripRevenues = tripRevenuesOnly,
            allPayments = raw.payments,
            eligibleBatchReimbursementIds = eligibleBatchIds,
            selectedReimbursementIds = effectiveSelectedIds,
            selectedReimbursementsTotalAmount = selectedBatchTotal,
            isProcessingBatchPayment = ctrl.isProcessingBatchPayment,
            chartsBundle = TripAnalyticsEngine.buildChartsBundle(
                filteredItems = filtered,
                allEnrichedItems = enriched,
                fuelEntries = raw.fuels,
                reconciliation = filteredMileageReconciliation
            ),
            selectedChartDetailBar = ctrl.selectedChartDetailBar,
            generatedPdf = ctrl.generatedPdf,
            isGeneratingPdf = ctrl.isGeneratingPdf,
            isLoading = false,
            errorMessage = ctrl.errorMessage,
            successMessage = ctrl.successMessage,
            performanceTelemetry = performanceTelemetry,
            performanceSessionAnalytics = sessionAnalytics,
            generalPerformanceOverview = generalPerformanceOverview,
            completedTripSummary = ctrl.completedTripSummary,
            pendingOpenTripSummary = ctrl.pendingOpenTripSummary,
            fuelLevelReference = raw.fuelLevelReference,
            completedTripGpsRoutes = raw.completedTripGpsRoutes
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = TripUiState(isLoading = true)
        )

    fun selectTab(tab: TripModuleTab) {
        _selectedTab.value = tab
    }

    fun selectReportCategory(category: TripReportCategory) {
        _selectedReportCategory.value = category
    }

    fun setPeriodFilter(period: TripPeriodFilter) {
        _filterState.value = _filterState.value.copy(period = period)
    }

    fun setCustomDateRange(startMs: Long?, endMs: Long?) {
        _filterState.value = _filterState.value.copy(
            period = TripPeriodFilter.CUSTOM,
            customStartMs = startMs,
            customEndMs = endMs
        )
    }

    fun setPurposeFilter(purpose: TripPurposeFilter) {
        _filterState.value = _filterState.value.copy(purpose = purpose)
    }

    fun setFinancialStatusFilter(status: TripFinancialStatusFilter) {
        _filterState.value = _filterState.value.copy(financialStatus = status)
    }

    fun setTollFilter(tollFilter: TripTollFilter) {
        _filterState.value = _filterState.value.copy(tollFilter = tollFilter)
    }

    fun setSearchQuery(query: String) {
        _filterState.value = _filterState.value.copy(searchQuery = query)
    }

    fun clearAllFilters() {
        _filterState.value = TripFilterState()
        _selectedChartDetailBar.value = null
    }

    fun selectChartBarForDetail(bar: TripChartBarItem?) {
        _selectedChartDetailBar.value = bar
    }

    fun clearMessages() {
        _errorMessage.value = null
        _successMessage.value = null
    }

    fun refreshGpsStatus() {
        gpsTrackingCoordinator?.refreshStatus()
    }

    fun setCurrentFuelBars(bars: Int) {
        viewModelScope.launch {
            val state = uiState.value
            val fuelName = state.activeTrip?.fuelTypeAtStart
                ?: state.performanceTelemetry.activeFuelLabel
            val odometer = state.currentVehicleOdometer.takeIf { it.isFinite() && it >= 0.0 }
            preferencesManager.saveTripFuelLevelReference(
                bars = bars.coerceIn(0, 9),
                fuelName = fuelName,
                odometerKm = odometer
            )
            _successMessage.value = "Nível atual do tanque salvo: ${bars.coerceIn(0, 9)}/9."
        }
    }

    fun setHomeAddress(address: String) {
        viewModelScope.launch {
            preferencesManager.setHomeAddress(address)
            _successMessage.value = "Endereço de residência atualizado."
        }
    }

    fun startTrip(
        origin: String,
        destination: String,
        startOdometer: Double,
        purpose: String,
        ratePerKm: Double,
        isResidence: Boolean,
        notes: String
    ) {
        viewModelScope.launch {
            val res = tripRepository.startTrip(
                origin = origin,
                destination = destination,
                startOdometer = startOdometer,
                purpose = purpose,
                ratePerKm = ratePerKm,
                notes = notes,
                startTimestamp = System.currentTimeMillis()
            )
            res.onSuccess { tripId ->
                val trip = tripRepository.getById(tripId)
                if (trip != null) {
                    val opening = uiState.value.performanceTelemetry
                    tripRepository.updateTrip(
                        trip.copy(
                            isResidence = isResidence,
                            fuelReferenceKmL = opening.avgConsumptionKmL,
                            autonomyStartKm = opening.estimatedAutonomyKm,
                            fuelTypeAtStart = opening.activeFuelLabel
                        )
                    )
                }
                _successMessage.value = "Deslocamento iniciado."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Erro ao iniciar deslocamento."
            }
        }
    }

    fun requestFinishTrip(trip: TripEntryEntity) {
        openSummaryAfterFinish = false
        operationalCoordinator.setPendingFinalizationTrip(trip.id)
    }

    fun requestFinishTripFromPerformance(trip: TripEntryEntity) {
        openSummaryAfterFinish = true
        operationalCoordinator.setPendingFinalizationTrip(trip.id)
    }

    fun dismissConfirmLastTrip() {
        openSummaryAfterFinish = false
        operationalCoordinator.setPendingFinalizationTrip(null)
    }

    fun consumePendingTripSummaryNavigation() {
        _pendingOpenTripSummary.value = false
    }

    fun finishActiveTrip(tripId: Long, endOdometer: Double, closeDay: Boolean) {
        viewModelScope.launch {
            val endTs = System.currentTimeMillis()
            val snapshotState = uiState.value
            val tripBeforeFinish = snapshotState.activeTrip?.takeIf { it.id == tripId }
                ?: tripRepository.getById(tripId)
            val telemetryBeforeFinish = snapshotState.performanceTelemetry
            val sessionBeforeFinish = telemetryRecorder.sessionAnalytics.value
            val shouldOpenSummary = openSummaryAfterFinish

            val fuelTypeAtStart = tripBeforeFinish?.fuelTypeAtStart ?: telemetryBeforeFinish.activeFuelLabel
            val fuelReferenceKmL = tripBeforeFinish?.fuelReferenceKmL ?: telemetryBeforeFinish.avgConsumptionKmL
            val distanceKm = tripBeforeFinish?.let { (endOdometer - it.startOdometer).coerceAtLeast(0.0) }
            val fuelEstimate = TripFuelEstimateEngine.calculate(
                distanceKm = distanceKm,
                historicalKmL = fuelReferenceKmL,
                idleTimeMs = sessionBeforeFinish.idleTimeMs,
                estimatedIdleFuelLiters = sessionBeforeFinish.estimatedIdleFuelLiters.takeIf { sessionBeforeFinish.hasIdleTelemetry },
                rpmEcoTimeMs = sessionBeforeFinish.rpmEcoTimeMs,
                rpmCruiseTimeMs = sessionBeforeFinish.rpmCruiseTimeMs,
                rpmHighTimeMs = sessionBeforeFinish.rpmHighTimeMs,
                fuelType = fuelTypeAtStart,
                obdMovingFuelLiters = sessionBeforeFinish.obdMovingFuelLiters,
                obdMovingDistanceKm = sessionBeforeFinish.obdMovingDistanceKm
            )
            val gpsHistory = tripBeforeFinish?.let { trip ->
                TripHistoryTelemetryCalculator.capture(
                    snapshot = telemetryBeforeFinish.gpsSnapshot,
                    tripId = trip.id,
                    startOdometer = trip.startOdometer,
                    endOdometer = endOdometer,
                    endTimestamp = endTs
                ).copy(
                    fuelReferenceKmL = fuelReferenceKmL,
                    autonomyStartKm = trip.autonomyStartKm,
                    autonomyEndKm = telemetryBeforeFinish.estimatedAutonomyKm,
                    estimatedDrivingFuelLiters = fuelEstimate.drivingLiters,
                    idleTimeMs = sessionBeforeFinish.idleTimeMs.takeIf { sessionBeforeFinish.hasIdleTelemetry },
                    estimatedIdleFuelLiters = fuelEstimate.idleLiters,
                    estimatedTotalFuelLiters = fuelEstimate.totalLiters,
                    fuelTypeAtStart = fuelTypeAtStart,
                    fuelEstimateMethod = fuelEstimate.source
                )
            } ?: TripHistoryTelemetry()
            val res = tripRepository.finishTripWithTelemetry(
                tripId = tripId,
                endOdometer = endOdometer,
                endTimestamp = endTs,
                telemetry = gpsHistory
            )
            res.onSuccess {
                val gpsRouteSnapshot = telemetryBeforeFinish.gpsSnapshot
                var routeArchiveFailed = false
                if (gpsRouteSnapshot.tripId == tripId && gpsRouteSnapshot.routePoints.size >= 2) {
                    routeArchiveFailed = !preferencesManager.saveCompletedTripGpsRouteSnapshot(
                        tripId = tripId,
                        snapshotJson = TripGpsMetricsEngine.encodeSnapshotJson(gpsRouteSnapshot),
                        completedAtMs = endTs
                    )
                }
                if (tripBeforeFinish != null) {
                    val savedTrip = tripRepository.getById(tripId) ?: tripBeforeFinish
                    val finishInputs = rawInputsWithBarCalibrationFlow.first()
                    val summary = TripPerformanceAnalyticsEngine.buildCompletedSummary(
                        trip = savedTrip,
                        endOdometer = endOdometer,
                        endTimestamp = endTs,
                        telemetry = telemetryBeforeFinish,
                        session = sessionBeforeFinish,
                        fuelEntries = finishInputs.fuels,
                        tollEntries = finishInputs.tolls,
                        historicalTrips = finishInputs.trips
                    )
                    _completedTripSummary.value = summary
                    if (shouldOpenSummary) {
                        _pendingOpenTripSummary.value = true
                    }
                }
                openSummaryAfterFinish = false
                if (closeDay) {
                    markTodayClosed()
                }
                operationalCoordinator.setPendingFinalizationTrip(null)
                _errorMessage.value = null
                _successMessage.value = if (routeArchiveFailed) {
                    "Deslocamento finalizado. Não foi possível arquivar a rota GPS."
                } else {
                    "Deslocamento finalizado com sucesso."
                }
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Não foi possível finalizar o deslocamento."
            }
        }
    }

    fun beginEditingTrip(trip: TripEntryEntity) {
        operationalCoordinator.setEditingTrip(trip.id)
    }

    fun cancelEditingTrip() {
        operationalCoordinator.setEditingTrip(null)
    }

    fun updateTrip(trip: TripEntryEntity) {
        viewModelScope.launch {
            tripRepository.updateTrip(trip)
                .onSuccess {
                    operationalCoordinator.setEditingTrip(null)
                    _successMessage.value = "Deslocamento atualizado."
                }
                .onFailure { err ->
                    _errorMessage.value = err.message ?: "Erro ao atualizar deslocamento."
                }
        }
    }

    fun deleteTrip(id: Long) {
        viewModelScope.launch {
            if (operationalCoordinator.editingTripId.value == id) {
                operationalCoordinator.setEditingTrip(null)
            }
            if (operationalCoordinator.pendingFinalizationTripId.value == id) {
                operationalCoordinator.setPendingFinalizationTrip(null)
            }
            tripRepository.deleteTrip(id)
                .onSuccess { _successMessage.value = "Deslocamento excluído." }
                .onFailure { err -> _errorMessage.value = err.message ?: "Erro ao excluir deslocamento." }
        }
    }

    fun markTodayClosed() {
        viewModelScope.launch {
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            preferencesManager.markDayClosed(todayStr)
            _showDayClosedSummaryDialog.value = true
        }
    }

    fun unmarkTodayClosed() {
        viewModelScope.launch {
            val todayStr = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
            preferencesManager.unmarkDayClosed(todayStr)
            _successMessage.value = "Dia reaberto para novos deslocamentos."
        }
    }

    fun setShowDayClosedSummary(show: Boolean) {
        _showDayClosedSummaryDialog.value = show
    }

    fun recordReimbursementPayment(revenueId: Long, amount: Double, notes: String) {
        val revRepo = revenueRepository ?: return
        viewModelScope.launch {
            revRepo.recordPayment(
                revenueId = revenueId,
                amount = amount,
                paymentDate = System.currentTimeMillis(),
                notes = notes
            ).onSuccess {
                _selectedReimbursementIds.value = _selectedReimbursementIds.value - revenueId
                _successMessage.value = "Recebimento registrado."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Erro ao registrar recebimento."
            }
        }
    }

    fun toggleReimbursementSelection(revenueId: Long) {
        if (_isProcessingBatchPayment.value) return
        val eligible = uiState.value.eligibleBatchReimbursementIds
        if (revenueId !in eligible) return
        val current = _selectedReimbursementIds.value.intersect(eligible)
        _selectedReimbursementIds.value = if (revenueId in current) {
            current - revenueId
        } else {
            current + revenueId
        }
    }

    fun toggleSelectAllEligibleReimbursements() {
        if (_isProcessingBatchPayment.value) return
        val eligible = uiState.value.eligibleBatchReimbursementIds
        if (eligible.isEmpty()) {
            _selectedReimbursementIds.value = emptySet()
            return
        }
        val current = _selectedReimbursementIds.value.intersect(eligible)
        _selectedReimbursementIds.value = if (current.size == eligible.size) {
            emptySet()
        } else {
            eligible
        }
    }

    fun clearReimbursementSelection() {
        if (_isProcessingBatchPayment.value) return
        _selectedReimbursementIds.value = emptySet()
    }

    fun confirmBatchReimbursementPayment(notes: String = "Recebimento em lote") {
        val revRepo = revenueRepository ?: return
        if (!batchPaymentLock.compareAndSet(false, true)) return

        val targetIds = uiState.value.selectedReimbursementIds.toList()
        if (targetIds.isEmpty()) {
            batchPaymentLock.set(false)
            return
        }

        _isProcessingBatchPayment.value = true
        _errorMessage.value = null
        viewModelScope.launch {
            try {
                revRepo.recordBatchPayments(
                    revenueIds = targetIds,
                    paymentDate = System.currentTimeMillis(),
                    notes = notes
                ).onSuccess { result ->
                    _selectedReimbursementIds.value = emptySet()
                    val countLabel = if (result.processedCount == 1) "1 reembolso" else "${result.processedCount} reembolsos"
                    _successMessage.value = "Recebimento em lote registrado: $countLabel (${Formatters.formatCurrency(result.totalPaidAmount)})."
                }.onFailure { err ->
                    _errorMessage.value = err.message ?: "Erro ao registrar recebimento em lote."
                }
            } finally {
                _isProcessingBatchPayment.value = false
                batchPaymentLock.set(false)
            }
        }
    }

    fun deleteReimbursementPayment(paymentId: Long) {
        val revRepo = revenueRepository ?: return
        viewModelScope.launch {
            revRepo.deletePayment(paymentId)
                .onSuccess { _successMessage.value = "Recebimento estornado." }
                .onFailure { err -> _errorMessage.value = err.message ?: "Erro ao excluir recebimento." }
        }
    }

    fun assignTollToTrip(tollId: Long, tripId: Long?) {
        viewModelScope.launch {
            tripRepository.assignTollToTripManually(tollId, tripId)
                .onSuccess { _successMessage.value = "Vínculo de pedágio atualizado." }
                .onFailure { err -> _errorMessage.value = err.message ?: "Erro ao vincular pedágio." }
        }
    }

    fun reassociateTollsRetroactively() {
        viewModelScope.launch {
            tripRepository.reassociateTollsRetroactively()
                .onSuccess { count ->
                    _successMessage.value = if (count > 0) {
                        "$count passagem(ns) de pedágio sincronizada(s)."
                    } else {
                        "Pedágios já estão sincronizados."
                    }
                }
                .onFailure { err ->
                    _errorMessage.value = err.message ?: "Erro na sincronização de pedágios."
                }
        }
    }

    fun generatePdf(context: Context, modality: TripPdfModality) {
        val snapshot = uiState.value
        viewModelScope.launch {
            _isGeneratingPdf.value = true
            _errorMessage.value = null
            val exporter = TripPdfExporter(context.applicationContext)
            exporter.generatePdfFile(
                modality = modality,
                items = snapshot.filteredTrips,
                filterState = snapshot.filterState,
                vehicleLabel = snapshot.vehicleDisplayLabel,
                reconciliation = snapshot.filteredMileageReconciliation
            ).onSuccess { pdf ->
                _generatedPdf.value = pdf
                _successMessage.value = "PDF '${modality.title}' gerado (${pdf.pageCount} pág.)."
            }.onFailure { err ->
                _errorMessage.value = err.message ?: "Falha ao gerar PDF."
            }
            _isGeneratingPdf.value = false
        }
    }

    fun savePdfToUri(context: Context, sourceFile: File, targetUri: Uri) {
        viewModelScope.launch {
            val exporter = TripPdfExporter(context.applicationContext)
            exporter.copyPdfFileToUri(sourceFile, targetUri)
                .onSuccess { _successMessage.value = "PDF salvo no dispositivo com sucesso." }
                .onFailure { err -> _errorMessage.value = err.message ?: "Falha ao salvar PDF." }
        }
    }

    fun dismissGeneratedPdfPreview() {
        _generatedPdf.value = null
    }

    class Factory(
        private val tripRepository: TripRepository,
        private val vehicleRepository: VehicleRepository,
        private val preferencesManager: PreferencesManager,
        private val tollRepository: TollRepository? = null,
        private val revenueRepository: RevenueRepository? = null,
        private val fuelRepository: FuelRepository? = null,
        private val operationalCoordinator: TripOperationalCoordinator = TripOperationalCoordinator(),
        private val maintenanceRepository: MaintenanceRepository? = null,
        private val gpsTrackingCoordinator: TripGpsTrackingCoordinator? = null,
        private val obdConnectionCoordinator: ObdConnectionCoordinator? = null,
        private val telemetryRecorder: TripPerformanceTelemetryRecorder = TripPerformanceTelemetryRecorder()
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            if (modelClass.isAssignableFrom(TripViewModel::class.java)) {
                return TripViewModel(
                    tripRepository = tripRepository,
                    vehicleRepository = vehicleRepository,
                    preferencesManager = preferencesManager,
                    tollRepository = tollRepository,
                    revenueRepository = revenueRepository,
                    fuelRepository = fuelRepository,
                    operationalCoordinator = operationalCoordinator,
                    maintenanceRepository = maintenanceRepository,
                    gpsTrackingCoordinator = gpsTrackingCoordinator,
                    obdConnectionCoordinator = obdConnectionCoordinator,
                    telemetryRecorder = telemetryRecorder
                ) as T
            }
            throw IllegalArgumentException("Unknown ViewModel class")
        }
    }
}
