package com.example.ui.components

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.dp
import com.example.backup.BackupPreviewSummary
import com.example.database.entity.AdxPairingKeyEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.TollDuplicatePdfPrompt
import com.example.domain.model.Vehicle
import com.example.features.adx.AdxSyncScreen
import com.example.features.adx.AdxSyncUiState
import com.example.features.adx.PendingVexFinReplace
import com.example.features.backup.BackupScreen
import com.example.features.backup.BackupUiState
import com.example.features.backup.RestoreSource
import com.example.features.fuel.FuelScreen
import com.example.features.fuel.FuelUiState
import com.example.features.maintenance.DeleteConfirmAlertDialog
import com.example.features.tolls.TollManagementScreen
import com.example.features.tolls.TollManagementUiState
import com.example.features.trips.TripDetailDialog
import com.example.features.vehicle.VehicleProfileScreen
import com.example.features.vehicle.VehicleProfileUiState
import com.example.ui.theme.AutovexTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-280dpi")
class AutovexPhase3Batch1DialogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun maintenanceDeleteConfirmAlertDialog_preservesCallbacksAndBlocksWhileSubmitting_at360dp() {
        var isSubmitting by mutableStateOf(false)
        var confirmClicks = 0
        var dismissClicks = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                DeleteConfirmAlertDialog(
                    title = "EXCLUIR SERVIÇO",
                    message = "Deseja remover 'Troca de Óleo' do plano preventivo?",
                    isSubmitting = isSubmitting,
                    onConfirm = { confirmClicks++ },
                    onDismiss = { dismissClicks++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_maintenance_delete_confirm").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_maintenance_delete_confirm_title").assertIsDisplayed()
        composeRule.onNodeWithText("Deseja remover 'Troca de Óleo' do plano preventivo?").assertIsDisplayed()

        val confirmNode = composeRule.onNodeWithTag("dialog_maintenance_delete_confirm_confirm")
        val dismissNode = composeRule.onNodeWithTag("dialog_maintenance_delete_confirm_dismiss")
        confirmNode.assertIsEnabled()
        dismissNode.assertIsEnabled()

        val confirmBounds = confirmNode.getUnclippedBoundsInRoot()
        val dismissBounds = dismissNode.getUnclippedBoundsInRoot()
        assertTrue((confirmBounds.bottom - confirmBounds.top) >= 48.dp)
        assertTrue((dismissBounds.bottom - dismissBounds.top) >= 48.dp)

        dismissNode.performClick()
        confirmNode.performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissClicks)
        assertEquals(1, confirmClicks)

