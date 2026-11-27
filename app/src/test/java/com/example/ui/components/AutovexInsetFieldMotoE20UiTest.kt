package com.example.ui.components

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import com.example.domain.model.AutomaticMeasurementStatus
import com.example.domain.model.Vehicle
import com.example.features.dashboard.DashboardScreen
import com.example.features.dashboard.DashboardUiState
import com.example.ui.theme.AutovexTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Validação em layout equivalente ao Moto E20 (Android 11 / API 30, 720x1600 @ 280dpi -> density = 1.75)
 * e também em tela ampla (tablet), garantindo que AutovexInsetField e o Cockpit abrem sem crash.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "w411dp-h914dp-280dpi")
class AutovexInsetFieldMotoE20UiTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun motoE20Android11_compactAndNormalInsetFields_renderWithoutCrashAndPreserveInput() {
        var enteredValue = ""
        composeRule.setContent {
            AutovexTheme {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    // Altura de ~14.86dp em 280dpi (density=1.75) => 26px (h * 0.28 = 7.28 < 5.dp = 8.75)
                    AutovexInsetField(
                        modifier = Modifier
                            .width(120.dp)
                            .height(15.dp),
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 1.dp),
                        hasAccentSeam = true,
                        testTag = "inset_moto_e20_26px"
                    ) {
                        Text("Compact")
                    }

                    // Largura reduzida
                    AutovexInsetField(
                        modifier = Modifier
                            .width(12.dp)
                            .height(48.dp),
                        contentPadding = PaddingValues(0.dp),
                        testTag = "inset_narrow_width"
                    ) {}

                    // Dimensão degenerada / insuficiente
                    AutovexInsetField(
                        modifier = Modifier
                            .width(2.dp)
                            .height(2.dp),
                        contentPadding = PaddingValues(0.dp),
                        testTag = "inset_tiny"
                    ) {}

                    // Campo de formulário padrão preservando entrada de dados
                    AutovexInsetFormTextField(
                        value = enteredValue,
                        onValueChange = { enteredValue = it },
                        label = "Odômetro",
                        placeholder = "Informe o KM",
                        testTag = "inset_form_odometer"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("inset_moto_e20_26px").assertIsDisplayed()
        composeRule.onNodeWithTag("inset_narrow_width").assertIsDisplayed()
        composeRule.onNodeWithTag("inset_form_odometer").performTextInput("85400")
        composeRule.waitForIdle()
        assertEquals("85400", enteredValue)
    }

    @Test
    fun motoE20Android11_cockpitDashboardScreen_opensWithoutCrash() {
        val sampleState = DashboardUiState(
            vehicle = Vehicle(
                id = 1L,
                brand = "Motorola Test",
                model = "Pulse 1.0",
                year = 2024,
                plate = "ABC1D23",
                fuelType = "Flex",
                tankCapacityLiters = 47.0,
                initialOdometer = 80_000.0,
                currentOdometer = 85_000.0
            ),
            automaticMeasurement = AutomaticMeasurementStatus(
                isActive = true,
                activeFuelType = "Etanol",
                referenceStartOdometer = 84_500.0,
                accumulatedPartialLiters = 20.0,
                partialFillsCount = 1
            ),
            totalAccumulatedSpent = 735.0,
            isLoading = false
        )

        composeRule.setContent {
            AutovexTheme {
                DashboardScreen(
                    uiState = sampleState,
                    onUpdateOdometer = {},
                    onQuickFuel = { _, _, _, _, _ -> },
                    onConfirmMaintenance = { _, _, _, _, _ -> },
                    onNavigateToVehicle = {},
                    onNavigateToMaintenance = {},
                    onNavigateToBackup = {},
                    onNavigateToFinancial = {},
                    onNavigateToPerformance = {},
                    onNavigateToIntelligence = {},
                    onNavigateToAlerts = {},
                    onNavigateToTolls = {},
                    onNavigateToSmartTimeline = {},
                    onNavigateToGeneralReport = {},
                    onNavigateToTrips = {},
                    onNavigateToRevenues = {},
                    onSelectIntelligenceComparisonMode = {},
                    onSelectIntelligenceFuelScope = {},
                    onDismissMessage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dashboard_scroll_container").assertIsDisplayed()
    }

    @Test
    @Config(sdk = [34], application = Application::class, qualifiers = "w840dp-h1280dp-xhdpi")
    fun largeScreen_insetFieldsRenderCleanlyWithoutRegression() {
        composeRule.setContent {
            AutovexTheme {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    AutovexInsetField(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(64.dp),
                        hasAccentSeam = true,
                        testTag = "inset_large_screen"
                    ) {
                        Text("85.160 km")
                    }
                    AutovexInsetSearchField(
                        value = "Etanol",
                        onValueChange = {},
                        placeholder = "Buscar",
                        testTag = "inset_large_search"
                    )
                }
            }
        }

        composeRule.onNodeWithTag("inset_large_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("inset_large_search").assertIsDisplayed()
    }
}
