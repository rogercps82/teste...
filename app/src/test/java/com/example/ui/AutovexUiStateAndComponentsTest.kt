package com.example.ui

import android.app.Application
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.MaintenanceRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.ActiveFuelCycleProgress
import com.example.domain.model.AutomaticMeasurementStatus
import com.example.domain.model.ChartDataPoint
import com.example.domain.model.ChartDateRange
import com.example.domain.model.ChartPeriodFilter
import com.example.domain.model.ChartsDashboardReport
import com.example.domain.model.CockpitMiniChartsData
import com.example.domain.model.DefaultMaintenanceCatalog
import com.example.domain.model.FuelConsumptionCycle
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.MaintenanceCockpitSummary
import com.example.domain.model.MaintenanceDomainUtils
import com.example.domain.model.MonthlySpendComparisonPoint
import com.example.domain.model.Vehicle
import com.example.domain.model.VehicleTelemetry
import com.example.features.charts.ChartsScreen
import com.example.features.charts.ChartsUiState
import com.example.features.dashboard.DashboardScreen
import com.example.features.dashboard.DashboardUiState
import com.example.features.fuel.FuelScreen
import com.example.features.fuel.FuelUiState
import com.example.features.maintenance.MaintenanceScreen
import com.example.features.maintenance.MaintenanceUiState
import com.example.features.maintenance.MaintenanceViewModel
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexInsetSearchField
import com.example.ui.components.AutovexMetallicNavigation
import com.example.ui.components.AutovexNavItem
import com.example.ui.components.IndustrialButtonType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class AutovexUiStateAndComponentsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun industrialButton_disabledAndLoadingStatesBlockClicks() {
        var clicks = 0
        var enabled by mutableStateOf(false)
        var loading by mutableStateOf(false)

        composeRule.setContent {
            AutovexIndustrialButton(
                text = "FINALIZAR",
                type = IndustrialButtonType.ORANGE_PRIMARY,
                enabled = enabled,
                isLoading = loading,
                onClick = { clicks++ },
                testTag = "test_industrial_btn"
            )
        }

        // Disabled blocks click
        composeRule.onNodeWithTag("test_industrial_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("test_industrial_btn").performClick()
        assertEquals(0, clicks)

        // Loading shows PROCESSANDO... and blocks click
        enabled = true
        loading = true
        composeRule.waitForIdle()
        composeRule.onNodeWithText("PROCESSANDO...").assertIsDisplayed()
        composeRule.onNodeWithTag("test_industrial_btn").performClick()
        assertEquals(0, clicks)

        // Enabled and not loading accepts click
        loading = false
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_industrial_btn").assertIsEnabled()
        composeRule.onNodeWithTag("test_industrial_btn").performClick()
        assertEquals(1, clicks)
    }

    @Test
    fun fuelScreen_showsDateTimeSelectorFullTankHelperAndValidCatalogOptions() {
        val e1 = FuelEntryEntity(id = 1L, timestamp = 1_000_000L, odometer = 10000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        val e2 = FuelEntryEntity(id = 2L, timestamp = 2_000_000L, odometer = 10500.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)

        val cycle = FuelConsumptionCycle(
            cycleNumber = 1,
            startEntry = e1,
            endEntry = e2,
            partialEntries = emptyList(),
            distanceKm = 500.0,
            totalLiters = 40.0,
            kmPerLiter = 12.5,
            totalCost = 200.0,
            costPerKm = 0.40
        )

        val state = FuelUiState(
            vehicle = Vehicle(id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-2026", fuelType = "Flex", tankCapacityLiters = 52.0, currentOdometer = 10500.0),
            formFuelType = FuelTypeCatalog.OUTROS,
            formCustomFuelType = "",
            completedCycles = listOf(cycle),
            activeCycle = ActiveFuelCycleProgress(
                referenceFullTank = e2,
                partialEntries = emptyList(),
                accumulatedPartialLiters = 0.0,
                accumulatedPartialCost = 0.0
            ),
            automaticMeasurement = AutomaticMeasurementStatus(
                isActive = true,
                statusBadgeText = AutomaticMeasurementStatus.STATUS_ACTIVE,
                referenceStartDateMs = 2_000_000L,
                referenceStartOdometer = 10500.0,
                currentCalculableDistanceKm = 0.0,
                guidanceMessage = AutomaticMeasurementStatus.ACTIVE_GUIDANCE_MESSAGE
            )
        )

        composeRule.setContent {
            FuelScreen(
                uiState = state,
                onSelectTab = {},
                onFormDateTimeChanged = {},
                onFormFuelTypeChanged = {},
                onFormCustomFuelTypeChanged = {},
                onFormGasStationChanged = {},
                onFormOdometerChanged = {},
                onFormLitersChanged = {},
                onFormPricePerLiterChanged = {},
                onFormTotalPriceChanged = {},
                onFormIsFullTankChanged = {},
                onFormNotesChanged = {},
                onSaveEntry = {},
                onResetForm = {},
                onEditEntry = {},
                onConfirmDelete = {},
                onCancelDelete = {},
                onExecuteDelete = {},
                onShowDetail = {},
                onDismissDetail = {},
                onSetPeriodFilter = {},
                onSetFuelTypeFilter = {},
                onNavigateBack = {},
                onDismissUserMessage = {}
            )
        }

        // Scroll form into view and validate editable date/time + fuel catalog chips + helper text
        composeRule.onNodeWithTag("fuel_scroll_container").performScrollToNode(hasTestTag("fuel_form_card"))
        composeRule.onNodeWithTag("fuel_date_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("fuel_time_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("fuel_chip_gasolina_comum").assertIsDisplayed()
        composeRule.onNodeWithTag("fuel_type_selector_row").performScrollToNode(hasTestTag("fuel_chip_diesel_s10"))
        composeRule.onNodeWithTag("fuel_chip_diesel_s10").assertIsDisplayed()
        composeRule.onNodeWithTag("fuel_type_selector_row").performScrollToNode(hasTestTag("fuel_chip_outros"))
        composeRule.onNodeWithTag("fuel_chip_outros").assertIsDisplayed()
        composeRule.onNodeWithText("1.0 Flex").assertDoesNotExist()
        composeRule.onNodeWithText("Marque somente quando completar o tanque.")
            .performScrollTo()
            .assertIsDisplayed()

        // Custom text field visible when "Outros" selected; Save disabled until fields completed
        composeRule.onNodeWithTag("fuel_scroll_container").performScrollToNode(hasTestTag("fuel_custom_type_input"))
        composeRule.onNodeWithTag("fuel_custom_type_input").assertIsDisplayed()
        composeRule.onNodeWithTag("fuel_scroll_container").performScrollToNode(hasTestTag("fuel_save_btn"))
        composeRule.onNodeWithTag("fuel_save_btn").assertIsNotEnabled()

        // Scroll down to consumption cycles & automatic measurement status panel
        composeRule.onNodeWithTag("fuel_scroll_container").performScrollToNode(hasTestTag("fuel_cycles_panel"))
        composeRule.onNodeWithTag("fuel_measurement_status_card").assertIsDisplayed()
        composeRule.onNodeWithText(AutomaticMeasurementStatus.STATUS_ACTIVE).assertIsDisplayed()
    }

    @Test
    fun dashboardScreen_showsAutomaticStatusWithoutManualButtonsAndHidesRemovedTelemetryModule() {
        val state = DashboardUiState(
            isLoading = false,
            vehicle = Vehicle(id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-2026", fuelType = "Flex", currentOdometer = 12000.0),
            telemetry = VehicleTelemetry(currentOdometer = 12000.0, monthFuelSpent = 200.0, totalFuelSpent = 200.0, totalExpensesSpent = 150.0),
            automaticMeasurement = AutomaticMeasurementStatus(
                isActive = true,
                statusBadgeText = AutomaticMeasurementStatus.STATUS_ACTIVE,
                referenceStartDateMs = 1_700_000_000_000L,
                referenceStartOdometer = 12000.0,
                currentCalculableDistanceKm = 180.0,
                partialFillsCount = 1,
                accumulatedPartialLiters = 15.0,
                guidanceMessage = AutomaticMeasurementStatus.ACTIVE_GUIDANCE_MESSAGE
            ),
            miniCharts = CockpitMiniChartsData(),
            maintenanceSummary = MaintenanceCockpitSummary(),
            totalAccumulatedSpent = 350.0
        )

        composeRule.setContent {
            DashboardScreen(
                uiState = state,
                onUpdateOdometer = {},
                onQuickFuel = { _, _, _, _, _ -> },
                onConfirmMaintenance = { _, _, _, _, _ -> },
                onNavigateToVehicle = {},
                onNavigateToMaintenance = {},
                onNavigateToBackup = {},
                onDismissMessage = {}
            )
        }

        // Painel automático exibe MEDIÇÃO EM ANDAMENTO e NENHUM botão manual de iniciar/encerrar
        composeRule.onNodeWithTag("dashboard_scroll_container").performScrollToNode(hasTestTag("panel_measurement_in_progress"))
        composeRule.onNodeWithTag("badge_measurement_status").assertIsDisplayed()
        composeRule.onNodeWithText(AutomaticMeasurementStatus.STATUS_ACTIVE).assertIsDisplayed()
        composeRule.onNodeWithTag("btn_iniciar_medicao").assertDoesNotExist()
        composeRule.onNodeWithTag("btn_finalizar_cockpit").assertDoesNotExist()
        composeRule.onNodeWithText("Iniciar medição").assertDoesNotExist()
        composeRule.onNodeWithText("Finalizar medição").assertDoesNotExist()
        composeRule.onNodeWithText("Iniciar ciclo").assertDoesNotExist()
        composeRule.onNodeWithText("Encerrar ciclo").assertDoesNotExist()

        // Telemetria removida permanece ausente; manutenção presente; mini-gráficos insuficientes exibem aviso discreto
        composeRule.onNodeWithTag("dashboard_scroll_container").performScrollToNode(hasTestTag("panel_cockpit_maintenance"))
        composeRule.onNodeWithTag("panel_cockpit_maintenance").assertIsDisplayed()
        composeRule.onNodeWithText("TELEMETRIA DE COMPONENTES").assertDoesNotExist()
        composeRule.onNodeWithText("Calibragem Pneus").assertDoesNotExist()
        composeRule.onNodeWithText("Voltagem Bateria").assertDoesNotExist()

        composeRule.onNodeWithTag("dashboard_scroll_container").performScrollToNode(hasTestTag("card_consumo_medio"))
        assertTrue(
            composeRule.onAllNodesWithText("Dados insuficientes para gerar tendência")
                .fetchSemanticsNodes().isNotEmpty()
        )
    }

    @Test
    fun chartsScreen_andBottomNavigation_renderGraficosTabAndAllCharts() {
        var clickedItem: AutovexNavItem? = null
        val report = ChartsDashboardReport(
            filter = ChartPeriodFilter.LAST_30_DAYS,
            dateRange = ChartDateRange(1_700_000_000_000L, 1_702_592_000_000L),
            consumptionKmLPoints = listOf(
                ChartDataPoint(1_700_100_000_000L, "16/11", 11.2, "Ciclo #1"),
                ChartDataPoint(1_700_900_000_000L, "25/11", 12.4, "Ciclo #2")
            ),
            fuelSpendPoints = listOf(
                ChartDataPoint(1_700_100_000_000L, "16/11", 220.0),
                ChartDataPoint(1_700_900_000_000L, "25/11", 240.0)
            ),
            pricePerLiterPoints = listOf(
                ChartDataPoint(1_700_100_000_000L, "16/11", 5.50),
                ChartDataPoint(1_700_900_000_000L, "25/11", 5.80)
            ),
            costPerKmPoints = listOf(
                ChartDataPoint(1_700_100_000_000L, "16/11", 0.49),
                ChartDataPoint(1_700_900_000_000L, "25/11", 0.47)
            ),
            monthlyComparisonPoints = listOf(
                MonthlySpendComparisonPoint("2023-11", "nov/23", 460.0, 350.0)
            ),
            maintenanceSpendPoints = listOf(
                ChartDataPoint(1_700_500_000_000L, "20/11", 350.0)
            ),
            periodTotalFuelSpent = 460.0,
            periodTotalLiters = 81.4,
            periodRealKmL = 11.8,
            periodAvgPricePerLiter = 5.65,
            periodAvgCostPerKm = 0.48,
            periodTotalMaintenanceSpent = 350.0
        )

        composeRule.setContent {
            androidx.compose.foundation.layout.Column {
                AutovexMetallicNavigation(
                    selectedRoute = "graficos",
                    onItemSelected = { clickedItem = it }
                )
                ChartsScreen(
                    uiState = ChartsUiState(
                        isLoading = false,
                        vehicle = Vehicle(id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-2026"),
                        selectedFilter = ChartPeriodFilter.LAST_30_DAYS,
                        report = report
                    ),
                    onSelectPeriodFilter = {},
                    onSelectCustomRange = { _, _ -> },
                    onNavigateBack = {}
                )
            }
        }

        // Bottom bar tem a nova aba Gráficos e responde ao clique
        composeRule.onNodeWithTag("nav_item_graficos").assertIsDisplayed()
        composeRule.onNodeWithTag("nav_item_graficos").performClick()
        assertEquals(AutovexNavItem.GRAFICOS, clickedItem)

        // Filtros e gráficos visíveis no ChartsScreen
        composeRule.onNodeWithTag("charts_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("chart_filter_last_7_days").assertIsDisplayed()
        composeRule.onNodeWithTag("charts_period_summary").assertIsDisplayed()
        composeRule.onNodeWithTag("charts_scroll_container").performScrollToNode(hasTestTag("chart_consumption_kml_canvas"))
        composeRule.onNodeWithTag("chart_consumption_kml_canvas").assertIsDisplayed()
        composeRule.onNodeWithTag("charts_scroll_container").performScrollToNode(hasTestTag("chart_maintenance_spend"))
        composeRule.onNodeWithTag("chart_maintenance_spend").assertIsDisplayed()
    }

    @Test
    fun chartsScreen_advancedSections_renderComparisonStationsPeriodsAndRankings() {
        val now = 1_710_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L
        val entries = listOf(
            FuelEntryEntity(id = 1L, timestamp = now - 25L * dayMs, odometer = 10000.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", gasStation = "Posto Alpha", isFullTank = true),
            FuelEntryEntity(id = 2L, timestamp = now - 20L * dayMs, odometer = 10480.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", gasStation = "Posto Alpha", isFullTank = true),
            FuelEntryEntity(id = 3L, timestamp = now - 15L * dayMs, odometer = 10960.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", gasStation = "Posto Alpha", isFullTank = true),
            FuelEntryEntity(id = 4L, timestamp = now - 10L * dayMs, odometer = 11360.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", gasStation = "Posto Beta", isFullTank = true),
            FuelEntryEntity(id = 5L, timestamp = now - 5L * dayMs, odometer = 11680.0, liters = 40.0, pricePerLiter = 4.0, totalPrice = 160.0, fuelType = "Etanol", gasStation = "", isFullTank = true)
        )
        val advanced = com.example.domain.model.ChartsAdvancedAnalytics.buildAdvancedBundle(
            fuelEntries = entries,
            globalPeriodFilter = ChartPeriodFilter.LAST_30_DAYS,
            globalFuelFilter = com.example.domain.model.ChartsAdvancedAnalytics.FILTER_ALL,
            globalStationFilter = com.example.domain.model.ChartsAdvancedAnalytics.FILTER_ALL,
            customStartMs = null,
            customEndMs = null,
            comparisonSelectedFuels = setOf("Gasolina Comum", "Etanol"),
            individualSelectedFuel = "Gasolina Comum",
            stationSectionFuelFilter = com.example.domain.model.ChartsAdvancedAnalytics.FILTER_ALL,
            periodSectionFuelFilter = com.example.domain.model.ChartsAdvancedAnalytics.FILTER_ALL,
            periodCompareA = ChartPeriodFilter.LAST_30_DAYS,
            periodCompareB = ChartPeriodFilter.LAST_90_DAYS,
            nowMs = now
        )
        var currentSection by mutableStateOf(com.example.domain.model.ChartsSectionTab.COMPARATIVO)

        composeRule.setContent {
            ChartsScreen(
                uiState = ChartsUiState(
                    isLoading = false,
                    vehicle = Vehicle(id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-2026"),
                    selectedSection = currentSection,
                    selectedFilter = ChartPeriodFilter.LAST_30_DAYS,
                    advanced = advanced
                ),
                onSelectPeriodFilter = {},
                onSelectCustomRange = { _, _ -> },
                onNavigateBack = {},
                onSelectSection = { currentSection = it }
            )
        }

        // Comparativo
        composeRule.onNodeWithTag("charts_scroll_container").performScrollToNode(hasTestTag("comparativo_verdict_banner"))
        composeRule.onNodeWithTag("comparativo_verdict_banner").assertIsDisplayed()

        // Individual
        composeRule.onNodeWithTag("charts_tab_individual").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("charts_scroll_container").performScrollToNode(hasTestTag("individual_selector_panel"))
        composeRule.onNodeWithTag("individual_selector_panel").assertIsDisplayed()

        // Postos (mostra CICLO COM POSTOS MISTOS e POSTO NÃO INFORMADO)
        composeRule.onNodeWithTag("charts_tab_postos").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("charts_scroll_container").performScrollToNode(hasTestTag("postos_mixed_cycles_notice"))
        composeRule.onNodeWithTag("postos_mixed_cycles_notice").assertIsDisplayed()
        composeRule.onNodeWithTag("charts_scroll_container").performScrollToNode(hasTestTag("station_card_posto_nao_informado"))
        composeRule.onNodeWithTag("station_card_posto_nao_informado").assertIsDisplayed()

        // Períodos
        composeRule.onNodeWithTag("charts_tab_periodos").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("charts_scroll_container").performScrollToNode(hasTestTag("period_delta_card"))
        composeRule.onNodeWithTag("period_delta_card").assertIsDisplayed()

        // Rankings (mostra cards de melhores resultados e metodologia)
        composeRule.onNodeWithTag("charts_tab_rankings").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("charts_scroll_container").performScrollToNode(hasTestTag("ranking_lowest_cost_fuel"))
        composeRule.onNodeWithTag("ranking_lowest_cost_fuel").assertIsDisplayed()
        composeRule.onNodeWithTag("charts_scroll_container").performScrollToNode(hasTestTag("charts_methodology_panel"))
        composeRule.onNodeWithTag("charts_methodology_panel").assertIsDisplayed()
    }

    @Test
    fun maintenanceScreen_rendersPlansAndCustomButton() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        runBlocking {
            db.vehicleDao().insertOrUpdate(
                VehicleEntity(id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-2026", currentOdometer = 12000.0)
            )
        }
        val prefs = PreferencesManager(context)
        val vm = MaintenanceViewModel(
            MaintenanceRepositoryImpl(db),
            VehicleRepositoryImpl(db, prefs)
        )

        val defaultPlans = DefaultMaintenanceCatalog.createUnconfiguredDefaultPlans()
            .mapIndexed { idx, plan -> plan.copy(id = idx + 1L) }
        val snapshots = defaultPlans.map { MaintenanceDomainUtils.evaluatePlanStatus(it, 12000.0) }
        val uiState = MaintenanceUiState(
            isLoading = false,
            vehicle = Vehicle(id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-2026", currentOdometer = 12000.0),
            planSnapshots = snapshots,
            summary = MaintenanceDomainUtils.buildCockpitSummary(defaultPlans, 12000.0)
        )

        composeRule.setContent {
            MaintenanceScreen(
                uiState = uiState,
                viewModel = vm,
                onNavigateBack = {}
            )
        }

        composeRule.onNodeWithTag("maintenance_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_add_custom_maintenance").assertIsDisplayed()
        composeRule.onNodeWithTag("maintenance_plan_card_ENGINE_OIL").assertIsDisplayed()

        runBlocking { db.close() }
    }

    @Test
    fun maintenanceScreen_correctiveHistoryAndNotifications_renderOrganizedAlignedCards() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val db = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .setQueryExecutor(Runnable::run)
            .setTransactionExecutor(Runnable::run)
            .build()
        runBlocking {
            db.vehicleDao().insertOrUpdate(
                VehicleEntity(id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-2026", currentOdometer = 125430.0)
            )
        }
        val prefs = PreferencesManager(context)
        val vm = MaintenanceViewModel(
            MaintenanceRepositoryImpl(db),
            VehicleRepositoryImpl(db, prefs)
        )

        val correctiveEntry = MaintenanceEntryEntity(
            id = 77L,
            vehicleId = 1L,
            timestamp = 1_710_000_000_000L,
            odometer = 125430.0,
            title = "Troca de bobina e velas de ignição",
            serviceType = "CORRECTIVE",
            workshop = "Auto Elétrica Central",
            cost = 640.0,
            notes = "Falha intermitente no cilindro 2",
            planId = null,
            isCorrective = true
        )

        val uiState = MaintenanceUiState(
            isLoading = false,
            selectedTab = 1,
            vehicle = Vehicle(id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-2026", currentOdometer = 125430.0),
            historyEntries = listOf(correctiveEntry),
            filteredHistory = listOf(correctiveEntry)
        )

        composeRule.setContent {
            MaintenanceScreen(
                uiState = uiState,
                viewModel = vm,
                onNavigateBack = {}
            )
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("maintenance_notification_permission_card").assertIsDisplayed()
        composeRule.onNodeWithText("NOTIFICAÇÕES LOCAIS").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_enable_maintenance_notifications").assertIsDisplayed()
        composeRule.onNodeWithTag("input_maintenance_search").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("maintenance_history_item_77").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("badge_corrective_77").assertIsDisplayed()
        composeRule.onNodeWithTag("badge_additional_77").assertIsDisplayed()
        composeRule.onNodeWithText("DATA DO SERVIÇO").assertIsDisplayed()
        composeRule.onNodeWithText("ODÔMETRO").assertIsDisplayed()
        composeRule.onNodeWithText("OFICINA / LOCAL").assertIsDisplayed()
        composeRule.onNodeWithText("OBSERVAÇÕES").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_edit_history_77").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_delete_history_77").assertIsDisplayed()

        runBlocking { db.close() }
    }

    @Test
    fun insetSearchField_acceptsInputAndClearsOnClearButtonClick() {
        var currentQuery by mutableStateOf("")

        composeRule.setContent {
            AutovexInsetSearchField(
                value = currentQuery,
                onValueChange = { currentQuery = it },
                placeholder = "Buscar registro",
                testTag = "test_inset_search",
                clearButtonTestTag = "test_inset_search_clear"
            )
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_inset_search").assertIsDisplayed()
        composeRule.onNodeWithText("Buscar registro").assertIsDisplayed()
        composeRule.onNodeWithTag("test_inset_search_clear").assertDoesNotExist()

        composeRule.onNodeWithTag("test_inset_search").performTextInput("Troca de óleo")
        composeRule.waitForIdle()
        assertEquals("Troca de óleo", currentQuery)
        composeRule.onNodeWithTag("test_inset_search_clear").assertIsDisplayed().performClick()
        composeRule.waitForIdle()
        assertEquals("", currentQuery)
    }
}

