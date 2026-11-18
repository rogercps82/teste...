package com.example.domain.model

import com.example.database.entity.MeasurementEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MeasurementModelsTest {

    @Test
    fun tireCategory_exposesAllFiveWheelPositionsWithPsiAndBar() {
        val tires = MeasurementComponent.componentsForCategory(MeasurementCategory.TIRES)
        assertEquals(5, tires.size)
        assertEquals(
            listOf(
                MeasurementComponent.TIRE_FRONT_LEFT,
                MeasurementComponent.TIRE_FRONT_RIGHT,
                MeasurementComponent.TIRE_REAR_LEFT,
                MeasurementComponent.TIRE_REAR_RIGHT,
                MeasurementComponent.TIRE_SPARE
            ),
            tires
        )
        tires.forEach { tire ->
            assertEquals(listOf("PSI", "bar"), tire.supportedUnits)
            assertEquals("PSI", tire.defaultUnit)
        }
    }

    @Test
    fun engineAndElectricalCategories_exposeExpectedComponentsAndUnits() {
        val electrical = MeasurementComponent.componentsForCategory(MeasurementCategory.ELECTRICAL)
        assertEquals(listOf(MeasurementComponent.BATTERY), electrical)
        assertEquals(listOf("V"), MeasurementComponent.BATTERY.supportedUnits)

        val engine = MeasurementComponent.componentsForCategory(MeasurementCategory.ENGINE)
        assertEquals(listOf(MeasurementComponent.ENGINE_TEMP, MeasurementComponent.OIL_LEVEL), engine)
        assertEquals(listOf("°C"), MeasurementComponent.ENGINE_TEMP.supportedUnits)
        assertEquals(listOf("%", "L"), MeasurementComponent.OIL_LEVEL.supportedUnits)
    }

    @Test
    fun parseDecimalInput_handlesCommaAndDotAndRejectsInvalidText() {
        assertEquals(32.5, MeasurementDomainUtils.parseDecimalInput("32,5")!!, 0.0001)
        assertEquals(12.6, MeasurementDomainUtils.parseDecimalInput(" 12.6 ")!!, 0.0001)
        assertNull(MeasurementDomainUtils.parseDecimalInput(""))
        assertNull(MeasurementDomainUtils.parseDecimalInput("abc"))
    }

    @Test
    fun validateMeasurementInput_acceptsPhysicallyPlausibleValuesWithoutArbitraryThresholds() {
        // Values that old arbitrary limit rules rejected should pass if physically plausible
        assertEquals(
            MeasurementDomainUtils.ValidationResult.Success,
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.TIRE_FRONT_LEFT,
                value = 45.0,
                unit = "PSI",
                odometer = 15000.0,
                timestamp = 1700000000000L
            )
        )
        assertEquals(
            MeasurementDomainUtils.ValidationResult.Success,
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.TIRE_SPARE,
                value = 4.1,
                unit = "bar",
                odometer = 15000.0,
                timestamp = 1700000000000L
            )
        )
        assertEquals(
            MeasurementDomainUtils.ValidationResult.Success,
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.BATTERY,
                value = 11.4,
                unit = "V",
                odometer = 15000.0,
                timestamp = 1700000000000L
            )
        )
        assertEquals(
            MeasurementDomainUtils.ValidationResult.Success,
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.OIL_LEVEL,
                value = 4.5,
                unit = "L",
                odometer = 15000.0,
                timestamp = 1700000000000L
            )
        )
    }

    @Test
    fun validateMeasurementInput_rejectsIncompleteOrPhysicallyInvalidInputs() {
        assertTrue(
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.TIRE_FRONT_LEFT,
                value = null,
                unit = "PSI",
                odometer = 1000.0,
                timestamp = 1700000000000L
            ) is MeasurementDomainUtils.ValidationResult.Error
        )
        assertTrue(
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.TIRE_FRONT_LEFT,
                value = -2.0,
                unit = "PSI",
                odometer = 1000.0,
                timestamp = 1700000000000L
            ) is MeasurementDomainUtils.ValidationResult.Error
        )
        assertTrue(
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.OIL_LEVEL,
                value = 120.0,
                unit = "%",
                odometer = 1000.0,
                timestamp = 1700000000000L
            ) is MeasurementDomainUtils.ValidationResult.Error
        )
        assertTrue(
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.BATTERY,
                value = 12.6,
                unit = "PSI",
                odometer = 1000.0,
                timestamp = 1700000000000L
            ) is MeasurementDomainUtils.ValidationResult.Error
        )
        assertTrue(
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.GENERAL,
                value = 5.0,
                unit = " ",
                odometer = 1000.0,
                timestamp = 1700000000000L
            ) is MeasurementDomainUtils.ValidationResult.Error
        )
        assertTrue(
            MeasurementDomainUtils.validateMeasurementInput(
                component = MeasurementComponent.GENERAL,
                value = 5.0,
                unit = "mm",
                odometer = -1.0,
                timestamp = 1700000000000L
            ) is MeasurementDomainUtils.ValidationResult.Error
        )
    }

    @Test
    fun filterMeasurements_filtersByCategoryAndComponentAndSortsDescending() {
        val m1 = MeasurementEntity(
            id = 1L,
            vehicleId = 1L,
            timestamp = 1000L,
            odometer = 100.0,
            measurementType = "TIRE_PRESSURE",
            componentId = "TIRE_FRONT_LEFT",
            value = 32.0,
            unit = "PSI"
        )
        val m2 = MeasurementEntity(
            id = 2L,
            vehicleId = 1L,
            timestamp = 3000L,
            odometer = 200.0,
            measurementType = "TIRE_PRESSURE",
            componentId = "TIRE_REAR_RIGHT",
            value = 34.0,
            unit = "PSI"
        )
        val m3 = MeasurementEntity(
            id = 3L,
            vehicleId = 1L,
            timestamp = 2000L,
            odometer = 150.0,
            measurementType = "OIL_LEVEL",
            componentId = "OIL_LEVEL",
            value = 90.0,
            unit = "%"
        )
        val legacyTire = MeasurementEntity(
            id = 4L,
            vehicleId = 1L,
            timestamp = 1500L,
            odometer = 120.0,
            measurementType = "PRESSÃO PNEUS",
            componentId = "GENERAL",
            value = 31.0,
            unit = "PSI"
        )

        val all = listOf(m1, m2, m3, legacyTire)

        val sortedAll = MeasurementDomainUtils.filterMeasurements(all, "TODOS", "TODOS")
        assertEquals(listOf(2L, 3L, 4L, 1L), sortedAll.map { it.id })

        val onlyTires = MeasurementDomainUtils.filterMeasurements(all, MeasurementCategory.TIRES.id, "TODOS")
        assertEquals(listOf(2L, 4L, 1L), onlyTires.map { it.id })

        val onlyRearRight = MeasurementDomainUtils.filterMeasurements(
            all,
            MeasurementCategory.TIRES.id,
            MeasurementComponent.TIRE_REAR_RIGHT.id
        )
        assertEquals(listOf(2L), onlyRearRight.map { it.id })

        val onlyEngine = MeasurementDomainUtils.filterMeasurements(all, MeasurementCategory.ENGINE.id, "TODOS")
        assertEquals(listOf(3L), onlyEngine.map { it.id })
    }

    @Test
    fun resolveCategoryAndLabel_handlesLegacyCoolantAndTireEntries() {
        val legacyCoolant = MeasurementEntity(
            id = 10L,
            vehicleId = 1L,
            timestamp = 1000L,
            odometer = 5000.0,
            measurementType = "COOLANT_TEMP",
            componentId = "COOLANT",
            value = 90.0,
            unit = "°C"
        )
        assertEquals(MeasurementCategory.ENGINE, MeasurementDomainUtils.resolveCategory(legacyCoolant))
        assertEquals(MeasurementComponent.ENGINE_TEMP, MeasurementDomainUtils.resolveComponent(legacyCoolant))
        assertEquals("Temperatura do Motor", MeasurementDomainUtils.getComponentDisplayLabel(legacyCoolant))

        val legacyTire = MeasurementEntity(
            id = 11L,
            vehicleId = 1L,
            timestamp = 1000L,
            odometer = 5000.0,
            measurementType = "PRESSÃO PNEUS",
            componentId = "GENERAL",
            value = 32.0,
            unit = "PSI"
        )
        assertEquals(MeasurementCategory.TIRES, MeasurementDomainUtils.resolveCategory(legacyTire))
        assertEquals("Pneus (Geral)", MeasurementDomainUtils.getComponentDisplayLabel(legacyTire))
    }
}
