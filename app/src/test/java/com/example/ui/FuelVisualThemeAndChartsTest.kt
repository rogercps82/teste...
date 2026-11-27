package com.example.ui

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import com.example.R
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.AutomaticMeasurementStatus
import com.example.domain.model.CockpitMiniChartsData
import com.example.domain.model.EfficiencyClassification
import com.example.domain.model.OpeningEstimateState
import com.example.domain.model.OpeningFuelVisualTheme
import com.example.domain.model.SmartOpeningConsumptionEvaluation
import com.example.domain.model.SmartOpeningTelemetry
import com.example.domain.model.Vehicle
import com.example.domain.model.VehicleTelemetry
import com.example.features.dashboard.DashboardScreen
import com.example.features.dashboard.DashboardUiState
import com.example.features.dashboard.QuickFuelDialog
import com.example.features.opening.SmartOpeningScreen
import com.example.features.opening.SmartOpeningUiState
import com.example.features.trips.ActiveTripTelemetryCard
import com.example.features.vehicle.VehicleProfileScreen
import com.example.features.vehicle.VehicleProfileUiState
import com.example.ui.charts.AutovexCinematicLineChart
import com.example.ui.charts.AutovexCinematicVerticalBarChart
import com.example.ui.charts.CinematicPoint
import com.example.ui.charts.CrystalBarChart
import com.example.ui.charts.CrystalLiquidTube
import com.example.ui.charts.CrystalTrendGraph
import com.example.ui.components.AutovexMetallicNavigation
import com.example.ui.components.AutovexTelemetryCard
import com.example.ui.components.DynamicFuelThemeStrip
import com.example.ui.components.TelemetryChartType
import com.example.ui.theme.AutovexFuelPalette
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.toStaticAnimated
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w412dp-h915dp")
class FuelVisualThemeAndChartsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun fuelVisualThemes_haveDistinctPalettesAndDistinctHeroDrawables() {
        val allThemes = listOf(
            FuelVisualTheme.Gasolina,
            FuelVisualTheme.Etanol,
            FuelVisualTheme.Diesel,
            FuelVisualTheme.Gnv,
            FuelVisualTheme.Neutral
        )

        // Todas as cores primárias devem ser distintas entre os 5 estados
        assertEquals(allThemes.size, allThemes.map { it.primary }.toSet().size)
        // Todas as cores secundárias e highlight devem manter identidade própria
        assertEquals(allThemes.size, allThemes.map { it.secondary }.toSet().size)
        assertEquals(allThemes.size, allThemes.map { it.highlight }.toSet().size)
        // Todas as artes locais devem apontar para drawables distintos
        assertEquals(allThemes.size, allThemes.map { it.imageRes }.toSet().size)

        assertEquals(R.drawable.img_splash_gasolina, FuelVisualTheme.Gasolina.imageRes)
        assertEquals(R.drawable.img_splash_etanol, FuelVisualTheme.Etanol.imageRes)
        assertEquals(R.drawable.img_splash_diesel, FuelVisualTheme.Diesel.imageRes)
        assertEquals(R.drawable.img_splash_gnv, FuelVisualTheme.Gnv.imageRes)
        assertEquals(R.drawable.img_splash_autovex_neutral, FuelVisualTheme.Neutral.imageRes)

        // Gasolina (âmbar/laranja) não pode compartilhar paleta azul/ciano de Diesel ou Neutro
        assertNotEquals(FuelVisualTheme.Gasolina.primary, FuelVisualTheme.Diesel.primary)
        assertNotEquals(FuelVisualTheme.Gasolina.primary, FuelVisualTheme.Neutral.primary)
        assertNotEquals(FuelVisualTheme.Gnv.primary, FuelVisualTheme.Diesel.primary)
        assertNotEquals(FuelVisualTheme.Etanol.primary, FuelVisualTheme.Gasolina.primary)

        // AutovexFuelPalette sincronizada com FuelVisualTheme
        assertEquals(FuelVisualTheme.Gasolina.primary, AutovexFuelPalette.Gasolina.accent)
        assertEquals(FuelVisualTheme.Etanol.primary, AutovexFuelPalette.Etanol.accent)
        assertEquals(FuelVisualTheme.Diesel.primary, AutovexFuelPalette.Diesel.accent)
        assertEquals(FuelVisualTheme.Gnv.primary, AutovexFuelPalette.Gnv.accent)

