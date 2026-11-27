package com.example.domain

import com.example.database.entity.FuelEntryEntity
import com.example.database.entity.TripEntryEntity
import com.example.domain.model.CalendarDayActivityType
import com.example.domain.model.CockpitIntelligenceAnalytics
import com.example.domain.model.ComparisonWindowMode
import com.example.domain.model.EfficiencyTrendStatus
import com.example.domain.model.IntelligenceFuelScope
import com.example.domain.model.SpendProjectionStatus
import com.example.domain.model.VariationAlertType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar
import java.util.TimeZone

class CockpitIntelligenceAnalyticsTest {

    private val utc = TimeZone.getTimeZone("UTC")

    private fun ts(year: Int, month1Based: Int, day: Int, hour: Int = 10): Long =
        Calendar.getInstance(utc).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month1Based - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

    private fun fuel(
        id: Long,
        timestamp: Long,
        odometer: Double,
        liters: Double,
        pricePerLiter: Double = 6.0,
        fuelType: String = "Gasolina Comum",
        isFullTank: Boolean = true
    ) = FuelEntryEntity(
        id = id,
        timestamp = timestamp,
        odometer = odometer,
        liters = liters,
        pricePerLiter = pricePerLiter,
        totalPrice = liters * pricePerLiter,
        fuelType = fuelType,
        isFullTank = isFullTank
    )

    @Test
    fun spendProjection_midMonth_computesLinearRunRateAndRemainingEstimate() {
        val now = ts(2026, 6, 15, 18) // Junho tem 30 dias -> dia 15 = 50% do mês
        val entries = listOf(
            fuel(1, ts(2026, 6, 4), 10200.0, 25.0, pricePerLiter = 6.0), // R$ 150
            fuel(2, ts(2026, 6, 12), 10500.0, 25.0, pricePerLiter = 6.0) // R$ 150 -> total R$ 300
        )

        val snapshot = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = entries,
            nowMs = now,
            timeZone = utc
        )
        val proj = snapshot.spendProjection

