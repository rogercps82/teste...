package com.example.ui.components

import android.app.Application
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.example.database.entity.MaintenancePlanEntity
import com.example.domain.model.MaintenancePlanStatusSnapshot
import com.example.domain.model.MaintenanceDueStatus
import com.example.domain.model.MaintenanceCriterion
import com.example.features.maintenance.BulkConfirmCompletionDialog
import com.example.features.maintenance.CopyConfigDialog
import com.example.features.maintenance.MaintenanceUiState
import com.example.ui.theme.AutovexTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-280dpi")
class AutovexPhase3Batch5DialogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `test batch 5 dialogs component presentation and accessibility`() {
        var dismissed = 0
        var confirmed = 0

        composeRule.setContent {
            AutovexTheme {
                BulkConfirmCompletionDialog(
                    uiState = MaintenanceUiState(
                        planSnapshots = listOf(
                            MaintenancePlanStatusSnapshot(
                                plan = MaintenancePlanEntity(id = 1L, itemKey = "oil", name = "Óleo do Motor", criterion = "KM", intervalKm = 10000.0),
                                criterion = MaintenanceCriterion.KM,
                                status = MaintenanceDueStatus.UP_TO_DATE,
                                kmRemaining = 5000.0,
                                daysRemaining = null,
                                triggeredReasons = emptyList()
                            )
                        ),
                        bulkSelectedPlanIds = setOf(1L),
                        bulkConfirmKmStr = "12500"
                    ),
                    onDismiss = { dismissed++ },
                    onTogglePlan = {},
                    onSelectAll = {},
                    onSelectDue = {},
                    onSelectConfigured = {},
                    onClearSelection = {},
                    onDateChanged = {},
                    onKmChanged = {},
                    onPaidValueChanged = {},
                    onWorkshopChanged = {},
                    onNotesChanged = {},
                    onIsCorrectiveChanged = {},
                    onConfirm = { confirmed++ }
                )
            }
        }

        composeRule.onNodeWithTag("dialog_bulk_confirm_maintenance").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_bulk_confirm_save").assertIsDisplayed().assertIsEnabled()

        val chipBounds = composeRule.onNodeWithTag("bulk_chip_all").getUnclippedBoundsInRoot()
        assertTrue("Bulk chip height >= 47.9dp", (chipBounds.bottom - chipBounds.top) >= 47.9.dp)

        val rowBounds = composeRule.onNodeWithTag("bulk_plan_row_oil").getUnclippedBoundsInRoot()
        assertTrue("Bulk plan row height >= 47.9dp", (rowBounds.bottom - rowBounds.top) >= 47.9.dp)
    }

    @Test
    fun `test copy config dialog #43`() {
        var dismissed = 0

        composeRule.setContent {
            AutovexTheme {
                CopyConfigDialog(
                    uiState = MaintenanceUiState(
                        planSnapshots = listOf(
                            MaintenancePlanStatusSnapshot(
                                plan = MaintenancePlanEntity(id = 1L, itemKey = "oil", name = "Óleo", criterion = "KM", intervalKm = 10000.0),
                                criterion = MaintenanceCriterion.KM,
                                status = MaintenanceDueStatus.UP_TO_DATE,
                                kmRemaining = 1000.0,
                                daysRemaining = null,
                                triggeredReasons = emptyList()
                            ),
                            MaintenancePlanStatusSnapshot(
                                plan = MaintenancePlanEntity(id = 2L, itemKey = "filter", name = "Filtro", criterion = "NONE"),
                                criterion = MaintenanceCriterion.NONE,
                                status = MaintenanceDueStatus.NOT_CONFIGURED,
                                kmRemaining = null,
                                daysRemaining = null,
                                triggeredReasons = emptyList()
                            )
                        ),
                        copySourcePlan = MaintenancePlanEntity(id = 1L, itemKey = "oil", name = "Óleo", criterion = "KM", intervalKm = 10000.0),
                        copySelectedTargetIds = setOf(2L)
                    ),
                    onDismiss = { dismissed++ },
                    onSelectSourcePlan = {},
                    onCriterionChanged = {},
                    onIntervalKmChanged = {},
                    onIntervalDaysChanged = {},
                    onWarningKmChanged = {},
                    onWarningDaysChanged = {},
                    onToggleTargetPlan = {},
                    onRequestApply = {},
                    onConfirmOverwrite = {},
                    onDismissOverwrite = {}
                )
            }
        }

        composeRule.onNodeWithTag("dialog_copy_config").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_apply_copy_config").assertIsDisplayed().assertIsEnabled()
    }

    @Test
    fun `test time picker component presentation`() {
        var dismissed = 0

        composeRule.setContent {
            AutovexTheme {
                AutovexTimePickerDialog(
                    initialTimestampMs = System.currentTimeMillis(),
                    onDismiss = { dismissed++ },
                    onTimeSelected = {}
                )
            }
        }

        composeRule.onNodeWithTag("dialog_time_picker").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_time_picker_confirm").assertIsDisplayed().assertIsEnabled()
    }
}
