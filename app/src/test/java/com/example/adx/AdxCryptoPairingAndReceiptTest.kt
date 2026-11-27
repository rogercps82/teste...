package com.example.adx

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.data.repository.FinancialRepositoryImpl
import com.example.data.repository.VehicleRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.domain.model.Vehicle
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.math.BigDecimal

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AdxCryptoPairingAndReceiptTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var prefs: PreferencesManager
    private lateinit var keyProvider: TestAdxKeyProvider
    private lateinit var pairingManager: AdxPairingManager
    private lateinit var exporter: AdxPackageExporter
    private lateinit var receiptProcessor: AdxReceiptProcessor
    private lateinit var vexFinSigner: TestVexFinReceiptSigner
    private lateinit var outputDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        prefs = PreferencesManager(context)
        keyProvider = TestAdxKeyProvider()
        pairingManager = AdxPairingManager(database, keyProvider)
        outputDir = File(context.cacheDir, "adx_receipt_test_${System.nanoTime()}").apply { mkdirs() }
        exporter = AdxPackageExporter(context, database, keyProvider, pairingManager, outputDir)
        receiptProcessor = AdxReceiptProcessor(context, database, pairingManager)
        vexFinSigner = TestVexFinReceiptSigner()
    }

    @After
    fun tearDown() {
        database.close()
        outputDir.deleteRecursively()
    }

    @Test
    fun canonicalJson_isDeterministic_normalizesNumbers_andRejectsNaNAndInfinity() {
        val doc1 = AdxCanonicalJson.obj {
            put("z", 10L)
            put("a", "texto")
            putDecimal("negZero", -0.0)
            putDecimal("dec", BigDecimal("12.500"))
            putDecimal("intDec", BigDecimal("100.00"))
        }
        val doc2 = AdxCanonicalJson.obj {
            put("intDec", 100L)
            putDecimal("dec", BigDecimal("12.5"))
            putDecimal("negZero", 0.0)
            put("a", "texto")
            put("z", 10L)
        }

        val json1 = AdxCanonicalJson.serialize(doc1)
        val json2 = AdxCanonicalJson.serialize(doc2)
        assertEquals(json1, json2)
        assertEquals("""{"a":"texto","dec":12.5,"intDec":100,"negZero":0,"z":10}""", json1)
        assertEquals(12345L, AdxCanonicalJson.doubleToCents(123.45))

        val nanError = runCatching { AdxCanonicalJson.decimalFromDouble(Double.NaN) }
        val infError = runCatching { AdxCanonicalJson.decimalFromDouble(Double.POSITIVE_INFINITY) }
        assertTrue(nanError.isFailure)
        assertTrue(infError.isFailure)
    }

    @Test
    fun offlinePairing_validatesFingerprint_blocksSilentOverwrite_supportsExplicitReplaceAndRevoke() = runBlocking {
        val localIdentity = pairingManager.ensureLocalIdentity()
        assertTrue(AdxCryptoManager.isValidSha256Hex(localIdentity.fingerprintSha256))

        val wrongFp = pairingManager.registerTrustedVexFinKey(
            publicKeySpkiBase64 = vexFinSigner.publicKeySpkiBase64,
            expectedFingerprint = "0".repeat(64)
        )
        assertTrue(wrongFp.isFailure)

        val selfPair = pairingManager.registerTrustedVexFinKey(
            publicKeySpkiBase64 = localIdentity.publicKeySpkiBase64,
            expectedFingerprint = localIdentity.fingerprintSha256
        )
        assertTrue(selfPair.isFailure)

        val paired1 = pairingManager.registerTrustedVexFinKey(
            publicKeySpkiBase64 = vexFinSigner.publicKeySpkiBase64,
            expectedFingerprint = vexFinSigner.fingerprintSha256
        ).getOrThrow()
        assertEquals(vexFinSigner.fingerprintSha256, paired1.fingerprintSha256)

        val secondSigner = TestVexFinReceiptSigner()
        val silentOverwrite = pairingManager.registerTrustedVexFinKey(
            publicKeySpkiBase64 = secondSigner.publicKeySpkiBase64,
            expectedFingerprint = secondSigner.fingerprintSha256,
            allowReplaceExisting = false
        )
        assertTrue(silentOverwrite.isFailure)
        assertEquals(vexFinSigner.fingerprintSha256, pairingManager.getActiveTrustedVexFinKey()!!.fingerprintSha256)

        val replaced = pairingManager.registerTrustedVexFinKey(
            publicKeySpkiBase64 = secondSigner.publicKeySpkiBase64,
            expectedFingerprint = secondSigner.fingerprintSha256,
            allowReplaceExisting = true
        ).getOrThrow()
        assertEquals(secondSigner.fingerprintSha256, replaced.fingerprintSha256)
        assertNull(pairingManager.findTrustedVexFinKeyByFingerprint(vexFinSigner.fingerprintSha256))
        assertNotNull(pairingManager.findTrustedVexFinKeyByFingerprint(secondSigner.fingerprintSha256))

        assertTrue(pairingManager.revokeTrustedVexFinKey().getOrThrow())
        assertNull(pairingManager.getActiveTrustedVexFinKey())
    }

    @Test
    fun receiptConsumption_confirmedAdvancesCursor_partialAckStopsBeforeGapAndRecovers_rejectedKeepsCursor() = runBlocking {
        pairingManager.ensureLocalIdentity()
        pairingManager.registerTrustedVexFinKey(
            publicKeySpkiBase64 = vexFinSigner.publicKeySpkiBase64,
            expectedFingerprint = vexFinSigner.fingerprintSha256
        ).getOrThrow()

        val vehicleRepo = VehicleRepositoryImpl(database, prefs)
        val financialRepo = FinancialRepositoryImpl(database)

        vehicleRepo.saveVehicle(
            Vehicle(id = 1L, brand = "Fiat", model = "Pulse", year = 2025, plate = "REC-0001", initialOdometer = 100.0, currentOdometer = 100.0)
        )
        financialRepo.addManualExpense("PARKING", "Estac 1", 20.0, 1_700_001_000_000L, true, null, "")
        financialRepo.addManualExpense("WASH", "Lavagem", 50.0, 1_700_002_000_000L, true, null, "")

        val pkg1 = exporter.exportIncrementalPackage().getOrThrow()
        val outboxItems = database.adxDao().getAllOutboxItemsSync()
        assertEquals(3, outboxItems.size)
        val item1 = outboxItems[0]
        val item2 = outboxItems[1]
        val item3 = outboxItems[2]

        // 1. PARTIAL_ACK: seq 1 CONFIRMED, seq 2 CONFLICT, seq 3 CONFIRMED
        // Cursor contínuo DEVE avançar APENAS para seq 1 (parando antes da lacuna seq 2!)
        val partialJson = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-partial-1",
            packageId = pkg1.packageHistory.packageId,
            traceId = pkg1.packageHistory.traceId,
            packageDigest = pkg1.rootDigest,
            overallStatus = "PARTIAL_ACK",
            confirmedCursor = item3.changeSeq,
            items = listOf(
                TestVexFinReceiptSigner.ReceiptItemInput(changeId = item1.changeId, changeSequence = item1.changeSeq, status = "CONFIRMED"),
                TestVexFinReceiptSigner.ReceiptItemInput(changeId = item2.changeId, changeSequence = item2.changeSeq, status = "CONFLICT", code = "CLOSED_PERIOD", message = "Período fechado no VexFin"),
                TestVexFinReceiptSigner.ReceiptItemInput(changeId = item3.changeId, changeSequence = item3.changeSeq, status = "CONFIRMED")
            )
        )
        val partialResult = receiptProcessor.processReceiptBytes(partialJson.toString().toByteArray(Charsets.UTF_8)).getOrThrow()
        assertEquals(AdxProtocol.PKG_STATUS_PARTIAL_ACK, partialResult.overallStatus)
        assertEquals(0L, partialResult.previousConfirmedCursor)
        assertEquals(item1.changeSeq, partialResult.newConfirmedCursor)
        assertEquals(2, partialResult.acceptedCount)
        assertEquals(1, partialResult.conflictCount)
        assertEquals(item1.changeSeq, database.adxDao().getCursorState()!!.lastConfirmedChangeSeq)

        val storedConflict = database.adxDao().getOutboxItemByChangeId(item2.changeId)!!
        assertEquals(AdxProtocol.ACK_CONFLICT, storedConflict.ackStatus)
        assertEquals("CLOSED_PERIOD", storedConflict.ackCode)
        assertEquals("Período fechado no VexFin", storedConflict.ackMessage)
        assertEquals(AdxProtocol.PKG_STATUS_PARTIAL_ACK, database.adxDao().getPackageById(pkg1.packageHistory.packageId)!!.status)

        // 2. Reenfileiramento + novo pacote INCREMENTAL + recibo CONFIRMED fecha a lacuna e avança cursor até seq 3!
        assertEquals(1, database.adxDao().requeueRejectedAndConflictItems())
        val pkg2 = exporter.exportIncrementalPackage().getOrThrow()
        val confirmJson = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-confirm-2",
            packageId = pkg2.packageHistory.packageId,
            traceId = pkg2.packageHistory.traceId,
            packageDigest = pkg2.rootDigest,
            overallStatus = "CONFIRMED",
            confirmedCursor = item3.changeSeq,
            items = listOf(
                TestVexFinReceiptSigner.ReceiptItemInput(changeId = item2.changeId, changeSequence = item2.changeSeq, status = "CONFIRMED")
            )
        )
        val confirmResult = receiptProcessor.processReceiptBytes(confirmJson.toString().toByteArray(Charsets.UTF_8)).getOrThrow()
        assertEquals(AdxProtocol.PKG_STATUS_CONFIRMED, confirmResult.overallStatus)
        assertEquals(item1.changeSeq, confirmResult.previousConfirmedCursor)
        assertEquals(item3.changeSeq, confirmResult.newConfirmedCursor)
        assertEquals(item3.changeSeq, database.adxDao().getCursorState()!!.lastConfirmedChangeSeq)
        assertEquals(AdxProtocol.PKG_STATUS_CONFIRMED, database.adxDao().getPackageById(pkg2.packageHistory.packageId)!!.status)

        // 3. Novo item com recibo REJECTED mantém cursor inalterado em seq 3
        financialRepo.addManualExpense("OTHER", "Desp 4", 15.0, 1_700_003_000_000L, true, null, "")
        val pkg3 = exporter.exportIncrementalPackage().getOrThrow()
        val rejectedJson = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-rejected-3",
            packageId = pkg3.packageHistory.packageId,
            traceId = pkg3.packageHistory.traceId,
            packageDigest = pkg3.rootDigest,
            overallStatus = "REJECTED",
            confirmedCursor = item3.changeSeq,
            diagnosticMessage = "Validação fiscal falhou"
        )
        val rejResult = receiptProcessor.processReceiptBytes(rejectedJson.toString().toByteArray(Charsets.UTF_8)).getOrThrow()
        assertEquals(AdxProtocol.PKG_STATUS_REJECTED, rejResult.overallStatus)
        assertEquals(item3.changeSeq, rejResult.newConfirmedCursor)
        assertEquals(item3.changeSeq, database.adxDao().getCursorState()!!.lastConfirmedChangeSeq)
    }

    @Test
    fun receiptSecurity_rejectsTampered_invalidSignature_unknownRevokedKey_wrongMetadata_replay_oversized_malformed() = runBlocking {
        pairingManager.ensureLocalIdentity()
        pairingManager.registerTrustedVexFinKey(
            publicKeySpkiBase64 = vexFinSigner.publicKeySpkiBase64,
            expectedFingerprint = vexFinSigner.fingerprintSha256
        ).getOrThrow()

        val vehicleRepo = VehicleRepositoryImpl(database, prefs)
        vehicleRepo.saveVehicle(
            Vehicle(id = 1L, brand = "Ford", model = "Territory", year = 2025, plate = "SEC-0001", initialOdometer = 10.0, currentOdometer = 10.0)
        )
        val pkg = exporter.exportIncrementalPackage().getOrThrow()
        val item = database.adxDao().getAllOutboxItemsSync().single()

        assertTrue(receiptProcessor.processReceiptBytes("{invalid-json".toByteArray()).isFailure)

        val oversized = ByteArray(AdxProtocol.MAX_RECEIPT_BYTES + 16) { ' '.code.toByte() }
        assertTrue(receiptProcessor.processReceiptBytes(oversized).isFailure)

        val badSig = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-badsig",
            packageId = pkg.packageHistory.packageId,
            traceId = pkg.packageHistory.traceId,
            packageDigest = pkg.rootDigest,
            overallStatus = "CONFIRMED",
            confirmedCursor = item.changeSeq,
            corruptSignature = true
        )
        assertTrue(receiptProcessor.processReceiptBytes(badSig.toString().toByteArray()).isFailure)

        val tampered = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-tampered",
            packageId = pkg.packageHistory.packageId,
            traceId = pkg.packageHistory.traceId,
            packageDigest = pkg.rootDigest,
            overallStatus = "CONFIRMED",
            confirmedCursor = item.changeSeq
        )
        tampered.put("confirmedCursor", 999L)
        assertTrue(receiptProcessor.processReceiptBytes(tampered.toString().toByteArray()).isFailure)

        val unknownSigner = TestVexFinReceiptSigner()
        val unknownReceipt = unknownSigner.buildSignedReceiptJson(
            receiptId = "rcpt-unknown",
            packageId = pkg.packageHistory.packageId,
            traceId = pkg.packageHistory.traceId,
            packageDigest = pkg.rootDigest,
            overallStatus = "CONFIRMED",
            confirmedCursor = item.changeSeq
        )
        assertTrue(receiptProcessor.processReceiptBytes(unknownReceipt.toString().toByteArray()).isFailure)

        val wrongPkg = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-wrongpkg",
            packageId = "00000000-0000-4000-8000-000000000000",
            traceId = pkg.packageHistory.traceId,
            packageDigest = pkg.rootDigest,
            overallStatus = "CONFIRMED",
            confirmedCursor = item.changeSeq
        )
        assertTrue(receiptProcessor.processReceiptBytes(wrongPkg.toString().toByteArray()).isFailure)

        val wrongTrace = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-wrongtrace",
            packageId = pkg.packageHistory.packageId,
            traceId = "99999999-9999-4999-8999-999999999999",
            packageDigest = pkg.rootDigest,
            overallStatus = "CONFIRMED",
            confirmedCursor = item.changeSeq
        )
        assertTrue(receiptProcessor.processReceiptBytes(wrongTrace.toString().toByteArray()).isFailure)

        val wrongDigest = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-wrongdigest",
            packageId = pkg.packageHistory.packageId,
            traceId = pkg.packageHistory.traceId,
            packageDigest = "a".repeat(64),
            overallStatus = "CONFIRMED",
            confirmedCursor = item.changeSeq
        )
        assertTrue(receiptProcessor.processReceiptBytes(wrongDigest.toString().toByteArray()).isFailure)

        assertEquals(0L, database.adxDao().getCursorState()!!.lastConfirmedChangeSeq)

        val validReceipt = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-replay-test",
            packageId = pkg.packageHistory.packageId,
            traceId = pkg.packageHistory.traceId,
            packageDigest = pkg.rootDigest,
            overallStatus = "CONFIRMED",
            confirmedCursor = item.changeSeq,
            items = listOf(TestVexFinReceiptSigner.ReceiptItemInput(changeId = item.changeId, changeSequence = item.changeSeq, status = "CONFIRMED"))
        )
        assertTrue(receiptProcessor.processReceiptBytes(validReceipt.toString().toByteArray()).isSuccess)
        assertEquals(item.changeSeq, database.adxDao().getCursorState()!!.lastConfirmedChangeSeq)

        val replayAttempt = receiptProcessor.processReceiptBytes(validReceipt.toString().toByteArray())
        assertTrue("Replay deveria ser bloqueado", replayAttempt.isFailure)

        pairingManager.revokeTrustedVexFinKey().getOrThrow()
        val afterRevoke = vexFinSigner.buildSignedReceiptJson(
            receiptId = "rcpt-after-revoke",
            packageId = pkg.packageHistory.packageId,
            traceId = pkg.packageHistory.traceId,
            packageDigest = pkg.rootDigest,
            overallStatus = "CONFIRMED",
            confirmedCursor = item.changeSeq
        )
        assertTrue(receiptProcessor.processReceiptBytes(afterRevoke.toString().toByteArray()).isFailure)
    }
}
