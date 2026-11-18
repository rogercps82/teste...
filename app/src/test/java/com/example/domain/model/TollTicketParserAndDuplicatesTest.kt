package com.example.domain.model

import com.example.database.entity.TollEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TollTicketParserAndDuplicatesTest {

    @Test
    fun parseRecognizedText_completeTicket_extractsAllFieldsAsCompleted() {
        val rawReceipt = """
            CCR AutoBAn S.A.
            CNPJ: 02.451.848/0001-62
            Praça: Itupeva
            Rodovia: SP-348 Km 77
            Data: 15/06/2025 14:32:10
            Pagamento: PIX
            Valor Pago: R$ 13,40
        """.trimIndent()

        val result = TollTicketTextParser.parseRecognizedText(rawReceipt)

        assertEquals(TollOcrStatus.COMPLETED, result.status)
        assertTrue(result.fieldsNeedingReview.isEmpty())
        assertEquals("15/06/2025", result.dateText)
        assertEquals("14:32", result.timeText)
        assertEquals("SP-348", result.highway)
        assertEquals("Itupeva", result.plaza)
        assertEquals("CCR AutoBAn S.A.", result.concessionaire)
        assertEquals("13,40", result.amountText)
        assertEquals(TollPaymentMethod.PIX, result.paymentMethodHint)
    }

    @Test
    fun parseRecognizedText_partialTicket_flagsMissingFieldsForReview() {
        val rawReceipt = """
            ECOVIAS DOS IMIGRANTES S.A.
            16/06/2025
            Rodovia SP-160
            TOTAL R$ 36,80
        """.trimIndent()

        val result = TollTicketTextParser.parseRecognizedText(rawReceipt)

        assertEquals(TollOcrStatus.NEEDS_REVIEW, result.status)
        assertEquals("16/06/2025", result.dateText)
        assertEquals("SP-160", result.highway)
        assertEquals("36,80", result.amountText)
        assertTrue(TollManualField.TIME in result.fieldsNeedingReview)
        assertTrue(TollManualField.PLAZA in result.fieldsNeedingReview)
    }

    @Test
    fun parseRecognizedText_blankOrUnreadable_returnsFailedStatus() {
        val blankResult = TollTicketTextParser.parseRecognizedText("   \n  ")
        assertEquals(TollOcrStatus.FAILED, blankResult.status)
        assertEquals(TollManualField.entries.toSet(), blankResult.fieldsNeedingReview)

        val noiseResult = TollTicketTextParser.parseRecognizedText("recibo ilegivel sem numeros")
        assertEquals(TollOcrStatus.FAILED, noiseResult.status)
    }

    @Test
    fun duplicateDetector_detectsManualAndVeloeDuplicatesWithoutFalsePositives() {
        val manualSaved = TollEntryEntity(
            id = 1L,
            batchId = null,
            passageTimestamp = 1_750_000_000_000L,
            dateText = "15/06/2025",
            timeText = "14:30",
            concessionaire = "CCR AutoBAn",
            highway = "SP-348",
            municipality = "",
            plaza = "Itupeva",
            paymentMethod = "Dinheiro",
            entryOrigin = "MANUAL",
            amount = 13.40
        )
        val veloeSaved = TollEntryEntity(
            id = 2L,
            batchId = 10L,
            batchCode = "VEL-2025-06",
            sourcePdfName = "veloe_jun.pdf",
            passageTimestamp = 1_750_010_000_000L,
            dateText = "16/06/2025",
            timeText = "09:10",
            concessionaire = "Ecovias S.A.",
            highway = "SP-160",
            municipality = "São Bernardo",
            entryOrigin = "VELOE_IMPORT",
            amount = 36.80
        )
        val existing = listOf(manualSaved, veloeSaved)

        // 1. Mesmo lançamento manual repetido
        val dupManual = TollDuplicateDetector.findPotentialDuplicates(
            dateText = "15/06/2025",
            timeText = "14:32",
            highway = "SP-348",
            plaza = "Itupeva",
            concessionaire = "CCR AutoBAn",
            amount = 13.40,
            existingEntries = existing
        )
        assertEquals(1, dupManual.size)
        assertEquals(1L, dupManual.single().existingEntry.id)

        // 2. Manual duplicando passagem importada da Veloe
        val dupVeloe = TollDuplicateDetector.findPotentialDuplicates(
            dateText = "16/06/2025",
            timeText = "09:12",
            highway = "SP-160",
            plaza = "Riacho Grande",
            concessionaire = "Ecovias",
            amount = 36.80,
            existingEntries = existing
        )
        assertEquals(1, dupVeloe.size)
        assertEquals(2L, dupVeloe.single().existingEntry.id)

        // 3. Mesmo valor e mesma data, mas praça explicitamente diferente em horário distinto -> NÃO duplica!
        val distinctPlazaSameValue = TollDuplicateDetector.findPotentialDuplicates(
            dateText = "15/06/2025",
            timeText = "15:10",
            highway = "SP-348",
            plaza = "Caieiras",
            concessionaire = "CCR AutoBAn",
            amount = 13.40,
            existingEntries = existing
        )
        assertTrue(distinctPlazaSameValue.isEmpty())

        // 4. Mesmo dia, valor e rodovia, porém 2 horas depois -> NÃO duplica!
        val distantTime = TollDuplicateDetector.findPotentialDuplicates(
            dateText = "16/06/2025",
            timeText = "11:45",
            highway = "SP-160",
            plaza = "",
            concessionaire = "Ecovias",
            amount = 36.80,
            existingEntries = existing
        )
        assertTrue(distantTime.isEmpty())
    }
}