        assertEquals(SpendProjectionStatus.AVAILABLE, proj.status)
        assertEquals(300.0, proj.spentSoFar, 0.01)
        assertEquals(600.0, proj.projectedMonthTotal!!, 0.01)
        assertEquals(300.0, proj.remainingEstimated!!, 0.01)
        assertEquals(20.0, proj.dailyAverageRate!!, 0.01)
        assertEquals(15, proj.daysElapsed)
        assertEquals(30, proj.daysInMonth)
        assertEquals(15, proj.daysRemaining)
        assertTrue(proj.evolutionPoints.last().isProjected)
        assertEquals(600.0, proj.evolutionPoints.last().cumulativeAmount, 0.01)
    }

    @Test
    fun spendProjection_noDataAndEarlySingleRefuel_useTransparentSafeguards() {
        val emptySnapshot = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = emptyList(),
            nowMs = ts(2026, 6, 10),
            timeZone = utc
        )
        assertEquals(SpendProjectionStatus.NO_DATA_THIS_MONTH, emptySnapshot.spendProjection.status)
        assertNull(emptySnapshot.spendProjection.projectedMonthTotal)

        // Dia 2 do mês com apenas 1 abastecimento: evita extrapolar 15x
        val earlySnapshot = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = listOf(fuel(1, ts(2026, 6, 1), 10000.0, 40.0, pricePerLiter = 6.0)),
            nowMs = ts(2026, 6, 2, 12),
            timeZone = utc
        )
        assertEquals(SpendProjectionStatus.INSUFFICIENT_SAMPLE, earlySnapshot.spendProjection.status)
        assertEquals(240.0, earlySnapshot.spendProjection.spentSoFar, 0.01)
        assertNull(earlySnapshot.spendProjection.projectedMonthTotal)
    }

    @Test
    fun efficiencyTrend_homogeneousCyclesOnly_detectsImprovingWorseningAndExcludesMixed() {
        // 4 ciclos fechados homogêneos de Gasolina:
        // Base (2 ciclos): 400km/40L = 10 km/L; 400km/40L = 10 km/L -> média 10.0 km/L
        // Recente (2 ciclos): 480km/40L = 12 km/L; 480km/40L = 12 km/L -> média 12.0 km/L (+20% melhora)
        val improvingEntries = listOf(
            fuel(1, ts(2026, 1, 1), 10000.0, 40.0, fuelType = "Gasolina Comum"),
            fuel(2, ts(2026, 1, 15), 10400.0, 40.0, fuelType = "Gasolina Comum"),
            fuel(3, ts(2026, 2, 1), 10800.0, 40.0, fuelType = "Gasolina Aditivada"), // mesma família Gasolina
            fuel(4, ts(2026, 2, 15), 11280.0, 40.0, fuelType = "Gasolina Comum"),
            fuel(5, ts(2026, 3, 1), 11760.0, 40.0, fuelType = "Gasolina Comum")
        )

        val improving = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = improvingEntries,
            activeFuelType = "Gasolina Comum",
            nowMs = ts(2026, 3, 5),
            timeZone = utc
        ).efficiencyTrend

        assertEquals(EfficiencyTrendStatus.IMPROVING, improving.status)
        assertEquals(12.0, improving.recentAvgKmL!!, 0.01)
        assertEquals(10.0, improving.baselineAvgKmL!!, 0.01)
        assertEquals(20.0, improving.deltaPercent!!, 0.1)

        // Mistura Gasolina -> Etanol nunca deve contaminar o cálculo homogêneo
        val mixedOnlyEntries = listOf(
            fuel(1, ts(2026, 1, 1), 10000.0, 40.0, fuelType = "Gasolina Comum"),
            fuel(2, ts(2026, 1, 15), 10400.0, 40.0, fuelType = "Etanol"),
            fuel(3, ts(2026, 2, 1), 10720.0, 40.0, fuelType = "Gasolina Comum"),
            fuel(4, ts(2026, 2, 15), 11100.0, 40.0, fuelType = "Etanol")
        )
        val mixedTrend = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = mixedOnlyEntries,
            nowMs = ts(2026, 3, 1),
            timeZone = utc
        ).efficiencyTrend
        assertEquals(EfficiencyTrendStatus.INSUFFICIENT_DATA, mixedTrend.status)
        assertEquals(0, mixedTrend.totalHomogeneousCycles)
    }

    @Test
    fun equivalentPeriodComparison_normalizesEqualDurationsForMonthToDateAnd30Days() {
        // 31 de Março vs Fevereiro (28 dias em 2026) -> normaliza rigorosamente para 28 dias equivalentes!
        val entries = listOf(
            fuel(1, ts(2026, 2, 10), 20000.0, 40.0, pricePerLiter = 5.0), // Fev D10: R$ 200
            fuel(2, ts(2026, 3, 10), 20500.0, 50.0, pricePerLiter = 6.0), // Mar D10: R$ 300
            fuel(3, ts(2026, 3, 30), 21000.0, 50.0, pricePerLiter = 6.0)  // Mar D30 (fora de D1..D28)
        )
        val trips = listOf(
            TripEntryEntity(id = 1, startTimestamp = ts(2026, 2, 12), origin = "A", destination = "B", startOdometer = 20000.0, endOdometer = 20120.0),
            TripEntryEntity(id = 2, startTimestamp = ts(2026, 3, 12), origin = "A", destination = "C", startOdometer = 20500.0, endOdometer = 20680.0)
        )

        val mtd = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = entries,
            tripEntries = trips,
            comparisonMode = ComparisonWindowMode.MONTH_TO_DATE,
            nowMs = ts(2026, 3, 31, 18),
            timeZone = utc
        ).periodComparison

        assertEquals(28, mtd.durationDays)
        assertTrue(mtd.hasComparableData)
        assertEquals(300.0, mtd.currentPeriod.fuelSpent!!, 0.01) // D30 excluído para manter janela exata de 28 dias
        assertEquals(200.0, mtd.previousPeriod.fuelSpent!!, 0.01)
        assertEquals(180.0, mtd.currentPeriod.kmDriven!!, 0.1)
        assertEquals(120.0, mtd.previousPeriod.kmDriven!!, 0.1)

        val rolling = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = entries,
            tripEntries = trips,
            comparisonMode = ComparisonWindowMode.ROLLING_30_DAYS,
            nowMs = ts(2026, 3, 31, 18),
            timeZone = utc
        ).periodComparison
        assertEquals(30, rolling.durationDays)
        assertEquals(600.0, rolling.currentPeriod.fuelSpent!!, 0.01)
    }

    @Test
    fun monthlyUsageCalendar_mapsRefuelsTripsBothAndEmptyDaysWithReadOnlyRecords() {
        val now = ts(2026, 5, 20, 15)
        val entries = listOf(
            fuel(1, ts(2026, 5, 5, 9), 15000.0, 35.0, pricePerLiter = 6.0),
            fuel(2, ts(2026, 5, 12, 14), 15420.0, 40.0, pricePerLiter = 6.0)
        )
        val trips = listOf(
            TripEntryEntity(id = 1, startTimestamp = ts(2026, 5, 8, 8), origin = "Casa", destination = "Escritório", startOdometer = 15100.0, endOdometer = 15145.0),
            TripEntryEntity(id = 2, startTimestamp = ts(2026, 5, 12, 10), origin = "Centro", destination = "Cliente", startOdometer = 15380.0, endOdometer = 15420.0)
        )

        val cal = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = entries,
            tripEntries = trips,
            nowMs = now,
            timeZone = utc
        ).usageCalendar

        assertEquals(31, cal.days.size)
        assertEquals(3, cal.activeDaysCount)
        assertEquals(2, cal.refuelDaysCount)
        assertEquals(2, cal.tripDaysCount)

        val day5 = cal.days.first { it.dayOfMonth == 5 }
        val day8 = cal.days.first { it.dayOfMonth == 8 }
        val day12 = cal.days.first { it.dayOfMonth == 12 }
        val day15 = cal.days.first { it.dayOfMonth == 15 }

        assertEquals(CalendarDayActivityType.REFUEL_ONLY, day5.activityType)
        assertEquals(CalendarDayActivityType.TRIP_ONLY, day8.activityType)
        assertEquals(CalendarDayActivityType.BOTH, day12.activityType)
        assertEquals(CalendarDayActivityType.NONE, day15.activityType)
        assertEquals(0f, day15.intensityFraction, 0.001f)
        assertEquals(2, day12.records.size)
        assertTrue(day12.intensityFraction >= day8.intensityFraction)
    }

    @Test
    fun unusualVariations_detectsSpendAndConsumptionAnomaliesWithNeutralAnalyticalMessages() {
        val now = ts(2026, 4, 15, 18)
        val entries = listOf(
            // Base histórica de 3 meses com ritmo baixo (~R$ 150/mês = R$ 5/dia) e rendimento estável (~12 km/L)
            fuel(1, ts(2026, 1, 5), 10000.0, 25.0, pricePerLiter = 6.0),
            fuel(2, ts(2026, 1, 28), 10300.0, 25.0, pricePerLiter = 6.0), // 12 km/L
            fuel(3, ts(2026, 2, 20), 10600.0, 25.0, pricePerLiter = 6.0), // 12 km/L
            fuel(4, ts(2026, 3, 18), 10900.0, 25.0, pricePerLiter = 6.0), // 12 km/L
            // Abril: gasto muito acima (R$ 480 em 15 dias = R$ 32/dia) e último ciclo caiu para 8.0 km/L (-33%)
            fuel(5, ts(2026, 4, 5), 11260.0, 40.0, pricePerLiter = 6.0),
            fuel(6, ts(2026, 4, 14), 11580.0, 40.0, pricePerLiter = 6.0)  // 320km / 40L = 8.0 km/L
        )

        val report = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = entries,
            activeFuelType = "Gasolina Comum",
            nowMs = now,
            timeZone = utc
        ).unusualVariations

        assertTrue(report.hasSufficientHistory)
        val spendAlert = report.alerts.firstOrNull { it.type == VariationAlertType.SPEND_ABOVE_HISTORICAL }
        val consumptionAlert = report.alerts.firstOrNull { it.type == VariationAlertType.CONSUMPTION_SHIFT }

        assertNotNull(spendAlert)
        assertEquals("Gasto superior à média histórica", spendAlert!!.headline)
        assertTrue(spendAlert.justificationDetails.isNotEmpty())

        assertNotNull(consumptionAlert)
        assertEquals("Consumo acima do padrão recente", consumptionAlert!!.headline)
        assertTrue(consumptionAlert.justificationDetails.isNotEmpty())

        // Garante ausência de diagnósticos mecânicos em qualquer alerta
        val forbiddenTerms = listOf("defeito", "quebrado", "sensor defeituoso", "oficina urgente")
        report.alerts.forEach { alert ->
            val combined = "${alert.headline} ${alert.summary}".lowercase()
            forbiddenTerms.forEach { term ->
                assertFalse("Alerta não deve conter diagnóstico mecânico ($term)", combined.contains(term))
            }
        }
    }

    @Test
    fun unusualVariations_andReactiveRecalculation_handleInsufficientHistoryAndEdits() {
        val now = ts(2026, 6, 15, 18)
        val initial = listOf(fuel(1, ts(2026, 6, 5), 10000.0, 20.0, pricePerLiter = 6.0))
        val snap1 = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = initial,
            nowMs = now,
            timeZone = utc
        )
        assertFalse(snap1.unusualVariations.hasSufficientHistory)
        assertEquals("Histórico insuficiente para análise", snap1.unusualVariations.statusMessage)
        assertEquals(120.0, snap1.spendProjection.spentSoFar, 0.01)

        // Edição / adição recalcula imediatamente
        val updated = initial + fuel(2, ts(2026, 6, 10), 10300.0, 30.0, pricePerLiter = 6.0)
        val snap2 = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = updated,
            nowMs = now,
            timeZone = utc
        )
        assertEquals(300.0, snap2.spendProjection.spentSoFar, 0.01)
        assertEquals(600.0, snap2.spendProjection.projectedMonthTotal!!, 0.01)

        // Filtro por combustível ativo isola apenas registros daquela família
        val mixedFuels = updated + fuel(3, ts(2026, 6, 12), 10500.0, 25.0, pricePerLiter = 4.0, fuelType = "Etanol")
        val ethanolOnly = CockpitIntelligenceAnalytics.buildSnapshot(
            fuelEntries = mixedFuels,
            activeFuelType = "Etanol",
            fuelScope = IntelligenceFuelScope.ACTIVE_FUEL_ONLY,
            nowMs = now,
            timeZone = utc
        )
        assertEquals(100.0, ethanolOnly.spendProjection.spentSoFar, 0.01)
    }
}
