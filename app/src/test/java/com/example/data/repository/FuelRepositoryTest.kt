package com.example.data.repository

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.core.datastore.PreferencesManager
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.VehicleEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class FuelRepositoryTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase
    private lateinit var fuelRepository: FuelRepositoryImpl
    private lateinit var preferencesManager: PreferencesManager
    private lateinit var vehicleRepository: VehicleRepositoryImpl

    @Before
    fun createDb() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        fuelRepository = FuelRepositoryImpl(database)
        preferencesManager = PreferencesManager(context)
        runBlocking { preferencesManager.cancelTrackingSession() }
        vehicleRepository = VehicleRepositoryImpl(database, preferencesManager)
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun deleteFuelEntry_highestOdometer_recalculatesVehicleOdometerToMaxRemaining() = runBlocking {
        val vehicle = VehicleEntity(
            id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-001",
            initialOdometer = 10000.0, currentOdometer = 10000.0
        )
        database.vehicleDao().insertOrUpdate(vehicle)

        val entry1 = FuelEntryEntity(id = 1L, vehicleId = 1L, timestamp = 1000L, odometer = 10500.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        val entry2 = FuelEntryEntity(id = 2L, vehicleId = 1L, timestamp = 2000L, odometer = 11000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        val entry3 = FuelEntryEntity(id = 3L, vehicleId = 1L, timestamp = 3000L, odometer = 11500.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)

        fuelRepository.addFuelEntry(entry1)
        fuelRepository.addFuelEntry(entry2)
        val entry3Id = fuelRepository.addFuelEntry(entry3)

        var currentVehicle = database.vehicleDao().getVehicle()
        assertEquals(11500.0, currentVehicle?.currentOdometer ?: 0.0, 0.001)

        fuelRepository.deleteFuelEntry(entry3Id)

        currentVehicle = database.vehicleDao().getVehicle()
        assertEquals(11000.0, currentVehicle?.currentOdometer ?: 0.0, 0.001)
    }

    @Test
    fun deleteFuelEntry_historicalEntry_doesNotLowerCurrentMaxOdometer() = runBlocking {
        val vehicle = VehicleEntity(
            id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-001",
            initialOdometer = 10000.0, currentOdometer = 10000.0
        )
        database.vehicleDao().insertOrUpdate(vehicle)

        val entry1 = FuelEntryEntity(id = 1L, vehicleId = 1L, timestamp = 1000L, odometer = 10500.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        val entry2 = FuelEntryEntity(id = 2L, vehicleId = 1L, timestamp = 2000L, odometer = 11000.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)

        val entry1Id = fuelRepository.addFuelEntry(entry1)
        fuelRepository.addFuelEntry(entry2)

        fuelRepository.deleteFuelEntry(entry1Id)

        val currentVehicle = database.vehicleDao().getVehicle()
        assertEquals(11000.0, currentVehicle?.currentOdometer ?: 0.0, 0.001)
    }

    @Test
    fun deleteFuelEntry_allEntriesDeleted_fallsBackToInitialOdometer() = runBlocking {
        val vehicle = VehicleEntity(
            id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-001",
            initialOdometer = 10000.0, currentOdometer = 10000.0
        )
        database.vehicleDao().insertOrUpdate(vehicle)

        val entry1 = FuelEntryEntity(id = 1L, vehicleId = 1L, timestamp = 1000L, odometer = 10500.0, liters = 40.0, pricePerLiter = 5.0, totalPrice = 200.0, fuelType = "Gasolina Comum", isFullTank = true)
        val entry1Id = fuelRepository.addFuelEntry(entry1)

        assertEquals(10500.0, database.vehicleDao().getVehicle()?.currentOdometer ?: 0.0, 0.001)

        fuelRepository.deleteFuelEntry(entry1Id)

        assertEquals(10000.0, database.vehicleDao().getVehicle()?.currentOdometer ?: 0.0, 0.001)
    }

    @Test
    fun tieBreaking_equalOdometerEntries_ordersByTimestampAndIdDesc() = runBlocking {
        val vehicle = VehicleEntity(
            id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-001",
            initialOdometer = 10000.0, currentOdometer = 10000.0
        )
        database.vehicleDao().insertOrUpdate(vehicle)

        val entry1 = FuelEntryEntity(id = 1L, vehicleId = 1L, timestamp = 1000L, odometer = 10500.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina Comum", isFullTank = false)
        val entry2 = FuelEntryEntity(id = 2L, vehicleId = 1L, timestamp = 2000L, odometer = 10500.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina Comum", isFullTank = true)

        fuelRepository.addFuelEntry(entry1)
        fuelRepository.addFuelEntry(entry2)

        val latest = database.fuelDao().getLatestEntry()
        assertEquals(2L, latest?.id)
        assertEquals(10500.0, database.vehicleDao().getVehicle()?.currentOdometer ?: 0.0, 0.001)
    }

    @Test
    fun addFuelEntry_duplicateRapidSubmissionsAreIdempotent() = runBlocking {
        val vehicle = VehicleEntity(
            id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-001",
            initialOdometer = 10000.0, currentOdometer = 10000.0
        )
        database.vehicleDao().insertOrUpdate(vehicle)

        val now = 1_700_000_000_000L
        val first = FuelEntryEntity(
            vehicleId = 1L, timestamp = now, odometer = 10350.0, liters = 35.0, pricePerLiter = 5.80, totalPrice = 203.0, fuelType = "Gasolina Comum", isFullTank = true
        )
        val duplicate = FuelEntryEntity(
            vehicleId = 1L, timestamp = now + 2_000L, odometer = 10350.0, liters = 35.0, pricePerLiter = 5.80, totalPrice = 203.0, fuelType = "Gasolina Comum", isFullTank = true
        )

        val id1 = fuelRepository.addFuelEntry(first)
        val id2 = fuelRepository.addFuelEntry(duplicate)

        assertEquals(id1, id2)
        assertEquals(1, database.fuelDao().getCount().first())
    }

    @Test
    fun addFuelEntry_regressiveOdometerThrowsIllegalArgumentException() = runBlocking {
        val vehicle = VehicleEntity(
            id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-001",
            initialOdometer = 10000.0, currentOdometer = 12000.0
        )
        database.vehicleDao().insertOrUpdate(vehicle)

        var threw = false
        try {
            fuelRepository.addFuelEntry(
                FuelEntryEntity(
                    vehicleId = 1L, timestamp = 5000L, odometer = 11500.0, liters = 20.0, pricePerLiter = 5.5, totalPrice = 110.0, fuelType = "Etanol", isFullTank = true
                )
            )
        } catch (_: IllegalArgumentException) {
            threw = true
        }
        assertTrue(threw)
        assertEquals(0, database.fuelDao().getCount().first())
    }

    @Test
    fun addFuelEntry_andUpdateFuelEntry_enforceTankCapacityPerSingleFill_butAllowPartialSumAcrossCycle() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-001",
                tankCapacityLiters = 50.0,
                initialOdometer = 10000.0, currentOdometer = 10000.0
            )
        )

        // 1) Exatamente igual à capacidade (50.0 L) -> permitido
        val exactCapacityEntry = FuelEntryEntity(
            vehicleId = 1L, timestamp = 1_000_000L, odometer = 10000.0, liters = 50.0, pricePerLiter = 5.8, totalPrice = 290.0, fuelType = "Gasolina Comum", isFullTank = true
        )
        val firstId = fuelRepository.addFuelEntry(exactCapacityEntry)
        assertTrue(firstId > 0L)

        // 2) Acima da capacidade (50.1 L) -> bloqueado com mensagem exata
        var exceededMessage: String? = null
        try {
            fuelRepository.addFuelEntry(
                FuelEntryEntity(
                    vehicleId = 1L, timestamp = 2_000_000L, odometer = 10300.0, liters = 50.1, pricePerLiter = 5.8, totalPrice = 290.58, fuelType = "Gasolina Comum", isFullTank = true
                )
            )
        } catch (e: IllegalArgumentException) {
            exceededMessage = e.message
        }
        assertEquals(com.example.domain.model.FuelCalculationUtils.TANK_CAPACITY_EXCEEDED_ERROR, exceededMessage)

        // 3) Dois abastecimentos parciais de 30L + 30L = 60L no mesmo ciclo -> ambos individuais <= 50L, devem ser aceitos
        fuelRepository.addFuelEntry(
            FuelEntryEntity(
                vehicleId = 1L, timestamp = 2_500_000L, odometer = 10250.0, liters = 30.0, pricePerLiter = 5.5, totalPrice = 165.0, fuelType = "Etanol", isFullTank = false
            )
        )
        fuelRepository.addFuelEntry(
            FuelEntryEntity(
                vehicleId = 1L, timestamp = 3_000_000L, odometer = 10500.0, liters = 30.0, pricePerLiter = 5.5, totalPrice = 165.0, fuelType = "Etanol", isFullTank = false
            )
        )
        assertEquals(3, database.fuelDao().getCount().first())

        // 4) Edição tentando ultrapassar capacidade -> bloqueada
        var updateBlocked = false
        try {
            fuelRepository.updateFuelEntry(exactCapacityEntry.copy(id = firstId, liters = 52.0, totalPrice = 301.6))
        } catch (_: IllegalArgumentException) {
            updateBlocked = true
        }
        assertTrue(updateBlocked)

        // 5) VehicleRepositoryImpl também bloqueia idempotência + capacidade
        val now = 1_700_000_000_000L
        val validEntry = FuelEntryEntity(
            vehicleId = 1L, timestamp = now, odometer = 10800.0, liters = 40.0, pricePerLiter = 5.8, totalPrice = 232.0, fuelType = "Gasolina Comum", isFullTank = true
        )
        val idA = vehicleRepository.addFuelEntry(validEntry)
        val idB = vehicleRepository.addFuelEntry(validEntry.copy(timestamp = now + 1000L))
        assertEquals(idA, idB)
        assertEquals(4, database.fuelDao().getCount().first())
    }

    @Test
    fun addFuelEntry_missingTankCapacity_blocksSingleEntrySafely() = runBlocking {
        database.vehicleDao().insertOrUpdate(
            VehicleEntity(
                id = 1L, brand = "AUTOVEX", model = "GT", year = 2026, plate = "AVX-001",
                tankCapacityLiters = 0.0,
                initialOdometer = 10000.0, currentOdometer = 10000.0
            )
        )

        var errorMsg: String? = null
        try {
            fuelRepository.addFuelEntry(
                FuelEntryEntity(
                    vehicleId = 1L, timestamp = 1_000_000L, odometer = 10100.0, liters = 20.0, pricePerLiter = 5.0, totalPrice = 100.0, fuelType = "Gasolina Comum", isFullTank = true
                )
            )
        } catch (e: IllegalArgumentException) {
            errorMsg = e.message
        }
        assertEquals(com.example.domain.model.FuelCalculationUtils.TANK_CAPACITY_MISSING_ERROR, errorMsg)
        assertEquals(0, database.fuelDao().getCount().first())
    }
}
