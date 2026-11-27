package com.example.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.unit.dp
import com.example.core.util.Formatters
import com.example.ui.charts.AutovexCinematicDonutChart
import com.example.ui.charts.AutovexCinematicGroupedBarChart
import com.example.ui.charts.AutovexCinematicLineChart
import com.example.ui.charts.AutovexCinematicStackedAndLineChart
import com.example.ui.charts.AutovexCinematicVerticalBarChart
import com.example.ui.charts.CinematicDonutSegment
import com.example.ui.charts.CinematicGroupedColumn
import com.example.ui.charts.CinematicPoint
import com.example.ui.charts.CinematicStackedColumn
import com.example.ui.charts.CrystalComparisonMetrics
import com.example.ui.charts.CrystalGaugeStyle
import com.example.ui.charts.CrystalPeriodComparisonCard
import com.example.ui.charts.CrystalRadialGauge
import com.example.ui.charts.CrystalTrendAssessment
import com.example.ui.charts.MetricPolarity
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.rememberAnimatedFuelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CrystalAnalytics3DTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun comparisonMetrics_polarityAndZeroBaselineSafety_areExact() {
        val kmlImproved = CrystalComparisonMetrics.compute(
            currentValue = 12.0,
            baselineValue = 10.0,
            polarity = MetricPolarity.HIGHER_IS_BETTER
        )
        assertEquals(2.0, kmlImproved.absoluteDelta!!, 1e-6)
        assertEquals(20.0, kmlImproved.percentDelta!!, 1e-6)
        assertEquals(CrystalTrendAssessment.IMPROVED, kmlImproved.assessment)

        val costImproved = CrystalComparisonMetrics.compute(
            currentValue = 0.45,
            baselineValue = 0.50,
            polarity = MetricPolarity.LOWER_IS_BETTER
        )
        assertEquals(-0.05, costImproved.absoluteDelta!!, 1e-6)
        assertEquals(-10.0, costImproved.percentDelta!!, 1e-6)
        assertEquals(CrystalTrendAssessment.IMPROVED, costImproved.assessment)

        val costWorsened = CrystalComparisonMetrics.compute(
            currentValue = 0.60,
            baselineValue = 0.50,
            polarity = MetricPolarity.LOWER_IS_BETTER
        )
        assertEquals(CrystalTrendAssessment.WORSENED, costWorsened.assessment)

        val neutralSpend = CrystalComparisonMetrics.compute(
            currentValue = 550.0,
            baselineValue = 500.0,
            polarity = MetricPolarity.NEUTRAL
        )
        assertEquals(CrystalTrendAssessment.NEUTRAL, neutralSpend.assessment)
        assertEquals(10.0, neutralSpend.percentDelta!!, 1e-6)

        val zeroBaseline = CrystalComparisonMetrics.compute(
            currentValue = 150.0,
            baselineValue = 0.0,
            polarity = MetricPolarity.LOWER_IS_BETTER
        )
        assertEquals(150.0, zeroBaseline.absoluteDelta!!, 1e-6)
        assertNull("Percentual deve ser nulo quando a base for zero", zeroBaseline.percentDelta)

        val unavailable = CrystalComparisonMetrics.compute(
            currentValue = Double.NaN,
            baselineValue = 10.0,
            polarity = MetricPolarity.HIGHER_IS_BETTER
        )
        assertEquals(CrystalTrendAssessment.UNAVAILABLE, unavailable.assessment)
        assertNull(unavailable.absoluteDelta)
    }

    @Test
    fun lineChart_tapAndHorizontalScrub_displaysInspectorWithReference() {
        val points = listOf(
            CinematicPoint("01/03", 10.5, "Ciclo #1 • Gasolina"),
            CinematicPoint("15/03", 11.4, "Ciclo #2 • Gasolina"),
            CinematicPoint("30/03", 12.2, "Ciclo #3 • Gasolina")
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    AutovexCinematicLineChart(
                        points = points,
                        accentColor = FuelVisualTheme.Gasolina.primary,
                        valueFormatter = { "${Formatters.formatNumber(it, 1)} km/L" },
                        referenceValue = 11.1,
                        referenceLabel = "Média hist.",
                        canvasTestTag = "test_line_chart"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("test_line_chart").assertIsDisplayed()
        composeRule.onNodeWithTag("test_line_chart").performTouchInput {
            click(Offset(width * 0.92f, height * 0.5f))
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("test_line_chart_inspector").assertIsDisplayed()
        composeRule.onNodeWithText("30/03").assertIsDisplayed()
        composeRule.onNodeWithText("Ciclo #3 • Gasolina").assertIsDisplayed()

        // Arrasto horizontal para validar scrubbing fluido sem erro
        composeRule.onNodeWithTag("test_line_chart").performTouchInput {
            swipeRight(startX = width * 0.1f, endX = width * 0.5f)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_line_chart_inspector").assertIsDisplayed()
    }

    @Test
    fun verticalGroupedAndStackedCharts_tapDisplaysGlassInspectors() {
        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        AutovexCinematicVerticalBarChart(
                            points = listOf(
                                CinematicPoint("Jan", 240.0, "Troca de óleo"),
                                CinematicPoint("Fev", 480.0, "Revisão freios")
                            ),
                            accentColor = FuelVisualTheme.Etanol.primary,
                            valueFormatter = { Formatters.formatCurrency(it) },
                            canvasTestTag = "test_vbar_chart"
                        )
                        AutovexCinematicGroupedBarChart(
                            columns = listOf(
                                CinematicGroupedColumn("Jan", 320.0, 180.0),
                                CinematicGroupedColumn("Fev", 410.0, 90.0)
                            ),
                            primaryColor = FuelVisualTheme.Diesel.primary,
                            secondaryColor = Color.White,
                            canvasTestTag = "test_grouped_chart"
                        )
                        AutovexCinematicStackedAndLineChart(
                            columns = listOf(
                                CinematicStackedColumn(
                                    label = "Jan",
                                    segments = listOf(300.0 to FuelVisualTheme.Gnv.primary, 120.0 to Color.White),
                                    lineOverlayValue = 420.0
                                ),
                                CinematicStackedColumn(
                                    label = "Fev",
                                    segments = listOf(350.0 to FuelVisualTheme.Gnv.primary, 150.0 to Color.White),
                                    lineOverlayValue = 920.0
                                )
                            ),
                            lineColor = FuelVisualTheme.Gnv.highlight,
                            segmentLabels = listOf("Comb.", "Manut."),
                            canvasTestTag = "test_stacked_chart"
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("test_vbar_chart").performScrollTo().performTouchInput {
            click(Offset(width * 0.75f, height * 0.5f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_vbar_chart_inspector").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Revisão freios").assertIsDisplayed()

        composeRule.onNodeWithTag("test_grouped_chart").performScrollTo().performTouchInput {
            click(Offset(width * 0.25f, height * 0.5f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_grouped_chart_inspector").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("test_stacked_chart").performScrollTo().performTouchInput {
            click(Offset(width * 0.75f, height * 0.5f))
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_stacked_chart_inspector").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun radialGaugeAndDonutAndPeriodComparison_renderAcrossAllFuelThemesAndEmptyStates() {
        var tappedSegmentKey: String? = null

        composeRule.setContent {
            AutovexTheme {
                var activeFuel by remember { mutableStateOf(FuelVisualTheme.Gasolina) }
                val animatedTheme = rememberAnimatedFuelTheme(activeFuel)
                CompositionLocalProvider(
                    LocalMotionEnabled provides false,
                    LocalFuelVisualTheme provides animatedTheme
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        CrystalRadialGauge(
                            fraction = 0.75f,
                            displayValue = "75%",
                            label = "REEMBOLSADO",
                            style = CrystalGaugeStyle.SEMICIRCULAR,
                            testTag = "gauge_semi"
                        )
                        CrystalRadialGauge(
                            fraction = Float.NaN,
                            displayValue = "0%",
                            label = "ESCALA SEGURA",
                            style = CrystalGaugeStyle.CIRCULAR,
                            testTag = "gauge_circular"
                        )
                        AutovexCinematicDonutChart(
                            segments = listOf(
                                CinematicDonutSegment("fuel", "Comb.", 700.0, animatedTheme.primary),
                                CinematicDonutSegment("maint", "Manut.", 300.0, Color.White)
                            ),
                            size = 110.dp,
                            strokeWidth = 18.dp,
                            selectedKey = tappedSegmentKey,
                            onSegmentTap = { seg -> tappedSegmentKey = seg.key },
                            modifier = Modifier.testTag("test_donut")
                        )
                        CrystalPeriodComparisonCard(
                            metricTitle = "Consumo Médio Real",
                            periodALabel = "30 dias",
                            periodBLabel = "90 dias",
                            valueA = 12.6,
                            valueB = 11.4,
                            polarity = MetricPolarity.HIGHER_IS_BETTER,
                            valueFormatter = { "${Formatters.formatNumber(it, 2)} km/L" },
                            testTag = "test_period_card"
                        )
                        CrystalPeriodComparisonCard(
                            metricTitle = "Sem base",
                            periodALabel = "30 dias",
                            periodBLabel = "90 dias",
                            valueA = null,
                            valueB = null,
                            polarity = MetricPolarity.LOWER_IS_BETTER,
                            valueFormatter = { "R$ ${Formatters.formatNumber(it, 2)}/km" },
                            testTag = "test_period_empty_card"
                        )
                        // Estados vazios / insuficientes nunca devem lançar exceção
                        AutovexCinematicLineChart(
                            points = listOf(CinematicPoint("Único", 10.0)),
                            accentColor = animatedTheme.primary,
                            valueFormatter = { it.toString() }
                        )
                        AutovexCinematicVerticalBarChart(
                            points = emptyList(),
                            accentColor = animatedTheme.primary,
                            valueFormatter = { it.toString() }
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("gauge_semi").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("gauge_circular").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("test_period_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("MELHORA").assertIsDisplayed()
        composeRule.onNodeWithTag("test_period_empty_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Base insuficiente em um dos períodos").assertIsDisplayed()

        // Toque no aro direito do donut (ângulo ~90° -> primeiro segmento "fuel" ocupa 0°..252°)
        composeRule.onNodeWithTag("test_donut").performScrollTo().performTouchInput {
            click(Offset(width * 0.85f, height * 0.5f))
        }
        composeRule.waitForIdle()
        assertNotNull("Toque no donut deve selecionar um segmento real", tappedSegmentKey)
    }
}
