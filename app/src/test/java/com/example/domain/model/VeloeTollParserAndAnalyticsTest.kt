package com.example.domain.model

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.example.core.pdf.PdfTextExtractor
import com.example.database.entity.FinancialEntryEntity
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class VeloeTollParserAndAnalyticsTest {

    @Before
    fun initPdfBox() {
        PDFBoxResourceLoader.init(ApplicationProvider.getApplicationContext())
    }

    private fun buildPdfBytes(pagesLines: List<List<String>>): ByteArray {
        PDDocument().use { doc ->
            pagesLines.forEach { lines ->
                val page = PDPage()
                doc.addPage(page)
                PDPageContentStream(doc, page).use { cs ->
                    cs.beginText()
                    cs.setFont(PDType1Font.HELVETICA, 10f)
                    cs.newLineAtOffset(40f, 750f)
                    lines.forEachIndexed { idx, line ->
                        if (idx > 0) cs.newLineAtOffset(0f, -15f)
                        cs.showText(line)
                    }
                    cs.endText()
                }
            }
            val baos = ByteArrayOutputStream()
            doc.save(baos)
            return baos.toByteArray()
        }
    }

    @Test
    fun extractAndParse_multiPageAndWrappedLines_preservesExactConcessionaireAndCapturesUnparsed() {
        val pdfBytes = buildPdfBytes(
            listOf(
                listOf(
                    "VELOE EXTRATO SEMANAL DE PEDAGIOS",
                    "Periodo: 01/04/2026 a 07/04/2026",
                    "01/04/2026 07:45 CCR AutoBAn S.A. SP-348 km 56 Jundiai - SP 2 eixos Passeio R$ 13,40",
                    "02/04/2026 18:10 Ecovias dos Imigrantes S/A SP-160 Sentido Sul",
                    "Sao Bernardo do Campo - SP Rodagem Simples Cat 1 R$ 36,80",
                    "03/04/2026 Linha incompleta sem valor - Jundiai - SP"
                ),
                listOf(
                    "VELOE EXTRATO SEMANAL - PAGINA 2",
                    "04/04/2026 11:22 Concessionaria Rota das Bandeiras S.A. SP-065 Itatiba - SP R$ 11,90",
                    "01/04/2026 07:45 CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 13,40",
                    "Total da fatura R$ 75,50"
                )
            )
        )

        val extraction = PdfTextExtractor.extractFromBytes(
            bytes = pdfBytes,
            fileName = "veloe_semana_14.pdf"
        ).getOrThrow()

        assertEquals(2, extraction.pageCount)
        assertFalse(extraction.isImageOnlyOrEmptyText)

        val draft = VeloeTollParser.buildDocumentDraft(
            extraction = extraction,
            existingBatches = emptyList(),
            existingEntries = emptyList()
        )

        assertEquals(TollDocumentStatus.WARNING_UNPARSED, draft.status)
        assertEquals(4, draft.passages.size)
        assertEquals(1, draft.unparsedLines.size)
        assertEquals(75.50, draft.reportedTotalAmount!!, 0.001)

        val p1 = draft.passages[0]
        assertEquals("01/04/2026", p1.dateText)
        assertEquals("07:45", p1.timeText)
        assertEquals("CCR AutoBAn S.A.", p1.concessionaire)
        assertEquals("SP-348", p1.highway)
        assertEquals("Jundiai", p1.municipality)
        assertEquals(13.40, p1.amount, 0.001)

        // Linha quebrada em duas linhas na página 1 deve ser agrupada e limpa de metadados proibidos
        val p2 = draft.passages[1]
        assertEquals("02/04/2026", p2.dateText)
        assertEquals("18:10", p2.timeText)
        assertEquals("Ecovias dos Imigrantes S/A", p2.concessionaire)
        assertEquals("SP-160", p2.highway)
        assertEquals(36.80, p2.amount, 0.001)
        assertFalse(p2.concessionaire.contains("Simples", ignoreCase = true))
        assertFalse(p2.municipality.contains("Rodagem", ignoreCase = true))

        // Página 2 mantém nome exato da concessionária e detecta duplicidade intra-PDF
        val p3 = draft.passages[2]
        assertEquals(2, p3.pageNumber)
        assertEquals("Concessionaria Rota das Bandeiras S.A.", p3.concessionaire)
        assertEquals("SP-065", p3.highway)
        assertEquals("Itatiba", p3.municipality)
        assertEquals(11.90, p3.amount, 0.001)

        val dupIntra = draft.passages[3]
        assertEquals(TollDuplicateStatus.INTRA_PDF, dupIntra.duplicateStatus)

        val unparsed = draft.unparsedLines.first()
        assertEquals("03/04/2026", unparsed.partialDateText)
        assertTrue(unparsed.rawText.contains("Linha incompleta"))
    }

    @Test
    fun extractAndParse_variousPdfTotalsAndSummariesNeverGeneratePassagesOrUnparsedLines() {
        val pdfBytes = buildPdfBytes(
            listOf(
                listOf(
                    "VELOE EXTRATO SEMANAL",
                    "Periodo: 01/04/2026 a 07/04/2026",
                    "01/04/2026 08:15 CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 13,40",
                    "02/04/2026 14:20 Ecovias S.A. SP-160 Cubatao - SP R$ 36,80",
                    "Subtotal R$ 50,20",
                    "Resumo Financeiro - R$ 50,20",
                    "Total de Pedagios R$ 50,20",
                    "Fechamento do Relatorio:",
                    "R$ 50,20",
                    "Total R$ 50,20",
                    "01/04/2026 a 07/04/2026   R$ 50,20"
                )
            )
        )

        val extraction = PdfTextExtractor.extractFromBytes(pdfBytes, "fechamento.pdf").getOrThrow()
        val draft = VeloeTollParser.buildDocumentDraft(
            extraction = extraction,
            existingBatches = emptyList(),
            existingEntries = emptyList()
        )

        assertEquals(TollDocumentStatus.READY, draft.status)
        assertEquals(2, draft.passages.size)
        assertTrue("Summary/total lines must never appear in unparsedLines", draft.unparsedLines.isEmpty())
        assertEquals(50.20, draft.passages.sumOf { it.amount }, 0.001)
        assertEquals(50.20, draft.reportedTotalAmount!!, 0.001)
    }

    @Test
    fun extractAndParse_realOrphanPassageWithoutDateOrTimeStillFlaggedWhileClosingTotalAboveOrBelowExcluded() {
        val pdfBytes = buildPdfBytes(
            listOf(
                listOf(
                    "01/04/2026 08:00 CCR AutoBAn S.A. SP-348 Jundiai - SP R$ 13,40",
                    // Passagem verdadeira com problema de leitura (sem data/horário), mas com rodovia e valor
                    "Concessionaria Arteris Fernao Dias BR-381 Mairipora - SP R$ 2,90",
                    // Fechamento imediatamente após passagem incompleta não pode ser absorvido
                    "02/04/2026 CCR ViaOeste SP-280 Barueri - SP",
                    "Total Geral R$ 16,30"
                )
            )
        )

        val extraction = PdfTextExtractor.extractFromBytes(pdfBytes, "misto.pdf").getOrThrow()
        val draft = VeloeTollParser.buildDocumentDraft(
            extraction = extraction,
            existingBatches = emptyList(),
            existingEntries = emptyList()
        )

        assertEquals(1, draft.passages.size)
        assertEquals(13.40, draft.passages.sumOf { it.amount }, 0.001)
        assertEquals(16.30, draft.reportedTotalAmount!!, 0.001)

        // Ambas as linhas verdadeiras incompletas foram preservadas para revisão; Total Geral não!
        assertEquals(2, draft.unparsedLines.size)
        assertTrue(draft.unparsedLines.any { it.rawText.contains("BR-381") })
        assertTrue(draft.unparsedLines.any { it.rawText.contains("SP-280") })
        assertFalse(draft.unparsedLines.any { it.rawText.contains("Total Geral", ignoreCase = true) })
    }

    @Test
    fun extractAndParse_imageOnlyPdfWithoutTextLayer_returnsFailedImageOnlyHonestly() {
        val emptyTextPdfBytes = buildPdfBytes(listOf(emptyList()))
        val extraction = PdfTextExtractor.extractFromBytes(
            bytes = emptyTextPdfBytes,
            fileName = "escaneado.pdf"
        ).getOrThrow()

        assertTrue(extraction.isImageOnlyOrEmptyText)
        val draft = VeloeTollParser.buildDocumentDraft(
            extraction = extraction,
            existingBatches = emptyList(),
            existingEntries = emptyList()
        )
        assertEquals(TollDocumentStatus.FAILED_IMAGE_ONLY, draft.status)
        assertNotNull(draft.errorMessage)
        assertTrue(draft.errorMessage!!.contains("OCR", ignoreCase = true))
        assertFalse(draft.canSave)
    }

    @Test
    fun buildDocumentDraft_detectsDuplicateAgainstExistingDatabaseWithoutAutoDeleting() {
        val pdfBytes = buildPdfBytes(
            listOf(
                listOf("05/04/2026 09:30 Concessionaria Ecovias S.A. SP-150 Cubatao - SP R$ 35,20")
            )
        )
        val extraction = PdfTextExtractor.extractFromBytes(pdfBytes, "extrato_rep.pdf").getOrThrow()
        val existingTimestamp = VeloeTollParser.parsePassageTimestamp("05/04/2026", "09:30")!!
        val existingEntry = TollEntryEntity(
            id = 99L,
            batchId = 1L,
            batchCode = "VEL-202604-001",
            sourcePdfName = "antigo.pdf",
            passageTimestamp = existingTimestamp,
            dateText = "05/04/2026",
            timeText = "09:30",
            concessionaire = "Concessionaria Ecovias S.A.",
            highway = "SP-150",
            municipality = "Cubatao",
            amount = 35.20
        )

        val draft = VeloeTollParser.buildDocumentDraft(
            extraction = extraction,
            existingBatches = emptyList(),
            existingEntries = listOf(existingEntry)
        )

        assertEquals(1, draft.passages.size)
        assertEquals(TollDuplicateStatus.EXISTING_DB, draft.passages.first().duplicateStatus)
        assertTrue(draft.passages.first().duplicateNote!!.contains("VEL-202604-001"))
    }

    @Test
    fun analyticsEngine_combinableFiltersAndEightChartSeriesWorkWithRealDataAndEmptyStates() {
        val ts1 = VeloeTollParser.parsePassageTimestamp("01/04/2026", "08:00")!!
        val ts2 = VeloeTollParser.parsePassageTimestamp("02/04/2026", "14:00")!!
        val ts3 = VeloeTollParser.parsePassageTimestamp("10/03/2026", "19:00")!!

        val e1 = TollEntryEntity(
            id = 1L, batchId = 1L, batchCode = "L1", sourcePdfName = "a.pdf",
            passageTimestamp = ts1, dateText = "01/04/2026", timeText = "08:00",
            concessionaire = "CCR AutoBAn S.A.", highway = "SP-348", municipality = "Jundiaí",
            amount = 13.40, isPaid = true, isReimbursable = true, isReimbursed = false
        )
        val e2 = TollEntryEntity(
            id = 2L, batchId = 1L, batchCode = "L1", sourcePdfName = "a.pdf",
            passageTimestamp = ts2, dateText = "02/04/2026", timeText = "14:00",
            concessionaire = "CCR AutoBAn S.A.", highway = "SP-330", municipality = "Campinas",
            amount = 16.60, isPaid = true, isReimbursable = true, isReimbursed = true
        )
        val e3 = TollEntryEntity(
            id = 3L, batchId = 2L, batchCode = "L2", sourcePdfName = "b.pdf",
            passageTimestamp = ts3, dateText = "10/03/2026", timeText = "19:00",
            concessionaire = "Ecovias S.A.", highway = "SP-160", municipality = "Cubatão",
            amount = 36.80, isPaid = true, isReimbursable = false, isReimbursed = false
        )
        val all = listOf(e1, e2, e3)

        val filterCombined = TollFilterState(
            searchQuery = "AutoBAn",
            selectedConcessionaire = "CCR AutoBAn S.A.",
            selectedHighway = "SP-348",
            selectedMunicipality = "Jundiaí",
            minAmount = 10.0,
            maxAmount = 20.0
        )
        val filtered = TollAnalyticsEngine.applyFilters(all, filterCombined, nowMs = ts2 + 86_400_000L)
        assertEquals(listOf(e1), filtered)

        val reportAll = TollAnalyticsEngine.evaluateAnalytics(all, all, TollFilterState(), nowMs = ts2 + 86_400_000L)
        assertEquals(66.80, reportAll.consolidated.totalAccumulatedAmount, 0.001)
        assertEquals(3, reportAll.consolidated.totalPassagesCount)
        assertTrue(reportAll.dailySpendSeries.isNotEmpty())
        assertTrue(reportAll.weeklySpendSeries.isNotEmpty())
        assertTrue(reportAll.monthlySpendSeries.isNotEmpty())
        assertEquals(2, reportAll.spendByConcessionaire.size)
        assertEquals(3, reportAll.spendByMunicipality.size)
        assertTrue(reportAll.passageCountByPeriod.isNotEmpty())
        assertEquals(2, reportAll.historicalEvolutionSeries.size)
        assertNotNull(reportAll.periodComparison)

        val emptyReport = TollAnalyticsEngine.evaluateAnalytics(emptyList(), emptyList(), TollFilterState())
        assertEquals(0, emptyReport.consolidated.totalPassagesCount)
        assertTrue(emptyReport.dailySpendSeries.isEmpty())
        assertTrue(emptyReport.spendByConcessionaire.isEmpty())
    }

    @Test
    fun tollsStrictlyExcludedFromRealVehicleCostPerKmAndOperationalMetrics() {
        val vehicle = Vehicle(
            id = 1L,
            brand = "AUTOVEX",
            model = "GT",
            year = 2026,
            plate = "AVX-001",
            fuelType = "Flex",
            tankCapacityLiters = 50.0,
            initialOdometer = 10000.0,
            currentOdometer = 11000.0
        )
        val fuel = listOf(
            FuelEntryEntity(
                id = 1L, timestamp = 1_700_000_000_000L, odometer = 11000.0,
                liters = 50.0, pricePerLiter = 6.0, totalPrice = 300.0,
                fuelType = "Gasolina Comum", isFullTank = true
            )
        )
        val maint = listOf(
            MaintenanceEntryEntity(
                id = 1L, timestamp = 1_700_050_000_000L, odometer = 11000.0,
                title = "Óleo", serviceType = "PREVENTIVE", cost = 200.0, isCompleted = true
            )
        )
        val financial = listOf(
            FinancialEntryEntity(
                id = 1L, timestamp = 1_700_060_000_000L, category = "INSURANCE",
                description = "Seguro", amount = 500.0, isPaid = true
            )
        )

        val baselineCost = AutovexIntelligenceEngine.calculateRealVehicleCost(vehicle, fuel, maint, financial)
        val baselineAnalysis = RealVehicleCostEngine.evaluate(fuel, maint, financial)

        // Mesmo que haja pedágios legados com categoria TOLL/PEDAGIO ou R$ 500 em toll_entries, Custo Real / km é idêntico (R$ 1000 / 1000 km = R$ 1,00/km)
        val financialWithLegacyTollTag = financial + FinancialEntryEntity(
            id = 2L, timestamp = 1_700_070_000_000L, category = "TOLL",
            description = "Pedágio legado", amount = 500.0, isPaid = true
        )
        val afterCost = AutovexIntelligenceEngine.calculateRealVehicleCost(vehicle, fuel, maint, financialWithLegacyTollTag)
        val afterAnalysis = RealVehicleCostEngine.evaluate(fuel, maint, financialWithLegacyTollTag)

        assertEquals(1.0, baselineCost.realCostPerKm!!, 0.0001)
        assertEquals(baselineCost.realCostPerKm!!, afterCost.realCostPerKm!!, 0.0001)
        assertEquals(baselineCost.totalVehicleCost, afterCost.totalVehicleCost, 0.001)
        assertEquals(baselineAnalysis.accumulatedPaidTotal, afterAnalysis.accumulatedPaidTotal, 0.001)

        // Resumo de pedágios funciona em paralelo de forma totalmente isolada
        val tollSummary = TollAnalyticsEngine.buildReimbursableSummary(
            listOf(
                TollEntryEntity(
                    id = 1L, batchId = 1L, batchCode = "B1", sourcePdfName = "v.pdf",
                    passageTimestamp = 1_700_070_000_000L, dateText = "15/11/2023", timeText = "10:00",
                    concessionaire = "CCR", highway = "SP-348", municipality = "Campinas",
                    amount = 250.0, isPaid = true, isReimbursable = true, isReimbursed = false
                )
            )
        )
        assertEquals(250.0, tollSummary.reimbursableAmount, 0.001)
        assertEquals(250.0, tollSummary.pendingReimbursementAmount, 0.001)
    }

    @Test
    fun analyticsEngine_usesCentExactBigDecimalMathAndValueWeightedReimbursementPercentage() {
        val ts = VeloeTollParser.parsePassageTimestamp("05/04/2026", "10:00")!!
        // 2 passagens: R$ 90,00 reembolsada + R$ 10,00 pendente => 90,0% em valor (não 50% por contagem!)
        val e1 = TollEntryEntity(
            id = 1L, batchId = 1L, batchCode = "L1", sourcePdfName = "a.pdf",
            passageTimestamp = ts, dateText = "05/04/2026", timeText = "10:00",
            concessionaire = "CCR", highway = "SP-348", municipality = "Campinas",
            amount = 90.00, isPaid = true, isReimbursable = true, isReimbursed = true
        )
        val e2 = TollEntryEntity(
            id = 2L, batchId = 1L, batchCode = "L1", sourcePdfName = "a.pdf",
            passageTimestamp = ts + 60_000L, dateText = "05/04/2026", timeText = "10:01",
            concessionaire = "Ecovias", highway = "SP-160", municipality = "Cubatão",
            amount = 10.00, isPaid = true, isReimbursable = true, isReimbursed = false
        )
        // Testa também soma decimal exata sem erro de ponto flutuante binário (0.10 + 0.20 == 0.30)
        assertEquals(0.30, TollAnalyticsEngine.sumMoney(listOf(0.10, 0.20)), 0.0)

        val report = TollAnalyticsEngine.evaluateAnalytics(
            allEntries = listOf(e1, e2),
            filteredEntries = listOf(e1, e2),
            filterState = TollFilterState(),
            batches = listOf(
                TollImportBatchEntity(
                    id = 1L, batchCode = "L1", sourceFileName = "a.pdf", sourceFileSha256 = "sha1",
                    storedPdfPath = "", weekStartMs = ts, weekEndMs = ts, weekLabel = "Sem 01",
                    pageCount = 1, reportedTotalAmount = 100.00, reportedTotalLabel = "Total"
                )
            )
        )

        assertEquals(90.0, report.smartDashboard.reimbursedPercentByValue, 0.001)
        assertEquals(100.00, report.smartDashboard.paidTotalAmount, 0.0)
        assertEquals(90.00, report.smartDashboard.reimbursedTotalAmount, 0.0)
        assertEquals(10.00, report.smartDashboard.pendingReimbursementAmount, 0.0)
        assertEquals(1, report.smartDashboard.partiallyReimbursedReportsCount)
        assertEquals(0, report.smartDashboard.fullyReimbursedReportsCount)
        assertEquals(0, report.smartDashboard.awaitingReimbursementReportsCount)

        val reimbSummary = TollAnalyticsEngine.buildReimbursableSummary(listOf(e1, e2))
        assertEquals(90.0, reimbSummary.reimbursedPercentByValue, 0.001)
    }

    @Test
    fun analyticsEngine_auditReconciliationHandlesMatchDivergenceAndMissingPdfTotalWithoutSilentMutation() {
        val ts = VeloeTollParser.parsePassageTimestamp("06/04/2026", "08:00")!!
        val batchMatch = TollImportBatchEntity(
            id = 1L, batchCode = "L1", sourceFileName = "ok.pdf", sourceFileSha256 = "s1",
            storedPdfPath = "", weekStartMs = ts, weekEndMs = ts, weekLabel = "Sem 1",
            pageCount = 1, reportedTotalAmount = 25.00, reportedTotalLabel = "Total"
        )
        val batchDivergent = TollImportBatchEntity(
            id = 2L, batchCode = "L2", sourceFileName = "div.pdf", sourceFileSha256 = "s2",
            storedPdfPath = "", weekStartMs = ts, weekEndMs = ts, weekLabel = "Sem 2",
            pageCount = 1, reportedTotalAmount = 50.00, reportedTotalLabel = "Total"
        )
        val batchNoTotal = TollImportBatchEntity(
            id = 3L, batchCode = "L3", sourceFileName = "sem_total.pdf", sourceFileSha256 = "s3",
            storedPdfPath = "", weekStartMs = ts, weekEndMs = ts, weekLabel = "Sem 3",
            pageCount = 1, reportedTotalAmount = null, reportedTotalLabel = null
        )
        val entries = listOf(
            TollEntryEntity(id = 1L, batchId = 1L, batchCode = "L1", sourcePdfName = "ok.pdf", passageTimestamp = ts, dateText = "06/04/2026", timeText = "08:00", concessionaire = "CCR", highway = "SP-348", municipality = "Jundiaí", amount = 25.00),
            TollEntryEntity(id = 2L, batchId = 2L, batchCode = "L2", sourcePdfName = "div.pdf", passageTimestamp = ts, dateText = "06/04/2026", timeText = "09:00", concessionaire = "Ecovias", highway = "SP-160", municipality = "Cubatão", amount = 30.00),
            TollEntryEntity(id = 3L, batchId = 3L, batchCode = "L3", sourcePdfName = "sem_total.pdf", passageTimestamp = ts, dateText = "06/04/2026", timeText = "10:00", concessionaire = "Rota", highway = "Não informada", municipality = "Itatiba", amount = 12.00)
        )

        val overview = TollAnalyticsEngine.buildAuditOverview(
            batches = listOf(batchMatch, batchDivergent, batchNoTotal),
            allEntries = entries
        )

        assertEquals(3, overview.reportAudits.size)
        assertEquals(1, overview.reportsMatchedCount)
        assertEquals(2, overview.reportsWithIssuesCount) // L2 divergence + L3 incomplete highway
        assertEquals(1, overview.reportsUnavailableCount) // L3 without reportedTotalAmount

        val auditDiv = overview.reportAudits.first { it.batchId == 2L }
        assertTrue(auditDiv.reconciliationAvailable)
        assertFalse(auditDiv.matchesPdfTotal)
        assertEquals(-20.00, auditDiv.differenceAmount, 0.001)
        assertTrue(auditDiv.hasAnyInconsistency)

        val auditNoTotal = overview.reportAudits.first { it.batchId == 3L }
        assertFalse(auditNoTotal.reconciliationAvailable)
        assertTrue(auditNoTotal.flaggedEntryIds.contains(3L))
    }

    @Test
    fun analyticsEngine_monthlyComparisonGroupsStrictlyByPassageDateNotImportedAt() {
        val marTs = VeloeTollParser.parsePassageTimestamp("15/03/2026", "09:00")!!
        val aprTs1 = VeloeTollParser.parsePassageTimestamp("04/04/2026", "11:00")!!
        val aprTs2 = VeloeTollParser.parsePassageTimestamp("18/04/2026", "16:30")!!
        // Simulando passagens de março e abril importadas juntas em maio (createdAt em maio!)
        val importedInMay = VeloeTollParser.parsePassageTimestamp("10/05/2026", "12:00")!!

        val eMar = TollEntryEntity(
            id = 1L, batchId = 1L, batchCode = "L1", sourcePdfName = "mar.pdf",
            passageTimestamp = marTs, dateText = "15/03/2026", timeText = "09:00",
            concessionaire = "CCR", highway = "SP-348", municipality = "Jundiaí",
            amount = 40.00, isPaid = true, isReimbursable = true, isReimbursed = true,
            createdAt = importedInMay, updatedAt = importedInMay
        )
        val eApr1 = TollEntryEntity(
            id = 2L, batchId = 2L, batchCode = "L2", sourcePdfName = "apr.pdf",
            passageTimestamp = aprTs1, dateText = "04/04/2026", timeText = "11:00",
            concessionaire = "Ecovias", highway = "SP-160", municipality = "Cubatão",
            amount = 50.00, isPaid = true, isReimbursable = true, isReimbursed = true,
            createdAt = importedInMay, updatedAt = importedInMay
        )
        val eApr2 = TollEntryEntity(
            id = 3L, batchId = 2L, batchCode = "L2", sourcePdfName = "apr.pdf",
            passageTimestamp = aprTs2, dateText = "18/04/2026", timeText = "16:30",
            concessionaire = "Ecovias", highway = "SP-160", municipality = "Cubatão",
            amount = 50.00, isPaid = true, isReimbursable = true, isReimbursed = false,
            createdAt = importedInMay, updatedAt = importedInMay
        )

        val rows = TollAnalyticsEngine.buildMonthlyComparisons(listOf(eMar, eApr1, eApr2))
        assertEquals(listOf("2026-03", "2026-04"), rows.map { it.monthKey })
        assertEquals(40.00, rows[0].spentAmount, 0.001)
        assertEquals(100.0, rows[0].reimbursedPercentByValue, 0.001)
        assertEquals(100.00, rows[1].spentAmount, 0.001)
        assertEquals(50.00, rows[1].reimbursedAmount, 0.001)
        assertEquals(50.00, rows[1].pendingAmount, 0.001)
        assertEquals(50.0, rows[1].reimbursedPercentByValue, 0.001)
        assertEquals(60.00, rows[1].previousMonthDeltaAmount!!, 0.001)
        assertEquals(150.0, rows[1].previousMonthDeltaPercent!!, 0.001)

        val twoMonths = TollAnalyticsEngine.compareTwoMonths(rows, "2026-03", "2026-04")!!
        assertEquals(60.00, twoMonths.spentDeltaAmount, 0.001)
        assertEquals(1, twoMonths.passageCountDelta)
    }

    @Test
    fun duplicatePdfDetector_detectsSha256AndEquivalentPassages_whileAllowingSameFilenameWithDifferentContent() {
        val ts1 = VeloeTollParser.parsePassageTimestamp("01/04/2026", "08:00")!!
        val existingBatch = TollImportBatchEntity(
            id = 1L,
            batchCode = "VEL-001",
            sourceFileName = "extrato.pdf",
            sourceFileSha256 = "sha_pdf_original",
            storedPdfPath = "",
            weekStartMs = ts1,
            weekEndMs = ts1,
            weekLabel = "Sem 01",
            pageCount = 1,
            importedAt = 1000L
        )
        val existingEntry = TollEntryEntity(
            id = 1L, batchId = 1L, batchCode = "VEL-001", sourcePdfName = "extrato.pdf",
            passageTimestamp = ts1, dateText = "01/04/2026", timeText = "08:00",
            concessionaire = "CCR AutoBAn S.A.", highway = "SP-348", municipality = "Jundiai",
            amount = 13.40
        )

        val incomingSamePassages = listOf(
            TollPassageDraft(
                passageTimestamp = ts1, dateText = "01/04/2026", timeText = "08:00",
                concessionaire = "CCR AutoBAn S.A.", highway = "SP-348", municipality = "Jundiai",
                amount = 13.40, sourcePdfName = "copia_renomeada.pdf"
            )
        )
        // 1. Detecta por SHA-256 idêntico
        val shaMatch = VeloeTollParser.findDuplicateBatchCandidate(
            extractionSha256 = "sha_pdf_original",
            passages = emptyList(),
            existingBatches = listOf(existingBatch),
            existingEntries = listOf(existingEntry)
        )
        assertNotNull(shaMatch)

        // 2. Detecta por passagens equivalentes mesmo com SHA/nome diferentes
        val sigMatch = VeloeTollParser.findDuplicateBatchCandidate(
            extractionSha256 = "sha_diferente",
            passages = incomingSamePassages,
            existingBatches = listOf(existingBatch),
            existingEntries = listOf(existingEntry)
        )
        assertNotNull(sigMatch)

        // 3. Mesmo nome de arquivo ("extrato.pdf"), mas conteúdo distinto: NÃO deve bloquear como duplicado!
        val tsDifferent = VeloeTollParser.parsePassageTimestamp("15/04/2026", "14:20")!!
        val distinctSameName = listOf(
            TollPassageDraft(
                passageTimestamp = tsDifferent, dateText = "15/04/2026", timeText = "14:20",
                concessionaire = "Ecovias S.A.", highway = "SP-160", municipality = "Cubatao",
                amount = 36.80, sourcePdfName = "extrato.pdf"
            )
        )
        val noMatch = VeloeTollParser.findDuplicateBatchCandidate(
            extractionSha256 = "sha_semana_nova",
            passages = distinctSameName,
            existingBatches = listOf(existingBatch),
            existingEntries = listOf(existingEntry)
        )
        assertEquals(null, noMatch)
    }
}