        isSubmitting = true
        composeRule.waitForIdle()
        confirmNode.assertIsNotEnabled()
        dismissNode.assertIsNotEnabled()
        confirmNode.performClick()
        dismissNode.performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissClicks)
        assertEquals(1, confirmClicks)
    }

    @Test
    fun fuelScreenDialogs_deleteLockAndInformationalDetailModal_workCleanly_at360dp() {
        val sampleEntry = FuelEntryEntity(
            id = 10L,
            vehicleId = 1L,
            timestamp = 1_760_000_000_000L,
            odometer = 45_120.0,
            liters = 32.5,
            pricePerLiter = 6.10,
            totalPrice = 198.25,
            fuelType = "Gasolina Comum",
            gasStation = "Posto Central",
            isFullTank = true,
            notes = "Teste Lote 1"
        )
        var uiState by mutableStateOf(
            FuelUiState(
                vehicle = Vehicle(id = 1L, brand = "Renault", model = "Sandero", year = 2024, plate = "AVX-2026"),
                entryToDelete = sampleEntry,
                isDeleting = false
            )
        )
        var deleteConfirmed = 0
        var deleteCancelled = 0
        var detailDismissed = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                FuelScreen(
                    uiState = uiState,
                    onSelectTab = {},
                    onFormFuelTypeChanged = {},
                    onFormGasStationChanged = {},
                    onFormOdometerChanged = {},
                    onFormLitersChanged = {},
                    onFormPricePerLiterChanged = {},
                    onFormTotalPriceChanged = {},
                    onFormIsFullTankChanged = {},
                    onFormNotesChanged = {},
                    onSaveEntry = {},
                    onResetForm = {},
                    onEditEntry = {},
                    onConfirmDelete = {},
                    onCancelDelete = { deleteCancelled++ },
                    onExecuteDelete = { deleteConfirmed++ },
                    onShowDetail = {},
                    onDismissDetail = { detailDismissed++ },
                    onSetPeriodFilter = {},
                    onSetFuelTypeFilter = {},
                    onNavigateBack = {},
                    onDismissUserMessage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_delete_fuel_entry").assertIsDisplayed()
        composeRule.onNodeWithTag("fuel_confirm_delete_btn").assertIsEnabled().performClick()
        composeRule.onNodeWithTag("dialog_delete_fuel_entry_dismiss").assertIsEnabled().performClick()
        assertEquals(1, deleteConfirmed)
        assertEquals(1, deleteCancelled)

        uiState = uiState.copy(isDeleting = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("fuel_confirm_delete_btn").assertIsNotEnabled()
        composeRule.onNodeWithTag("dialog_delete_fuel_entry_dismiss").assertIsNotEnabled()

        // Alterna para modal somente informativo de detalhes (sem botão dismiss vazio)
        uiState = uiState.copy(entryToDelete = null, isDeleting = false, entryToDetail = sampleEntry)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_fuel_detail").assertIsDisplayed()
        composeRule.onNodeWithText("Posto Central").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_fuel_detail_dismiss").assertDoesNotExist()
        composeRule.onNodeWithTag("dialog_fuel_detail_confirm").performClick()
        composeRule.waitForIdle()
        assertEquals(1, detailDismissed)
    }

    @Test
    fun backupRestoreDialog_preservesPreviewSafetyCheckboxAndOperatingGuard_at360dp() {
        var safetyChecked by mutableStateOf(true)
        var isOperating by mutableStateOf(false)
        var executeClicks = 0
        var cancelClicks = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                BackupScreen(
                    uiState = BackupUiState(
                        pendingRestoreSource = RestoreSource.ExternalUri(
                            uri = Uri.parse("content://backup/autovex_test.json"),
                            displayName = "autovex_test.json"
                        ),
                        restorePreview = BackupPreviewSummary(
                            schemaVersion = 12,
                            timestamp = 1_760_000_000_000L,
                            vehicleLabel = "Renault Sandero (AVX-2026)",
                            fuelCount = 14,
                            maintenanceCount = 6,
                            financialCount = 8,
                            plansCount = 9,
                            alertsCount = 2,
                            tollEntriesCount = 5,
                            measurementsCount = 3
                        ),
                        createSafetyBackupBeforeRestore = safetyChecked,
                        isOperating = isOperating
                    ),
                    onTriggerBackup = {},
                    onToggleAutoBackup = {},
                    onRefreshList = {},
                    onConfirmRestore = {},
                    onToggleSafetyBackupBeforeRestore = { safetyChecked = it },
                    onCancelRestore = { cancelClicks++ },
                    onExecuteRestore = { executeClicks++ },
                    onNavigateBack = {},
                    onDismissMessage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_confirm_restore_backup").assertIsDisplayed()
        composeRule.onNodeWithText("Origem: autovex_test.json").assertIsDisplayed()
        composeRule.onNodeWithText("Veículo: Renault Sandero (AVX-2026) (Esquema v12)").assertIsDisplayed()

        composeRule.onNodeWithTag("checkbox_safety_backup").assertIsOn().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("checkbox_safety_backup").assertIsOff()

        composeRule.onNodeWithTag("btn_confirm_restore").assertIsEnabled().performClick()
        composeRule.onNodeWithTag("btn_cancel_restore").assertIsEnabled().performClick()
        assertEquals(1, executeClicks)
        assertEquals(1, cancelClicks)

        isOperating = true
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_restore").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_cancel_restore").assertIsNotEnabled()
    }

    @Test
    fun adxSyncDialogs_replaceAndRevokeKey_preserveTagsAndLayout_at360dp() {
        var replaceConfirmed = 0
        var replaceCancelled = 0
        var revokeConfirmed = 0
        var uiState by mutableStateOf(
            AdxSyncUiState(
                trustedVexFinKey = AdxPairingKeyEntity(
                    keyId = "vexfin-key-1",
                    role = "PEER_VEXFIN",
                    peerAppName = "VexFin",
                    algorithm = "ECDSA_P256",
                    publicKeySpkiBase64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEtest",
                    fingerprintSha256 = "AB:CD:EF:12",
                    pairedAt = 1_760_000_000_000L
                ),
                pendingReplaceVexFinRequest = PendingVexFinReplace(
                    publicKeySpkiBase64 = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEnew",
                    expectedFingerprint = "11:22:33:44",
                    peerLabel = "VexFin"
                )
            )
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                AdxSyncScreen(
                    uiState = uiState,
                    onGenerateFullPackage = {},
                    onGenerateIncrementalPackage = {},
                    onSharePackage = {},
                    onConsumePendingShare = {},
                    onImportReceiptUri = {},
                    onRegisterVexFinKey = { _, _ -> },
                    onConfirmReplaceVexFinKey = { replaceConfirmed++ },
                    onCancelReplaceVexFinKey = { replaceCancelled++ },
                    onRevokeVexFinKey = { revokeConfirmed++ },
                    onRequeueProblematicItems = {},
                    onNotifyInfo = {},
                    onDismissMessage = {},
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_adx_replace_vexfin_key").assertIsDisplayed()
        val replaceBtn = composeRule.onNodeWithTag("btn_adx_confirm_replace_vexfin")
        replaceBtn.assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("dialog_adx_replace_vexfin_key_dismiss").performClick()
        assertEquals(1, replaceConfirmed)
        assertEquals(1, replaceCancelled)

        // Fecha diálogo de substituição e abre diálogo de revogação pela tela
        uiState = uiState.copy(pendingReplaceVexFinRequest = null)
        composeRule.waitForIdle()
        composeRule.onNode(hasScrollAction()).performScrollToNode(hasTestTag("btn_adx_revoke_vexfin"))
        composeRule.onNodeWithTag("btn_adx_revoke_vexfin").performClick()
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("dialog_adx_revoke_vexfin_key").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_adx_confirm_revoke_vexfin").performClick()
        composeRule.waitForIdle()
        assertEquals(1, revokeConfirmed)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun vehicleOdometerDuplicatePdfAndTripDetailDialogs_preserveActions_at412dp() {
        var odometerConfirmed = 0
        var odometerCancelled = 0
        var proceedDup = 0
        var cancelDup = 0
        var tripEdit = 0
        var tripClose = 0
        var mode by mutableStateOf(0)

        val trip = TripEntryEntity(
            id = 5L,
            vehicleId = 1L,
            startTimestamp = 1_760_000_000_000L,
            endTimestamp = 1_760_003_600_000L,
            startOdometer = 45_000.0,
            endOdometer = 45_042.0,
            origin = "Base Central",
            destination = "Cliente Sul",
            purpose = "TRABALHO",
            ratePerKm = 1.85,
            isResidence = false,
            notes = "Deslocamento validado"
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                when (mode) {
                    0 -> VehicleProfileScreen(
                        uiState = VehicleProfileUiState(
                            vehicle = Vehicle(id = 1L, brand = "Renault", model = "Sandero", year = 2024, plate = "AVX-2026", currentOdometer = 45_000.0),
                            showOdometerConfirmation = true,
                            pendingCurrentOdometer = 44_900.0,
                            inconsistencyMessage = "Atenção: valor menor que o histórico recente."
                        ),
                        onSaveVehicle = { _, _, _, _, _, _, _, _, _, _ -> },
                        onConfirmOdometerUpdate = { odometerConfirmed++ },
                        onCancelOdometerUpdate = { odometerCancelled++ },
                        onNavigateBack = {},
                        onDismissMessage = {}
                    )
                    1 -> TollManagementScreen(
                        uiState = TollManagementUiState(
                            isLoading = false,
                            activeDuplicatePdfPrompt = TollDuplicatePdfPrompt(
                                draftId = "draft-1",
                                incomingFileName = "extrato_novo.pdf",
                                existingBatchCode = "VEL-001",
                                existingFileName = "extrato_antigo.pdf",
                                existingImportedAt = 1_760_000_000_000L,
                                existingWeekLabel = "Sem 01",
                                existingPassagesCount = 4,
                                matchReason = "Conteúdo SHA-256 idêntico detectado."
                            )
                        ),
                        onProcessPdfUris = {},
                        onSelectPreviewDraft = {},
                        onRemovePreviewDraft = {},
                        onToggleDraftPassage = { _, _ -> },
                        onEditDraftPassage = { _, _, _, _, _, _, _, _, _, _ -> },
                        onRecoverUnparsedLine = { _, _, _, _, _, _, _, _ -> },
                        onDismissUnparsedLine = { _, _ -> },
                        onSaveSingleDraft = {},
                        onSaveAllDrafts = {},
                        onCancelImport = {},
                        onSetViewMode = {},
                        onSelectWeeklyBatch = {},
                        onSelectChartCategory = {},
                        onSearchQueryChange = {},
                        onSelectPeriodFilter = {},
                        onSetCustomDateRange = { _, _ -> },
                        onSelectConcessionaire = {},
                        onSelectHighway = {},
                        onSelectMunicipality = {},
                        onApplyAmountRange = { _, _ -> },
                        onClearFilters = {},
                        onUpdateSavedEntry = { _, _, _, _, _, _, _, _, _, _ -> },
                        onToggleReimbursed = {},
                        onDeleteSavedEntry = {},
                        onDeleteBatch = {},
                        onResolveStoredPdfUri = { null },
                        onNotifyMessage = { _, _ -> },
                        onDismissMessage = {},
                        onNavigateBack = {},
                        onCancelDuplicatePdf = { cancelDup++ },
                        onProceedDuplicatePdf = { proceedDup++ }
                    )
                    else -> TripDetailDialog(
                        trip = trip,
                        onEditClick = { tripEdit++ },
                        onDismiss = { tripClose++ }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_vehicle_odometer_confirmation").assertIsDisplayed()
        composeRule.onNodeWithText("Atenção: valor menor que o histórico recente.").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_confirm_odometer_dialog").performClick()
        composeRule.onNodeWithTag("btn_cancel_odometer_dialog").performClick()
        assertEquals(1, odometerConfirmed)
        assertEquals(1, odometerCancelled)

        mode = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_duplicate_pdf_alert").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_proceed_duplicate_pdf").performClick()
        composeRule.onNodeWithTag("btn_cancel_duplicate_pdf").performClick()
        assertEquals(1, proceedDup)
        assertEquals(1, cancelDup)

        mode = 2
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_trip_detail").assertIsDisplayed()
        composeRule.onNodeWithText("Base Central").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_trip_detail_confirm").performClick()
        composeRule.onNodeWithTag("dialog_trip_detail_dismiss").performClick()
        assertEquals(1, tripEdit)
        assertEquals(1, tripClose)
    }
}
