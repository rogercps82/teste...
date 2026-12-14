package com.example.features.trips

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.pdf.TripPdfExporter
import com.example.core.pdf.TripPdfModality
import com.example.data.repository.RevenueRepositoryImpl
import com.example.data.repository.TripRepositoryImpl
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TollEntryEntity
import com.example.database.entity.TollImportBatchEntity
import com.example.database.entity.TripEntryEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.TripAnalyticsEngine
import com.example.domain.model.TripFilterState
import com.example.domain.model.TripPurposeFilter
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
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class TripAnalyticsAndPdfTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var tripRepository: TripRepositoryImpl
    private lateinit var revenueRepository: RevenueRepositoryImpl

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        tripRepository = TripRepositoryImpl(database)
        revenueRepository = RevenueRepositoryImpl(database)
        runBlocking {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "Telemetry GT",
                    year = 2026,
                    plate = "AVX-2026",
                    initialOdometer = 1000.0,
                    currentOdometer = 2000.0
                )
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun cityNormalization_groupsAccentAndCaseVariationsIntoSingleCity() {
        val now = sameDayMillis(9, 0)
        val t1 = TripEntryEntity(
            id = 1L,
            startTimestamp = now,
            endTimestamp = now + 3_600_000L,
            origin = "Campinas - SP",
            destination = "Av. Paulista - São Paulo / SP",
            startOdometer = 1000.0,
            endOdometer = 1100.0,
            purpose = "TRABALHO",
            ratePerKm = 1.0
        )
        val t2 = TripEntryEntity(
            id = 2L,
            startTimestamp = now + 7_200_000L,
            endTimestamp = now + 10_800_000L,
            origin = "campinas",
            destination = "sao paulo  ",
            startOdometer = 1100.0,
            endOdometer = 1200.0,
            purpose = "TRABALHO",
            ratePerKm = 1.0
        )

        val enriched = TripAnalyticsEngine.enrichTrips(listOf(t1, t2), emptyList(), emptyList())
        val bundle = TripAnalyticsEngine.buildChartsBundle(enriched, enriched, emptyList(), nowMillis = now + 20_000_000L)

        assertEquals(1, bundle.citiesBars.size)
        assertEquals(2, bundle.citiesBars.first().count)
        assertEquals(200.0, bundle.citiesBars.first().value, 0.001)
    }

    @Test
    fun chartsAndFuelCostPerKm_excludesTollsAndComputesAllSixGroups() {
        val now = sameDayMillis(8, 0)
        val trips = listOf(
            TripEntryEntity(
                id = 10L,
                startTimestamp = now,
                endTimestamp = now + 3_600_000L,
                origin = "Campinas",
                destination = "Jundiaí",
                startOdometer = 1000.0,
                endOdometer = 1060.0,
                purpose = "TRABALHO",
                ratePerKm = 1.20
            ),
            TripEntryEntity(
                id = 11L,
                startTimestamp = now + 5_400_000L,
                endTimestamp = now + 7_200_000L,
                origin = "Jundiaí",
                destination = "Campinas",
                startOdometer = 1060.0,
                endOdometer = 1100.0,
                purpose = "PESSOAL",
                ratePerKm = 0.0
            )
        )
        val fuels = listOf(
            FuelEntryEntity(id = 1L, odometer = 1000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina", isFullTank = true),
            FuelEntryEntity(id = 2L, odometer = 1500.0, liters = 50.0, pricePerLiter = 6.0, totalPrice = 300.0, fuelType = "Gasolina", isFullTank = true),
            FuelEntryEntity(id = 3L, odometer = 3000.0, liters = 100.0, pricePerLiter = 10.0, totalPrice = 1000.0, fuelType = "Gasolina", isFullTank = true, deletedAt = now)
        )

        val estFuelCostPerKm = TripAnalyticsEngine.estimateFuelCostPerKm(fuels)
        assertNotNull(estFuelCostPerKm)
        // 300.0 over 500 km = 0.60/km (never includes tolls)
        assertEquals(0.60, estFuelCostPerKm!!, 0.001)

        val enriched = TripAnalyticsEngine.enrichTrips(trips, emptyList(), emptyList())
        val workFiltered = TripAnalyticsEngine.applyFilters(enriched, TripFilterState(purpose = TripPurposeFilter.TRABALHO), now + 10_000_000L)
        assertEquals(1, workFiltered.size)

        val bundle = TripAnalyticsEngine.buildChartsBundle(enriched, enriched, fuels, now + 10_000_000L)
        assertEquals(100.0, bundle.totalKm, 0.001)
        assertEquals(60.0, bundle.workKm, 0.001)
        assertEquals(40.0, bundle.personalKm, 0.001)
        assertTrue(bundle.kmByDayOrMonthBars.isNotEmpty())
        assertTrue(bundle.citiesBars.isNotEmpty())
        assertTrue(bundle.routesBars.isNotEmpty())
        assertEquals(4, bundle.timeWindowBars.size)
        assertEquals(3, bundle.financialStatusBars.size)
        assertEquals(3, bundle.comparisons.size)
    }

    @Test
    fun pdfExporter_generatesAllSixModalitiesWithPaginationAndEmptyDataset() = runBlocking {
        val exporter = TripPdfExporter(context)
        val baseTs = sameDayMillis(7, 0)

        // Empty dataset generates valid single-page PDF cleanly
        val emptyRes = exporter.generatePdfFile(
            modality = TripPdfModality.ALL_TRIPS,
            items = emptyList(),
            filterState = TripFilterState(),
            vehicleLabel = "AUTOVEX • AVX-2026"
        )
        assertTrue("Empty PDF failed: ${emptyRes.exceptionOrNull()}", emptyRes.isSuccess)
        val emptyPdf = emptyRes.getOrThrow()
        assertEquals(1, emptyPdf.pageCount)
        assertEquals(0, emptyPdf.recordCount)
        assertTrue(emptyPdf.file.exists() && emptyPdf.file.readBytes().copyOfRange(0, 5).decodeToString() == "%PDF-")

        // Large dataset (45 trips) triggers multi-page pagination
        val manyTrips = (1..45).map { idx ->
            val purpose = if (idx % 3 == 0) "PESSOAL" else "TRABALHO"
            TripEntryEntity(
                id = idx.toLong(),
                startTimestamp = baseTs + idx * 60_000L,
                endTimestamp = baseTs + idx * 60_000L + 1_800_000L,
                origin = "Base Campinas $idx",
                destination = "Cliente Cidade $idx",
                startOdometer = 1000.0 + idx * 20,
                endOdometer = 1020.0 + idx * 20,
                purpose = purpose,
                ratePerKm = 1.10,
                notes = if (idx == 1) "Observação completa" else ""
            )
        }
        val enriched = TripAnalyticsEngine.enrichTrips(manyTrips, emptyList(), emptyList())

        for (modality in TripPdfModality.entries) {
            val res = exporter.generatePdfFile(
                modality = modality,
                items = enriched,
                filterState = TripFilterState(),
                vehicleLabel = "AUTOVEX Telemetry GT"
            )
            assertTrue("Failed for $modality: ${res.exceptionOrNull()}", res.isSuccess)
            val generated = res.getOrThrow()
            assertTrue("File missing for $modality", generated.file.exists() && generated.file.length() > 100L)
            assertTrue("Invalid PDF header for $modality", generated.file.readBytes().copyOfRange(0, 5).decodeToString() == "%PDF-")
            if (modality == TripPdfModality.ALL_TRIPS || modality == TripPdfModality.DETAILED_HISTORY) {
                assertTrue("Expected multi-page pagination for $modality, got ${generated.pageCount}", generated.pageCount >= 2)
            }
        }
    }

    @Test
    fun deletePayment_recalculatesStatusAndDeleteTrip_cascadesRevenuesCleanly() = runBlocking {
        val start = sameDayMillis(9, 0)
        val tripId = tripRepository.startTrip("Origem", "Destino", 1000.0, "TRABALHO", 1.0, "", start).getOrThrow()
        tripRepository.finishTrip(tripId, 1100.0, start + 3_600_000L).getOrThrow()

        val revs = revenueRepository.getAllRevenuesSync()
        assertEquals(1, revs.size)
        val revId = revs.first().id
        assertEquals(100.0, revs.first().totalAmount, 0.001)

        // Two partial payments -> RECEBIDA
        revenueRepository.recordPayment(revId, 40.0, start + 4_000_000L, "Parc 1").getOrThrow()
        revenueRepository.recordPayment(revId, 60.0, start + 5_000_000L, "Parc 2").getOrThrow()
        assertEquals("RECEBIDA", revenueRepository.getRevenueById(revId)!!.status)
        assertEquals(100.0, revenueRepository.getRevenueById(revId)!!.receivedAmount, 0.001)

        // Reverse second payment -> PARCIALMENTE_RECEBIDA with 40.0
        val payments = revenueRepository.getAllPaymentsSync()
        assertEquals(2, payments.size)
        val secondPayment = payments.maxByOrNull { it.paymentDate }!!
        revenueRepository.deletePayment(secondPayment.id).getOrThrow()
        val afterFirstReverse = revenueRepository.getRevenueById(revId)!!
        assertEquals("PARCIALMENTE_RECEBIDA", afterFirstReverse.status)
        assertEquals(40.0, afterFirstReverse.receivedAmount, 0.001)

        // Reverse remaining payment -> PENDENTE with 0.0
        val remainingPayment = revenueRepository.getAllPaymentsSync().first()
        revenueRepository.deletePayment(remainingPayment.id).getOrThrow()
        val afterSecondReverse = revenueRepository.getRevenueById(revId)!!
        assertEquals("PENDENTE", afterSecondReverse.status)
        assertEquals(0.0, afterSecondReverse.receivedAmount, 0.001)

        // Delete trip -> revenues deleted without orphans
        tripRepository.deleteTrip(tripId).getOrThrow()
        assertTrue(revenueRepository.getAllRevenuesSync().isEmpty())
    }

    @Test
    fun tollAssociation_usesPassageTimestampAndLeavesAmbiguousTollsUnassignedUntilManualChoice() = runBlocking {
        val batchId = database.tollDao().insertBatch(
            TollImportBatchEntity(
                batchCode = "B1",
                sourceFileName = "t.pdf",
                sourceFileSha256 = "sha",
                storedPdfPath = "",
                weekStartMs = 1L,
                weekEndMs = 2L,
                weekLabel = "S1",
                pageCount = 1,
                importedAt = 9_999_999_999_999L // completely different from passageTimestamp!
            )
        )
        val start = sameDayMillis(10, 0)
        // Unique unambiguous toll during Trip 1
        val uniqueTollId = database.tollDao().insertEntry(
            TollEntryEntity(
                batchId = batchId,
                batchCode = "B1",
                sourcePdfName = "t.pdf",
                passageTimestamp = start + 1_800_000L,
                dateText = "01/05/2026",
                timeText = "10:30",
                concessionaire = "CCR",
                highway = "SP-330",
                municipality = "Campinas",
                amount = 12.50,
                isReimbursable = true
            )
        )
        // Ambiguous toll covered by overlapping Trip 2 & Trip 3
        val ambTollId = database.tollDao().insertEntry(
            TollEntryEntity(
                batchId = batchId,
                batchCode = "B1",
                sourcePdfName = "t.pdf",
                passageTimestamp = start + 7_200_000L,
                dateText = "01/05/2026",
                timeText = "12:00",
                concessionaire = "Ecovias",
                highway = "SP-160",
                municipality = "São Bernardo",
                amount = 33.80,
                isReimbursable = true
            )
        )

        val trip1Id = tripRepository.startTrip("A", "B", 1000.0, "TRABALHO", 1.0, "", start).getOrThrow()
        tripRepository.finishTrip(trip1Id, 1050.0, start + 3_600_000L).getOrThrow()

        val trip2Id = tripRepository.startTrip("B", "C", 1050.0, "TRABALHO", 1.0, "", start + 5_400_000L).getOrThrow()
        tripRepository.finishTrip(trip2Id, 1080.0, start + 9_000_000L).getOrThrow()

        val trip3Id = tripRepository.startTrip("B2", "C2", 1080.0, "TRABALHO", 1.0, "", start + 6_000_000L).getOrThrow()
        tripRepository.finishTrip(trip3Id, 1100.0, start + 9_000_000L).getOrThrow()

        tripRepository.reassociateTollsRetroactively().getOrThrow()

        val tolls = database.tollDao().getAllEntriesListSync().associateBy { it.id }
        assertEquals(trip1Id, tolls[uniqueTollId]?.tripId)
        assertNull("Ambiguous toll must NOT be auto-guessed", tolls[ambTollId]?.tripId)

        val ambiguous = TripAnalyticsEngine.findAmbiguousTolls(database.tripDao().getAllListSync(), tolls.values.toList())
        assertEquals(1, ambiguous.size)
        assertEquals(ambTollId, ambiguous.first().toll.id)
        assertEquals(2, ambiguous.first().candidateTrips.size)

        // Manual choice assigns toll and syncs TOLL_REIMBURSEMENT revenue
        tripRepository.assignTollToTripManually(ambTollId, trip2Id).getOrThrow()
        val updatedToll = database.tollDao().getAllEntriesListSync().find { it.id == ambTollId }!!
        assertEquals(trip2Id, updatedToll.tripId)
        val tollRev = revenueRepository.getAllRevenuesSync().find { it.tripId == trip2Id && it.category == "TOLL_REIMBURSEMENT" }
        assertNotNull(tollRev)
        assertEquals(33.80, tollRev!!.totalAmount, 0.001)
    }

    @Test
    fun tripAnalytics_excludesSoftDeletedTripsAndLinkedTolls() {
        val activeTrip = TripEntryEntity(
            id = 501L,
            startTimestamp = 1_000L,
            endTimestamp = 3_601_000L,
            origin = "Campinas",
            destination = "Jundiaí",
            startOdometer = 10_000.0,
            endOdometer = 10_050.0,
            purpose = "TRABALHO",
            ratePerKm = 0.99
        )
        val deletedTrip = activeTrip.copy(
            id = 502L,
            startOdometer = 20_000.0,
            endOdometer = 20_100.0,
            deletedAt = 4_000L
        )
        val activeToll = TollEntryEntity(
            passageTimestamp = 2_000L,
            dateText = "01/01/2026",
            timeText = "10:00",
            concessionaire = "Ativa",
            highway = "SP-330",
            municipality = "Campinas",
            amount = 5.0,
            tripId = activeTrip.id
        )
        val deletedToll = activeToll.copy(
            amount = 90.0,
            concessionaire = "Removida",
            tripId = activeTrip.id,
            deletedAt = 4_000L
        )

        val enriched = TripAnalyticsEngine.enrichTrips(
            trips = listOf(activeTrip, deletedTrip),
            tolls = listOf(activeToll, deletedToll),
            revenues = emptyList()
        )

        assertEquals(1, enriched.size)
        assertEquals(activeTrip.id, enriched.single().trip.id)
        assertEquals(1, enriched.single().associatedTolls.size)
        assertEquals(5.0, enriched.single().allTollsTotal, 0.001)
    }

    @Test
    fun tripAnalytics_doesNotTreatInvalidOdometerOrOverflowedReimbursementAsValid() {
        val invalidOdometer = TripEntryEntity(
            id = 601L,
            startTimestamp = 1_000L,
            endTimestamp = 3_601_000L,
            origin = "A",
            destination = "B",
            startOdometer = Double.NaN,
            endOdometer = 10_100.0,
            purpose = "TRABALHO",
            ratePerKm = 0.99
        )
        val overflowedRate = TripEntryEntity(
            id = 602L,
            startTimestamp = 1_000L,
            endTimestamp = 3_601_000L,
            origin = "A",
            destination = "B",
            startOdometer = 10_000.0,
            endOdometer = 10_100.0,
            purpose = "TRABALHO",
            ratePerKm = Double.MAX_VALUE
        )

        val enriched = TripAnalyticsEngine.enrichTrips(
            trips = listOf(invalidOdometer, overflowedRate),
            tolls = emptyList(),
            revenues = emptyList()
        ).associateBy { it.trip.id }

        assertEquals(false, enriched.getValue(601L).isCompleted)
        assertEquals(0.0, enriched.getValue(601L).distanceKm, 0.001)
        assertEquals(0.0, enriched.getValue(601L).kmExpectedReimbursement, 0.001)
        assertEquals(true, enriched.getValue(602L).isCompleted)
        assertEquals(0.0, enriched.getValue(602L).kmExpectedReimbursement, 0.001)
    }

    private fun sameDayMillis(hour: Int, minute: Int): Long {
        return Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }
}
