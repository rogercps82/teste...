package com.example.maintenance

import android.app.Application
import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.example.database.AutovexDatabase
import com.example.database.entity.MaintenancePlanEntity
import com.example.database.entity.VehicleEntity
import com.example.domain.model.MaintenanceCriterion
import com.example.domain.model.MaintenanceDomainUtils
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
class MaintenanceNotificationWorkerTest {

    private lateinit var context: Context
    private lateinit var database: AutovexDatabase

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, AutovexDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        runBlocking {
            database.vehicleDao().insertOrUpdate(
                VehicleEntity(
                    id = 1L,
                    brand = "AUTOVEX",
                    model = "GT",
                    year = 2026,
                    plate = "AVX-2026",
                    initialOdometer = 10000.0,
                    currentOdometer = 19700.0
                )
            )
        }
    }

    @After
    fun tearDown() {
        database.close()
    }

    @Test
    fun evaluateAndNotify_triggersForUpcomingAndOverdueAndSuppressesDuplicates() = runBlocking {
        val now = 1_700_000_000_000L
        val dayMs = MaintenanceDomainUtils.DAY_MS

        // 1. Unconfigured item -> must NOT notify
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "AC_FILTER",
                name = "Filtro de ar-condicionado",
                criterion = MaintenanceCriterion.NONE.id
            )
        )
        // 2. Up-to-date item -> must NOT notify
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "FUEL_FILTER",
                name = "Filtro de combustível",
                criterion = MaintenanceCriterion.KM.id,
                intervalKm = 20000.0,
                warningKmBefore = 500.0,
                nextDueKm = 30000.0
            )
        )
        // 3. Upcoming by KM (19700 vs 20000 with 500 warning) -> MUST notify
        val oilId = database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "ENGINE_OIL",
                name = "Troca de óleo do motor",
                criterion = MaintenanceCriterion.KM.id,
                intervalKm = 10000.0,
                warningKmBefore = 500.0,
                nextDueKm = 20000.0
            )
        )
        // 4. Overdue by DATE -> MUST notify
        database.maintenancePlanDao().insert(
            MaintenancePlanEntity(
                vehicleId = 1L,
                itemKey = "AIR_FILTER",
                name = "Filtro de ar do motor",
                criterion = MaintenanceCriterion.DATE.id,
                intervalDays = 180,
                warningDaysBefore = 10,
                nextDueDate = now - 2 * dayMs
            )
        )

        val notifications = mutableListOf<Pair<String, String>>()
        val firstRunCount = MaintenanceNotificationHelper.evaluateAndNotify(
            context = context,
            database = database,
            nowMillis = now,
            dispatcher = { _, title, body, _ ->
                notifications.add(title to body)
                true
            }
        )

        assertEquals(2, firstRunCount)
        assertTrue(notifications.any { it.first.contains("Manutenção Próxima: Troca de óleo do motor") })
        assertTrue(notifications.any { it.first.contains("Manutenção Vencida: Filtro de ar do motor") })

        // Repeated run under same status must suppress duplicates
        notifications.clear()
        val secondRunCount = MaintenanceNotificationHelper.evaluateAndNotify(
            context = context,
            database = database,
            nowMillis = now,
            dispatcher = { _, title, body, _ ->
                notifications.add(title to body)
                true
            }
        )
        assertEquals(0, secondRunCount)
        assertTrue(notifications.isEmpty())

        // Vehicle advances past due km -> status changes from UPCOMING to OVERDUE -> new alert triggers once
        database.vehicleDao().updateOdometer(20100.0)
        val thirdRunCount = MaintenanceNotificationHelper.evaluateAndNotify(
            context = context,
            database = database,
            nowMillis = now,
            dispatcher = { _, title, body, _ ->
                notifications.add(title to body)
                true
            }
        )
        assertEquals(1, thirdRunCount)
        assertTrue(notifications.single().first.contains("Manutenção Vencida: Troca de óleo do motor"))
        assertTrue(database.maintenancePlanDao().getById(oilId)!!.lastNotifiedAlertKey!!.contains("OVERDUE"))
    }
}
