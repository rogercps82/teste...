package com.example.features.maintenance

import com.example.database.entity.MaintenanceEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class TireInspectionModelsTest {

    @Test
    fun codec_roundTripsPressureTreadConditionAndNotesForSelectedWheel() {
        val encoded = TireInspectionCodec.encode(
            pressurePsi = 32.0,
            treadDepthMm = 5.4,
            condition = TireCondition.ATTENTION,
            notes = "Desgaste irregular"
        )
        val entry = MaintenanceEntryEntity(
            timestamp = 1_700_000_000_000L,
            odometer = 12000.0,
            title = "Inspeção do pneu Dianteiro esquerdo",
            serviceType = "INSPECTION",
            notes = encoded,
            planItemKey = TireInspectionCodec.planKey(TirePosition.FRONT_LEFT)
        )

        val decoded = TireInspectionCodec.decode(entry)

        assertNotNull(decoded)
        assertEquals(TirePosition.FRONT_LEFT, decoded!!.position)
        assertEquals(32.0, decoded.pressurePsi!!, 0.001)
        assertEquals(5.4, decoded.treadDepthMm!!, 0.001)
        assertEquals(TireCondition.ATTENTION, decoded.condition)
        assertEquals("Desgaste irregular", decoded.notes)
        assertEquals(12000.0, decoded.odometerKm, 0.001)
    }

    @Test
    fun codec_ignoresNonTireMaintenanceHistory() {
        val entry = MaintenanceEntryEntity(
            title = "Troca de óleo",
            serviceType = "PREVENTIVE",
            notes = "Óleo 5W30",
            planItemKey = "ENGINE_OIL"
        )

        assertNull(TireInspectionCodec.decode(entry))
        assertEquals(false, TireInspectionCodec.isTireEntry(entry))
    }
}
