package com.example.ui

import android.app.Application
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.Vehicle
import com.example.features.maintenance.DateSelectorRow
import com.example.features.trips.ActiveTripTelemetryCard
import com.example.ui.components.AutovexCompactCardIconAction
import com.example.ui.components.AutovexGlassActionButton
import com.example.ui.components.AutovexGlassIconButton
import com.example.ui.components.AutovexIndustrialButton
import com.example.ui.components.AutovexMachinedCheckbox
import com.example.ui.components.AutovexMetallicNavigation
import com.example.ui.components.AutovexNavItem
import com.example.ui.components.AutovexVehicleHero
import com.example.ui.components.IndustrialButtonType
import com.example.ui.components.SanderoNineBarFuelGauge
import com.example.ui.theme.AutovexNumericTypography
import com.example.ui.theme.AutovexTheme
import com.example.ui.theme.InterFontFamily
import com.example.ui.theme.LocalMotionEnabled
import com.example.ui.theme.OrbitronFontFamily
import com.example.ui.theme.OxaniumFontFamily
import com.example.ui.theme.RajdhaniFontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowAlertDialog
import java.util.Calendar

/**
 * Testes da FASE 1 (Fundação Tipográfica, Tokens e Acessibilidade) em tela compacta 360dp:
 * - P0-01: Tipografia global Inter em body/label, preservação de Oxanium/Rajdhani/Orbitron tabular e nav bar.
 * - P0-02: Legibilidade em 360dp (AutovexVehicleHero e grade 2x2 de ActiveTripTelemetryCard sem sobreposição).
 * - P0-03: Alvos de toque >= 48x48dp sem sobreposição em controles interativos principais e medidor 0/9.
 * - P0-04: Substituição do android.app.DatePickerDialog nativo pelo AutovexDatePickerDialog em Manutenção.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [30], application = Application::class, qualifiers = "w360dp-h800dp-280dpi")
class Phase1TypographyTouchAndCalendarTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun p001_globalTypographyAndMetallicNavigation_renderCleanlyAt360dp() {
        var bodyLargeFamily: FontFamily? = null
        var bodyMediumFamily: FontFamily? = null
        var bodySmallFamily: FontFamily? = null
        var labelMediumFamily: FontFamily? = null
        var labelSmallFamily: FontFamily? = null
        var displayFamily: FontFamily? = null
        var titleFamily: FontFamily? = null
        var selectedRoute by mutableStateOf("dashboard")

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    bodyLargeFamily = MaterialTheme.typography.bodyLarge.fontFamily
                    bodyMediumFamily = MaterialTheme.typography.bodyMedium.fontFamily
                    bodySmallFamily = MaterialTheme.typography.bodySmall.fontFamily
                    labelMediumFamily = MaterialTheme.typography.labelMedium.fontFamily
                    labelSmallFamily = MaterialTheme.typography.labelSmall.fontFamily
                    displayFamily = MaterialTheme.typography.displayMedium.fontFamily
                    titleFamily = MaterialTheme.typography.titleMedium.fontFamily

                    AutovexMetallicNavigation(
                        selectedRoute = selectedRoute,
                        onItemSelected = { selectedRoute = it.route }
                    )
                }
            }
        }

        composeRule.waitForIdle()

        assertEquals(InterFontFamily, bodyLargeFamily)
        assertEquals(InterFontFamily, bodyMediumFamily)
        assertEquals(InterFontFamily, bodySmallFamily)
        assertEquals(InterFontFamily, labelMediumFamily)
        assertEquals(InterFontFamily, labelSmallFamily)
        assertEquals(OxaniumFontFamily, displayFamily)
        assertEquals(RajdhaniFontFamily, titleFamily)
        assertEquals(OrbitronFontFamily, AutovexNumericTypography.tabularAmount.fontFamily)
        assertEquals("tnum", AutovexNumericTypography.tabularAmount.fontFeatureSettings)

        AutovexNavItem.entries.forEach { item ->
            composeRule.onNodeWithText(item.title).assertIsDisplayed()
        }
    }

    @Test
    fun p003_touchTargetsMeet48dpMinimumWithoutOverlapAt360dp() {
        var iconClicks = 0
        var actionClicks = 0
        var industrialClicks = 0
        var checkboxClicks = 0
        var compactClicks = 0
        var selectedBars by mutableIntStateOf(5)

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            AutovexGlassIconButton(
                                icon = Icons.Filled.Edit,
                                contentDescription = "Editar",
                                onClick = { iconClicks++ },
                                size = 38.dp,
                                testTag = "p1_glass_icon_btn"
                            )
                            AutovexMachinedCheckbox(
                                checked = false,
                                onCheckedChange = { checkboxClicks++ },
                                accentColor = Color(0xFF00E5FF),
                                contentDescriptionText = "Selecionar item",
                                touchWidth = 22.dp,
                                touchHeight = 34.dp,
                                testTag = "p1_machined_checkbox"
                            )
                            AutovexCompactCardIconAction(
                                icon = Icons.Filled.Delete,
                                contentDescriptionText = "Excluir item",
                                onClick = { compactClicks++ },
                                touchWidth = 30.dp,
                                touchHeight = 32.dp,
                                testTag = "p1_compact_icon_action"
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            AutovexGlassActionButton(
                                text = "FECHAR",
                                onClick = { actionClicks++ },
                                minHeight = 34.dp,
                                testTag = "p1_glass_action_btn"
                            )
                            AutovexIndustrialButton(
                                text = "CONFIRMAR",
                                onClick = { industrialClicks++ },
                                type = IndustrialButtonType.ORANGE_PRIMARY,
                                height = 38.dp,
                                testTag = "p1_industrial_btn"
                            )
                        }

                        SanderoNineBarFuelGauge(
                            selectedBars = selectedBars,
                            fuelAccentColor = Color(0xFF00E5FF),
                            fuelHighlightColor = Color(0xFF80F2FF),
                            onSelectBars = { selectedBars = it }
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()

        val tagsToVerify = listOf(
            "p1_glass_icon_btn",
            "p1_machined_checkbox",
            "p1_compact_icon_action",
            "p1_glass_action_btn",
            "p1_industrial_btn",
            "gauge_bar_0"
        )

        val boundsByTag = tagsToVerify.associateWith { tag ->
            composeRule.onNodeWithTag(tag).assertIsDisplayed().getUnclippedBoundsInRoot()
        }

        boundsByTag.forEach { (tag, bounds) ->
            val width = bounds.right - bounds.left
            val height = bounds.bottom - bounds.top
            assertTrue("Largura de $tag deve ser >= 48dp (atual: $width)", width >= 47.5.dp)
            assertTrue("Altura de $tag deve ser >= 48dp (atual: $height)", height >= 47.5.dp)
        }

        val iconBounds = boundsByTag.getValue("p1_glass_icon_btn")
        val checkboxBounds = boundsByTag.getValue("p1_machined_checkbox")
        val compactBounds = boundsByTag.getValue("p1_compact_icon_action")
        assertTrue(
            "Sobreposição entre GlassIconButton e MachinedCheckbox",
            iconBounds.right <= checkboxBounds.left + 0.5.dp
        )
        assertTrue(
            "Sobreposição entre MachinedCheckbox e CompactCardIconAction",
            checkboxBounds.right <= compactBounds.left + 0.5.dp
        )

        composeRule.onNodeWithTag("p1_glass_icon_btn").performClick()
        composeRule.onNodeWithTag("p1_machined_checkbox").performClick()
        composeRule.onNodeWithTag("p1_compact_icon_action").performClick()
        composeRule.onNodeWithTag("p1_glass_action_btn").performClick()
        composeRule.onNodeWithTag("p1_industrial_btn").performClick()
        composeRule.onNodeWithTag("gauge_bar_0").performClick()
        composeRule.waitForIdle()

        assertEquals(1, iconClicks)
        assertEquals(1, checkboxClicks)
        assertEquals(1, compactClicks)
        assertEquals(1, actionClicks)
        assertEquals(1, industrialClicks)
        assertEquals(0, selectedBars)
    }

    @Test
    fun p002_vehicleHeroAndActiveTripTelemetry2x2Grid_displayWithoutOverlapAt360dp() {
        val sampleVehicle = Vehicle(
            id = 1L,
            brand = "Renault",
            model = "Sandero",
            year = 2022,
            plate = "ABC1D23",
            currentOdometer = 48_520.0
        )
        val activeTrip = TripEntryEntity(
            id = 10L,
            origin = "Centro",
            destination = "Aeroporto Internacional",
            startOdometer = 48_500.0,
            startTimestamp = System.currentTimeMillis() - 35 * 60_000L
        )
        var finishClicks = 0

        composeRule.setContent {
            AutovexTheme {
                CompositionLocalProvider(LocalMotionEnabled provides false) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AutovexVehicleHero(
                            vehicle = sampleVehicle,
                            onVehicleClick = {}
                        )
                        ActiveTripTelemetryCard(
                            activeTrip = activeTrip,
                            currentOdometer = 48_520.0,
                            onFinishClick = { finishClicks++ },
                            isAnimationEnabled = false
                        )
                    }
                }
            }
        }

        composeRule.waitForIdle()

        val distBounds = composeRule.onNodeWithTag("metric_telemetry_distance")
            .performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val timeBounds = composeRule.onNodeWithTag("metric_telemetry_time")
            .assertIsDisplayed().getUnclippedBoundsInRoot()
        val speedBounds = composeRule.onNodeWithTag("metric_telemetry_speed")
            .performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val elevBounds = composeRule.onNodeWithTag("metric_telemetry_elevation")
            .assertIsDisplayed().getUnclippedBoundsInRoot()

        assertTrue("Distância e tempo não podem se sobrepor", distBounds.right <= timeBounds.left + 0.5.dp)
        assertTrue("Velocidade e desnível não podem se sobrepor", speedBounds.right <= elevBounds.left + 0.5.dp)
        assertTrue("Segunda linha deve ficar abaixo da primeira", distBounds.bottom <= speedBounds.top + 0.5.dp)

        val finishBtnBounds = composeRule.onNodeWithTag("btn_finish_active_trip_telemetry")
            .performScrollTo().assertIsDisplayed().getUnclippedBoundsInRoot()
        val finishBtnHeight = finishBtnBounds.bottom - finishBtnBounds.top
        assertTrue(
            "Botão finalizar deslocamento deve ter altura >= 48dp (atual: $finishBtnHeight)",
            finishBtnHeight >= 47.5.dp
        )

        composeRule.onNodeWithTag("btn_finish_active_trip_telemetry").performClick()
        assertEquals(1, finishClicks)
    }

    @Test
    @Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-280dpi")
    fun p004_maintenanceDateSelectorRow_usesAutovexDatePickerDialogInsteadOfNativePicker() {
        var selectedDateMs by mutableStateOf<Long?>(null)

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp)
                ) {
                    DateSelectorRow(
                        label = "Última Manutenção (Opcional)",
                        dateMillis = selectedDateMs,
                        onDateSelected = { selectedDateMs = it },
                        onClear = { selectedDateMs = null }
                    )
                }
            }
        }

        composeRule.waitForIdle()

        // Verifica que o seletor de data está visível e abre o AutovexDatePickerDialog ao clicar
        composeRule.onNodeWithText("Não selecionada").assertIsDisplayed().performClick()
        composeRule.waitForIdle()

        // Garante que o diálogo aberto é Compose (DialogWrapper) e NÃO android.app.DatePickerDialog nativo
        assertFalse(
            "android.app.DatePickerDialog nativo não deve ser aberto",
            ShadowAlertDialog.getLatestDialog() is android.app.DatePickerDialog
        )

        // Garante que o AutovexDatePickerDialog Compose abriu com seus botões padrão
        composeRule.onNodeWithText("CONFIRMAR").assertIsDisplayed()
        composeRule.onNodeWithText("CANCELAR").assertIsDisplayed()

        // Confirma seleção e valida callback em milissegundos normalizado às 12:00:00.000
        composeRule.onNodeWithText("CONFIRMAR").performClick()
        composeRule.waitForIdle()

        assertNotNull("Callback onDateSelected deve receber timestamp válido", selectedDateMs)
        val cal = Calendar.getInstance().apply { timeInMillis = selectedDateMs!! }
        assertEquals(12, cal.get(Calendar.HOUR_OF_DAY))
        assertEquals(0, cal.get(Calendar.MINUTE))
        assertEquals(0, cal.get(Calendar.SECOND))
        assertEquals(0, cal.get(Calendar.MILLISECOND))

        // Valida botão LIMPAR com área de toque >= 48dp e limpeza funcional do campo
        val clearBounds = composeRule.onNodeWithText("LIMPAR")
            .assertIsDisplayed()
            .getUnclippedBoundsInRoot()
        assertTrue(
            "Botão LIMPAR deve ter altura >= 48dp (atual: ${clearBounds.bottom - clearBounds.top})",
            (clearBounds.bottom - clearBounds.top) >= 47.5.dp
        )
        composeRule.onNodeWithText("LIMPAR").performClick()
        composeRule.waitForIdle()
        assertNull("LIMPAR deve limpar a data selecionada", selectedDateMs)
    }
}
