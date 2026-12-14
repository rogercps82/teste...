package com.example.domain.model

import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.MaintenanceEntryEntity
import com.example.database.entity.TollEntryEntity
import org.junit.Assert.assertEquals
import org.junit.Test

class GeneralPerformanceReportIntegrityTest {

    @Test
    fun generalReport_excludesSoftDeletedFuelMaintenanceAndTollsFromEverySection() {
        val now = 1_710_000_000_000L
        val fuels = listOf(
            FuelEntryEntity(
                id = 1L, timestamp = now - 10L * 86_400_000L, odometer = 10_000.0,
                liters = 10.0, pricePerLiter = 5.0, totalPrice = 50.0,
                fuelType = "Gasolina", isFullTank = true
            ),
            FuelEntryEntity(
                id = 2L, timestamp = now - 5L * 86_400_000L, odometer = 10_500.0,
                liters = 20.0, pricePerLiter = 10.0, totalPrice = 200.0,
                fuelType = "Diesel", isFullTank = true, deletedAt = now - 4L * 86_400_000L
            )
        )
        val maintenance = listOf(
            MaintenanceEntryEntity(
                id = 10L, timestamp = now - 8L * 86_400_000L, odometer = 10_200.0,
                title = "Revisão ativa", serviceType = "PREVENTIVE", cost = 30.0, isCompleted = true
            ),
            MaintenanceEntryEntity(
                id = 11L, timestamp = now - 6L * 86_400_000L, odometer = 10_300.0,
                title = "Serviço removido", serviceType = "CORRECTIVE", cost = 100.0,
                isCompleted = true, deletedAt = now - 5L * 86_400_000L
            )
        )
        val tolls = listOf(
            TollEntryEntity(
                passageTimestamp = now - 7L * 86_400_000L, dateText = "01/03/2024",
                timeText = "10:00", concessionaire = "Ativa", highway = "SP-330",
                municipality = "Campinas", amount = 5.0
            ),
            TollEntryEntity(
                passageTimestamp = now - 6L * 86_400_000L, dateText = "02/03/2024",
                timeText = "11:00", concessionaire = "Removida", highway = "SP-330",
                municipality = "Jundiaí", amount = 90.0, deletedAt = now - 5L * 86_400_000L
            )
        )

        val report = GeneralPerformanceReportEngine.evaluate(
            vehicle = null,
            fuelEntries = fuels,
            maintenanceEntries = maintenance,
            maintenancePlans = emptyList(),
            financialEntries = emptyList(),
            tollEntries = tolls,
            period = GeneralReportPeriod.ALL,
            nowMs = now
        )

        assertEquals(1, report.fuelSection.totalRefuelsCount)
        assertEquals(10.0, report.fuelSection.totalLiters, 0.001)
        assertEquals(50.0, report.fuelSection.totalFuelPaid, 0.001)
        assertEquals(1, report.maintenanceSection.completedCount)
        assertEquals(30.0, report.maintenanceSection.totalPaid, 0.001)
        assertEquals(1, report.maintenanceSection.itemsInPeriod.size)
        assertEquals(1, report.tollSection.passagesCount)
        assertEquals(5.0, report.tollSection.totalAmount, 0.001)
        assertEquals(1, report.executive.fuelEntriesCount)
        assertEquals(1, report.executive.completedMaintenanceCount)
        assertEquals(1, report.executive.tollsCount)
    }
}
