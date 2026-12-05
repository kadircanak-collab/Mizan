package com.mizan.app.domain.calculator

import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.DayHistoryItem
import com.mizan.app.domain.model.HistorySummary
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.YearMonth

class PeriodEvaluationTest {

    private fun day(
        date: LocalDate,
        consumed: Double,
        tdee: Double = 2400.0,
        target: Double = 1900.0,
        meals: Int = 3,
    ): DayHistoryItem {
        val status = MetabolismCalculator.computeCalorieStatus(
            consumedKcal = consumed,
            dailyCalorieTarget = target,
            tdee = tdee,
            targetDeficitKcal = tdee - target,
        )
        return DayHistoryItem(
            logDate = date,
            consumedKcal = consumed,
            dailyCalorieTarget = target,
            tdee = tdee,
            remainingKcal = status.remainingKcal,
            actualDeficitVsTdee = status.actualDeficitVsTdee,
            progressRatio = status.progressRatio,
            lightStatus = status.lightStatus,
            mealCount = meals,
            proteinG = if (meals > 0) 130.0 else 0.0,
            carbsG = if (meals > 0) 180.0 else 0.0,
            fatG = if (meals > 0) 60.0 else 0.0,
        )
    }

    @Test
    fun `evaluatePeriod ignores unlogged days and calculates accurate net deficit and kg`() {
        val monday = LocalDate.of(2026, 11, 30)
        val days = listOf(
            day(monday, consumed = 1900.0, meals = 3),          // +500 deficit
            day(monday.plusDays(1), consumed = 1800.0, meals = 3), // +600 deficit
            day(monday.plusDays(2), consumed = 2600.0, meals = 4), // -200 surplus
            day(monday.plusDays(3), consumed = 0.0, meals = 0),    // unlogged -> ignored
            day(monday.plusDays(4), consumed = 0.0, meals = 0),
            day(monday.plusDays(5), consumed = 0.0, meals = 0),
            day(monday.plusDays(6), consumed = 0.0, meals = 0),
        )
        val history = HistorySummary(
            startDate = monday,
            endDate = monday.plusDays(6),
            daysCount = 7,
            avgConsumedKcal = 0.0,
            avgDeficitVsTdee = 0.0,
            daysOnTarget = 2,
            days = days,
        )

        val eval = MetabolismCalculator.evaluatePeriod(history)
        assertEquals(7, eval.totalDaysInPeriod)
        assertEquals(3, eval.loggedDaysCount)
        assertEquals(6300.0, eval.totalConsumedKcal, 0.1)
        assertEquals(7200.0, eval.totalTdeeLoggedDays, 0.1)
        assertEquals(900.0, eval.netDeficitVsTdee, 0.1)
        assertEquals(1500.0, eval.plannedDeficitLoggedDays, 0.1)
        assertEquals(2100.0, eval.avgDailyConsumedKcal, 0.1)
        assertEquals(2, eval.daysIdealOrNear)
        assertEquals(1, eval.daysOverTarget)
        // -900 / 7700 = -0.1168 -> rounded to -0.12 kg
        assertEquals(-0.12, eval.estimatedWeightChangeKg, 0.01)
    }

    @Test
    fun `evaluatePeriod reports surplus with positive estimated weight change`() {
        val monday = LocalDate.of(2026, 11, 30)
        val days = listOf(
            day(monday, consumed = 3100.0, tdee = 2400.0, meals = 3), // -700
            day(monday.plusDays(1), consumed = 3200.0, tdee = 2400.0, meals = 3), // -800
        )
        val history = HistorySummary(
            startDate = monday,
            endDate = monday.plusDays(1),
            daysCount = 2,
            avgConsumedKcal = 3150.0,
            avgDeficitVsTdee = -750.0,
            daysOnTarget = 0,
            days = days,
        )

        val eval = MetabolismCalculator.evaluatePeriod(history)
        assertEquals(-1500.0, eval.netDeficitVsTdee, 0.1)
        assertTrue(eval.estimatedWeightChangeKg > 0.15)
    }

    @Test
    fun `sliceMonthIntoWeeks groups December 2026 into Monday-anchored calendar weeks`() {
        val ym = YearMonth.of(2026, 12) // Dec 1 2026 is Tuesday -> 5 calendar weeks
        val days = (1..ym.lengthOfMonth()).map { d ->
            val date = ym.atDay(d)
            day(date, consumed = if (d <= 10) 1900.0 else 0.0, meals = if (d <= 10) 3 else 0)
        }

        val slices = MetabolismCalculator.sliceMonthIntoWeeks(days)
        assertEquals(5, slices.size)
        assertEquals(LocalDate.of(2026, 12, 1), slices.first().startDate)
        assertEquals(LocalDate.of(2026, 12, 6), slices.first().endDate)
        assertEquals(6, slices.first().loggedDays)
        assertEquals(3000.0, slices.first().netDeficitVsTdee, 0.1)
        assertEquals(LocalDate.of(2026, 12, 31), slices.last().endDate)
        assertEquals(0, slices.last().loggedDays)
    }
}
