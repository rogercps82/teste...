package com.example.ui.components

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.MaintenanceCockpitSummary
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDueStatus
import com.example.domain.model.MaintenancePlanStatusSnapshot
import com.example.domain.model.Vehicle
import com.example.features.dashboard.DashboardScreen
import com.example.features.dashboard.DashboardUiState
import com.example.features.dashboard.QuickFuelDialog
import com.example.features.maintenance.AddAdditionalMaintenanceDialog
import com.example.features.maintenance.ConfirmCompletionDialog
import com.example.features.maintenance.EditHistoryDialog
import com.example.features.maintenance.MaintenanceUiState
import com.example.features.maintenance.PlanConfigDialog
import com.example.ui.theme.AutovexTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-280dpi")
class AutovexPhase3Batch2DialogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun editableFieldInside(tag: String) = composeRule.onNode(
        hasAnyAncestor(hasTestTag(tag)) and
            SemanticsMatcher("EditableText") { node ->
                node.config.getOrNull(SemanticsProperties.EditableText) != null
            },
        useUnmergedTree = true
    )

    private fun samplePlan(): MaintenancePlanEntity = MaintenancePlanEntity(
        id = 7L,
        vehicleId = 1L,
        itemKey = "ENGINE_OIL",
        name = "Troca de óleo do motor",
        isCustom = false,
        criterion = MaintenanceCriterion.BOTH.id,
        intervalKm = 10_000.0,
        intervalDays = 180,
        warningKmBefore = 500.0,
        warningDaysBefore = 15,
        lastMaintenanceKm = 40_000.0,
        nextDueKm = 50_000.0
    )

    @Test
    fun dashboardOdometerAndCockpitMaintenanceDialogs_validateSubmitCancelAndLockWhileSubmitting_at360dp() {
        val plan = samplePlan()
        val snapshot = MaintenancePlanStatusSnapshot(
            plan = plan,
            criterion = MaintenanceCriterion.BOTH,
            status = MaintenanceDueStatus.UPCOMING,
            kmRemaining = 320.0,
            daysRemaining = 10,
            triggeredReasons = listOf("Faltam 320 km")
        )
        var uiState by mutableStateOf(
            DashboardUiState(
                vehicle = Vehicle(
                    id = 1L,
                    brand = "Renault",
                    model = "Sandero",
                    year = 2024,
                    plate = "AVX-2026",
                    fuelType = "Flex",
                    tankCapacityLiters = 50.0,
                    currentOdometer = 49_680.0
                ),
                maintenanceSummary = MaintenanceCockpitSummary(
                    nextMaintenance = snapshot,
                    alertItems = listOf(snapshot),
                    upcomingCount = 1,
                    configuredCount = 1
                ),
                isSubmitting = false
            )
        )
        var updatedOdometer: Double? = null
        var confirmedPlanId: Long? = null
        var confirmedKm: Double? = null
        var confirmedPaid: Double? = null
        var confirmedWorkshop: String? = null
        var confirmedNotes: String? = null

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                DashboardScreen(
                    uiState = uiState,
                    onUpdateOdometer = { updatedOdometer = it },
                    onQuickFuel = { _, _, _, _, _ -> },
                    onConfirmMaintenance = { id, km, paid, workshop, notes ->
                        confirmedPlanId = id
                        confirmedKm = km
                        confirmedPaid = paid
                        confirmedWorkshop = workshop
                        confirmedNotes = notes
                    },
                    onNavigateToVehicle = {},
                    onNavigateToMaintenance = {},
                    onNavigateToBackup = {},
                    onDismissMessage = {}
                )
            }
        }

        composeRule.waitForIdle()

        // 1. OdometerUpdateDialog (#23): validação, bloqueio isSubmitting, alvo >= 48dp e envio válido
        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag("btn_adjust_odometer_cockpit"))
        composeRule.onNodeWithTag("btn_adjust_odometer_cockpit").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_update_odometer").assertIsDisplayed()
        val confirmOdoNode = composeRule.onNodeWithTag("btn_confirm_odometer")
        val cancelOdoNode = composeRule.onNodeWithTag("btn_cancel_odometer")
        val confirmOdoBounds = confirmOdoNode.getUnclippedBoundsInRoot()
        val cancelOdoBounds = cancelOdoNode.getUnclippedBoundsInRoot()
        assertTrue((confirmOdoBounds.bottom - confirmOdoBounds.top) >= 48.dp)
        assertTrue((cancelOdoBounds.bottom - cancelOdoBounds.top) >= 48.dp)

        // Valor menor que o atual -> erro inline
        editableFieldInside("input_new_odometer").performTextReplacement("45000")
        confirmOdoNode.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("igual ou maior", substring = true).assertIsDisplayed()
        assertEquals(null, updatedOdometer)

        // Bloqueio durante isSubmitting
        uiState = uiState.copy(isSubmitting = true)
        composeRule.waitForIdle()
        confirmOdoNode.assertIsNotEnabled()
        cancelOdoNode.assertIsNotEnabled()

        uiState = uiState.copy(isSubmitting = false)
        composeRule.waitForIdle()
        editableFieldInside("input_new_odometer").performTextReplacement("49850")
        confirmOdoNode.performClick()
        composeRule.waitForIdle()
        assertEquals(49_850.0, updatedOdometer!!, 0.01)

        // 2. CockpitMaintenanceConfirmDialog (#25): validação, cancelar e confirmação válida
        composeRule.onNodeWithTag("dashboard_scroll_container")
            .performScrollToNode(hasTestTag("btn_cockpit_confirm_maintenance"))
        composeRule.onNodeWithTag("btn_cockpit_confirm_maintenance").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_cockpit_maintenance_confirm").assertIsDisplayed()
        composeRule.onNodeWithText("Troca de óleo do motor").assertIsDisplayed()

        // Valor pago inválido
        editableFieldInside("input_cockpit_maintenance_value").performTextReplacement("abc")
        composeRule.onNodeWithTag("btn_confirm_cockpit_maintenance").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("cockpit_maintenance_error_text").assertIsDisplayed()
        assertEquals(null, confirmedPlanId)

        // Preenche válido e confirma
        editableFieldInside("input_cockpit_maintenance_km").performScrollTo().performTextReplacement("49900")
        editableFieldInside("input_cockpit_maintenance_value").performScrollTo().performTextReplacement("315.50")
        editableFieldInside("input_cockpit_maintenance_workshop").performScrollTo().performTextReplacement("Oficina Vex")
        editableFieldInside("input_cockpit_maintenance_notes").performScrollTo().performTextReplacement("Óleo 5W30")
        composeRule.onNodeWithTag("btn_confirm_cockpit_maintenance").performClick()
        composeRule.waitForIdle()

        assertEquals(7L, confirmedPlanId)
        assertEquals(49_900.0, confirmedKm!!, 0.01)
        assertEquals(315.50, confirmedPaid!!, 0.01)
        assertEquals("Oficina Vex", confirmedWorkshop)
        assertEquals("Óleo 5W30", confirmedNotes)
    }

    @Test
    fun quickFuelDialog_validatesTotalPreviewToggleAndSubmittingLock_at360dp() {
        var isSubmitting by mutableStateOf(false)
        var dismissed = 0
        var savedOdo: Double? = null
        var savedLiters: Double? = null
        var savedPrice: Double? = null
        var savedFuel: String? = null
        var savedFullTank: Boolean? = null

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                QuickFuelDialog(
                    currentOdometer = 40_000.0,
                    tankCapacityLiters = 50.0,
                    defaultFuelType = "Gasolina Comum",
                    isSubmitting = isSubmitting,
                    onDismiss = { dismissed++ },
                    onConfirm = { odo, liters, price, type, full ->
                        savedOdo = odo
                        savedLiters = liters
                        savedPrice = price
                        savedFuel = type
                        savedFullTank = full
                    }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_quick_fuel").assertIsDisplayed()
        composeRule.onNodeWithTag("quick_fuel_dialog_fuel_badge").assertIsDisplayed()

        val saveBtn = composeRule.onNodeWithTag("btn_save_quick_fuel")
        val cancelBtn = composeRule.onNodeWithTag("btn_cancel_quick_fuel")
        val saveBounds = saveBtn.getUnclippedBoundsInRoot()
        val cancelBounds = cancelBtn.getUnclippedBoundsInRoot()
        assertTrue((saveBounds.bottom - saveBounds.top) >= 48.dp)
        assertTrue((cancelBounds.bottom - cancelBounds.top) >= 48.dp)

        // Submissão vazia -> erro de validação
        saveBtn.performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("quick_fuel_error_text").performScrollTo().assertIsDisplayed()

        // Preenche valores válidos, troca para Etanol e Parcial
        composeRule.onNodeWithTag("quick_fuel_option_etanol").performScrollTo().performClick()
        editableFieldInside("quick_fuel_odometer_input").performScrollTo().performTextReplacement("40450")
        editableFieldInside("quick_fuel_liters_input").performScrollTo().performTextReplacement("30")
        editableFieldInside("quick_fuel_price_input").performScrollTo().performTextReplacement("4.10")
        composeRule.onNodeWithTag("quick_fuel_partial_chip").performScrollTo().performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithText("Valor Total Estimado:", substring = true).performScrollTo().assertIsDisplayed()

        // Lock em isSubmitting
        isSubmitting = true
        composeRule.waitForIdle()
        saveBtn.assertIsNotEnabled()
        cancelBtn.assertIsNotEnabled()

        isSubmitting = false
        composeRule.waitForIdle()
        saveBtn.performClick()
        composeRule.waitForIdle()

        assertEquals(40_450.0, savedOdo!!, 0.01)
        assertEquals(30.0, savedLiters!!, 0.01)
        assertEquals(4.10, savedPrice!!, 0.01)
        assertEquals("Etanol", savedFuel)
        assertFalse(savedFullTank!!)

        cancelBtn.performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun maintenancePlanConfigAndConfirmCompletionDialogs_preserveRulesTagsAndCallbacks_at360dp() {
        var mode by mutableStateOf(0)
        var planState by mutableStateOf(
            MaintenanceUiState(
                isCreatingCustomPlan = true,
                planName = "",
                planCriterion = MaintenanceCriterion.KM,
                planIntervalKmStr = "10000",
                planFormError = null,
                isSubmitting = false
            )
        )
        var confirmState by mutableStateOf(
            MaintenanceUiState(
                confirmKmStr = "",
                confirmPaidValueStr = "250.00",
                confirmWorkshop = "",
                confirmNotes = "",
                confirmIsCorrective = false,
                isSubmitting = false
            )
        )
        var savePlanClicks = 0
        var cancelPlanClicks = 0
        var confirmSaveClicks = 0
        var confirmCancelClicks = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                if (mode == 0) {
                    PlanConfigDialog(
                        uiState = planState,
                        onDismiss = { cancelPlanClicks++ },
                        onNameChanged = { planState = planState.copy(planName = it) },
                        onCriterionChanged = { planState = planState.copy(planCriterion = it) },
                        onIntervalKmChanged = { planState = planState.copy(planIntervalKmStr = it) },
                        onIntervalDaysChanged = { planState = planState.copy(planIntervalDaysStr = it) },
                        onWarningKmChanged = { planState = planState.copy(planWarningKmStr = it) },
                        onWarningDaysChanged = { planState = planState.copy(planWarningDaysStr = it) },
                        onLastKmChanged = { planState = planState.copy(planLastKmStr = it) },
                        onLastDateChanged = { planState = planState.copy(planLastDateMs = it) },
                        onNextDueKmChanged = { planState = planState.copy(planNextDueKmStr = it) },
                        onNextDueDateChanged = { planState = planState.copy(planNextDueDateMs = it) },
                        onNotesChanged = { planState = planState.copy(planNotes = it) },
                        onSave = { savePlanClicks++ }
                    )
                } else {
                    ConfirmCompletionDialog(
                        plan = samplePlan(),
                        uiState = confirmState,
                        onDismiss = { confirmCancelClicks++ },
                        onDateChanged = { confirmState = confirmState.copy(confirmDateMs = it) },
                        onKmChanged = { confirmState = confirmState.copy(confirmKmStr = it) },
                        onPaidValueChanged = { confirmState = confirmState.copy(confirmPaidValueStr = it) },
                        onWorkshopChanged = { confirmState = confirmState.copy(confirmWorkshop = it) },
                        onNotesChanged = { confirmState = confirmState.copy(confirmNotes = it) },
                        onIsCorrectiveChanged = { confirmState = confirmState.copy(confirmIsCorrective = it) },
                        onConfirm = { confirmSaveClicks++ }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_plan_config").assertIsDisplayed()
        // Botão salvar desabilitado enquanto nome está vazio
        composeRule.onNodeWithTag("btn_save_maintenance_plan").assertIsNotEnabled()

        val chipBounds = composeRule.onNodeWithTag("criterion_chip_both").getUnclippedBoundsInRoot()
        assertTrue((chipBounds.bottom - chipBounds.top) >= 48.dp)
        composeRule.onNodeWithTag("criterion_chip_both").performClick()

        editableFieldInside("input_plan_name").performTextReplacement("Correia Dentada")
        composeRule.waitForIdle()
        assertEquals("Correia Dentada", planState.planName)
        assertEquals(MaintenanceCriterion.BOTH, planState.planCriterion)

        planState = planState.copy(planFormError = "Informe um intervalo válido.")
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("plan_form_error_text").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("btn_save_maintenance_plan").assertIsEnabled().performClick()
        composeRule.onNodeWithTag("btn_cancel_maintenance_plan").assertIsEnabled().performClick()
        assertEquals(1, savePlanClicks)
        assertEquals(1, cancelPlanClicks)

        planState = planState.copy(isSubmitting = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_maintenance_plan").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_cancel_maintenance_plan").assertIsNotEnabled()

        // Alterna para ConfirmCompletionDialog (#27)
        mode = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_confirm_completion").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_confirm_completion_save").assertIsNotEnabled()

        val chkBounds = composeRule.onNodeWithTag("chk_confirm_is_corrective").performScrollTo().getUnclippedBoundsInRoot()
        assertTrue((chkBounds.bottom - chkBounds.top) >= 48.dp)
        composeRule.onNodeWithTag("chk_confirm_is_corrective").performClick()
        editableFieldInside("input_confirm_km").performScrollTo().performTextReplacement("50100")
        composeRule.waitForIdle()

        assertTrue(confirmState.confirmIsCorrective)
        composeRule.onNodeWithTag("btn_confirm_completion_save").assertIsEnabled().performClick()
        composeRule.onNodeWithTag("btn_cancel_completion_save").assertIsEnabled().performClick()
        assertEquals(1, confirmSaveClicks)
        assertEquals(1, confirmCancelClicks)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun editHistoryAndAddAdditionalMaintenanceDialogs_preserveValidationAndLayout_at412dp() {
        var mode by mutableStateOf(0)
        val entry = MaintenanceEntryEntity(
            id = 33L,
            vehicleId = 1L,
            timestamp = 1_760_000_000_000L,
            odometer = 48_000.0,
            title = "Alinhamento e Balanceamento",
            serviceType = "PREVENTIVE",
            workshop = "Auto Center",
            cost = 180.0
        )
        var editState by mutableStateOf(
            MaintenanceUiState(
                historyBeingEdited = entry,
                editHistoryTitle = entry.title,
                editHistoryDateMs = entry.timestamp,
                editHistoryKmStr = "48000",
                editHistoryCostStr = "180.00",
                editHistoryWorkshop = entry.workshop,
                editHistoryNotes = "",
                editHistoryIsCorrective = false,
                isSubmitting = false
            )
        )
        var additionalState by mutableStateOf(
            MaintenanceUiState(
                showAdditionalMaintenanceDialog = true,
                additionalTitle = "",
                additionalKmStr = "",
                additionalPaidValueStr = "",
                additionalWorkshop = "",
                additionalNotes = "",
                additionalIsCorrective = false,
                isSubmitting = false
            )
        )
        var editSaves = 0
        var editCancels = 0
        var addSaves = 0
        var addCancels = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                if (mode == 0) {
                    EditHistoryDialog(
                        uiState = editState,
                        onDismiss = { editCancels++ },
                        onTitleChanged = { editState = editState.copy(editHistoryTitle = it) },
                        onDateChanged = { editState = editState.copy(editHistoryDateMs = it) },
                        onKmChanged = { editState = editState.copy(editHistoryKmStr = it) },
                        onCostChanged = { editState = editState.copy(editHistoryCostStr = it) },
                        onWorkshopChanged = { editState = editState.copy(editHistoryWorkshop = it) },
                        onNotesChanged = { editState = editState.copy(editHistoryNotes = it) },
                        onIsCorrectiveChanged = { editState = editState.copy(editHistoryIsCorrective = it) },
                        onSave = { editSaves++ }
                    )
                } else {
                    AddAdditionalMaintenanceDialog(
                        uiState = additionalState,
                        onDismiss = { addCancels++ },
                        onTitleChanged = { additionalState = additionalState.copy(additionalTitle = it) },
                        onDateChanged = { additionalState = additionalState.copy(additionalDateMs = it) },
                        onKmChanged = { additionalState = additionalState.copy(additionalKmStr = it) },
                        onPaidValueChanged = { additionalState = additionalState.copy(additionalPaidValueStr = it) },
                        onWorkshopChanged = { additionalState = additionalState.copy(additionalWorkshop = it) },
                        onNotesChanged = { additionalState = additionalState.copy(additionalNotes = it) },
                        onIsCorrectiveChanged = { additionalState = additionalState.copy(additionalIsCorrective = it) },
                        onSave = { addSaves++ }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_edit_maintenance_history").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_save_history_edit").performClick()
        composeRule.onNodeWithTag("btn_cancel_history_edit").performClick()
        assertEquals(1, editSaves)
        assertEquals(1, editCancels)

        editState = editState.copy(isSubmitting = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_history_edit").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_cancel_history_edit").assertIsNotEnabled()

        mode = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_add_additional_maintenance").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_save_additional_maintenance").assertIsNotEnabled()

        editableFieldInside("input_additional_title").performTextReplacement("Troca de vela")
        editableFieldInside("input_additional_km").performScrollTo().performTextReplacement("50250")
        composeRule.waitForIdle()

        val saveAddBounds = composeRule.onNodeWithTag("btn_save_additional_maintenance").getUnclippedBoundsInRoot()
        assertTrue((saveAddBounds.bottom - saveAddBounds.top) >= 48.dp)
        composeRule.onNodeWithTag("btn_save_additional_maintenance").assertIsEnabled().performClick()
        composeRule.onNodeWithTag("btn_cancel_additional_maintenance").assertIsEnabled().performClick()
        assertEquals(1, addSaves)
        assertEquals(1, addCancels)
    }
}
