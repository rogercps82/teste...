package com.example

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.database.AutovexDatabase
import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.VehicleEntity
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = Application::class)
class AutovexDatabaseTest {

    private lateinit var database: AutovexDatabase

    @Before
    fun createDb() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
    }

    @After
    fun closeDb() {
        database.close()
    }

    @Test
    fun testSingleVehicleInsertAndOdometerUpdate() = runBlocking {
        val vehicleDao = database.vehicleDao()
        val vehicle = VehicleEntity(
            id = 1L,
            brand = "AUTOVEX",
            model = "CyberVex GT",
            year = 2026,
            plate = "AVX-2026",
            fuelType = "FLEX",
            initialOdometer = 12000.0,
            currentOdometer = 12000.0
        )

        vehicleDao.insertOrUpdate(vehicle)

        val retrieved = vehicleDao.getVehicle()
        assertNotNull(retrieved)
        assertEquals("CyberVex GT", retrieved?.model)
        assertEquals("AVX-2026", retrieved?.plate)
        assertEquals(12000.0, retrieved?.currentOdometer ?: 0.0, 0.001)

        // Atualizar odômetro
        vehicleDao.updateOdometer(12500.0)
        val updated = vehicleDao.getVehicle()
        assertEquals(12500.0, updated?.currentOdometer ?: 0.0, 0.001)
    }

    @Test
    fun testFuelDaoReactiveCount() = runBlocking {
        val vehicleDao = database.vehicleDao()
        val fuelDao = database.fuelDao()

        vehicleDao.insertOrUpdate(
            VehicleEntity(
                id = 1L,
                brand = "AUTOVEX",
                model = "CyberVex GT",
                year = 2026,
                plate = "AVX-2026"
            )
        )

        val fuelEntry = FuelEntryEntity(
            vehicleId = 1L,
            timestamp = System.currentTimeMillis(),
            odometer = 12300.0,
            liters = 40.0,
            pricePerLiter = 6.00,
            totalPrice = 240.00,
            fuelType = "Gasolina",
            isFullTank = true
        )

        fuelDao.insert(fuelEntry)

        val count = fuelDao.getCount().first()
        assertEquals(1, count)

        val totalLiters = fuelDao.getTotalLiters().first()
        assertEquals(40.0, totalLiters ?: 0.0, 0.001)
    }
}
