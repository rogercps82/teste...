package com.example.domain.model

import com.example.core.constants.AppConstants
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SanderoTankCapacityModelTest {

    @Test
    fun totalCapacityIncludesFiveLiterReserve() {
        assertEquals(45.0, AppConstants.SANDERO_USABLE_CAPACITY_BEFORE_RESERVE_LITERS, 0.0)
        assertEquals(5.0, AppConstants.SANDERO_RESERVE_CAPACITY_LITERS, 0.0)
        assertEquals(50.0, AppConstants.DEFAULT_VEHICLE_TANK_CAPACITY, 0.0)
    }

    @Test
    fun nineBarGaugeUsesTotalCapacityAndKeepsLowFuelAlert() {
        assertEquals(
            50.0,
            BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(
                selectedBars = BarAutonomyCalibrationEngine.TOTAL_BARS,
                tankCapacityLiters = AppConstants.DEFAULT_VEHICLE_TANK_CAPACITY
            ),
            0.0001
        )
        assertEquals(
            50.0 / 9.0,
            BarAutonomyCalibrationEngine.calculateInitialVolumeLiters(
                selectedBars = 1,
                tankCapacityLiters = AppConstants.DEFAULT_VEHICLE_TANK_CAPACITY
            ),
            0.0001
        )
        assertTrue(BarAutonomyCalibrationEngine.isReserveAlertLevel(1))
        assertTrue(BarAutonomyCalibrationEngine.isReserveAlertLevel(2))
        assertFalse(BarAutonomyCalibrationEngine.isReserveAlertLevel(3))
    }
}
