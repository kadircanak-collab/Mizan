package com.mizan.app.domain.util

import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.CalorieStatus
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class TurkishFormatterTest {

    @Test
    fun `formats Turkish thousands with dot and decimals with comma`() {
        assertEquals("1.380", TurkishFormatter.formatInt(1380))
        assertEquals("1.800", TurkishFormatter.formatKcal(1800.2))
        assertEquals("12,6", TurkishFormatter.formatDecimal(12.6, 1))
        assertEquals("1,88", TurkishFormatter.formatDecimal(1.88, 2))
        assertEquals("0", TurkishFormatter.formatDecimal(0.0, 1))
    }

    @Test
    fun `formats macro grams and shorthand Turkish units`() {
        assertEquals("24g", TurkishFormatter.formatMacroGrams(23.7))
        assertEquals("1,6g", TurkishFormatter.formatMacroGrams(1.6))
        assertEquals("2 adet", TurkishFormatter.formatQuantityUnit(2.0, "adet"))
        assertEquals("1 yk", TurkishFormatter.formatQuantityUnit(1.0, "yemek kaşığı"))
        assertEquals("1,5 tk", TurkishFormatter.formatQuantityUnit(1.5, "tatlı kaşığı"))
        assertEquals("2 çk", TurkishFormatter.formatQuantityUnit(2.0, "çay kaşığı"))
    }

    @Test
    fun `calorieFeedbackMessage and calorieBadgeLabel cover all Calorie Light states`() {
        fun statusOf(
            consumed: Double,
            target: Double = 1800.0,
            light: CalorieLightStatus,
        ) = CalorieStatus(
            consumedKcal = consumed,
            dailyCalorieTarget = target,
            tdee = 2300.0,
            targetDeficitKcal = 500.0,
            remainingKcal = (target - consumed).coerceAtLeast(0.0),
            excessKcal = (consumed - target).coerceAtLeast(0.0),
            actualDeficitVsTdee = 2300.0 - consumed,
            progressRatio = consumed / target,
            lightStatus = light,
            statusMessageTr = "",
        )

        val empty = statusOf(0.0, 1800.0, CalorieLightStatus.UNDER_MINIMUM)
        assertEquals("Güne başlamaya hazırsın • 1.800 kcal hedefin", TurkishFormatter.calorieFeedbackMessage(empty))
        assertEquals("Yeni Gün", TurkishFormatter.calorieBadgeLabel(empty))

        val low = statusOf(500.0, 1800.0, CalorieLightStatus.UNDER_MINIMUM)
        assertEquals("1.300 kcal açığın kaldı • Düşük alım", TurkishFormatter.calorieFeedbackMessage(low))
        assertEquals("Düşük Alım", TurkishFormatter.calorieBadgeLabel(low))

        val ideal = statusOf(1380.0, 1800.0, CalorieLightStatus.IDEAL_DEFICIT)
        assertEquals("420 kcal açığın kaldı", TurkishFormatter.calorieFeedbackMessage(ideal))
        assertEquals("İdeal Açıkta", TurkishFormatter.calorieBadgeLabel(ideal))

        val near = statusOf(1680.0, 1800.0, CalorieLightStatus.NEAR_TARGET)
        assertEquals("120 kcal açığın kaldı • Hedefe çok yakınsın", TurkishFormatter.calorieFeedbackMessage(near))
        assertEquals("Hedefe Yakın", TurkishFormatter.calorieBadgeLabel(near))

        val exact = statusOf(1800.0, 1800.0, CalorieLightStatus.NEAR_TARGET)
        assertEquals("Hedefini tam tutturdun", TurkishFormatter.calorieFeedbackMessage(exact))
        assertEquals("Tam Hedefte", TurkishFormatter.calorieBadgeLabel(exact))

        val over = statusOf(1980.0, 1800.0, CalorieLightStatus.OVER_TARGET)
        assertEquals("180 kcal fazla tükettin", TurkishFormatter.calorieFeedbackMessage(over))
        assertEquals("Hedef Aşıldı", TurkishFormatter.calorieBadgeLabel(over))

        // Regression test for QA-FE-02: sub-1 kcal overflow never contradicts OVER_TARGET badge
        val tinyOver = statusOf(2195.2, 2195.1, CalorieLightStatus.OVER_TARGET)
        assertEquals("0,1 kcal fazla tükettin", TurkishFormatter.calorieFeedbackMessage(tinyOver))
        assertEquals("Hedef Aşıldı", TurkishFormatter.calorieBadgeLabel(tinyOver))
    }

    @Test
    fun `formats Turkish dates and weekdays accurately`() {
        val date = LocalDate.of(2026, 11, 26) // Thursday (Perşembe)
        assertEquals("Kasım 2026", TurkishFormatter.formatMonthYearTr(date))
        assertEquals("26 Kasım Perşembe", TurkishFormatter.formatFullDateTr(date))
        assertEquals("26 Kasım", TurkishFormatter.formatShortDayMonthTr(date))
        assertEquals("Pzt", TurkishFormatter.weekdayShortTr(DayOfWeek.MONDAY))
        assertEquals("Çar", TurkishFormatter.weekdayShortTr(DayOfWeek.WEDNESDAY))
        assertEquals("Paz", TurkishFormatter.weekdayShortTr(DayOfWeek.SUNDAY))
        assertEquals("Çarşamba", TurkishFormatter.weekdayFullTr(DayOfWeek.WEDNESDAY))
    }

    @Test
    fun `normalizeTurkish folds all Turkish diacritics to ASCII`() {
        assertEquals("kasar peyniri", TurkishFormatter.normalizeTurkish("Kaşar Peyniri"))
        assertEquals("zeytinyagi", TurkishFormatter.normalizeTurkish("Zeytinyağı"))
        assertEquals("ispanakli borek", TurkishFormatter.normalizeTurkish("Ispanaklı Börek"))
        assertEquals("cgiiosu", TurkishFormatter.normalizeTurkish("ÇĞIİÖŞÜ"))
        assertEquals("siyah zeytin", TurkishFormatter.normalizeTurkish("  Siyah Zeytin  "))
    }
}
