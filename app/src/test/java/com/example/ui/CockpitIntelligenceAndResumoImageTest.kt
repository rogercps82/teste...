package com.example.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.R
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.CockpitIntelligenceAnalytics
import com.example.domain.model.ComparisonWindowMode
import com.example.features.dashboard.CockpitIntelligenceSection
import com.example.features.dashboard.MonthSummaryDynamicFuelImage
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.rememberAnimatedFuelTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CockpitIntelligenceAndResumoImageTest {

    @get:Rule
    val composeRule = createComposeRule()

    private val utc = TimeZone.getTimeZone("UTC")

    private fun ts(year: Int, month1Based: Int, day: Int, hour: Int = 10): Long =
        Calendar.getInstance(utc).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    @Test
    fun monthSummaryDynamicFuelImage_updatesAcrossAll5FuelCategoriesAndPreservesExactDimensions() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val allThemes = listOf(
            FuelVisualTheme.Neutral to R.string.smart_opening_hero_cd_neutral,
            FuelVisualTheme.Gasolina to R.string.smart_opening_hero_cd_gasolina,
            FuelVisualTheme.Etanol to R.string.smart_opening_hero_cd_etanol,
            FuelVisualTheme.Diesel to R.string.smart_opening_hero_cd_diesel,
            FuelVisualTheme.Gnv to R.string.smart_opening_hero_cd_gnv
        )
        var currentTheme by mutableStateOf(FuelVisualTheme.Neutral)

        composeRule.setContent {
            AutovexTheme {
                val animated = rememberAnimatedFuelTheme(targetTheme = currentTheme)
                CompositionLocalProvider(
                    LocalFuelVisualTheme provides animated,
                    LocalMotionEnabled provides false
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(60.dp)
                    ) {
                        MonthSummaryDynamicFuelImage(
                            fuelTheme = animated,
                            modifier = Modifier
                                .fillMaxWidth(0.55f)
                                .fillMaxHeight()
                                .align(Alignment.CenterEnd)
                        )
                    }
                }
            }
        }

        val baselineBounds = composeRule
            .onNodeWithTag("cockpit_month_summary_fuel_image_container")
            .getUnclippedBoundsInRoot()
        val baselineWidth = baselineBounds.right - baselineBounds.left
        val baselineHeight = baselineBounds.bottom - baselineBounds.top

        assertTrue("Altura deve permanecer exatamente 60.dp", kotlin.math.abs(baselineHeight.value - 60f) < 1f)
        assertTrue("Largura deve ser positiva", baselineWidth.value > 0f)

        allThemes.forEach { (theme, expectedCdRes) ->
            composeRule.runOnIdle { currentTheme = theme }
            composeRule.waitForIdle()

            val expectedCd = context.getString(expectedCdRes)
            composeRule.onNodeWithTag("cockpit_month_summary_fuel_image")
                .assertIsDisplayed()
                .assertContentDescriptionEquals(expectedCd)

            val bounds = composeRule
                .onNodeWithTag("cockpit_month_summary_fuel_image_container")
                .getUnclippedBoundsInRoot()
            assertEquals("Largura preservada para ${theme.canonicalName}", baselineWidth.value, (bounds.right - bounds.left).value, 0.5f)
            assertEquals("Altura preservada para ${theme.canonicalName}", baselineHeight.value, (bounds.bottom - bounds.top).value, 0.5f)
            assertEquals("Posição horizontal preservada para ${theme.canonicalName}", baselineBounds.left.value, bounds.left.value, 0.5f)
            assertEquals("Posição vertical preservada para ${theme.canonicalName}", baselineBounds.top.value, bounds.top.value, 0.5f)
        }
    }

    @Test
    fun intelligenceSection_completeData_rendersAll5CardsAndSupportsCalendarAndAlertInteractions() {
        val now = ts(2026, 4, 15, 18)
        val entries = listOf(
            FuelEntryEntity(id = 1, timestamp = ts(2026, 1, 5), odometer = 10000.0, liters = 25.0, pricePerLiter = 6.0, totalPrice = 150.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 2, timestamp = ts(2026, 1, 28), odometer = 10300.0, liters = 25.0, pricePerLiter = 6.0, totalPrice = 150.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 3, timestamp = ts(2026, 2, 20), odometer = 10600.0, liters = 25.0, pricePerLiter = 6.0, totalPrice = 150.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 4, timestamp = ts(2026, 3, 10), odometer = 10900.0, liters = 25.0, pricePerLiter = 6.0, totalPrice = 150.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 5, timestamp = ts(2026, 4, 5), odometer = 11260.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true),
            FuelEntryEntity(id = 6, timestamp = ts(2026, 4, 14), odometer = 11580.0, liters = 40.0, pricePerLiter = 6.0, totalPrice = 240.0, fuelType = "Gasolina Comum", isFullTank = true)
        )
        val trips = listOf(
            TripEntryEntity(id = 1, startTimestamp = ts(2026, 4, 14, 8), origin = "Casa", destination = "Trabalho", startOdometer = 11540.0, endOdometer = 11580.0)
        )

        val snapshot = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = entries,
            tripEntries = trips,
            activeFuelType = "Gasolina Comum",
            nowMs = now,
            timeZone = utc
        )
        var selectedMode: ComparisonWindowMode? = null

        composeRule.setContent {
            AutovexTheme {
                val animated = rememberAnimatedFuelTheme(targetTheme = FuelVisualTheme.Gasolina)
                CompositionLocalProvider(
                    LocalFuelVisualTheme provides animated,
                    LocalMotionEnabled provides false
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        CockpitIntelligenceSection(
                            snapshot = snapshot,
                            fuelTheme = animated,
                            onSelectComparisonMode = { selectedMode = it },
                            onSelectFuelScope = {}
                        )
                    }
                }
            }
        }

        // 1. Projeção de gastos
        composeRule.onNodeWithTag("card_intelligence_spend_projection").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("projection_month_total").performScrollTo().assertIsDisplayed()

        // 2. Tendência de eficiência
        composeRule.onNodeWithTag("card_intelligence_efficiency_trend").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("badge_efficiency_trend_status").performScrollTo().assertIsDisplayed()

        // 3. Comparativo entre períodos + troca de janela equivalente
        composeRule.onNodeWithTag("card_intelligence_period_comparison").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("chip_comparison_mode_rolling_30_days").performScrollTo().performClick()
        assertEquals(ComparisonWindowMode.ROLLING_30_DAYS, selectedMode)

        // 4. Calendário interativo: tocar no dia 14 exibe inspetor com registros reais do dia
        composeRule.onNodeWithTag("calendar_day_14").performScrollTo().performClick()
        composeRule.onNodeWithTag("calendar_selected_day_inspector").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Casa → Trabalho", substring = true).performScrollTo().assertIsDisplayed()

        // 5. Detecção de variações incomuns: tocar no alerta expande justificativa numérica
        composeRule.onNodeWithTag("variation_alert_spend_above_historical").performScrollTo().performClick()
        composeRule.onNodeWithTag("variation_alert_details_spend_above_historical", useUnmergedTree = true)
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun intelligenceSection_emptyHistory_rendersTransparentInsufficientDataStatesWithoutCrash() {
        val emptySnapshot = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = emptyList(),
            tripEntries = emptyList(),
            nowMs = ts(2026, 6, 10),
            timeZone = utc
        )

        composeRule.setContent {
            AutovexTheme {
                val animated = rememberAnimatedFuelTheme(targetTheme = FuelVisualTheme.Neutral)
                CompositionLocalProvider(
                    LocalFuelVisualTheme provides animated,
                    LocalMotionEnabled provides false
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        CockpitIntelligenceSection(
                            snapshot = emptySnapshot,
                            fuelTheme = animated,
                            onSelectComparisonMode = {},
                            onSelectFuelScope = {}
                        )
                    }
                }
            }
        }

        composeRule.onNodeWithTag("card_intelligence_spend_projection").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("card_intelligence_efficiency_trend").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("card_intelligence_period_comparison").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("card_intelligence_usage_calendar").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("card_intelligence_unusual_variations").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("Histórico insuficiente para análise")
            .performScrollTo()
            .assertIsDisplayed()
    }
}
