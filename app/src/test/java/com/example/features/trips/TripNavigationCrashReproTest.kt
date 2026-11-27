package com.example.features.trips

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import com.example.MainActivity
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Teste direcionado de reprodução e verificação da abertura do módulo
 * "MÓDULO VIAGENS & DESLOCAMENTOS" a partir da MainActivity / AutovexNavHost reais,
 * incluindo navegação entre todas as 5 abas internas (PAINEL, DESLOCAMENTOS,
 * RELATÓRIOS, REEMBOLSOS, GRÁFICOS).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w360dp-h760dp-xhdpi")
class TripNavigationCrashReproTest {

    @get:Rule
    val composeRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun openingTripsModuleFromCockpit_andSwitchingAllSubTabs_doesNotCrash() {
        // 1. Aguardar SmartOpeningScreen e entrar no Cockpit
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag("btn_enter_cockpit").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("btn_enter_cockpit").performClick()

        // 2. Aguardar DashboardScreen carregar
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag("dashboard_scroll_container").fetchSemanticsNodes().isNotEmpty()
        }

        // 3. Rolar até o botão "MÓDULO VIAGENS & DESLOCAMENTOS" e clicar
        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag("btn_shortcut_trips"))
        composeRule.onNodeWithTag("btn_shortcut_trips").performClick()

        // 4. Confirmar abertura real da tela TripManagementScreen sem crash
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag("trip_management_screen").fetchSemanticsNodes().isNotEmpty()
        }
        composeRule.onNodeWithTag("trip_management_screen").assertIsDisplayed()

        // Aguardar carregamento do TripViewModel finalizar (barra de abas visível)
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag("trip_module_tabs_bar").fetchSemanticsNodes().isNotEmpty()
        }

        // 5. Percorrer todas as 5 abas do módulo para garantir ausência de crash secundário
        TripModuleTab.entries.forEach { tab ->
            composeRule.onNodeWithTag(tab.testTag).performClick()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("trip_management_screen").assertIsDisplayed()
        }
    }
}