        // Conversão estática preserva cores do tema centralizado
        allThemes.forEach { theme ->
            val staticAnimated = theme.toStaticAnimated()
            assertEquals(theme.primary, staticAnimated.primary)
            assertEquals(theme.secondary, staticAnimated.secondary)
            assertEquals(theme.highlight, staticAnimated.highlight)
            assertEquals(theme.deepAmbient, staticAnimated.deepAmbient)
        }
    }

    @Test
    fun fuelVisualTheme_fromFuelNameResolvesAllSupportedFuels() {
        assertEquals(OpeningFuelVisualTheme.GASOLINA, FuelVisualTheme.fromFuelName("Gasolina Aditivada").themeKey)
        assertEquals(OpeningFuelVisualTheme.ETANOL, FuelVisualTheme.fromFuelName("Etanol Comum").themeKey)
        assertEquals(OpeningFuelVisualTheme.ETANOL, FuelVisualTheme.fromFuelName("Álcool").themeKey)
        assertEquals(OpeningFuelVisualTheme.DIESEL, FuelVisualTheme.fromFuelName("Diesel S10").themeKey)
        assertEquals(OpeningFuelVisualTheme.GNV, FuelVisualTheme.fromFuelName("GNV").themeKey)
        assertEquals(OpeningFuelVisualTheme.NEUTRAL, FuelVisualTheme.fromFuelName("Misto").themeKey)
        assertEquals(OpeningFuelVisualTheme.NEUTRAL, FuelVisualTheme.fromFuelName(null, isActive = false).themeKey)
    }

    @Test
    fun smartOpeningScreen_updatesDynamicArtworkBorderEstimateAndEvalCardsAcrossAllFiveStates() {
        fun openingStateFor(
            theme: OpeningFuelVisualTheme,
            fuelName: String?,
            isActive: Boolean,
            estimateAvailable: Boolean = true,
            evalAvailable: Boolean = true
        ) = SmartOpeningUiState(
            isLoading = false,
            telemetry = SmartOpeningTelemetry(
                vehicleDisplayName = "AUTOVEX GT 2.0",
                isMeasurementActive = isActive,
                statusLabel = if (isActive) "MEDIÇÃO ATIVA" else "SEM MEDIÇÃO ATIVA",
                activeFuelType = fuelName,
                visualTheme = theme,
                cycleStartDateMs = if (isActive) 1_750_000_000_000L else null,
                accumulatedLiters = if (isActive) 42.5 else null,
                partialFillsCount = if (isActive) 1 else 0,
                currentOdometerKm = 48_320.0,
                cycleStartOdometerKm = if (isActive) 48_010.0 else null,
                estimateState = if (estimateAvailable) {
                    OpeningEstimateState.Available(
                        historicalAvgKmPerLiter = 12.2,
                        pureCyclesCount = 4,
                        accumulatedLiters = 42.5,
                        currentOdometerKm = 48_320.0,
                        estimatedRemainingDistanceKm = 200.0,
                        estimatedFinalOdometerKm = 48_520.0
                    )
                } else {
                    OpeningEstimateState.Unavailable(
                        message = "Aguardando histórico suficiente para estimativa."
                    )
                },
                consumptionEvaluation = if (evalAvailable) {
                    SmartOpeningConsumptionEvaluation.Available(
                        fuelName = fuelName ?: "Gasolina",
                        classification = EfficiencyClassification.IMPROVING,
                        historicalAvgKmPerLiter = 11.8,
                        recentAvgKmPerLiter = 12.6,
                        evolutionDeltaPercent = 6.8,
                        validCyclesCount = 5,
                        trendLabel = "Consumo melhorando",
                        trendSummary = "+6,8% acima da média histórica",
                        explanation = "Os últimos ciclos apresentaram ganho consistente de eficiência."
                    )
                } else {
                    SmartOpeningConsumptionEvaluation.Unavailable(
                        message = "Complete mais ciclos para liberar a avaliação."
                    )
                },
                disclaimer = "Baseado no histórico real"
            )
        )

        val currentState = mutableStateOf(
            openingStateFor(
                theme = OpeningFuelVisualTheme.NEUTRAL,
                fuelName = null,
                isActive = false,
                estimateAvailable = false,
                evalAvailable = false
            )
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                SmartOpeningScreen(
                    uiState = currentState.value,
                    onEnterCockpit = {}
                )
            }
        }

        // Estado 1: Neutro (estimativa e avaliação indisponíveis — sem amarelo/azul fixo)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_opening_hero_image").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_opening_animated_border").assertIsDisplayed()
        composeRule.onNodeWithTag("smart_opening_estimate_card").assertExists()
        composeRule.onNodeWithTag("smart_opening_consumption_eval_card").assertExists()

        // Garante que o card "Odômetro atual" tenha exatamente o mesmo tamanho padrão e alinhamento dos demais cards
        val fuelBounds = composeRule.onNodeWithTag("smart_opening_card_fuel").getUnclippedBoundsInRoot()
        val dateBounds = composeRule.onNodeWithTag("smart_opening_card_start_date").getUnclippedBoundsInRoot()
        val litersBounds = composeRule.onNodeWithTag("smart_opening_card_liters").getUnclippedBoundsInRoot()
        val odoBounds = composeRule.onNodeWithTag("smart_opening_card_odometer").getUnclippedBoundsInRoot()
        assertEquals("Largura do card Odômetro deve igualar Litros", litersBounds.width.value, odoBounds.width.value, 1.5f)
        assertEquals("Altura do card Odômetro deve igualar Litros", litersBounds.height.value, odoBounds.height.value, 1.5f)
        assertEquals("Altura do card Odômetro deve igualar Combustível", fuelBounds.height.value, odoBounds.height.value, 1.5f)
        assertEquals("Altura dos cards da primeira linha deve ser igual", fuelBounds.height.value, dateBounds.height.value, 1.5f)

        // Estado 2: Gasolina (âmbar/laranja/dourado)
        composeRule.runOnIdle {
            currentState.value = openingStateFor(OpeningFuelVisualTheme.GASOLINA, "Gasolina Comum", isActive = true)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_opening_fuel_badge").assertTextContains("GASOLINA", substring = true)
        composeRule.onNodeWithTag("smart_opening_estimate_card").assertExists()
        composeRule.onNodeWithTag("smart_opening_consumption_eval_card").assertExists()

        // Estado 3: Etanol (verde esmeralda)
        composeRule.runOnIdle {
            currentState.value = openingStateFor(OpeningFuelVisualTheme.ETANOL, "Etanol", isActive = true)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_opening_fuel_badge").assertTextContains("ETANOL", substring = true)

        // Estado 4: Diesel (azul royal + ciano)
        composeRule.runOnIdle {
            currentState.value = openingStateFor(OpeningFuelVisualTheme.DIESEL, "Diesel S10", isActive = true)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_opening_fuel_badge").assertTextContains("DIESEL", substring = true)

        // Estado 5: GNV (roxo + lilás)
        composeRule.runOnIdle {
            currentState.value = openingStateFor(OpeningFuelVisualTheme.GNV, "GNV", isActive = true)
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("smart_opening_fuel_badge").assertTextContains("GNV", substring = true)
    }

    @Test
    fun dashboardCockpitAndNavigation_propagateCentralizedFuelThemeAcrossAllPanels() {
        fun dashboardStateFor(fuelType: String?, isActive: Boolean) = DashboardUiState(
            isLoading = false,
            vehicle = Vehicle(
                id = 1L,
                brand = "AUTOVEX",
                model = "GT 2.0",
                year = 2026,
                plate = "AVX-2026",
                fuelType = fuelType ?: "FLEX",
                tankCapacityLiters = 55.0,
                initialOdometer = 40_000.0,
                currentOdometer = 48_320.0
            ),
            telemetry = VehicleTelemetry(
                currentOdometer = 48_320.0,
                totalDrivenKm = 8_320.0,
                totalFuelSpent = 1_850.0,
                totalExpensesSpent = 620.0,
                monthFuelSpent = 540.0,
                monthFuelLiters = 92.5,
                realKmL = 12.4,
                costPerKm = 0.48,
                avgPricePerLiter = 5.84
            ),
            lastFuelEntry = FuelEntryEntity(
                id = 10L,
                vehicleId = 1L,
                timestamp = 1_750_000_000_000L,
                odometer = 48_010.0,
                liters = 42.5,
                pricePerLiter = 5.89,
                totalPrice = 250.32,
                fuelType = fuelType ?: "Gasolina Comum",
                gasStation = "Posto Central",
                isFullTank = true,
                notes = ""
            ),
            automaticMeasurement = AutomaticMeasurementStatus(
                isActive = isActive,
                statusBadgeText = if (isActive) AutomaticMeasurementStatus.STATUS_ACTIVE else AutomaticMeasurementStatus.STATUS_WAITING,
                referenceStartDateMs = if (isActive) 1_750_000_000_000L else null,
                referenceStartOdometer = if (isActive) 48_010.0 else null,
                currentCalculableDistanceKm = if (isActive) 310.0 else 0.0,
                partialFillsCount = if (isActive) 1 else 0,
                accumulatedPartialLiters = if (isActive) 42.5 else 0.0,
                accumulatedPartialCost = if (isActive) 250.32 else 0.0,
                activeFuelType = fuelType
            ),
            miniCharts = CockpitMiniChartsData(
                monthFuelSpentSeries = listOf(180.0, 210.0, 195.0, 240.0),
                monthFuelLitersSeries = listOf(30.0, 36.0, 34.0, 42.0),
                accumulatedSpentSeries = listOf(1200.0, 1600.0, 2050.0, 2470.0),
                consumptionKmLSeries = listOf(11.4, 12.0, 11.9, 12.6),
                costPerKmSeries = listOf(0.52, 0.50, 0.49, 0.48),
                pricePerLiterSeries = listOf(5.79, 5.82, 5.85, 5.89),
                maintenanceSpendSeries = listOf(180.0, 220.0, 220.0),
                odometerSeries = listOf(42_000.0, 44_500.0, 46_800.0, 48_320.0)
            ),
            totalAccumulatedSpent = 2_470.0
        )

        val currentState = mutableStateOf(dashboardStateFor(fuelType = null, isActive = false))
        val activeThemeState = mutableStateOf(FuelVisualTheme.Neutral)

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                CompositionLocalProvider(
                    LocalFuelVisualTheme provides activeThemeState.value.toStaticAnimated()
                ) {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        DashboardScreen(
                            uiState = currentState.value,
                            onUpdateOdometer = {},
                            onQuickFuel = { _, _, _, _, _ -> },
                            onConfirmMaintenance = { _, _, _, _, _ -> },
                            onNavigateToVehicle = {},
                            onNavigateToMaintenance = {},
                            onNavigateToBackup = {},
                            onDismissMessage = {},
                            modifier = Modifier.weight(1f)
                        )
                        AutovexMetallicNavigation(
                            selectedRoute = "dashboard",
                            onItemSelected = {}
                        )
                    }
                }
            }
        }

        // Verifica renderização completa do Cockpit e barra inferior no estado Neutro
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("autovex_vehicle_hero").assertIsDisplayed()
        composeRule.onNodeWithTag("cockpit_hero_fuel_image").assertIsDisplayed()
        composeRule.onNodeWithTag("cockpit_hero_fuel_badge").assertTextContains("STANDBY TELEMÉTRICO", substring = true)
        composeRule.onNodeWithTag("badge_measurement_status").assertIsDisplayed()
        composeRule.onNodeWithTag("autovex_metallic_navigation").assertIsDisplayed()
        composeRule.onNodeWithTag("navLiquidPill").assertExists()

        // Alterna dinamicamente para todos os 4 combustíveis sem sair da tela
        val transitions = listOf(
            Triple("Gasolina Comum", FuelVisualTheme.Gasolina, "GASOLINA"),
            Triple("Etanol", FuelVisualTheme.Etanol, "ETANOL"),
            Triple("Diesel S10", FuelVisualTheme.Diesel, "DIESEL"),
            Triple("GNV", FuelVisualTheme.Gnv, "GNV")
        )
        transitions.forEach { (fuelName, expectedTheme, expectedBadge) ->
            composeRule.runOnIdle {
                currentState.value = dashboardStateFor(fuelType = fuelName, isActive = true)
                activeThemeState.value = expectedTheme
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("cockpit_hero_fuel_image").assertIsDisplayed()
            composeRule.onNodeWithTag("cockpit_hero_fuel_badge").assertTextContains(expectedBadge, substring = true)
            composeRule.onNodeWithTag("measurement_active_fuel_banner").assertIsDisplayed()
        }

        // Rola pelo Cockpit para garantir renderização de todos os blocos e cards volumétricos
        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag("btn_shortcut_general_report"))
        composeRule.onNodeWithTag("btn_shortcut_general_report").assertIsDisplayed()

        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag("card_gasto_acumulado_total"))
        composeRule.onNodeWithTag("card_gasto_acumulado_total").assertIsDisplayed()

        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag("card_distancia_percorrida"))
        composeRule.onNodeWithTag("card_distancia_percorrida").assertIsDisplayed()
    }

    @Test
    fun crystalLiquidCharts_renderVolumetricConduitsCapsulesCinematicChartsAndTelemetryCards() {
        val samplePoints = listOf(
            CinematicPoint("01/05", 10.8, "Ciclo 1"),
            CinematicPoint("08/05", 11.6, "Ciclo 2"),
            CinematicPoint("15/05", 11.3, "Ciclo 3"),
            CinematicPoint("22/05", 12.5, "Ciclo 4"),
            CinematicPoint("29/05", 13.1, "Ciclo 5")
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    CrystalTrendGraph(
                        values = listOf(10.5, 11.8, 11.2, 12.6, 13.1),
                        accentColor = FuelVisualTheme.Gasolina.primary,
                        testTag = "test_crystal_trend"
                    )
                    CrystalBarChart(
                        values = listOf(28.0, 36.5, 42.0, 31.5, 45.0),
                        accentColor = FuelVisualTheme.Etanol.primary,
                        testTag = "test_crystal_bars"
                    )
                    CrystalLiquidTube(
                        fraction = 0.72f,
                        accentColor = FuelVisualTheme.Gnv.primary,
                        testTag = "test_crystal_tube"
                    )
                    AutovexCinematicLineChart(
                        points = samplePoints,
                        accentColor = FuelVisualTheme.Gasolina.primary,
                        valueFormatter = { "%.1f km/L".format(it) },
                        canvasTestTag = "test_cinematic_line_3d"
                    )
                    AutovexCinematicVerticalBarChart(
                        points = samplePoints,
                        accentColor = FuelVisualTheme.Etanol.primary,
                        valueFormatter = { "R$ %.0f".format(it * 25.0) },
                        canvasTestTag = "test_cinematic_vbar_3d"
                    )
                    AutovexTelemetryCard(
                        title = "Litros no Mês",
                        value = "142,5",
                        unit = "L",
                        accentColor = FuelVisualTheme.Diesel.primary,
                        chartType = TelemetryChartType.ORANGE_BARS,
                        chartValues = listOf(32.0, 38.5, 34.0, 38.0),
                        testTag = "test_card_litros_mes"
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("test_crystal_trend").assertIsDisplayed()
        composeRule.onNodeWithTag("test_crystal_bars").assertIsDisplayed()
        composeRule.onNodeWithTag("test_crystal_tube").assertIsDisplayed()
        composeRule.onNodeWithTag("test_cinematic_line_3d").assertIsDisplayed()
        composeRule.onNodeWithTag("test_cinematic_vbar_3d").assertIsDisplayed()
        composeRule.onNodeWithTag("test_card_litros_mes").assertIsDisplayed()
        composeRule.onNodeWithTag("test_card_litros_mes_real_chart").assertIsDisplayed()
    }

    @Test
    fun activeTripTelemetryCard_adaptsToAllFiveFuelPalettesPreservingRouteAndFinishCallback() {
        val activeThemeState = mutableStateOf(FuelVisualTheme.Neutral)
        var finishClicks = 0
        val trip = TripEntryEntity(
            id = 42L,
            vehicleId = 1L,
            startTimestamp = System.currentTimeMillis() - 18 * 60_000L,
            endTimestamp = null,
            origin = "Matriz Campinas",
            destination = "Filial Sorocaba",
            startOdometer = 48_100.0,
            endOdometer = null,
            purpose = "TRABALHO",
            ratePerKm = 0.99
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                CompositionLocalProvider(
                    LocalFuelVisualTheme provides activeThemeState.value.toStaticAnimated()
                ) {
                    ActiveTripTelemetryCard(
                        activeTrip = trip,
                        currentOdometer = 48_185.0,
                        onFinishClick = { finishClicks += 1 },
                        isAnimationEnabled = false
                    )
                }
            }
        }

        val allPalettes = listOf(
            FuelVisualTheme.Neutral,
            FuelVisualTheme.Gasolina,
            FuelVisualTheme.Etanol,
            FuelVisualTheme.Diesel,
            FuelVisualTheme.Gnv
        )
        allPalettes.forEach { theme ->
            composeRule.runOnIdle { activeThemeState.value = theme }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("card_active_trip_telemetry").assertIsDisplayed()
            composeRule.onNodeWithTag("canvas_telemetry_route").assertIsDisplayed()
        }

        composeRule.onNodeWithTag("btn_finish_active_trip_telemetry").performClick()
        composeRule.waitForIdle()
        assertTrue("Callback de finalização do deslocamento deve permanecer intacto", finishClicks == 1)
    }

    @Test
    fun dynamicFuelThemeStrip_rendersAllFivePalettesWithMatchingBadges() {
        val activeThemeState = mutableStateOf(FuelVisualTheme.Neutral)

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                CompositionLocalProvider(
                    LocalFuelVisualTheme provides activeThemeState.value.toStaticAnimated()
                ) {
                    DynamicFuelThemeStrip(
                        fuelTheme = LocalFuelVisualTheme.current,
                        title = "CENTRAL DE ABASTECIMENTO",
                        subtitle = "Identidade cromática sincronizada com o Cockpit",
                        testTag = "test_dynamic_fuel_strip"
                    )
                }
            }
        }

        listOf(
            FuelVisualTheme.Neutral to "STANDBY TELEMÉTRICO",
            FuelVisualTheme.Gasolina to "GASOLINA",
            FuelVisualTheme.Etanol to "ETANOL",
            FuelVisualTheme.Diesel to "DIESEL",
            FuelVisualTheme.Gnv to "GNV"
        ).forEach { (theme, expectedBadge) ->
            composeRule.runOnIdle { activeThemeState.value = theme }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("test_dynamic_fuel_strip").assertIsDisplayed()
            composeRule.onNodeWithText(expectedBadge, substring = true).assertIsDisplayed()
        }
    }

    @Test
    fun cockpitQuickFuelDialog_followsActiveFuelAndUpdatesDynamicallyOnSelection() {
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                CompositionLocalProvider(
                    LocalFuelVisualTheme provides FuelVisualTheme.Etanol.toStaticAnimated()
                ) {
                    androidx.compose.foundation.layout.Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        QuickFuelDialog(
                            currentOdometer = 48_320.0,
                            tankCapacityLiters = 55.0,
                            defaultFuelType = "Etanol",
                            isSubmitting = false,
                            onDismiss = {},
                            onConfirm = { _, _, _, _, _ -> }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()

        // Deve abrir já sincronizado com o combustível ativo do Cockpit (Etanol)
        composeRule.onNodeWithTag("dialog_quick_fuel").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_fuel_dialog_fuel_badge")
            .assertIsDisplayed()
            .assertTextContains("ETANOL", substring = true)

        // Trocar para Gasolina Comum atualiza imediatamente a identidade cromática do modal
        composeRule.onNodeWithTag("quick_fuel_option_gasolina_comum").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_fuel_dialog_fuel_badge")
            .assertTextContains("GASOLINA", substring = true)

        // Trocar para Diesel S10 atualiza imediatamente a identidade cromática do modal
        composeRule.onNodeWithTag("quick_fuel_option_diesel_s10").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_fuel_dialog_fuel_badge")
            .assertTextContains("DIESEL", substring = true)

        // Trocar para GNV atualiza imediatamente a identidade cromática do modal
        composeRule.onNodeWithTag("quick_fuel_option_gnv").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_fuel_dialog_fuel_badge")
            .assertTextContains("GNV", substring = true)
    }

    @Test
    fun vehicleProfileScreen_omitsColorPickerAndBorderAnimationToggle() {
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                VehicleProfileScreen(
                    uiState = VehicleProfileUiState(
                        vehicle = Vehicle(
                            id = 1L,
                            brand = "AUTOVEX",
                            model = "GT 2.0",
                            year = 2026,
                            plate = "AVX-2026",
                            fuelType = "Flex",
                            tankCapacityLiters = 55.0,
                            initialOdometer = 10_000.0,
                            currentOdometer = 15_000.0
                        )
                    ),
                    onSaveVehicle = { _, _, _, _, _, _, _, _, _, _ -> },
                    onConfirmOdometerUpdate = {},
                    onCancelOdometerUpdate = {},
                    onNavigateBack = {},
                    onDismissMessage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("vehicle_info_card").assertIsDisplayed()
        composeRule.onNodeWithTag("card_theme_color_picker").assertDoesNotExist()
        composeRule.onNodeWithTag("card_border_animation_toggle").assertDoesNotExist()
    }
}
