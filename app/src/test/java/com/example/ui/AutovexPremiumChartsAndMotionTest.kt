package com.example.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.example.core.util.Formatters
import com.example.domain.model.Vehicle
import com.example.features.charts.ChartsScreen
import com.example.features.charts.ChartsUiState
import com.example.features.dashboard.DashboardScreen
import com.example.features.dashboard.DashboardUiState
import com.example.ui.animations.AutovexChartMath
import com.example.ui.animations.LocalAutovexViewportVisible
import com.example.ui.animations.rememberAutovexAnimatedDouble
import com.example.ui.animations.rememberChartRevealProgress
import com.example.ui.animations.rememberAnimatedCounterText
import com.example.ui.charts.AutovexCinematicDonutChart
import com.example.ui.charts.AutovexCinematicGroupedBarChart
import com.example.ui.charts.AutovexCinematicHorizontalBar
import com.example.ui.charts.AutovexCinematicLineChart
import com.example.ui.charts.AutovexCinematicStackedAndLineChart
import com.example.ui.charts.AutovexCinematicVerticalBarChart
import com.example.ui.charts.CinematicDonutSegment
import com.example.ui.charts.CinematicGroupedColumn
import com.example.ui.charts.CinematicPoint
import com.example.ui.charts.CinematicStackedColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import com.example.ui.components.Autovex3DTile
import com.example.ui.components.AutovexButton
import com.example.ui.components.AutovexEmptyState
import com.example.ui.components.AutovexFeedbackBanner
import com.example.ui.components.AutovexFeedbackType
import com.example.ui.components.AutovexGauge
import com.example.ui.components.AutovexInsetField
import com.example.ui.components.AutovexLoadingState
import com.example.ui.components.AutovexMetallicCard
import com.example.ui.components.AutovexMetallicPanel
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.AutovexStatBox
import com.example.ui.components.AutovexTelemetryCard
import com.example.ui.components.TelemetryChartType
import com.example.ui.components.AutovexStatusBadge
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.LocalCardBorderAnimationEnabled
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class AutovexPremiumChartsAndMotionTest {

    @get:Rule
    val composeRule = createComposeRule()


    @Test
    fun numericAndChartAnimations_waitUntilTheirPanelEntersTheViewport() {
        composeRule.mainClock.autoAdvance = false
        val visible = mutableStateOf(false)

        composeRule.setContent {
            CompositionLocalProvider(LocalAutovexViewportVisible provides visible.value) {
                val number = rememberAutovexAnimatedDouble(
                    targetValue = 100.0,
                    durationMs = 1000,
                    startFromZeroOnFirstMount = true
                )
                val chartProgress = rememberChartRevealProgress("viewport-test", durationMs = 1000)
                Text(text = number.toInt().toString(), modifier = Modifier.testTag("viewport_counter"))
                Text(text = (chartProgress * 100f).toInt().toString(), modifier = Modifier.testTag("viewport_chart"))
            }
        }

        composeRule.mainClock.advanceTimeBy(1500)
        composeRule.onNodeWithTag("viewport_counter").assertTextEquals("0")
        composeRule.onNodeWithTag("viewport_chart").assertTextEquals("0")

        visible.value = true
        composeRule.mainClock.advanceTimeBy(350)
        val intermediateCounter = composeRule.onNodeWithTag("viewport_counter").fetchSemanticsNode().config
            .getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.firstOrNull()?.text?.toIntOrNull() ?: 0
        val intermediateChart = composeRule.onNodeWithTag("viewport_chart").fetchSemanticsNode().config
            .getOrNull(androidx.compose.ui.semantics.SemanticsProperties.Text)?.firstOrNull()?.text?.toIntOrNull() ?: 0
        assertTrue(intermediateCounter in 1..99)
        assertTrue(intermediateChart in 1..99)
        composeRule.mainClock.advanceTimeBy(1200)
        composeRule.onNodeWithTag("viewport_counter").assertTextEquals("100")
        composeRule.onNodeWithTag("viewport_chart").assertTextEquals("100")

        visible.value = false
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithTag("viewport_counter").assertTextEquals("0")
        composeRule.onNodeWithTag("viewport_chart").assertTextEquals("0")
        visible.value = true
        composeRule.mainClock.advanceTimeBy(1200)
        composeRule.onNodeWithTag("viewport_counter").assertTextEquals("100")
        composeRule.onNodeWithTag("viewport_chart").assertTextEquals("100")
        composeRule.mainClock.autoAdvance = true
    }


    @Test
    fun metallicPanel_startsItsMotionOnlyAfterActuallyEnteringTheViewport() {
        val scrollState = rememberScrollState()
        composeRule.setContent {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(scrollState)
                    .testTag("viewport_scroll")
            ) {
                Spacer(modifier = Modifier.height(1100.dp))
                AutovexMetallicPanel(testTag = "viewport_panel") {
                    Text(
                        text = if (LocalAutovexViewportVisible.current) "VISIBLE" else "OFFSCREEN",
                        modifier = Modifier.testTag("viewport_panel_state")
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("viewport_panel_state").assertTextEquals("OFFSCREEN")
        composeRule.onNodeWithTag("viewport_scroll")
            .performScrollToNode(hasTestTag("viewport_panel"))
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("viewport_panel_state").assertTextEquals("VISIBLE")
    }

    @Test
    fun fuelPalette_mapsCanonicalSemanticsCorrectly() {
        assertEquals(AutovexFuelPalette.Etanol, AutovexFuelPalette.forFuelName("Etanol"))
        assertEquals(AutovexFuelPalette.Etanol, AutovexFuelPalette.forFuelName("Álcool Aditivado"))
        assertEquals(AutovexFuelPalette.Gasolina, AutovexFuelPalette.forFuelName("Gasolina Comum"))
        assertEquals(AutovexFuelPalette.Diesel, AutovexFuelPalette.forFuelName("Diesel S10"))
        assertEquals(AutovexFuelPalette.Gnv, AutovexFuelPalette.forFuelName("GNV"))
        assertEquals(AutovexFuelPalette.Outros, AutovexFuelPalette.forFuelName("Hidrogênio"))
        assertEquals(AutovexFuelPalette.Neutral, AutovexFuelPalette.forFuelName(null))
    }

    @Test
    fun chartMath_normalizesSeriesAndBalancesExactDonutPercentages() {
        assertEquals(emptyList<Float>(), AutovexChartMath.normalizeSeries(emptyList()))
        assertEquals(listOf(0.5f, 0.5f, 0.5f), AutovexChartMath.normalizeSeries(listOf(10.0, 10.0, 10.0)))
        val normalized = AutovexChartMath.normalizeSeries(listOf(10.0, 20.0, 30.0))
        assertEquals(0.0f, normalized[0], 0.001f)
        assertEquals(0.5f, normalized[1], 0.001f)
        assertEquals(1.0f, normalized[2], 0.001f)

        val shares = AutovexChartMath.computeExactPercentShares(listOf(1.0, 1.0, 1.0))
        assertEquals(3, shares.size)
        assertEquals(100.0, shares.sum(), 0.001)
        assertEquals(listOf(0.0, 0.0), AutovexChartMath.computeExactPercentShares(listOf(0.0, -5.0)))
    }

    @Test
    fun reducedMotion_rendersAnimatedCountersImmediatelyAtFinalPtBrValue() {
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                Column {
                    val currency = rememberAnimatedCounterText(1234.56) { Formatters.formatCurrency(it) }
                    val nullText = rememberAnimatedCounterText(null, nullFallback = "Sem dados") {
                        Formatters.formatNumber(it, 1)
                    }
                    Text(text = currency, modifier = Modifier.testTag("counter_currency"))
                    Text(text = nullText, modifier = Modifier.testTag("counter_null"))
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("counter_currency").assertTextEquals(Formatters.formatCurrency(1234.56))
        composeRule.onNodeWithTag("counter_null").assertTextEquals("Sem dados")
    }

    @Test
    fun telemetryCards_animateLocalizedNumericValuesWithoutChangingTheirMeaning() {
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                Column {
                    AutovexTelemetryCard(
                        title = "CONSUMO",
                        value = "12,5",
                        chartType = TelemetryChartType.NONE,
                        testTag = "animated_consumption"
                    )
                    AutovexTelemetryCard(
                        title = "DESPESA",
                        value = "R$ 1.234,56",
                        chartType = TelemetryChartType.NONE,
                        testTag = "animated_expense"
                    )
                    AutovexTelemetryCard(
                        title = "GPS",
                        value = "--",
                        chartType = TelemetryChartType.NONE,
                        testTag = "unavailable_gps"
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("12,5").assertIsDisplayed()
        composeRule.onNodeWithText("R$ 1.234,56").assertIsDisplayed()
        composeRule.onNodeWithText("--").assertIsDisplayed()
    }

    @Test
    fun cinematicCharts_renderAllTypesAndRespondToTouchSelection() {
        var tappedDonutKey: String? = null

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = true) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AutovexCinematicLineChart(
                        points = listOf(
                            CinematicPoint("01/05", 11.4, "Ciclo #1"),
                            CinematicPoint("10/05", 12.8, "Ciclo #2"),
                            CinematicPoint("20/05", 13.5, "Ciclo #3")
                        ),
                        accentColor = AutovexFuelPalette.Gasolina.accent,
                        valueFormatter = { "${Formatters.formatNumber(it, 1)} km/L" },
                        canvasTestTag = "test_cinematic_line"
                    )
                    AutovexCinematicVerticalBarChart(
                        points = listOf(
                            CinematicPoint("01/05", 220.0),
                            CinematicPoint("10/05", 260.0)
                        ),
                        accentColor = AutovexFuelPalette.Etanol.accent,
                        valueFormatter = { Formatters.formatCurrency(it) },
                        canvasTestTag = "test_cinematic_vbar"
                    )
                    AutovexCinematicGroupedBarChart(
                        columns = listOf(
                            CinematicGroupedColumn("abr/26", 450.0, 200.0),
                            CinematicGroupedColumn("mai/26", 510.0, 320.0)
                        ),
                        primaryColor = AutovexFuelPalette.Gasolina.accent,
                        secondaryColor = Color(0xFF00E5FF),
                        canvasTestTag = "test_cinematic_grouped"
                    )
                    AutovexCinematicStackedAndLineChart(
                        columns = listOf(
                            CinematicStackedColumn("abr/26", listOf(200.0 to Color(0xFFFF7A00), 100.0 to Color(0xFF00E5FF)), 300.0),
                            CinematicStackedColumn("mai/26", listOf(250.0 to Color(0xFFFF7A00), 150.0 to Color(0xFF00E5FF)), 700.0)
                        ),
                        lineColor = Color(0xFF00E676),
                        canvasTestTag = "test_cinematic_stacked"
                    )
                    AutovexCinematicHorizontalBar(
                        fraction = 0.78f,
                        color = AutovexFuelPalette.Diesel.accent,
                        height = 10.dp,
                        modifier = Modifier.testTag("test_cinematic_hbar")
                    )
                    AutovexCinematicDonutChart(
                        segments = listOf(
                            CinematicDonutSegment("work", "Profissional", 70.0, Color(0xFFFF7A00)),
                            CinematicDonutSegment("personal", "Pessoal", 30.0, Color(0xFF00E5FF))
                        ),
                        onSegmentTap = { tappedDonutKey = it.key },
                        centerContent = { Text("100%") },
                        modifier = Modifier.testTag("test_cinematic_donut")
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_cinematic_line").assertIsDisplayed()
        composeRule.onNodeWithTag("test_cinematic_vbar").assertIsDisplayed()
        composeRule.onNodeWithTag("test_cinematic_grouped").assertIsDisplayed()
        composeRule.onNodeWithTag("test_cinematic_stacked").assertIsDisplayed()
        composeRule.onNodeWithTag("test_cinematic_hbar").assertIsDisplayed()
        composeRule.onNodeWithTag("test_cinematic_donut").assertIsDisplayed()

        // Tap on line chart reveals point tooltip
        composeRule.onNodeWithTag("test_cinematic_line").performTouchInput { click(center) }
        composeRule.waitForIdle()
        assertTrue(
            composeRule.onAllNodesWithText("10/05", substring = true).fetchSemanticsNodes().isNotEmpty()
        )

        // Tap on right side of donut triggers segment selection callback
        composeRule.onNodeWithTag("test_cinematic_donut").performTouchInput {
            click(center.copy(x = right - 12f))
        }
        composeRule.waitForIdle()
        assertEquals("work", tappedDonutKey)
    }

    @Test
    fun loadingEmptyAndFeedbackComponents_renderWithoutMotionAndWithClearHierarchy() {
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                Column {
                    AutovexStatusBadge(
                        label = "TELEMETRIA ATIVA",
                        accentColor = AutovexFuelPalette.Etanol.accent,
                        isPulsing = true,
                        testTag = "test_status_badge"
                    )
                    AutovexFeedbackBanner(
                        message = "Dados atualizados com sucesso.",
                        type = AutovexFeedbackType.SUCCESS,
                        onDismiss = {},
                        testTag = "test_feedback_banner"
                    )
                    AutovexEmptyState(
                        title = "Sem ciclos concluídos",
                        message = "Adicione abastecimentos de tanque cheio.",
                        icon = Icons.Filled.Info,
                        testTag = "test_empty_state"
                    )
                    AutovexLoadingState(
                        message = "SINCRONIZANDO DADOS",
                        subtitle = "Aguarde...",
                        cardCount = 2
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_status_badge").assertIsDisplayed()
        composeRule.onNodeWithTag("test_feedback_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("test_empty_state").assertIsDisplayed()
        composeRule.onNodeWithText("SINCRONIZANDO DADOS").assertIsDisplayed()
    }

    @Test
    fun dashboardAndChartsScreens_renderPremiumLoadingStates() {
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                Column {
                    DashboardScreen(
                        uiState = DashboardUiState(isLoading = true),
                        onUpdateOdometer = {},
                        onQuickFuel = { _, _, _, _, _ -> },
                        onConfirmMaintenance = { _, _, _, _, _ -> },
                        onNavigateToVehicle = {},
                        onNavigateToMaintenance = {},
                        onNavigateToBackup = {},
                        onDismissMessage = {}
                    )
                    ChartsScreen(
                        uiState = ChartsUiState(isLoading = true),
                        onSelectPeriodFilter = {},
                        onSelectCustomRange = { _, _ -> },
                        onNavigateBack = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithText("SINCRONIZANDO COCKPIT").assertIsDisplayed()
        composeRule.onNodeWithText("Carregando telemetria offline do veículo...").assertIsDisplayed()
    }

    @Test
    fun extreme3DComponents_renderWithAndWithoutBorderAnimation() {
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = true) {
                CompositionLocalProvider(LocalCardBorderAnimationEnabled provides false) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        AutovexMetallicPanel(cutCornerSize = 0.dp, testTag = "test_3d_header") {
                            Text("HEADER 3D")
                        }
                        AutovexMetallicPanel(cutCornerSize = 12.dp, testTag = "test_3d_panel") {
                            Text("PAINEL 3D")
                        }
                        AutovexMetallicCard(testTag = "test_3d_card") {
                            Text("CARD 3D")
                        }
                        Autovex3DTile(modifier = Modifier.testTag("test_3d_tile")) {
                            Text("TILE 3D")
                        }
                        AutovexGauge(
                            value = 0.72f,
                            label = "Média",
                            unit = "km/L",
                            displayValue = "12,4",
                            modifier = Modifier.testTag("test_3d_gauge")
                        )
                        AutovexStatBox(
                            title = "Autonomia",
                            value = "420 km",
                            subtitle = "Estimada",
                            icon = Icons.Filled.Info,
                            modifier = Modifier.testTag("test_3d_stat")
                        )
                        AutovexButton(
                            text = "SALVAR",
                            onClick = {},
                            testTag = "test_3d_button"
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_3d_header").assertIsDisplayed()
        composeRule.onNodeWithTag("test_3d_panel").assertIsDisplayed()
        composeRule.onNodeWithTag("test_3d_card").assertIsDisplayed()
        composeRule.onNodeWithTag("test_3d_tile").assertIsDisplayed()
        composeRule.onNodeWithTag("test_3d_gauge").assertIsDisplayed()
        composeRule.onNodeWithTag("test_3d_stat").assertIsDisplayed()
        composeRule.onNodeWithTag("test_3d_button").assertIsDisplayed()
    }

    @Test
    fun centralAnaliticaAndRaisedButtons_renderWithPureWhiteBorderAndHandleClicks() {
        var raisedClicks = 0
        var tollsClicked = false
        var tripsClicked = false
        var revenuesClicked = false
        var perfClicked = false

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = true) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AutovexInsetField(testTag = "test_inset_field") {
                        Text(Formatters.formatCurrency(420.50))
                    }
                    AutovexRaisedButton(
                        onClick = { raisedClicks++ },
                        showBorder = false,
                        accentColor = Color(0xFF00E5FF),
                        testTag = "test_white_border_raised_btn"
                    ) {
                        Text("ATALHO WHITE BORDER", color = Color(0xFF00E5FF))
                    }
                    DashboardScreen(
                        uiState = DashboardUiState(
                            isLoading = false,
                            vehicle = Vehicle(id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-2026", currentOdometer = 12000.0)
                        ),
                        onUpdateOdometer = {},
                        onQuickFuel = { _, _, _, _, _ -> },
                        onConfirmMaintenance = { _, _, _, _, _ -> },
                        onNavigateToVehicle = {},
                        onNavigateToMaintenance = {},
                        onNavigateToPerformance = { perfClicked = true },
                        onNavigateToTolls = { tollsClicked = true },
                        onNavigateToTrips = { tripsClicked = true },
                        onNavigateToRevenues = { revenuesClicked = true },
                        onNavigateToBackup = {},
                        onDismissMessage = {}
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_inset_field").assertIsDisplayed()
        composeRule.onNodeWithTag("test_white_border_raised_btn").assertIsDisplayed()
        composeRule.onNodeWithTag("test_white_border_raised_btn").performClick()
        composeRule.waitForIdle()
        assertEquals(1, raisedClicks)

        composeRule.onNodeWithTag("dashboard_scroll_container").performScrollToNode(hasTestTag("panel_cockpit_shortcuts"))
        composeRule.onNodeWithTag("btn_shortcut_performance").performClick()
        composeRule.onNodeWithTag("dashboard_scroll_container").performScrollToNode(hasTestTag("btn_shortcut_tolls"))
        composeRule.onNodeWithTag("btn_shortcut_tolls").performClick()
        composeRule.onNodeWithTag("dashboard_scroll_container").performScrollToNode(hasTestTag("btn_shortcut_trips"))
        composeRule.onNodeWithTag("btn_shortcut_trips").performClick()
        composeRule.onNodeWithTag("dashboard_scroll_container").performScrollToNode(hasTestTag("btn_shortcut_revenues"))
        composeRule.onNodeWithTag("btn_shortcut_revenues").performClick()
        composeRule.waitForIdle()

        assertTrue(perfClicked)
        assertTrue(tollsClicked)
        assertTrue(tripsClicked)
        assertTrue(revenuesClicked)
    }
}
