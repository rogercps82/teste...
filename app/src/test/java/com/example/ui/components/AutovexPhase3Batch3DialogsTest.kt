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
import com.example.core.pdf.GeneratedTripPdf
import com.example.core.pdf.TripPdfModality
import com.example.database.entity.RevenueEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.AmbiguousTollAlert
import com.example.domain.model.TollManualField
import com.example.domain.model.TollOcrFailureReason
import com.example.domain.model.TollOcrStatus
import com.example.domain.model.TollPaymentMethod
import com.example.domain.model.TollTicketOcrResult
import com.example.domain.model.TripReimbursementSummary
import com.example.domain.model.VeloeTollParser
import com.example.features.tolls.ManualTollEntryUiState
import com.example.features.tolls.TollManualEntryDialog
import com.example.features.tolls.TollPassageEditorDialog
import com.example.features.trips.EditTripDialog
import com.example.features.trips.FinishTripDialog
import com.example.features.trips.TripManagementScreen
import com.example.features.trips.TripModuleTab
import com.example.features.trips.TripReimbursementsSection
import com.example.features.trips.TripReportsSection
import com.example.features.trips.TripUiState
import com.example.ui.theme.AutovexTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class, qualifiers = "w360dp-h800dp-280dpi")
class AutovexPhase3Batch3DialogsTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun editableFieldInside(tag: String) = composeRule.onNode(
        hasAnyAncestor(hasTestTag(tag)) and
            SemanticsMatcher("EditableText") { node ->
                node.config.getOrNull(SemanticsProperties.EditableText) != null
            },
        useUnmergedTree = true
    )

    private fun sampleWorkTrip(
        id: Long = 10L,
        origin: String = "Garagem / Base",
        destination: String = "Cliente Campinas",
        startOdo: Double = 50_000.0,
        endOdo: Double? = 50_120.0,
        startTs: Long = 1_760_000_000_000L,
        endTs: Long? = 1_760_007_200_000L,
        isResidence: Boolean = false
    ) = TripEntryEntity(
        id = id,
        vehicleId = 1L,
        startTimestamp = startTs,
        endTimestamp = endTs,
        origin = origin,
        destination = destination,
        startOdometer = startOdo,
        endOdometer = endOdo,
        purpose = "TRABALHO",
        ratePerKm = 1.15,
        isResidence = isResidence,
        notes = "Visita técnica"
    )

    @Test
    fun startTripAndHomeAddressDialogs_validateCallbacksAndTouchTargets_at360dp() {
        var startedOrigin: String? = null
        var startedDest: String? = null
        var startedOdo: Double? = null
        var startedPurpose: String? = null
        var startedRate: Double? = null
        var startedResidence: Boolean? = null
        var startedNotes: String? = null
        var savedHome: String? = null

        val uiState = TripUiState(
            isLoading = false,
            suggestedOrigin = "Base Central",
            suggestedStartOdometer = 42_300.0,
            defaultRatePerKm = 1.10,
            homeAddress = "Rua das Acácias, 100"
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                TripManagementScreen(
                    uiState = uiState,
                    onStartTrip = { org, dst, odo, purp, rate, res, notes ->
                        startedOrigin = org
                        startedDest = dst
                        startedOdo = odo
                        startedPurpose = purp
                        startedRate = rate
                        startedResidence = res
                        startedNotes = notes
                    },
                    onFinishTripWithDayCheck = { _, _, _ -> },
                    onSetHomeAddress = { savedHome = it },
                    onMarkDayClosed = {},
                    onUnmarkDayClosed = {},
                    onSetShowDayClosedSummary = {},
                    onDeleteTrip = {},
                    onNavigateBack = {}
                )
            }
        }

        composeRule.waitForIdle()

        // #33 HomeAddressDialog
        composeRule.onNodeWithTag("btn_home_address").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_home_address").assertIsDisplayed()
        val saveHomeBounds = composeRule.onNodeWithTag("btn_save_home_address").getUnclippedBoundsInRoot()
        assertTrue((saveHomeBounds.bottom - saveHomeBounds.top) >= 48.dp)
        editableFieldInside("input_home_address").performTextReplacement("Av. Paulista, 1500")
        composeRule.onNodeWithTag("btn_save_home_address").performClick()
        composeRule.waitForIdle()
        assertEquals("Av. Paulista, 1500", savedHome)

        // #30 StartTripDialog
        composeRule.onNodeWithTag("btn_start_new_trip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_start_trip").assertIsDisplayed()

        val confirmStartBounds = composeRule.onNodeWithTag("btn_confirm_start_trip").getUnclippedBoundsInRoot()
        assertTrue((confirmStartBounds.bottom - confirmStartBounds.top) >= 48.dp)

        // Destino vazio -> erro inline
        composeRule.onNodeWithTag("btn_confirm_start_trip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("start_trip_error_text").performScrollTo().assertIsDisplayed()
        assertEquals(null, startedDest)

        // Selecionar PESSOAL e depois retornar para TRABALHO + Usar Residência
        val personalChipBounds = composeRule.onNodeWithTag("chip_start_purpose_pessoal").getUnclippedBoundsInRoot()
        assertTrue((personalChipBounds.bottom - personalChipBounds.top) >= 48.dp)
        composeRule.onNodeWithTag("chip_start_purpose_pessoal").performClick()
        composeRule.onNodeWithTag("chip_start_purpose_trabalho").performClick()

        composeRule.onNodeWithText("Usar Residência: Rua das Acácias, 100").performScrollTo().performClick()
        editableFieldInside("input_start_odometer").performScrollTo().performTextReplacement("42350")
        editableFieldInside("input_start_notes").performScrollTo().performTextReplacement("Retorno")
        composeRule.onNodeWithTag("btn_confirm_start_trip").performClick()
        composeRule.waitForIdle()

        assertEquals("Base Central", startedOrigin)
        assertEquals("Rua das Acácias, 100", startedDest)
        assertEquals(42_350.0, startedOdo!!, 0.01)
        assertEquals("TRABALHO", startedPurpose)
        assertEquals(1.10, startedRate!!, 0.01)
        assertTrue(startedResidence!!)
        assertEquals("Retorno", startedNotes)
    }

    @Test
    fun finishAndEditTripDialogs_validateFieldsPreserveCloseDayAndDateTimeControls_at360dp() {
        var mode by mutableStateOf(0)
        val activeTrip = sampleWorkTrip(
            id = 21L,
            endOdo = null,
            endTs = null,
            isResidence = true
        )
        val completedTrip = sampleWorkTrip(id = 22L)
        var finishedOdo: Double? = null
        var finishedCloseDay: Boolean? = null
        var savedEditedTrip: TripEntryEntity? = null
        var dismissedCount = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                if (mode == 0) {
                    FinishTripDialog(
                        activeTrip = activeTrip,
                        currentVehicleOdometer = 50_080.0,
                        onDismiss = { dismissedCount++ },
                        onConfirm = { odo, closeDay ->
                            finishedOdo = odo
                            finishedCloseDay = closeDay
                        }
                    )
                } else {
                    EditTripDialog(
                        trip = completedTrip,
                        homeAddress = "Rua Alfa, 50",
                        onDismiss = { dismissedCount++ },
                        onSave = { savedEditedTrip = it }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // #31 FinishTripDialog
        composeRule.onNodeWithTag("dialog_finish_trip").assertIsDisplayed()
        editableFieldInside("input_finish_end_odometer").performTextReplacement("49900")
        composeRule.onNodeWithTag("btn_confirm_finish_trip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("finish_trip_error_text").performScrollTo().assertIsDisplayed()
        assertEquals(null, finishedOdo)

        val noChipBounds = composeRule.onNodeWithTag("chip_finish_close_day_no").performScrollTo().getUnclippedBoundsInRoot()
        assertTrue((noChipBounds.bottom - noChipBounds.top) >= 48.dp)
        composeRule.onNodeWithTag("chip_finish_close_day_no").performClick()
        editableFieldInside("input_finish_end_odometer").performScrollTo().performTextReplacement("50115")
        composeRule.onNodeWithTag("btn_confirm_finish_trip").performClick()
        composeRule.waitForIdle()
        assertEquals(50_115.0, finishedOdo!!, 0.01)
        assertFalse(finishedCloseDay!!)

        // #32 EditTripDialog
        mode = 1
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_edit_trip").assertIsDisplayed()

        // Destino vazio -> erro inline
        editableFieldInside("input_edit_trip_destination").performScrollTo().performTextReplacement("")
        composeRule.onNodeWithTag("btn_save_edited_trip").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("edit_trip_error_text").performScrollTo().assertIsDisplayed()

        // Ativar checkbox de data/hora -> exibe botões com >= 48dp
        composeRule.onNodeWithTag("chk_edit_trip_datetime").performScrollTo().performClick()
        composeRule.waitForIdle()
        val startDateBtn = composeRule.onNodeWithTag("btn_edit_start_date").performScrollTo()
        startDateBtn.assertIsDisplayed()
        val dateBounds = startDateBtn.getUnclippedBoundsInRoot()
        assertTrue((dateBounds.bottom - dateBounds.top) >= 48.dp)

        editableFieldInside("input_edit_trip_destination").performScrollTo().performTextReplacement("Cliente Jundiaí")
        editableFieldInside("input_edit_trip_end_odo").performScrollTo().performTextReplacement("50145")
        composeRule.onNodeWithTag("btn_save_edited_trip").performClick()
        composeRule.waitForIdle()
        assertEquals("Cliente Jundiaí", savedEditedTrip?.destination)
        assertEquals(50_145.0, savedEditedTrip?.endOdometer ?: 0.0, 0.01)

        composeRule.onNodeWithTag("btn_cancel_edited_trip").performClick()
        assertEquals(1, dismissedCount)
    }

    @Test
    fun reimbursementBatchPaymentAndAmbiguousTollDialogs_workEndToEnd_at360dp() {
        val rev1 = RevenueEntryEntity(
            id = 101L,
            category = "KM_REIMBURSEMENT",
            description = "Garagem -> Campinas",
            totalAmount = 150.0,
            receivedAmount = 20.0,
            status = "PARCIALMENTE_RECEBIDA"
        )
        val trip1 = sampleWorkTrip(id = 31L, destination = "Campinas")
        val trip2 = sampleWorkTrip(id = 32L, destination = "Sorocaba")
        val toll = TollEntryEntity(
            id = 401L,
            passageTimestamp = 1_760_003_600_000L,
            dateText = "15/10/2026",
            timeText = "11:20",
            concessionaire = "CCR AutoBAn",
            highway = "SP-348",
            municipality = "Jundiaí",
            amount = 14.80
        )

        var uiState by mutableStateOf(
            TripUiState(
                selectedTab = TripModuleTab.REEMBOLSOS,
                isLoading = false,
                tripRevenues = listOf(rev1),
                eligibleBatchReimbursementIds = setOf(101L),
                selectedReimbursementIds = setOf(101L),
                selectedReimbursementsTotalAmount = 130.0,
                reimbursementSummary = TripReimbursementSummary(
                    expectedKmAmount = 150.0,
                    expectedTollsAmount = 0.0,
                    totalExpectedAmount = 150.0,
                    totalReceivedAmount = 20.0,
                    totalPendingAmount = 130.0,
                    recoveryPercent = 13.3,
                    pendingCount = 0,
                    requestedCount = 0,
                    partialCount = 1,
                    receivedCount = 0
                ),
                ambiguousTolls = listOf(AmbiguousTollAlert(toll = toll, candidateTrips = listOf(trip1, trip2)))
            )
        )
        var batchNotesReceived: String? = null
        var recordedRevId: Long? = null
        var recordedAmt: Double? = null
        var recordedNotes: String? = null
        var assignedTollId: Long? = null
        var assignedTripId: Long? = null

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                TripReimbursementsSection(
                    uiState = uiState,
                    onRecordPayment = { id, amt, notes ->
                        recordedRevId = id
                        recordedAmt = amt
                        recordedNotes = notes
                    },
                    onDeletePayment = {},
                    onAssignAmbiguousToll = { tId, tripId ->
                        assignedTollId = tId
                        assignedTripId = tripId
                    },
                    onSyncTollsRetroactively = {},
                    onConfirmBatchPayment = { batchNotesReceived = it }
                )
            }
        }

        composeRule.waitForIdle()

        // #44 Ambiguous Toll Link Dialog
        composeRule.onNodeWithText("15/10/2026 11:20 • CCR AutoBAn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_ambiguous_toll").assertIsDisplayed()
        composeRule.onNodeWithTag("btn_close_ambiguous_toll").assertIsDisplayed()
        val tripBtn = composeRule.onNodeWithTag("btn_assign_ambiguous_trip_32")
        val tripBounds = tripBtn.getUnclippedBoundsInRoot()
        assertTrue((tripBounds.bottom - tripBounds.top) >= 48.dp)
        tripBtn.performClick()
        composeRule.waitForIdle()
        assertEquals(401L, assignedTollId)
        assertEquals(32L, assignedTripId)

        // #34 Batch Confirm Dialog (inclui bloqueio durante isProcessingBatchPayment)
        composeRule.onNodeWithTag("btn_batch_register_payment").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_confirm_batch_payment").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_batch_count").assertIsDisplayed()
        composeRule.onNodeWithTag("dialog_batch_total").assertIsDisplayed()

        uiState = uiState.copy(isProcessingBatchPayment = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_confirm_batch_payment").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_cancel_batch_payment").assertIsNotEnabled()

        uiState = uiState.copy(isProcessingBatchPayment = false)
        composeRule.waitForIdle()
        editableFieldInside("input_batch_payment_notes").performScrollTo().performTextReplacement("Lote Quinzena 1")
        composeRule.onNodeWithTag("btn_confirm_batch_payment").assertIsEnabled().performClick()
        composeRule.waitForIdle()
        assertEquals("Lote Quinzena 1", batchNotesReceived)

        // #35 Individual Payment Dialog
        composeRule.onNodeWithTag("btn_record_payment_101").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_record_payment").assertIsDisplayed()

        editableFieldInside("input_payment_amount").performTextReplacement("200")
        composeRule.onNodeWithTag("btn_confirm_record_payment").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("payment_dialog_error_text").assertIsDisplayed()
        assertEquals(null, recordedRevId)

        editableFieldInside("input_payment_amount").performTextReplacement("50.00")
        editableFieldInside("input_payment_notes").performTextReplacement("Depósito PIX")
        composeRule.onNodeWithTag("btn_confirm_record_payment").performClick()
        composeRule.waitForIdle()
        assertEquals(101L, recordedRevId)
        assertEquals(50.0, recordedAmt!!, 0.01)
        assertEquals("Depósito PIX", recordedNotes)
    }

    @Test
    fun generatedPdfDialog_displaysMetadataActionsAndSingleCloseButton_at360dp() {
        var dismissed = 0
        val samplePdf = GeneratedTripPdf(
            modality = TripPdfModality.FINANCIAL_REPORT,
            file = File("/tmp/autovex_financeiro_test.pdf"),
            contentUri = Uri.parse("content://com.example.fileprovider/pdfs/test.pdf"),
            pageCount = 2,
            recordCount = 0
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                TripReportsSection(
                    uiState = TripUiState(
                        isLoading = false,
                        generatedPdf = samplePdf
                    ),
                    onSelectReportCategory = {},
                    onGeneratePdf = {},
                    onSavePdfToUri = { _, _ -> },
                    onDismissGeneratedPdf = { dismissed++ },
                    onOpenTripDetail = {}
                )
            }
        }

        composeRule.waitForIdle()
        // #45 Generated PDF Ready Dialog
        composeRule.onNodeWithTag("dialog_generated_pdf").assertIsDisplayed()
        composeRule.onNodeWithText("autovex_financeiro_test.pdf", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("período vazio", substring = true).assertIsDisplayed()
        composeRule.onNodeWithTag("btn_open_generated_pdf").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_share_generated_pdf").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("btn_save_generated_pdf_saf").performScrollTo().assertIsDisplayed()

        val closeBtn = composeRule.onNodeWithTag("btn_close_generated_pdf")
        val closeBounds = closeBtn.getUnclippedBoundsInRoot()
        assertTrue((closeBounds.bottom - closeBounds.top) >= 48.dp)
        closeBtn.performClick()
        composeRule.waitForIdle()
        assertEquals(1, dismissed)
    }

    @Test
    fun manualTollEntryAndOcrDetailsDialogs_preserveLocksDiagnosticsAndSubmission_at360dp() {
        val ocrResult = TollTicketOcrResult(
            status = TollOcrStatus.NEEDS_REVIEW,
            failureReason = TollOcrFailureReason.PARTIAL_RECOGNITION,
            diagnosticMessage = "Praça com baixa nitidez",
            imageAccessed = true,
            decodeCompleted = true,
            ocrExecuted = true,
            textIdentified = true,
            recognizedLinesCount = 8,
            identifiedFieldsCount = 4,
            dateText = "15/10/2026",
            timeText = "09:45",
            concessionaire = "CCR ViaOeste",
            amountText = "11,20",
            fieldsNeedingReview = setOf(TollManualField.PLAZA, TollManualField.HIGHWAY)
        )

        var state by mutableStateOf(
            ManualTollEntryUiState(
                isOpen = true,
                dateText = "15/10/2026",
                timeText = "09:45",
                concessionaire = "CCR ViaOeste",
                highway = "SP-280",
                plaza = "Barueri",
                amountRaw = "11,20",
                paymentMethod = TollPaymentMethod.DINHEIRO,
                ocrStatus = TollOcrStatus.NEEDS_REVIEW,
                lastOcrResult = ocrResult,
                showOcrDetailsDialog = false,
                fieldsNeedingReview = setOf(TollManualField.PLAZA),
                formError = "Valor inválido de teste"
            )
        )
        var submitted = 0
        var dismissed = 0

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                TollManualEntryDialog(
                    state = state,
                    onDismiss = { dismissed++ },
                    onDateChanged = { state = state.copy(dateText = it) },
                    onTimeChanged = { state = state.copy(timeText = it) },
                    onHighwayChanged = { state = state.copy(highway = it) },
                    onPlazaChanged = { state = state.copy(plaza = it) },
                    onConcessionaireChanged = { state = state.copy(concessionaire = it) },
                    onAmountChanged = { state = state.copy(amountRaw = it) },
                    onPaymentMethodChanged = { state = state.copy(paymentMethod = it) },
                    onTripSelected = { state = state.copy(selectedTripId = it) },
                    onReimbursableChanged = { state = state.copy(isReimbursable = it) },
                    onProcessTicketOcr = { _, _ -> },
                    onNotifyError = {},
                    onSubmit = { submitted++ },
                    onShowOcrDetails = { state = state.copy(showOcrDetailsDialog = true) },
                    onDismissOcrDetails = { state = state.copy(showOcrDetailsDialog = false) }
                )
            }
        }

        composeRule.waitForIdle()
        // #40 TollManualEntryDialog
        composeRule.onNodeWithTag("dialog_manual_toll_entry").assertIsDisplayed()
        composeRule.onNodeWithTag("banner_ocr_status").assertIsDisplayed()
        composeRule.onNodeWithTag("manual_toll_error_text").performScrollTo().assertIsDisplayed()

        // Abrir #46 TollOcrDetailsDialog
        composeRule.onNodeWithTag("btn_ocr_details").performScrollTo().performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("dialog_ocr_details").assertIsDisplayed()
        composeRule.onNodeWithText("1. RESULTADO DO PROCESSAMENTO").assertIsDisplayed()
        composeRule.onNodeWithText("Praça com baixa nitidez").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("2. CAMPOS IDENTIFICADOS").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("3. CAMPOS PENDENTES DE REVISÃO").performScrollTo().assertIsDisplayed()

        composeRule.onNodeWithTag("btn_close_ocr_details").performClick()
        composeRule.waitForIdle()
        assertFalse(state.showOcrDetailsDialog)

        // Chip pagamento >= 48dp e seleção PIX
        val pixChip = composeRule.onNodeWithTag("chip_payment_PIX").performScrollTo()
        val pixBounds = pixChip.getUnclippedBoundsInRoot()
        assertTrue((pixBounds.bottom - pixBounds.top) >= 48.dp)
        pixChip.performClick()
        composeRule.waitForIdle()
        assertEquals(TollPaymentMethod.PIX, state.paymentMethod)

        // Bloqueio durante isSaving
        state = state.copy(isSaving = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_manual_toll").assertIsNotEnabled()
        composeRule.onNodeWithTag("btn_cancel_manual_toll").assertIsNotEnabled()

        state = state.copy(isSaving = false)
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("btn_save_manual_toll").assertIsEnabled().performClick()
        assertEquals(1, submitted)
    }

    @Test
    @Config(qualifiers = "w412dp-h915dp-420dpi")
    fun tollPassageEditorDialog_supportsPdfAndManualOriginModes_at412dp() {
        var manualMode by mutableStateOf(false)
        var pdfSavedCity: String? = null
        var manualSavedPlaza: String? = null
        var manualSavedMethod: String? = null
        var manualSavedTripId: Long? = null
        var manualSavedReimbursed: Boolean? = null
        val workTrip = sampleWorkTrip(
            id = 77L,
            destination = "Cliente Limeira",
            startTs = VeloeTollParser.parsePassageTimestamp("15/10/2026", "10:00")!!,
            endTs = VeloeTollParser.parsePassageTimestamp("15/10/2026", "11:30")!!
        )

        composeRule.setContent {
            AutovexTheme(motionEnabledOverride = false) {
                if (!manualMode) {
                    TollPassageEditorDialog(
                        title = "EDITAR PASSAGEM VELOE",
                        initialDateText = "15/10/2026",
                        initialTimeText = "10:30",
                        initialConcessionaire = "CCR AutoBAn",
                        initialHighway = "SP-348",
                        initialMunicipality = "Campinas",
                        initialAmountRaw = "15.40",
                        initialIsPaid = true,
                        initialIsReimbursable = true,
                        showReimbursedToggle = true,
                        initialIsReimbursed = false,
                        isManualOrigin = false,
                        onDismiss = {},
                        onConfirm = { _, _, _, _, municipality, _, _, _, _ ->
                            pdfSavedCity = municipality
                        }
                    )
                } else {
                    TollPassageEditorDialog(
                        title = "EDITAR PEDÁGIO MANUAL",
                        initialDateText = "15/10/2026",
                        initialTimeText = "10:30",
                        initialConcessionaire = "Intervias",
                        initialHighway = "SP-147",
                        initialMunicipality = "",
                        initialAmountRaw = "12.90",
                        initialIsPaid = true,
                        initialIsReimbursable = true,
                        showReimbursedToggle = true,
                        initialIsReimbursed = false,
                        isManualOrigin = true,
                        initialPlaza = "Iracemápolis",
                        initialPaymentMethod = "Dinheiro",
                        initialTripId = null,
                        finishedWorkTrips = listOf(workTrip),
                        onDismiss = {},
                        onConfirmWithManualExtras = { _, _, _, _, _, plaza, method, _, _, _, reimbursed, tripId ->
                            manualSavedPlaza = plaza
                            manualSavedMethod = method
                            manualSavedReimbursed = reimbursed
                            manualSavedTripId = tripId
                        },
                        onConfirm = { _, _, _, _, _, _, _, _, _ -> }
                    )
                }
            }
        }

        composeRule.waitForIdle()
        // #41 modo PDF
        composeRule.onNodeWithTag("dialog_toll_passage_editor").assertIsDisplayed()
        editableFieldInside("input_toll_municipality").performScrollTo().performTextReplacement("Valinhos")
        composeRule.onNodeWithTag("btn_save_toll_editor").performClick()
        composeRule.waitForIdle()
        assertEquals("Valinhos", pdfSavedCity)

        // #41 modo Manual com extras
        manualMode = true
        composeRule.waitForIdle()
        editableFieldInside("input_toll_plaza").performScrollTo().performTextReplacement("Limeira Sul")
        composeRule.onNodeWithTag("chip_edit_payment_CREDIT_CARD").performScrollTo().performClick()
        composeRule.onNodeWithTag("edit_trip_option_77").performScrollTo().performClick()
        composeRule.onNodeWithTag("chk_toll_editor_reimbursed").performScrollTo().performClick()
        composeRule.onNodeWithTag("btn_save_toll_editor").performClick()
        composeRule.waitForIdle()

        assertEquals("Limeira Sul", manualSavedPlaza)
        assertEquals("Cartão de crédito", manualSavedMethod)
        assertEquals(true, manualSavedReimbursed)
        assertEquals(77L, manualSavedTripId)
    }
}
