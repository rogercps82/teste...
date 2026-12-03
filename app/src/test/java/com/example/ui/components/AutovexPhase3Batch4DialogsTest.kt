package com.example.ui.components

import android.app.Application
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.unit.dp
import com.example.adx.HistoricalEntityBreakdown
import com.example.adx.HistoricalImportCommitResult
import com.example.adx.HistoricalImportDryRunReport
import com.example.adx.HistoricalImportPhase
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.RevenueEntryEntity
import com.example.domain.model.FinancialExpenseCategory
import com.example.features.adx.HistoricalAdxImportDialog
import com.example.features.adx.HistoricalImportUiState
import com.example.features.financial.FinancialExpensesScreen
import com.example.features.financial.FinancialUiState
import com.example.features.revenue.RevenueScreen
import com.example.features.revenue.RevenueUiState
import com.example.ui.theme.AutovexTheme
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-280dpi")
class AutovexPhase3Batch4DialogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun editableFieldInside(tag: String) = composeRule.onNode(
        hasAnyAncestor(hasTestTag(tag)) and
            SemanticsMatcher("EditableText") { node ->
                node.config.getOrNull(SemanticsProperties.EditableText) != null
            },
        useUnmergedTree = true
    )

    private fun samplePendingRevenue(
        id: Long = 10L,
        category: String = "KM_REIMBURSEMENT",
        description: String = "Garagem -> Campinas",
        totalAmount: Double = 200.0,
        receivedAmount: Double = 80.0
    ) = RevenueEntryEntity(
        id = id,
        vehicleId = 1L,
        category = category,
        description = description,
        totalAmount = totalAmount,
        receivedAmount = receivedAmount,
        status = if (receivedAmount > 0.0) "PARCIALMENTE_RECEBIDA" else "PENDENTE",
        referenceDate = 1_760_000_000_000L,
        payer = "Cliente Alpha"
    )

    private fun sampleDryRunReport(
        blockingReasons: List<String> = emptyList(),
        warnings: List<String> = listOf("Backup v9 sem SHA-256 explícito; validação estrutural aplicada.")
    ) = HistoricalImportDryRunReport(
        sourceLabel = "autovex_v9_backup.json",
        sourceSchemaVersion = 9,
        sourceBackupType = "PORTABLE_SAF",
        sourceTimestamp = 1_760_000_000_000L,
        sourceIntegrityVerified = true,
        sourceRawSha256 = "a".repeat(64),
        vehicleSummary = "Fiat Strada (BRA-9V90)",
        totalRecordsRead = 42,
        eligibleAdxRecordsCount = 40,
        excludedLocalRecordsCount = 2,
        excludedMeasurementCount = 1,
        excludedAlertCount = 1,
        newRecordsCount = 38,
        existingMatchedRecordsCount = 2,
        associatedRelationshipsCount = 14,
        syncUuidPreservedCount = 2,
        syncUuidToGenerateCount = 38,
        workTripsCount = 6,
        personalTripsCount = 2,
        pendingRevenuesCount = 4,
        tollBatchesCount = 2,
        tollEntriesCount = 18,
        tollHistoryCount = 6,
        maintenanceMirrorsCount = 1,
        expectedFullPackageRecordsCount = 40,
        entityBreakdowns = listOf(
            HistoricalEntityBreakdown(
                entityType = "fuel_entries",
                totalInBackup = 6,
                newCount = 6,
                existingCount = 0,
                updateSeedCount = 0,
                conflictCount = 0,
                preservedUuidCount = 0,
                generatedUuidCount = 6,
                includedInAdxFull = true
            )
        ),
        unknownFields = emptyList(),
        warnings = warnings,
        blockingReasons = blockingReasons
    )

    @Test
    fun revenueDialogs_batchManualAndRecordPayment_preserveValidationsCallbacksAndLocks_at360dp() {
        val rev10 = samplePendingRevenue(id = 10L, totalAmount = 200.0, receivedAmount = 80.0)
        var uiState by mutableStateOf(
            RevenueUiState(
                revenues = listOf(rev10),
                totalReceived = 80.0,
                totalReceivable = 120.0,
                kmReimbursementTotal = 200.0,
                pendingCount = 1,
                eligibleBatchReimbursementIds = setOf(10L),
                selectedReimbursementIds = setOf(10L),
                selectedReimbursementsTotalAmount = 120.0,
                isProcessingBatchPayment = false,
                isLoading = false
            )
        )

        var batchConfirmedNotes: String? = null
        var manualCategory: String? = null
        var manualDesc: String? = null
        var manualAmount: Double? = null
        var manualPayer: String? = null
        var paymentRevId: Long? = null
        var paymentAmount: Double? = null

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                RevenueScreen(
                    uiState = uiState,
                    onSaveManualRevenue = { _, cat, desc, amt, _, payer, _ ->
                        manualCategory = cat
                        manualDesc = desc
                        manualAmount = amt
                        manualPayer = payer
                    },
                    onRecordPayment = { revId, amt, _, _ ->
                        paymentRevId = revId
                        paymentAmount = amt
                    },
                    onDeleteRevenue = {},
                    onNavigateBack = {},
                    onConfirmBatchPayment = { notes -> batchConfirmedNotes = notes }
                )
            }
        }

        composeRule.waitForIdle()

        // #36 Batch Confirm Dialog (abertura, bloqueio por isProcessingBatchPayment e envio)
        composeRule.onNodeWithTag("btn_batch_register_payment").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_confirm_batch_payment").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_batch_count").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_batch_total").assertIsDisplayed()

        val batchConfirmBounds = composeRule.onNodeWithTag("btn_confirm_batch_payment").getUnclippedBoundsInRoot()
        val batchCancelBounds = composeRule.onNodeWithTag("btn_cancel_batch_payment").getUnclippedBoundsInRoot()
        assertTrue((batchConfirmBounds.bottom - batchConfirmBounds.top) >= 48.dp)
        assertTrue((batchCancelBounds.bottom - batchCancelBounds.top) >= 48.dp)

        uiState = uiState.copy(isProcessingBatchPayment = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_batch_payment").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_cancel_batch_payment").assertIsNotEnabled()

        uiState = uiState.copy(isProcessingBatchPayment = false)
        composeRule.waitForIdle()
        editableFieldInside("input_batch_payment_notes").performScrollTo().performTextReplacement("Fechamento Quinzena")
        composeRule.onNodeWithTag("btn_confirm_batch_payment").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals("Fechamento Quinzena", batchConfirmedNotes)

        // #37 ManualRevenueDialog (validações inline + submit com vírgula decimal)
        composeRule.onNodeWithTag("btn_add_manual_revenue").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_manual_revenue").assertIsDisplayed()

        val saveManualBounds = composeRule.onNodeWithTag("btn_save_manual_revenue").getUnclippedBoundsInRoot()
        val cancelManualBounds = composeRule.onNodeWithTag("btn_cancel_manual_revenue").getUnclippedBoundsInRoot()
        assertTrue((saveManualBounds.bottom - saveManualBounds.top) >= 48.dp)
        assertTrue((cancelManualBounds.bottom - cancelManualBounds.top) >= 48.dp)

        // Descrição vazia -> erro inline
        composeRule.onNodeWithTag("btn_save_manual_revenue").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manual_revenue_error_text").assertIsDisplayed()
        composeRule.onNodeWithText("Informe a descrição.").assertIsDisplayed()
        assertNull(manualDesc)

        // Valor inválido -> erro inline
        editableFieldInside("input_manual_revenue_description").performTextReplacement("Frete Extra")
        editableFieldInside("input_manual_revenue_amount").performTextReplacement("0")
        composeRule.onNodeWithTag("btn_save_manual_revenue").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("manual_revenue_error_text").assertIsDisplayed()
        composeRule.onNodeWithText("Informe um valor válido.").assertIsDisplayed()
        assertNull(manualAmount)

        // Valores válidos
        editableFieldInside("input_manual_revenue_amount").performTextReplacement("245,50")
        editableFieldInside("input_manual_revenue_payer").performTextReplacement("Transportadora Sul")
        composeRule.onNodeWithTag("btn_save_manual_revenue").performClick()
        composeRule.waitForIdle()
        assertEquals("MANUAL_REVENUE", manualCategory)
        assertEquals("Frete Extra", manualDesc)
        assertEquals(245.50, manualAmount!!, 0.001)
        assertEquals("Transportadora Sul", manualPayer)

        // #38 RecordPaymentDialog (saldo restante pré-preenchido + validação + recebimento)
        composeRule.onNodeWithTag("btn_pay_revenue_10").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_record_revenue_payment").assertIsDisplayed()
        composeRule.onNodeWithText("120.00", substring = true).assertIsDisplayed()

        val confirmPayBounds = composeRule.onNodeWithTag("btn_confirm_record_revenue_payment").getUnclippedBoundsInRoot()
        val cancelPayBounds = composeRule.onNodeWithTag("btn_cancel_record_revenue_payment").getUnclippedBoundsInRoot()
        assertTrue((confirmPayBounds.bottom - confirmPayBounds.top) >= 48.dp)
        assertTrue((cancelPayBounds.bottom - cancelPayBounds.top) >= 48.dp)

        editableFieldInside("input_revenue_payment_amount").performTextReplacement("-10")
        composeRule.onNodeWithTag("btn_confirm_record_revenue_payment").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("record_revenue_payment_error_text").assertIsDisplayed()
        composeRule.onNodeWithText("Informe um valor válido.").assertIsDisplayed()
        assertNull(paymentRevId)

        editableFieldInside("input_revenue_payment_amount").performTextReplacement("75,25")
        composeRule.onNodeWithTag("btn_confirm_record_revenue_payment").performClick()
        composeRule.waitForIdle()
        assertEquals(10L, paymentRevId)
        assertEquals(75.25, paymentAmount!!, 0.001)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun revenueManualAndPaymentDialogs_dismissCleanlyWithoutCallbacks_at412dp() {
        val rev11 = samplePendingRevenue(id = 11L, totalAmount = 100.0, receivedAmount = 0.0)
        var savedCount = 0
        var paidCount = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                RevenueScreen(
                    uiState = RevenueUiState(
                        revenues = listOf(rev11),
                        eligibleBatchReimbursementIds = setOf(11L),
                        isLoading = false
                    ),
                    onSaveManualRevenue = { _, _, _, _, _, _, _ -> savedCount++ },
                    onRecordPayment = { _, _, _, _ -> paidCount++ },
                    onDeleteRevenue = {},
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_add_manual_revenue").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_manual_revenue").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_cancel_manual_revenue").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_manual_revenue").assertDoesNotExist()
        assertEquals(0, savedCount)

        composeRule.onNodeWithTag("btn_pay_revenue_11").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_record_revenue_payment").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_cancel_record_revenue_payment").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_record_revenue_payment").assertDoesNotExist()
        assertEquals(0, paidCount)
    }

    @Test
    fun financialExpenseEditorDialog_createAndEditPreserveCategoriesDueDateDatePickerAndSubmitLock_at360dp() {
        val existingExpense = FinancialEntryEntity(
            id = 20L,
            timestamp = 1_760_000_000_000L,
            category = FinancialExpenseCategory.IPVA.id,
            description = "IPVA Parcela 1",
            amount = 420.50,
            isPaid = true,
            notes = "Cota única"
        )
        var uiState by mutableStateOf(
            FinancialUiState(
                isLoading = false,
                manualExpenses = listOf(existingExpense),
                isSubmitting = false
            )
        )

        var savedEditingEntry: FinancialEntryEntity? = null
        var savedCategory: FinancialExpenseCategory? = null
        var savedDesc: String? = null
        var savedAmountRaw: String? = null
        var savedIsPaid: Boolean? = null
        var savedDueDateMs: Long? = null
        var savedNotes: String? = null

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                FinancialExpensesScreen(
                    uiState = uiState,
                    onSetPeriodFilter = {},
                    onSetCustomDateRange = { _, _ -> },
                    onSetFilterMode = {},
                    onSetCategoryFilter = {},
                    onSaveManualExpense = { editing, cat, desc, amtRaw, _, paid, dueMs, notes ->
                        savedEditingEntry = editing
                        savedCategory = cat
                        savedDesc = desc
                        savedAmountRaw = amtRaw
                        savedIsPaid = paid
                        savedDueDateMs = dueMs
                        savedNotes = notes
                    },
                    onDeleteManualExpense = {},
                    onTogglePaidStatus = {},
                    onNavigateBack = {},
                    onDismissMessage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_financial_manual_expenses").performClick()
        composeRule.waitForIdle()

        // #39 Criação de nova despesa financeira
        composeRule.onNodeWithTag("btn_add_financial_expense").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_financial_expense_editor").assertIsDisplayed()

        val saveBounds = composeRule.onNodeWithTag("btn_save_expense").getUnclippedBoundsInRoot()
        val cancelBounds = composeRule.onNodeWithTag("btn_cancel_expense").getUnclippedBoundsInRoot()
        assertTrue((saveBounds.bottom - saveBounds.top) >= 48.dp)
        assertTrue((cancelBounds.bottom - cancelBounds.top) >= 48.dp)

        val seguroChip = composeRule.onNodeWithTag("editor_cat_seguro")
        val chipBounds = seguroChip.getUnclippedBoundsInRoot()
        assertTrue((chipBounds.bottom - chipBounds.top) >= 48.dp)
        seguroChip.performClick()

        editableFieldInside("input_expense_description").performScrollTo().performTextReplacement("Seguro Anual")
        editableFieldInside("input_expense_amount").performScrollTo().performTextReplacement("1850,40")

        // Date picker de lançamento abre e fecha sem perder estado do formulário
        val datePickerBounds = composeRule.onNodeWithTag("btn_expense_date_picker").performScrollTo().getUnclippedBoundsInRoot()
        assertTrue((datePickerBounds.bottom - datePickerBounds.top) >= 48.dp)
        composeRule.onNodeWithTag("btn_expense_date_picker").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithText("CONFIRMAR").performClick()
        composeRule.waitForIdle()

        // Desmarca "Despesa já paga" -> exibe seletor de vencimento previsto (>= 48dp)
        composeRule.onNodeWithTag("checkbox_expense_paid").performScrollTo().performClick()
        composeRule.waitForIdle()
        val duePicker = composeRule.onNodeWithTag("btn_expense_due_date_picker").performScrollTo()
        duePicker.assertIsDisplayed()
        val dueBounds = duePicker.getUnclippedBoundsInRoot()
        assertTrue((dueBounds.bottom - dueBounds.top) >= 48.dp)

        editableFieldInside("input_expense_notes").performScrollTo().performTextReplacement("Apólice 2026")
        composeRule.onNodeWithTag("btn_save_expense").performClick()
        composeRule.waitForIdle()

        assertNull(savedEditingEntry)
        assertEquals(FinancialExpenseCategory.SEGURO, savedCategory)
        assertEquals("Seguro Anual", savedDesc)
        assertEquals("1850,40", savedAmountRaw)
        assertFalse(savedIsPaid!!)
        assertNotNull(savedDueDateMs)
        assertEquals("Apólice 2026", savedNotes)

        // #39 Edição de despesa existente + bloqueio por isSubmitting
        composeRule.onNodeWithTag("btn_edit_expense_20").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_financial_expense_editor").assertIsDisplayed()
        composeRule.onNodeWithText("EDITAR DESPESA").assertIsDisplayed()
        editableFieldInside("input_expense_description").assertTextContains("IPVA Parcela 1")

        uiState = uiState.copy(isSubmitting = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_expense").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_cancel_expense").assertIsNotEnabled()

        uiState = uiState.copy(isSubmitting = false)
        composeRule.waitForIdle()
        editableFieldInside("input_expense_description").performScrollTo().performTextReplacement("IPVA Quitacao")
        composeRule.onNodeWithTag("btn_save_expense").assertIsEnabled().performClick()
        composeRule.waitForIdle()

        assertEquals(20L, savedEditingEntry?.id)
        assertEquals("IPVA Quitacao", savedDesc)
        assertTrue(savedIsPaid!!)
        assertNull(savedDueDateMs)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun financialExpenseEditorDialog_rendersAndCancelsCleanly_at412dp() {
        var saveCount = 0
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                FinancialExpensesScreen(
                    uiState = FinancialUiState(isLoading = false),
                    onSetPeriodFilter = {},
                    onSetCustomDateRange = { _, _ -> },
                    onSetFilterMode = {},
                    onSetCategoryFilter = {},
                    onSaveManualExpense = { _, _, _, _, _, _, _, _ -> saveCount++ },
                    onDeleteManualExpense = {},
                    onTogglePaidStatus = {},
                    onNavigateBack = {},
                    onDismissMessage = {}
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("tab_financial_manual_expenses").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_add_financial_expense").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_financial_expense_editor").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_cancel_expense").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_financial_expense_editor").assertDoesNotExist()
        assertEquals(0, saveCount)
    }

    @Test
    fun historicalAdxImportDialog_preservesAllPhasesDryRunLocksAndCompletion_at360dp() {
        var uiState by mutableStateOf(
            HistoricalImportUiState(
                isDialogOpen = true,
                phase = HistoricalImportPhase.AWAITING_FILE
            )
        )
        var pickClicks = 0
        var simulateClicks = 0
        var confirmClicks = 0
        var dismissClicks = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                HistoricalAdxImportDialog(
                    state = uiState,
                    onPickFile = { pickClicks++ },
                    onResimulate = { simulateClicks++ },
                    onConfirmImport = { confirmClicks++ },
                    onDismiss = { dismissClicks++ }
                )
            }
        }

        composeRule.waitForIdle()
        // Etapa 1: AWAITING_FILE -> confirmar bloqueado, selecionar arquivo habilitado
        composeRule.onNodeWithTag("historical_import_dialog").assertIsDisplayed()
        composeRule.onNodeWithTag("historical_import_phase_label").assertIsDisplayed()
        composeRule.onNodeWithText("ETAPA 1/9").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_historical_confirm").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_historical_select_file").assertIsEnabled().performClick()
        assertEquals(1, pickClicks)

        // Etapa 6 com bloqueio: conflitos visíveis e confirmar desabilitado
        uiState = HistoricalImportUiState(
            isDialogOpen = true,
            phase = HistoricalImportPhase.READY_FOR_CONFIRMATION,
            selectedUri = Uri.parse("content://backups/v9.json"),
            selectedFileName = "autovex_v9_backup.json",
            dryRunReport = sampleDryRunReport(blockingReasons = listOf("Placa do veículo diverge do banco ativo."))
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("ETAPA 6/9").assertIsDisplayed()
        composeRule.onNodeWithTag("historical_dry_run_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("historical_dry_run_conflicts").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_historical_confirm").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_historical_simulate").performScrollTo().assertIsEnabled().performClick()
        assertEquals(1, simulateClicks)

        // Etapa 6 pronto para confirmação: confirmar >= 48dp e habilitado
        uiState = uiState.copy(dryRunReport = sampleDryRunReport(blockingReasons = emptyList()))
        composeRule.waitForIdle()
        val confirmBtn = composeRule.onNodeWithTag("btn_historical_confirm")
        val confirmBounds = confirmBtn.getUnclippedBoundsInRoot()
        assertTrue((confirmBounds.bottom - confirmBounds.top) >= 48.dp)
        confirmBtn.assertIsEnabled().performClick()
        assertEquals(1, confirmClicks)

        // Etapa 7: IMPORTING / isWorking -> progress visível, botões desabilitados
        uiState = uiState.copy(
            phase = HistoricalImportPhase.IMPORTING,
            isWorking = true
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("historical_import_progress").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_historical_confirm").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_historical_cancel").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_historical_select_file").performScrollTo().assertIsNotEnabled()

        // Etapa 8: COMPLETED -> resumo de commit e ação única CONCLUIR >= 48dp
        uiState = HistoricalImportUiState(
            isDialogOpen = true,
            phase = HistoricalImportPhase.COMPLETED,
            selectedUri = Uri.parse("content://backups/v9.json"),
            selectedFileName = "autovex_v9_backup.json",
            commitResult = HistoricalImportCommitResult(
                sourceLabel = "autovex_v9_backup.json",
                sourceSchemaVersion = 9,
                insertedCount = 38,
                reusedExistingCount = 2,
                updatedSeedCount = 1,
                preservedSyncUuidsCount = 2,
                assignedNewSyncUuidsCount = 38,
                associatedLinksCount = 14,
                excludedLocalInsertedCount = 2,
                totalActiveFinancialCoreInDb = 40,
                safetyBackupPath = "/tmp/safety.db",
                completedAtMillis = 1_760_000_050_000L
            ),
            isWorking = false
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("historical_import_success_card").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_historical_cancel").assertDoesNotExist()
        val doneBtn = composeRule.onNodeWithTag("btn_historical_done")
        val doneBounds = doneBtn.getUnclippedBoundsInRoot()
        assertTrue((doneBounds.bottom - doneBounds.top) >= 48.dp)
        doneBtn.assertIsEnabled().performClick()
        assertEquals(1, dismissClicks)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun historicalAdxImportDialog_displaysDiagnosticErrorAndCancelAction_at412dp() {
        var dismissed = 0
        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                HistoricalAdxImportDialog(
                    state = HistoricalImportUiState(
                        isDialogOpen = true,
                        phase = HistoricalImportPhase.FAILED,
                        selectedUri = Uri.parse("content://backups/corrupted.json"),
                        selectedFileName = "corrupted.json",
                        errorDiagnostic = "SHA-256 inválido no arquivo PORTABLE_SAF."
                    ),
                    onPickFile = {},
                    onResimulate = {},
                    onConfirmImport = {},
                    onDismiss = { dismissed++ }
                )
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("historical_import_dialog").assertIsDisplayed()
        composeRule.onNodeWithText("ETAPA 9/9").assertIsDisplayed()
        composeRule.onNodeWithTag("historical_import_error_box").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("SHA-256 inválido no arquivo PORTABLE_SAF.").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_historical_confirm").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_historical_cancel").assertIsEnabled().performClick()
        assertEquals(1, dismissed)
    }
}
