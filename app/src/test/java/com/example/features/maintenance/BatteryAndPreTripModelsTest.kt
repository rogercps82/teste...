package com.example.features.maintenance

import com.example.database.entity.MaintenanceEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class BatteryAndPreTripModelsTest {
    @Test
    fun batteryCodec_roundTripsVoltageConditionAndMetadata() {
        val entry = MaintenanceEntryEntity(
            timestamp = 1_700_000_000_000L,
            odometer = 12500.0,
            title = "Inspeção da bateria",
            serviceType = "INSPECTION",
            workshop = "Auto Center",
            notes = BatteryInspectionCodec.encode(12.6, BatteryCondition.GOOD, "Teste em repouso"),
            planItemKey = BatteryInspectionCodec.PLAN_KEY
        )
        val record = BatteryInspectionCodec.decode(entry)
        assertNotNull(record)
        assertEquals(12.6, record!!.voltage, 0.001)
        assertEquals(BatteryCondition.GOOD, record.condition)
        assertEquals("Auto Center", record.workshop)
        assertEquals("Teste em repouso", record.notes)
        assertEquals(12500.0, record.odometerKm, 0.001)
    }

    @Test
    fun batteryCodec_ignoresOtherMaintenanceEntries() {
        val entry = MaintenanceEntryEntity(title = "Troca de óleo", serviceType = "PREVENTIVE", planItemKey = "ENGINE_OIL")
        assertNull(BatteryInspectionCodec.decode(entry))
    }

    @Test
    fun preTripChecklistRequiresExplicitConfirmationOfEveryItem() {
        val empty = PreTripChecklistResult(emptySet())
        assertEquals(false, empty.isComplete)
        val complete = PreTripChecklistResult(PreTripCheck.entries.toSet())
        assertEquals(true, complete.isComplete)
        assertEquals(1f, complete.progress, 0.001f)
    }
}
