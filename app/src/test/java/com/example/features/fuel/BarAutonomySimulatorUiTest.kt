package com.example.features.fuel

import android.app.Application
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.database.entity.FuelEntryEntity
import com.example.domain.model.BarAutonomyCalibrationEngine
import com.example.domain.model.CalibrationAssociationMode
import com.example.domain.model.ChartsAdvancedAnalytics
import com.example.domain.model.FuelTypeCatalog
import com.example.domain.model.Vehicle
import com.example.ui.charts.CalibrationEvolutionChartPanel
import com.example.ui.components.SanderoNineBarFuelGauge
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.LocalMotionEnabled
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class BarAutonomySimulatorUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val baseTimeMs = 1_760_000_000_000L
    private val hourMs = 3_600_000L
    private val sandero45 = Vehicle(
        id = 1L,
        brand = "Renault",
        model = "Sandero",
        year = 2020,
        plate = "SND-2020",
        fuelType = "Flex",
        tankCapacityLiters = 45.0,
        initialOdometer = 50_000.0,
        currentOdometer = 50_000.0
    )

    private fun hasStateDescription(expected: String): SemanticsMatcher =
        SemanticsMatcher.expectValue(SemanticsProperties.StateDescription, expected)

    @Test
    fun nineBarGauge_interactiveSelectionReserveRedTransitionAndSequentialAnimation() {
        var selectedBars by mutableIntStateOf(4)
        val gasSpec = AutovexFuelPalette.forFuelName(FuelTypeCatalog.GASOLINA_COMUM)

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides true) {
                    SanderoNineBarFuelGauge(
                        selectedBars = selectedBars,
                        fuelAccentColor = gasSpec.accent,
                        fuelHighlightColor = gasSpec.glow,
                        onSelectBars = { selectedBars = it }
                    )
                }
            }
        }
        composeRule.mainClock.advanceTimeBy(500L)
        composeRule.waitForIdle()

        // Estado inicial 4/9 -> paleta normal
        composeRule.onNodeWithTag("sandero_nine_bar_canvas_container")
            .assert(hasStateDescription("NORMAL:4/9"))

        // Toque em barra 2 -> ativa alerta vermelho de reserva (2/9) + avança animação sequencial
        composeRule.onNodeWithTag("gauge_bar_2").performClick()
        composeRule.mainClock.advanceTimeBy(160L)
        composeRule.mainClock.advanceTimeBy(300L)
        composeRule.waitForIdle()
        assertEquals(2, selectedBars)
        composeRule.onNodeWithTag("sandero_nine_bar_canvas_container")
            .assert(hasStateDescription("RESERVE_RED:2/9"))

        // Toque em barra 1 -> mantém alerta vermelho (1/9)
        composeRule.onNodeWithTag("gauge_bar_1").performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        assertEquals(1, selectedBars)
        composeRule.onNodeWithTag("sandero_nine_bar_canvas_container")
            .assert(hasStateDescription("RESERVE_RED:1/9"))

        // Toque novamente em barra 1 -> zera para 0/9 (vazio, sem alerta vermelho)
        composeRule.onNodeWithTag("gauge_bar_1").performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        assertEquals(0, selectedBars)
        composeRule.onNodeWithTag("sandero_nine_bar_canvas_container")
            .assert(hasStateDescription("EMPTY:0/9"))

        // Toque em barra 9 -> preenchimento sequencial completo até 9/9 (paleta normal)
        composeRule.onNodeWithTag("gauge_bar_9").performClick()
        composeRule.mainClock.advanceTimeBy(160L)
        composeRule.mainClock.advanceTimeBy(350L)
        composeRule.waitForIdle()
        assertEquals(9, selectedBars)
        composeRule.onNodeWithTag("sandero_nine_bar_canvas_container")
            .assert(hasStateDescription("NORMAL:9/9"))

        // Toque em barra 3 -> retorna/mantém paleta normal (fora da reserva)
        composeRule.onNodeWithTag("gauge_bar_3").performClick()
        composeRule.mainClock.advanceTimeBy(400L)
        composeRule.waitForIdle()
        assertEquals(3, selectedBars)
        composeRule.onNodeWithTag("sandero_nine_bar_canvas_container")
            .assert(hasStateDescription("NORMAL:3/9"))
    }

    @Test
    fun fuelScreenSimulatorSubTab_switchesToBarAutonomyUpdatesReadoutsAndShowsReserveBanner() {
        val gasEntries = listOf(
            FuelEntryEntity(1L, 1L, baseTimeMs, 50_000.0, 35.0, 6.0, 210.0, FuelTypeCatalog.GASOLINA_COMUM, "Posto A", true),
            FuelEntryEntity(2L, 1L, baseTimeMs + 24 * hourMs, 50_360.0, 30.0, 6.0, 180.0, FuelTypeCatalog.GASOLINA_COMUM, "Posto A", true)
        )

        fun buildState(subTab: FuelSimulatorSubTab, bars: Int, fuel: String): FuelUiState {
            val (calc, summary) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(
                selectedBars = bars,
                selectedFuelName = fuel,
                vehicle = sandero45,
                fuelEntries = gasEntries,
                savedRecords = emptyList()
            )
            return FuelUiState(
                vehicle = sandero45,
                selectedTab = 2,
                allEntries = gasEntries,
                simulator = FuelSimulatorUiState(
                    activeSubTab = subTab,
                    barAutonomy = BarAutonomySimulatorUiState(
                        selectedBars = bars,
                        selectedFuelName = fuel,
                        selectedChartFuelName = fuel,
                        calculation = calc,
                        calibrationSummary = summary,
                        chartCalibrationSummary = summary
                    )
                )
            )
        }

        var uiState by mutableStateOf(buildState(FuelSimulatorSubTab.COST_COMPARISON, 4, FuelTypeCatalog.GASOLINA_COMUM))

        composeRule.setContent {
            AutovexTheme {
                FuelScreen(
                    uiState = uiState,
                    onSelectTab = {},
                    onFormFuelTypeChanged = {},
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
                    onDismissUserMessage = {},
                    onSelectSimulatorSubTab = { sub ->
                        uiState = buildState(sub, uiState.simulator.barAutonomy.selectedBars, uiState.simulator.barAutonomy.selectedFuelName)
                    },
                    onSelectBarLevel = { b ->
                        uiState = buildState(uiState.simulator.activeSubTab, b, uiState.simulator.barAutonomy.selectedFuelName)
                    },
                    onSelectBarFuel = { f ->
                        uiState = buildState(uiState.simulator.activeSubTab, uiState.simulator.barAutonomy.selectedBars, f)
                    }
                )
            }
        }

        // Subaba padrão preserva o simulador comparativo existente
        composeRule.onNodeWithTag("fuel_smart_simulator_panel").assertIsDisplayed()

        // Troca para subaba AUTONOMIA POR BARRAS
        composeRule.onNodeWithTag("fuel_simulator_subtab_bars").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("bar_autonomy_simulator_panel").assertIsDisplayed()

        // 4/9 em 45 L com 12 km/L -> 20 L e ~240 km
        composeRule.onNodeWithTag("txt_bar_selected_level").assertTextContains("4/9", substring = true)
        composeRule.onNodeWithTag("txt_bar_estimated_volume").assertTextContains("20 L", substring = true)
        composeRule.onNodeWithTag("txt_bar_estimated_autonomy").assertTextContains("240 km", substring = true)

        // Toca na barra 2 -> ativa banner de reserva e atualiza volume/autonomia para 10 L / ~120 km
        composeRule.onNodeWithTag("gauge_bar_2").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("banner_bar_reserve_alert").assertExists()
        composeRule.onNodeWithTag("txt_bar_selected_level").assertTextContains("2/9", substring = true)
        composeRule.onNodeWithTag("txt_bar_estimated_volume").assertTextContains("10 L", substring = true)
        composeRule.onNodeWithTag("txt_bar_estimated_autonomy").assertTextContains("120 km", substring = true)

        // Troca para Etanol (sem média) -> exibe MÉDIA INDISPONÍVEL e não inventa autonomia
        composeRule.onNodeWithTag("bar_sim_fuel_etanol").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("txt_bar_estimated_autonomy").assertTextContains("MÉDIA INDISPONÍVEL", substring = true)
    }

    @Test
    fun calibrationEvolutionChart_neverFabricatesPointsForUncalibratedLevelsAndUpdatesWithRealObservations() {
        var records by mutableStateOf(emptyList<com.example.domain.model.BarAutonomySimulationRecord>())
        val gasKey = ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM)

        composeRule.setContent {
            val summary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
                fuelName = FuelTypeCatalog.GASOLINA_COMUM,
                fuelKey = gasKey,
                tankCapacityLiters = 45.0,
                savedRecords = records
            )
            AutovexTheme {
                CalibrationEvolutionChartPanel(
                    summary = summary,
                    availableFuels = listOf(FuelTypeCatalog.GASOLINA_COMUM, FuelTypeCatalog.ETANOL),
                    selectedChartFuel = FuelTypeCatalog.GASOLINA_COMUM,
                    onSelectChartFuel = {}
                )
            }
        }

        // Sem observações reais -> 0 pontos calibrados desenhados no canvas
        composeRule.onNodeWithTag("canvas_calibration_evolution")
            .assert(hasStateDescription("CALIBRATED_POINTS:0"))
        composeRule.onNodeWithTag("txt_chart_calibrated_points_count")
            .assertTextContains("0 pts", substring = true)

        // Adiciona observações reais APENAS nos níveis 2 e 6 -> exatamente 2 pontos calibrados (nunca 9!)
        val (calc2, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(2, FuelTypeCatalog.GASOLINA_COMUM, sandero45, emptyList(), emptyList())
        val rec2 = BarAutonomyCalibrationEngine.createSimulationRecord(calc2, baseTimeMs).copy(
            associatedRefuelId = 101L,
            associatedRefuelTimestampMs = baseTimeMs + hourMs,
            associatedRefuelLiters = 35.5,
            observedLiters = 9.5,
            associationMode = CalibrationAssociationMode.AUTOMATIC
        )
        val (calc6, _) = BarAutonomyCalibrationEngine.evaluateCurrentSimulation(6, FuelTypeCatalog.GASOLINA_COMUM, sandero45, emptyList(), emptyList())
        val rec6 = BarAutonomyCalibrationEngine.createSimulationRecord(calc6, baseTimeMs + 2 * hourMs).copy(
            associatedRefuelId = 102L,
            associatedRefuelTimestampMs = baseTimeMs + 3 * hourMs,
            associatedRefuelLiters = 13.0,
            observedLiters = 32.0,
            associationMode = CalibrationAssociationMode.AUTOMATIC
        )
        records = listOf(rec2, rec6)
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("canvas_calibration_evolution")
            .assert(hasStateDescription("CALIBRATED_POINTS:2"))
        composeRule.onNodeWithTag("txt_chart_calibrated_points_count")
            .assertTextContains("2 pts", substring = true)

        // Clicar no nível 5 (sem calibração) informa explicitamente "Não calibrado"
        composeRule.onNodeWithTag("chart_level_badge_5").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chart_calibration_inspector").assertIsDisplayed()
    }

    @Test
    fun barCalibrationGuideCard_showsRemainingFullTankCountAndInteractiveSteps() {
        val gasSpec = AutovexFuelPalette.forFuelName(FuelTypeCatalog.GASOLINA_COMUM)
        val gasKey = ChartsAdvancedAnalytics.fuelKey(FuelTypeCatalog.GASOLINA_COMUM)
        var selectedBars by mutableIntStateOf(4)
        var saveClickedCount = 0
        var goToRefuelClickedCount = 0

        val initialSummary = BarAutonomyCalibrationEngine.buildFuelCalibrationSummary(
            fuelName = FuelTypeCatalog.GASOLINA_COMUM,
            fuelKey = gasKey,
            tankCapacityLiters = 45.0,
            savedRecords = emptyList()
        )
        var summaryState by mutableStateOf(initialSummary)

        composeRule.setContent {
            val guidance = BarAutonomyCalibrationEngine.buildCalibrationGuidance(
                summary = summaryState,
                historyForFuel = emptyList(),
                selectedBars = selectedBars
            )
            AutovexTheme {
                BarCalibrationGuideCard(
                    summary = summaryState,
                    guidance = guidance,
                    isTankCapacityValid = true,
                    fuelAccent = gasSpec.accent,
                    fuelHighlight = gasSpec.glow,
                    onSelectBars = { selectedBars = it },
                    onSaveSimulation = { saveClickedCount++ },
                    onStartGuidedFullTankRefuel = { goToRefuelClickedCount++ },
                    onInspectSimulation = {}
                )
            }
        }

        // Estado inicial exibe explicitamente "Faltam 6 registros de Tanque Cheio"
        composeRule.onNodeWithTag("txt_calibration_remaining_full_tanks")
            .assertTextContains("Faltam 6", substring = true)
            .assertTextContains("Tanque Cheio", substring = true)
        composeRule.onNodeWithTag("txt_calibration_obs_count")
            .assertTextContains("0/6", substring = true)

        // Passo 1 interativo: clicar em salvar leitura dispara onSaveSimulation e avança para Passo 2
        composeRule.onNodeWithTag("btn_guide_save_reading").performClick()
        composeRule.waitForIdle()
        assertEquals(1, saveClickedCount)

        // Passo 2 interativo: clicar no botão "IR PARA ABASTECER (TANQUE CHEIO)"
        composeRule.onNodeWithTag("btn_guide_go_to_refuel").performClick()
        composeRule.waitForIdle()
        assertEquals(1, goToRefuelClickedCount)

        // Passo 3 interativo: tocar na aba 3 e tocar no chip da barra 6 seleciona 6 barras
        composeRule.onNodeWithTag("btn_guide_step_3").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("guide_level_chip_6").performClick()
        composeRule.waitForIdle()
        assertEquals(6, selectedBars)
    }
}
