package com.example.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.view.View
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.LocalGasStation
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.RevenuePaymentEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.AutomaticMeasurementStatus
import com.example.domain.model.MaintenanceCockpitSummary
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDueStatus
import com.example.domain.model.MaintenancePlanStatusSnapshot
import com.example.domain.model.MileageReconciliationEngine
import com.example.domain.model.OpeningCycleStatus
import com.example.domain.model.OpeningEstimateState
import com.example.domain.model.OpeningFuelVisualTheme
import com.example.domain.model.SmartOpeningTelemetry
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.Vehicle
import com.example.features.dashboard.DashboardScreen
import com.example.features.dashboard.DashboardUiState
import com.example.features.opening.SmartOpeningScreen
import com.example.features.opening.SmartOpeningUiState
import com.example.features.revenue.RevenueScreen
import com.example.features.revenue.RevenueUiState
import com.example.features.trips.TripManagementScreen
import com.example.features.trips.TripModuleTab
import com.example.features.trips.TripReimbursementsSection
import com.example.features.trips.TripUiState
import com.example.domain.model.ChartDataPoint
import com.example.features.charts.BarSeriesChartPanel
import com.example.features.charts.LineChartPanel
import com.example.ui.charts.AutovexCinematicDonutChart
import com.example.ui.charts.AutovexCinematicStackedAndLineChart
import com.example.ui.charts.CinematicDonutSegment
import com.example.ui.charts.CinematicStackedColumn
import com.example.ui.charts.CrystalGaugeStyle
import com.example.ui.charts.CrystalRadialGauge
import com.example.ui.charts.CrystalTrendGraph
import com.example.ui.components.AutovexButton
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexHudBackground
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexMetallicCard
import com.example.ui.components.AutovexMetallicNavigation
import com.example.ui.components.AutovexRaisedButton
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.opticalLiquidGlassChip
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.FuelVisualTheme
import com.example.ui.theme.LocalFuelVisualTheme
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.TextPrimary
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.toStaticAnimated
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h760dp-xhdpi")
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class IndustrialVisualCaptureTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val artifactDir: File = File("/app/applet/.aistudio").let { studioRoot ->
        if (studioRoot.exists()) {
            File(studioRoot, "artifacts/brain/6ed8319a-f6e8-4a03-9587-e8a5bf61d8e2")
        } else {
            File(System.getProperty("java.io.tmpdir"), "autovex_visual_captures")
        }
    }

    private fun captureRootToPng(fileName: String) {
        composeRule.waitForIdle()
        val decorView: View = composeRule.activity.window.decorView
        val width = decorView.width.coerceAtLeast(720)
        val height = decorView.height.coerceAtLeast(1520)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        composeRule.runOnUiThread {
            decorView.draw(canvas)
        }
        artifactDir.mkdirs()
        val outputFile = File(artifactDir, fileName)
        FileOutputStream(outputFile).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        assertTrue(
            "PNG capture must exist and be non-empty: ${outputFile.absolutePath}",
            outputFile.exists() && outputFile.length() > 10_000L
        )
    }

    @Test
    fun capture01_cockpitDashboardIndustrial3D() {
        val calStart = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 16, 8, 30, 0) }
        val calDue = Calendar.getInstance().apply { set(2027, Calendar.MAY, 9, 10, 0, 0) }

        val vehicle = Vehicle(
            id = 1L,
            brand = "Renault",
            model = "Sandero",
            year = 2011,
            plate = "EYD-0J67",
            fuelType = "Flex",
            tankCapacityLiters = 45.0,
            initialOdometer = 220_000.0,
            currentOdometer = 232_408.0
        )

        val oilPlan = MaintenancePlanEntity(
            id = 1L,
            itemKey = "ENGINE_OIL",
            name = "Troca de óleo do motor",
            criterion = MaintenanceCriterion.BOTH.id,
            intervalKm = 10_000.0,
            intervalDays = 180,
            nextDueKm = 241_019.0,
            nextDueDate = calDue.timeInMillis
        )

        val maintenanceSummary = MaintenanceCockpitSummary(
            nextMaintenance = MaintenancePlanStatusSnapshot(
                plan = oilPlan,
                criterion = MaintenanceCriterion.BOTH,
                status = MaintenanceDueStatus.UP_TO_DATE,
                kmRemaining = 8_611.0,
                daysRemaining = 164,
                triggeredReasons = emptyList()
            ),
            configuredCount = 5
        )

        val uiState = DashboardUiState(
            isLoading = false,
            vehicle = vehicle,
            automaticMeasurement = AutomaticMeasurementStatus(
                isActive = true,
                statusBadgeText = AutomaticMeasurementStatus.STATUS_ACTIVE,
                referenceStartDateMs = calStart.timeInMillis,
                referenceStartOdometer = 231_984.0,
                currentCalculableDistanceKm = 424.0,
                partialFillsCount = 1,
                accumulatedPartialLiters = 28.5,
                accumulatedPartialCost = 175.0,
                activeFuelType = "Gasolina Comum",
                guidanceMessage = AutomaticMeasurementStatus.ACTIVE_GUIDANCE_MESSAGE
            ),
            maintenanceSummary = maintenanceSummary,
            activeAlertsCount = 1
        )

        val fuelTheme = FuelVisualTheme.Gasolina.toStaticAnimated()

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalMotionEnabled provides false,
                    LocalFuelVisualTheme provides fuelTheme
                ) {
                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        containerColor = Color(0xFF06080B),
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                        bottomBar = {
                            AutovexMetallicNavigation(
                                selectedRoute = "dashboard",
                                onItemSelected = {}
                            )
                        }
                    ) { innerPadding ->
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            DashboardScreen(
                                uiState = uiState,
                                onUpdateOdometer = {},
                                onQuickFuel = { _, _, _, _, _ -> },
                                onConfirmMaintenance = { _, _, _, _, _ -> },
                                onNavigateToVehicle = {},
                                onNavigateToMaintenance = {},
                                onNavigateToBackup = {},
                                onDismissMessage = {}
                            )
                        }
                    }
                }
            }
        }

        captureRootToPng("capture_cockpit_industrial.png")

        // Rola o Cockpit para validar visualmente os botões mecânicos 3D (+ ABASTECER, ODÔMETRO,
        // MANUTENÇÃO, CONFIRMAR), painel de Manutenção Preventiva e Central Analítica
        composeRule.onNodeWithTag("dashboard_scroll_container").performScrollToIndex(1)
        captureRootToPng("capture_cockpit_buttons_industrial.png")
    }

    @Test
    fun capture02_tripCockpitKmPessoaisIndustrial3D() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 20, 14, 0, 0) }.timeInMillis
        val vehicle = Vehicle(
            id = 1L,
            brand = "Renault",
            model = "Sandero",
            year = 2011,
            plate = "EYD-0J67",
            fuelType = "Flex",
            tankCapacityLiters = 45.0,
            initialOdometer = 232_000.0,
            currentOdometer = 232_098.0,
            createdAt = now - 8_000_000L
        )
        val workTrip = TripEntryEntity(
            id = 1L,
            startTimestamp = now - 5_000_000L,
            endTimestamp = now - 4_000_000L,
            origin = "Base Central",
            destination = "Cliente Industrial",
            startOdometer = 232_000.0,
            endOdometer = 232_060.0,
            purpose = "TRABALHO",
            ratePerKm = 0.99
        )
        val personalTrips = listOf(
            TripEntryEntity(id = 2L, startTimestamp = now - 3_600_000L, endTimestamp = now - 3_400_000L, origin = "Casa", destination = "Mercado", startOdometer = 232_060.0, endOdometer = 232_066.0, purpose = "PESSOAL", ratePerKm = 0.0),
            TripEntryEntity(id = 3L, startTimestamp = now - 3_000_000L, endTimestamp = now - 2_800_000L, origin = "Mercado", destination = "Escola", startOdometer = 232_066.0, endOdometer = 232_074.0, purpose = "PESSOAL", ratePerKm = 0.0),
            TripEntryEntity(id = 4L, startTimestamp = now - 2_400_000L, endTimestamp = now - 2_200_000L, origin = "Escola", destination = "Farmácia", startOdometer = 232_074.0, endOdometer = 232_081.0, purpose = "PESSOAL", ratePerKm = 0.0),
            TripEntryEntity(id = 5L, startTimestamp = now - 1_800_000L, endTimestamp = now - 1_600_000L, origin = "Farmácia", destination = "Academia", startOdometer = 232_081.0, endOdometer = 232_090.0, purpose = "PESSOAL", ratePerKm = 0.0),
            TripEntryEntity(id = 6L, startTimestamp = now - 1_200_000L, endTimestamp = now - 1_000_000L, origin = "Academia", destination = "Casa", startOdometer = 232_090.0, endOdometer = 232_098.0, purpose = "PESSOAL", ratePerKm = 0.0)
        )
        val allTrips = listOf(workTrip) + personalTrips
        val reconciliation = MileageReconciliationEngine.reconcile(
            vehicle = vehicle,
            tripEntries = allTrips,
            fuelEntries = emptyList(),
            maintenanceEntries = emptyList()
        )
        val enriched = TripAnalyticsEngine.enrichTrips(allTrips, emptyList(), emptyList())
        val generalReport = TripAnalyticsEngine.buildGeneralReport(enriched)

        val tripUiState = TripUiState(
            selectedTab = TripModuleTab.PAINEL,
            vehicleDisplayLabel = "Renault Sandero • EYD-0J67",
            trips = allTrips,
            enrichedTrips = enriched,
            filteredTrips = enriched,
            currentVehicleOdometer = 232_098.0,
            suggestedStartOdometer = 232_098.0,
            generalReport = generalReport,
            mileageReconciliation = reconciliation,
            filteredMileageReconciliation = reconciliation,
            isLoading = false
        )

        val fuelTheme = FuelVisualTheme.Gasolina.toStaticAnimated()

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalMotionEnabled provides false,
                    LocalFuelVisualTheme provides fuelTheme
                ) {
                    TripManagementScreen(
                        uiState = tripUiState,
                        onStartTrip = { _, _, _, _, _, _, _ -> },
                        onFinishTripWithDayCheck = { _, _, _ -> },
                        onSetHomeAddress = {},
                        onMarkDayClosed = {},
                        onUnmarkDayClosed = {},
                        onSetShowDayClosedSummary = {},
                        onDeleteTrip = {},
                        onNavigateBack = {}
                    )
                }
            }
        }

        captureRootToPng("capture_trips_km_pessoais.png")
    }

    @Test
    fun capture03_smartOpeningFuelArtworkIndustrial3D() {
        val calStart = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 16, 8, 30, 0) }
        val openingState = SmartOpeningUiState(
            isLoading = false,
            telemetry = SmartOpeningTelemetry(
                vehicleDisplayName = "Renault Sandero (2011)",
                cycleStatus = OpeningCycleStatus.ACTIVE,
                isMeasurementActive = true,
                statusLabel = SmartOpeningTelemetry.STATUS_MEASURING,
                activeFuelType = "Gasolina Comum",
                visualTheme = OpeningFuelVisualTheme.GASOLINA,
                cycleStartDateMs = calStart.timeInMillis,
                cycleStartOdometerKm = 231_984.0,
                accumulatedLiters = 41.2,
                partialFillsCount = 1,
                currentOdometerKm = 232_408.0,
                estimateState = OpeningEstimateState.Available(
                    historicalAvgKmPerLiter = 13.0,
                    pureCyclesCount = 6,
                    accumulatedLiters = 41.2,
                    currentOdometerKm = 232_408.0,
                    estimatedRemainingDistanceKm = 112.0,
                    estimatedFinalOdometerKm = 232_520.0
                )
            ),
            currentVehicleOdometer = 232_408.0
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalMotionEnabled provides false
                ) {
                    SmartOpeningScreen(
                        uiState = openingState,
                        onEnterCockpit = {}
                    )
                }
            }
        }

        captureRootToPng("capture_opening_industrial.png")
    }

    @Test
    fun capture04_buttonsAllStatesShowcase() {
        val fuelTheme = FuelVisualTheme.Gasolina.toStaticAnimated()

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalMotionEnabled provides false,
                    LocalFuelVisualTheme provides fuelTheme
                ) {
                    AutovexHudBackground(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            AutovexMetallicCard(
                                modifier = Modifier.fillMaxWidth(),
                                glowAccent = fuelTheme.primary
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(
                                        text = "1. NORMAL (ALTO-RELEVO 5 CAMADAS)",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TextSecondary,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AutovexIndustrialButton(
                                            text = "+ ABASTECER",
                                            icon = Icons.Filled.LocalGasStation,
                                            type = IndustrialButtonType.ORANGE_PRIMARY,
                                            accentColor = fuelTheme.primary,
                                            onClick = {},
                                            height = 46.dp,
                                            modifier = Modifier.weight(1.1f),
                                            testTag = "btn_showcase_normal_primary"
                                        )
                                        AutovexIndustrialButton(
                                            text = "ODÔMETRO",
                                            type = IndustrialButtonType.STEEL_SECONDARY,
                                            accentColor = fuelTheme.primary,
                                            onClick = {},
                                            height = 46.dp,
                                            modifier = Modifier.weight(0.9f),
                                            testTag = "btn_showcase_normal_secondary"
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AutovexGlassIconButton(
                                            icon = Icons.AutoMirrored.Filled.ArrowBack,
                                            contentDescription = "Voltar",
                                            accentColor = fuelTheme.primary,
                                            onClick = {},
                                            testTag = "btn_showcase_icon_back"
                                        )
                                        AutovexGlassIconButton(
                                            icon = Icons.Filled.Home,
                                            contentDescription = "Início",
                                            accentColor = fuelTheme.primary,
                                            onClick = {},
                                            testTag = "btn_showcase_icon_home"
                                        )
                                        AutovexGlassActionButton(
                                            text = "BACKUP SAF",
                                            icon = Icons.Filled.Storage,
                                            accentColor = fuelTheme.primary,
                                            onClick = {},
                                            modifier = Modifier.weight(1f),
                                            testTag = "btn_showcase_action_normal"
                                        )
                                    }
                                }
                            }

                            AutovexMetallicCard(
                                modifier = Modifier.fillMaxWidth(),
                                glowAccent = fuelTheme.primary
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(
                                        text = "2. PRESSIONADO (AFUNDAMENTO VERTICAL REAL)",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TextSecondary,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AutovexIndustrialButton(
                                            text = "CONFIRMAR",
                                            icon = Icons.Filled.CheckCircle,
                                            type = IndustrialButtonType.ORANGE_PRIMARY,
                                            accentColor = fuelTheme.primary,
                                            onClick = {},
                                            height = 46.dp,
                                            modifier = Modifier.weight(1f),
                                            testTag = "btn_showcase_pressed_primary"
                                        )
                                        AutovexIndustrialButton(
                                            text = "MANUTENÇÃO",
                                            icon = Icons.Filled.Build,
                                            type = IndustrialButtonType.STEEL_SECONDARY,
                                            accentColor = fuelTheme.primary,
                                            onClick = {},
                                            height = 46.dp,
                                            modifier = Modifier.weight(1f),
                                            testTag = "btn_showcase_pressed_secondary"
                                        )
                                    }
                                }
                            }

                            AutovexMetallicCard(
                                modifier = Modifier.fillMaxWidth(),
                                glowAccent = fuelTheme.primary
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(
                                        text = "3. ATIVO (LED INTEGRADO) & ATALHO",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TextSecondary,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .opticalLiquidGlassChip(
                                                    isSelected = true,
                                                    accentColor = fuelTheme.primary
                                                )
                                                .testTag("chip_showcase_active"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "PAINEL",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 11.5.sp
                                                )
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(46.dp)
                                                .opticalLiquidGlassChip(
                                                    isSelected = false,
                                                    accentColor = fuelTheme.primary
                                                )
                                                .testTag("chip_showcase_inactive"),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = "DESLOCAMENTOS",
                                                style = MaterialTheme.typography.labelLarge.copy(
                                                    color = TextSecondary,
                                                    fontWeight = FontWeight.SemiBold,
                                                    fontSize = 11.sp
                                                )
                                            )
                                        }
                                    }
                                    AutovexRaisedButton(
                                        onClick = {},
                                        isSelected = true,
                                        accentColor = fuelTheme.primary,
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                                        modifier = Modifier.fillMaxWidth(),
                                        testTag = "tile_showcase_active"
                                    ) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Filled.TrendingUp,
                                                contentDescription = null,
                                                tint = fuelTheme.highlight,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Spacer(modifier = Modifier.width(8.dp))
                                            Text(
                                                text = "DESEMPENHO • ATALHO ATIVO",
                                                style = MaterialTheme.typography.labelMedium.copy(
                                                    color = TextPrimary,
                                                    fontWeight = FontWeight.Bold
                                                )
                                            )
                                        }
                                    }
                                }
                            }

                            AutovexMetallicCard(
                                modifier = Modifier.fillMaxWidth(),
                                glowAccent = fuelTheme.primary
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                                    Text(
                                        text = "4. DESABILITADO (LED DESLIGADO & LEGÍVEL)",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = TextSecondary,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp
                                        )
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        AutovexIndustrialButton(
                                            text = "SALVAR",
                                            icon = Icons.Filled.CheckCircle,
                                            type = IndustrialButtonType.ORANGE_PRIMARY,
                                            accentColor = fuelTheme.primary,
                                            enabled = false,
                                            onClick = {},
                                            height = 44.dp,
                                            modifier = Modifier.weight(1f),
                                            testTag = "btn_showcase_disabled_primary"
                                        )
                                        AutovexIndustrialButton(
                                            text = "EXPORTAR",
                                            icon = Icons.Filled.Storage,
                                            type = IndustrialButtonType.STEEL_SECONDARY,
                                            accentColor = fuelTheme.primary,
                                            enabled = false,
                                            onClick = {},
                                            height = 44.dp,
                                            modifier = Modifier.weight(1f),
                                            testTag = "btn_showcase_disabled_secondary"
                                        )
                                    }
                                    AutovexButton(
                                        text = "Ação Secundária Completa",
                                        icon = Icons.Filled.Build,
                                        isPrimary = false,
                                        enabled = false,
                                        accentColor = fuelTheme.primary,
                                        onClick = {},
                                        testTag = "btn_showcase_disabled_full"
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Mantém os dois botões da seção PRESSIONADO acionados simultaneamente via multitouch no root
        val primaryCenter = composeRule.onNodeWithTag("btn_showcase_pressed_primary")
            .fetchSemanticsNode().boundsInRoot.center
        val secondaryCenter = composeRule.onNodeWithTag("btn_showcase_pressed_secondary")
            .fetchSemanticsNode().boundsInRoot.center
        composeRule.onRoot().performTouchInput {
            down(pointerId = 0, position = primaryCenter)
            down(pointerId = 1, position = secondaryCenter)
        }
        captureRootToPng("capture_buttons_states_industrial.png")
    }

    @Test
    fun capture05_premiumSportChartsShowcase() {
        val fuelTheme = FuelVisualTheme.Gasolina.toStaticAnimated()

        val consumptionPoints = listOf(
            ChartDataPoint(timestamp = 1L, label = "02/10", value = 11.4, secondaryLabel = "Ciclo #1 • Gasolina"),
            ChartDataPoint(timestamp = 2L, label = "14/10", value = 12.1, secondaryLabel = "Ciclo #2 • Gasolina"),
            ChartDataPoint(timestamp = 3L, label = "27/10", value = 11.8, secondaryLabel = "Ciclo #3 • Gasolina"),
            ChartDataPoint(timestamp = 4L, label = "08/11", value = 12.9, secondaryLabel = "Ciclo #4 • Gasolina"),
            ChartDataPoint(timestamp = 5L, label = "19/11", value = 13.4, secondaryLabel = "Ciclo #5 • Gasolina"),
            ChartDataPoint(timestamp = 6L, label = "26/11", value = 13.8, secondaryLabel = "Ciclo #6 • Gasolina")
        )
        val spendPoints = listOf(
            ChartDataPoint(timestamp = 1L, label = "Jul", value = 410.0, secondaryLabel = "Combustível"),
            ChartDataPoint(timestamp = 2L, label = "Ago", value = 520.0, secondaryLabel = "Combustível"),
            ChartDataPoint(timestamp = 3L, label = "Set", value = 465.0, secondaryLabel = "Combustível"),
            ChartDataPoint(timestamp = 4L, label = "Out", value = 610.0, secondaryLabel = "Combustível"),
            ChartDataPoint(timestamp = 5L, label = "Nov", value = 548.0, secondaryLabel = "Combustível")
        )
        val stackedCols = listOf(
            CinematicStackedColumn(
                label = "Ago",
                segments = listOf(340.0 to FuelVisualTheme.Gasolina.primary, 160.0 to Color(0xFFD8E4F2)),
                lineOverlayValue = 500.0
            ),
            CinematicStackedColumn(
                label = "Set",
                segments = listOf(410.0 to FuelVisualTheme.Gasolina.primary, 90.0 to Color(0xFFD8E4F2)),
                lineOverlayValue = 1000.0
            ),
            CinematicStackedColumn(
                label = "Out",
                segments = listOf(380.0 to FuelVisualTheme.Gasolina.primary, 220.0 to Color(0xFFD8E4F2)),
                lineOverlayValue = 1600.0
            ),
            CinematicStackedColumn(
                label = "Nov",
                segments = listOf(450.0 to FuelVisualTheme.Gasolina.primary, 130.0 to Color(0xFFD8E4F2)),
                lineOverlayValue = 2180.0
            )
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalMotionEnabled provides false,
                    LocalFuelVisualTheme provides fuelTheme
                ) {
                    AutovexHudBackground(modifier = Modifier.fillMaxSize()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            LineChartPanel(
                                title = "CONSUMO POR CICLO REAL",
                                subtitle = "Evolução medida em tanques cheios consecutivos",
                                icon = Icons.Filled.TrendingUp,
                                accentColor = FuelVisualTheme.Gasolina.primary,
                                points = consumptionPoints,
                                valueFormatter = { "${com.example.core.util.Formatters.formatNumber(it, 1)} km/L" },
                                legendText = "Consumo real (km/L)",
                                emptyMessage = "Sem dados",
                                testTag = "showcase_line_panel"
                            )

                            BarSeriesChartPanel(
                                title = "GASTO MENSAL COMBUSTÍVEL",
                                subtitle = "Consolidado real dos abastecimentos",
                                icon = Icons.Filled.LocalGasStation,
                                accentColor = FuelVisualTheme.Etanol.primary,
                                points = spendPoints,
                                valueFormatter = { com.example.core.util.Formatters.formatCurrency(it) },
                                legendText = "Total pago no mês",
                                emptyMessage = "Sem dados",
                                testTag = "showcase_bar_panel"
                            )

                            AutovexMetallicCard(
                                modifier = Modifier.fillMaxWidth(),
                                glowAccent = fuelTheme.primary
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text(
                                        text = "INSTRUMENTOS • DONUT, GAUGE & TENDÊNCIA",
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            color = Color(0xFFC4D0DD),
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.7.sp
                                        )
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceEvenly,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        AutovexCinematicDonutChart(
                                            segments = listOf(
                                                CinematicDonutSegment("fuel", "Combustível", 680.0, FuelVisualTheme.Gasolina.primary),
                                                CinematicDonutSegment("maint", "Manutenção", 240.0, Color(0xFFDCE8F8)),
                                                CinematicDonutSegment("toll", "Pedágios", 120.0, FuelVisualTheme.Gnv.primary)
                                            ),
                                            size = 102.dp,
                                            strokeWidth = 15.dp,
                                            centerContent = {
                                                Text(
                                                    text = "100%",
                                                    style = MaterialTheme.typography.labelMedium.copy(
                                                        color = Color.White,
                                                        fontWeight = FontWeight.Black
                                                    )
                                                )
                                            }
                                        )
                                        CrystalRadialGauge(
                                            fraction = 0.78f,
                                            displayValue = "78%",
                                            label = "EFICIÊNCIA",
                                            subtitle = "Base real",
                                            style = CrystalGaugeStyle.SEMICIRCULAR,
                                            accentColor = FuelVisualTheme.Diesel.primary,
                                            size = 112.dp
                                        )
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        CrystalTrendGraph(
                                            values = listOf(11.2, 11.9, 11.6, 12.5, 13.1, 13.6),
                                            accentColor = FuelVisualTheme.Gnv.primary,
                                            height = 56.dp,
                                            modifier = Modifier.weight(1f)
                                        )
                                        AutovexCinematicStackedAndLineChart(
                                            columns = stackedCols,
                                            lineColor = FuelVisualTheme.Etanol.primary,
                                            height = 56.dp,
                                            interactiveTooltip = false,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        captureRootToPng("capture_charts_sport_refined.png")
    }

    @Test
    fun capture06_batchReimbursementsAnd3DIcons() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 24, 15, 30, 0) }.timeInMillis
        val fuelTheme = FuelVisualTheme.Gasolina.toStaticAnimated()

        val rev1 = RevenueEntryEntity(
            id = 1L,
            category = "KM_REIMBURSEMENT",
            description = "Reembolso KM: Base Central ➔ Cliente Industrial (60.0 km)",
            totalAmount = 148.50,
            receivedAmount = 48.50,
            referenceDate = now - 86_400_000L,
            status = "PARCIALMENTE_RECEBIDA",
            tripId = 1L
        )
        val rev2 = RevenueEntryEntity(
            id = 2L,
            category = "TOLL_REIMBURSEMENT",
            description = "Reembolso Pedágios: Rod. Anhanguera / Praça Itupeva (2 passagens)",
            totalAmount = 32.40,
            receivedAmount = 0.0,
            referenceDate = now - 86_400_000L,
            status = "PENDENTE",
            tripId = 1L
        )
        val rev3 = RevenueEntryEntity(
            id = 3L,
            category = "KM_REIMBURSEMENT",
            description = "Reembolso KM: Campinas ➔ Sorocaba (94.2 km)",
            totalAmount = 94.20,
            receivedAmount = 94.20,
            referenceDate = now - 172_800_000L,
            status = "RECEBIDA",
            tripId = 2L
        )
        val pay3 = RevenuePaymentEntity(
            id = 10L,
            revenueId = 3L,
            amount = 94.20,
            paymentDate = now - 86_400_000L,
            notes = "Depósito empresa"
        )
        val allRevs = listOf(rev1, rev2, rev3)
        // Estado comparativo:
        // rev1 = pendente (parcial), NÃO selecionado
        // rev2 = pendente, SELECIONADO
        // rev3 = pago (RECEBIDA) + histórico com botão excluir compacto
        val uiState = TripUiState(
            selectedTab = TripModuleTab.REEMBOLSOS,
            tripRevenues = allRevs,
            allPayments = listOf(pay3),
            reimbursementSummary = TripAnalyticsEngine.buildReimbursementSummary(allRevs),
            eligibleBatchReimbursementIds = setOf(1L, 2L),
            selectedReimbursementIds = setOf(2L),
            selectedReimbursementsTotalAmount = 32.40,
            isLoading = false
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalMotionEnabled provides false,
                    LocalFuelVisualTheme provides fuelTheme
                ) {
                    AutovexHudBackground(modifier = Modifier.fillMaxSize()) {
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("capture_trip_reimb_scroll"),
                            contentPadding = PaddingValues(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            item {
                                TripReimbursementsSection(
                                    uiState = uiState,
                                    onRecordPayment = { _, _, _ -> },
                                    onDeletePayment = {},
                                    onAssignAmbiguousToll = { _, _ -> },
                                    onSyncTollsRetroactively = {}
                                )
                            }
                        }
                    }
                }
            }
        }

        captureRootToPng("capture_batch_reimbursements_3d_icons.png")
        composeRule.onNodeWithTag("capture_trip_reimb_scroll").performTouchInput {
            swipeUp(startY = bottom * 0.85f, endY = top + 40f, durationMillis = 300)
        }
        captureRootToPng("capture_batch_reimbursements_paid_history.png")
    }

    @Test
    fun capture07_revenueCardsProportionsComparison() {
        val now = Calendar.getInstance().apply { set(2026, Calendar.NOVEMBER, 24, 15, 30, 0) }.timeInMillis
        val fuelTheme = FuelVisualTheme.Gasolina.toStaticAnimated()

        val revPendingUnselected = RevenueEntryEntity(
            id = 101L,
            category = "KM_REIMBURSEMENT",
            description = "Reembolso KM: Base Central ➔ Cliente Industrial Norte (60.0 km)",
            totalAmount = 148.50,
            receivedAmount = 48.50,
            referenceDate = now - 86_400_000L,
            status = "PARCIALMENTE_RECEBIDA",
            tripId = 1L
        )
        val revPendingSelected = RevenueEntryEntity(
            id = 102L,
            category = "TOLL_REIMBURSEMENT",
            description = "Reembolso Pedágios: Rod. Anhanguera / Praça Itupeva (2 passagens)",
            totalAmount = 32.40,
            receivedAmount = 0.0,
            referenceDate = now - 86_400_000L,
            status = "PENDENTE",
            tripId = 1L
        )
        val revPaid = RevenueEntryEntity(
            id = 103L,
            category = "KM_REIMBURSEMENT",
            description = "Reembolso KM: Campinas ➔ Sorocaba (Visita Técnica)",
            totalAmount = 94.20,
            receivedAmount = 94.20,
            referenceDate = now - 172_800_000L,
            status = "RECEBIDA",
            tripId = 2L
        )

        val state = RevenueUiState(
            revenues = listOf(revPendingUnselected, revPendingSelected, revPaid),
            kmReimbursementTotal = 242.70,
            tollReimbursementTotal = 32.40,
            totalReceived = 142.70,
            totalReceivable = 132.40,
            receivedCount = 1,
            pendingCount = 2,
            eligibleBatchReimbursementIds = setOf(101L, 102L),
            selectedReimbursementIds = setOf(102L),
            selectedReimbursementsTotalAmount = 32.40,
            isLoading = false
        )

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(
                    LocalMotionEnabled provides false,
                    LocalFuelVisualTheme provides fuelTheme
                ) {
                    RevenueScreen(
                        uiState = state,
                        onSaveManualRevenue = { _, _, _, _, _, _, _ -> },
                        onRecordPayment = { _, _, _, _ -> },
                        onDeleteRevenue = {},
                        onNavigateBack = {}
                    )
                }
            }
        }

        captureRootToPng("capture_revenue_summary_no_icons.png")
        composeRule.onNodeWithTag("revenue_screen_scroll").performScrollToIndex(2)
        captureRootToPng("capture_revenue_cards_proportions.png")
    }
}
