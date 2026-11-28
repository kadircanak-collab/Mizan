package com.mizan.app.domain.util

import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.CalorieStatus
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.DayOfWeek
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

object TurkishFormatter {

    private val trLocale = Locale("tr", "TR")

    private fun createSymbols(): DecimalFormatSymbols = DecimalFormatSymbols(trLocale).apply {
        groupingSeparator = '.'
        decimalSeparator = ','
    }

    private val intFormat = ThreadLocal.withInitial { DecimalFormat("#,##0", createSymbols()) }
    private val oneDecFormat = ThreadLocal.withInitial { DecimalFormat("#,##0.#", createSymbols()) }
    private val twoDecFormat = ThreadLocal.withInitial { DecimalFormat("#,##0.##", createSymbols()) }

    fun formatInt(value: Int): String = intFormat.get()!!.format(value)

    fun formatKcal(value: Double): String = intFormat.get()!!.format(value.roundToInt())

    fun formatDecimal(value: Double, maxDecimals: Int = 1): String = when {
        maxDecimals <= 0 -> intFormat.get()!!.format(value.roundToInt())
        maxDecimals == 1 -> oneDecFormat.get()!!.format(value)
        else -> twoDecFormat.get()!!.format(value)
    }

    fun formatMacroGrams(value: Double): String {
        val rounded = value.roundToInt()
        return if (abs(value - rounded) < 0.05 || value >= 10.0) {
            "${rounded}g"
        } else {
            "${formatDecimal(value, 1)}g"
        }
    }

    fun formatQuantityUnit(quantity: Double, unit: String): String {
        val qStr = formatDecimal(quantity, 1)
        val shortUnit = when (unit.lowercase()) {
            "yemek kaşığı" -> "yk"
            "tatlı kaşığı" -> "tk"
            "çay kaşığı" -> "çk"
            else -> unit
        }
        return "$qStr $shortUnit"
    }

    /**
     * Exact deterministic Turkish copy rules from docs/design/screens-spec.md.
     * Driven directly by status.lightStatus so feedback never contradicts calorieBadgeLabel.
     */
    fun calorieFeedbackMessage(status: CalorieStatus): String {
        val target = status.dailyCalorieTarget.roundToInt()
        val remainingPos = maxOf(0.0, status.dailyCalorieTarget - status.consumedKcal).roundToInt()
        val excessVal = maxOf(status.excessKcal, status.consumedKcal - status.dailyCalorieTarget).coerceAtLeast(0.0)
        val excessRounded = excessVal.roundToInt()

        return when (status.lightStatus) {
            CalorieLightStatus.OVER_TARGET -> {
                val excessStr = if (excessRounded == 0 && excessVal > 0.0) {
                    formatDecimal(excessVal, 1)
                } else {
                    formatInt(maxOf(1, excessRounded))
                }
                "$excessStr kcal fazla tükettin"
            }
            CalorieLightStatus.UNDER_MINIMUM -> {
                if (status.consumedKcal <= 0.0) {
                    "Güne başlamaya hazırsın • ${formatInt(target)} kcal hedefin"
                } else {
                    "${formatInt(remainingPos)} kcal açığın kaldı • Düşük alım"
                }
            }
            CalorieLightStatus.IDEAL_DEFICIT -> {
                "${formatInt(remainingPos)} kcal açığın kaldı"
            }
            CalorieLightStatus.NEAR_TARGET -> {
                if (abs(status.dailyCalorieTarget - status.consumedKcal) < 0.5) {
                    "Hedefini tam tutturdun"
                } else {
                    "${formatInt(remainingPos)} kcal açığın kaldı • Hedefe çok yakınsın"
                }
            }
        }
    }

    fun calorieBadgeLabel(status: CalorieStatus): String {
        return when (status.lightStatus) {
            CalorieLightStatus.UNDER_MINIMUM -> if (status.consumedKcal <= 0.0) "Yeni Gün" else "Düşük Alım"
            CalorieLightStatus.IDEAL_DEFICIT -> "İdeal Açıkta"
            CalorieLightStatus.NEAR_TARGET -> {
                if (abs(status.dailyCalorieTarget - status.consumedKcal) < 0.5) "Tam Hedefte" else "Hedefe Yakın"
            }
            CalorieLightStatus.OVER_TARGET -> "Hedef Aşıldı"
        }
    }

    private val monthNamesTr = listOf(
        "Ocak", "Şubat", "Mart", "Nisan", "Mayıs", "Haziran",
        "Temmuz", "Ağustos", "Eylül", "Ekim", "Kasım", "Aralık",
    )

    fun formatMonthYearTr(date: LocalDate): String =
        "${monthNamesTr[date.monthValue - 1]} ${date.year}"

    fun formatFullDateTr(date: LocalDate): String =
        "${date.dayOfMonth} ${monthNamesTr[date.monthValue - 1]} ${weekdayFullTr(date.dayOfWeek)}"

    fun formatShortDayMonthTr(date: LocalDate): String =
        "${date.dayOfMonth} ${monthNamesTr[date.monthValue - 1]}"

    fun weekdayShortTr(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Pzt"
        DayOfWeek.TUESDAY -> "Sal"
        DayOfWeek.WEDNESDAY -> "Çar"
        DayOfWeek.THURSDAY -> "Per"
        DayOfWeek.FRIDAY -> "Cum"
        DayOfWeek.SATURDAY -> "Cmt"
        DayOfWeek.SUNDAY -> "Paz"
    }

    fun weekdayFullTr(dayOfWeek: DayOfWeek): String = when (dayOfWeek) {
        DayOfWeek.MONDAY -> "Pazartesi"
        DayOfWeek.TUESDAY -> "Salı"
        DayOfWeek.WEDNESDAY -> "Çarşamba"
        DayOfWeek.THURSDAY -> "Perşembe"
        DayOfWeek.FRIDAY -> "Cuma"
        DayOfWeek.SATURDAY -> "Cumartesi"
        DayOfWeek.SUNDAY -> "Pazar"
    }

    /**
     * Turkish/ASCII folding for search and offline NL parser ("kaşar" == "kasar", "zeytinyağı" == "zeytinyagi")
     */
    fun normalizeTurkish(text: String): String {
        val sb = StringBuilder(text.length)
        for (ch in text.lowercase(trLocale)) {
            sb.append(
                when (ch) {
                    'ç' -> 'c'
                    'ğ' -> 'g'
                    'ı', 'İ', 'î' -> 'i'
                    'ö' -> 'o'
                    'ş' -> 's'
                    'ü' -> 'u'
                    'â' -> 'a'
                    else -> ch
                }
            )
        }
        return sb.toString().trim()
    }
}
