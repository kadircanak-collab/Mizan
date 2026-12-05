package com.mizan.app.domain.calculator

import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.CalorieStatus
import com.mizan.app.domain.model.DayHistoryItem
import com.mizan.app.domain.model.HistorySummary
import com.mizan.app.domain.model.MacroTargets
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.MetabolismMetrics
import com.mizan.app.domain.model.MicronutrientProgress
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.model.PeriodEvaluationSummary
import com.mizan.app.domain.model.Sex
import com.mizan.app.domain.model.WeeklySliceSummary
import java.time.DayOfWeek
import java.time.temporal.TemporalAdjusters
import com.mizan.app.domain.util.TurkishFormatter
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToInt

/**
 * Pure Kotlin Mifflin-St Jeor metabolism, calorie light, and nutrition scaling engine.
 * Mirrors backend/app/services/metabolism.py 100% for instant live UI preview & offline mode.
 */
object MetabolismCalculator {

    private fun round1(value: Double): Double = round(value * 10.0) / 10.0
    private fun round2(value: Double): Double = round(value * 100.0) / 100.0
    private fun round4(value: Double): Double = round(value * 10000.0) / 10000.0

    fun calculate(
        age: Int,
        heightCm: Double,
        weightKg: Double,
        sex: Sex,
        activityLevel: ActivityLevel,
        targetDeficitKcal: Double,
    ): MetabolismMetrics {
        val sexOffset = if (sex == Sex.MALE) 5.0 else -161.0
        val bmr = round1(10.0 * weightKg + 6.25 * heightCm - 5.0 * age + sexOffset)
        val tdee = round1(bmr * activityLevel.multiplier)
        val rawTarget = round1(tdee - targetDeficitKcal)
        val minSafe = sex.minSafeKcal
        val dailyTarget = round1(max(minSafe, rawTarget))
        val effectiveDeficit = round1(tdee - dailyTarget)
        val safetyWarning = rawTarget < minSafe
        val warningMessage = if (safetyWarning) {
            "Seçtiğin kalori açığı güvenli alt sınırın (${minSafe.toInt()} kcal) altına düşüyor. " +
                "Günlük hedefin sağlığın için ${minSafe.toInt()} kcal olarak sınırlandı."
        } else {
            null
        }

        val macroTargets = MacroTargets(
            proteinG = round1((dailyTarget * 0.25) / 4.0),
            carbsG = round1((dailyTarget * 0.45) / 4.0),
            fatG = round1((dailyTarget * 0.30) / 9.0),
        )

        return MetabolismMetrics(
            bmr = bmr,
            tdee = tdee,
            activityMultiplier = activityLevel.multiplier,
            targetDeficitKcal = round1(targetDeficitKcal),
            effectiveDeficitKcal = effectiveDeficit,
            rawTarget = rawTarget,
            minSafeKcal = minSafe,
            dailyCalorieTarget = dailyTarget,
            safetyWarning = safetyWarning,
            safetyWarningMessageTr = warningMessage,
            macroTargets = macroTargets,
        )
    }

    fun computeCalorieStatus(
        consumedKcal: Double,
        dailyCalorieTarget: Double,
        tdee: Double,
        targetDeficitKcal: Double,
    ): CalorieStatus {
        val safeTarget = round1(max(1.0, dailyCalorieTarget))
        val consumed = round1(max(0.0, consumedKcal))
        val ratio = round4(consumed / safeTarget)
        val remaining = round1(safeTarget - consumed)
        val excess = round1(max(0.0, consumed - safeTarget))
        val actualDeficitVsTdee = round1(tdee - consumed)

        val lightStatus = when {
            consumed <= 0.0 -> CalorieLightStatus.UNDER_MINIMUM
            consumed > safeTarget -> CalorieLightStatus.OVER_TARGET
            ratio < 0.60 -> CalorieLightStatus.UNDER_MINIMUM
            ratio <= 0.90 -> CalorieLightStatus.IDEAL_DEFICIT
            else -> CalorieLightStatus.NEAR_TARGET
        }

        val statusMessageTr = when {
            consumed <= 0.0 -> "Henüz öğün eklemedin"
            consumed > safeTarget -> {
                val excessRounded = excess.roundToInt()
                if (excessRounded == 0) {
                    "${TurkishFormatter.formatDecimal(excess, 1)} kcal fazla tükettin"
                } else {
                    "$excessRounded kcal fazla tükettin"
                }
            }
            abs(safeTarget - consumed) < 0.5 -> "Günlük hedefine tam ulaştın!"
            else -> "${remaining.roundToInt()} kcal açığın kaldı"
        }

        return CalorieStatus(
            consumedKcal = consumed,
            dailyCalorieTarget = safeTarget,
            tdee = round1(tdee),
            targetDeficitKcal = round1(targetDeficitKcal),
            remainingKcal = remaining,
            excessKcal = excess,
            actualDeficitVsTdee = actualDeficitVsTdee,
            progressRatio = ratio,
            lightStatus = lightStatus,
            statusMessageTr = statusMessageTr,
        )
    }

    fun roundNutrition(raw: NutritionTotals): NutritionTotals = NutritionTotals(
        calories = round1(raw.calories),
        proteinG = round1(raw.proteinG),
        carbsG = round1(raw.carbsG),
        fatG = round1(raw.fatG),
        fiberG = round1(raw.fiberG),
        sugarG = round1(raw.sugarG),
        sodiumMg = round1(raw.sodiumMg),
        calciumMg = round1(raw.calciumMg),
        ironMg = round2(raw.ironMg),
        vitaminCMg = round2(raw.vitaminCMg),
        vitaminDMcg = round2(raw.vitaminDMcg),
        vitaminB12Mcg = round2(raw.vitaminB12Mcg),
    )

    fun scaleNutrition(per100g: NutritionTotals, grams: Double): NutritionTotals {
        val factor = max(0.0, grams) / 100.0
        return roundNutrition(per100g.scaledBy(factor))
    }

    fun sumNutrition(items: List<NutritionTotals>): NutritionTotals {
        val raw = items.fold(NutritionTotals.ZERO) { acc, item -> acc + item }
        return roundNutrition(raw)
    }

    fun estimatedWeeklyWeightChangeKg(effectiveDeficitKcal: Double): Double =
        round2((effectiveDeficitKcal * 7.0) / 7700.0)

    data class MicroReferenceSpec(
        val key: String,
        val labelTr: String,
        val unit: String,
        val dailyReference: Double,
        val isUpperLimit: Boolean,
    )

    fun microSpecsForSex(sex: Sex): List<MicroReferenceSpec> = listOf(
        MicroReferenceSpec("fiber_g", "Lif", "g", if (sex == Sex.MALE) 30.0 else 25.0, false),
        MicroReferenceSpec("sugar_g", "Şeker", "g", if (sex == Sex.MALE) 36.0 else 25.0, true),
        MicroReferenceSpec("sodium_mg", "Sodyum", "mg", 2300.0, true),
        MicroReferenceSpec("calcium_mg", "Kalsiyum", "mg", 1000.0, false),
        MicroReferenceSpec("iron_mg", "Demir", "mg", if (sex == Sex.FEMALE) 18.0 else 8.0, false),
        MicroReferenceSpec("vitamin_c_mg", "C Vitamini", "mg", if (sex == Sex.MALE) 90.0 else 75.0, false),
        MicroReferenceSpec("vitamin_d_mcg", "D Vitamini", "mcg", 15.0, false),
        MicroReferenceSpec("vitamin_b12_mcg", "B12 Vitamini", "mcg", 2.4, false),
    )

    fun buildMicronutrientProgress(
        totals: NutritionTotals,
        sex: Sex,
        meals: List<MealEntry> = emptyList(),
    ): List<MicronutrientProgress> {
        return microSpecsForSex(sex).map { spec ->
            val consumed = totals.valueForMicroKey(spec.key)
            val pct = if (spec.dailyReference > 0.0) round1((consumed / spec.dailyReference) * 100.0) else 0.0
            val topSource = findTopSourceForMicro(spec.key, meals)
            MicronutrientProgress(
                key = spec.key,
                labelTr = spec.labelTr,
                unit = spec.unit,
                consumed = consumed,
                dailyReference = spec.dailyReference,
                percentOfDaily = pct,
                isUpperLimit = spec.isUpperLimit,
                topSourceName = topSource?.first,
                topSourceValue = topSource?.second,
            )
        }
    }

    fun enrichMicrosWithTopSources(
        micros: List<MicronutrientProgress>,
        meals: List<MealEntry>,
    ): List<MicronutrientProgress> = micros.map { micro ->
        val top = findTopSourceForMicro(micro.key, meals)
        micro.copy(
            topSourceName = top?.first,
            topSourceValue = top?.second,
        )
    }

    private fun findTopSourceForMicro(key: String, meals: List<MealEntry>): Pair<String, Double>? {
        if (meals.isEmpty()) return null
        val contributions = mutableMapOf<String, Double>()
        meals.forEach { meal ->
            if (meal.isComposite && meal.ingredients.isNotEmpty()) {
                meal.ingredients.forEach { ing ->
                    val amount = ing.nutrition.valueForMicroKey(key)
                    if (amount > 0.0) {
                        contributions[ing.name] = (contributions[ing.name] ?: 0.0) + amount
                    }
                }
            } else {
                val amount = meal.nutrition.valueForMicroKey(key)
                if (amount > 0.0) {
                    contributions[meal.name] = (contributions[meal.name] ?: 0.0) + amount
                }
            }
        }
        val best = contributions.maxByOrNull { it.value } ?: return null
        return if (best.value > 0.0) best.key to round2(best.value) else null
    }

    const val KCAL_PER_KG_BODY_FAT = 7700.0

    /**
     * Evaluates a weekly or monthly history period strictly on days that have at least one
     * meal logged, so unlogged/future days do not inflate the calorie deficit.
     */
    fun evaluatePeriod(history: HistorySummary): PeriodEvaluationSummary {
        val logged = history.days.filter { it.mealCount > 0 }
        val loggedCount = logged.size

        val totalConsumed = round1(logged.sumOf { it.consumedKcal })
        val totalTdee = round1(logged.sumOf { it.tdee })
        val totalTarget = round1(logged.sumOf { it.dailyCalorieTarget })
        val netDeficitVsTdee = round1(totalTdee - totalConsumed)
        val netDiffVsTarget = round1(totalTarget - totalConsumed)
        val plannedDeficit = round1(totalTdee - totalTarget)
        val estimatedWeightChangeKg = round2(-netDeficitVsTdee / KCAL_PER_KG_BODY_FAT)

        val avgConsumed = if (loggedCount > 0) round1(totalConsumed / loggedCount) else 0.0
        val avgTdee = if (loggedCount > 0) round1(totalTdee / loggedCount) else (history.days.lastOrNull()?.tdee ?: 0.0)
        val avgDeficit = if (loggedCount > 0) round1(netDeficitVsTdee / loggedCount) else 0.0
        val avgProtein = if (loggedCount > 0) round1(logged.sumOf { it.proteinG } / loggedCount) else 0.0
        val avgCarbs = if (loggedCount > 0) round1(logged.sumOf { it.carbsG } / loggedCount) else 0.0
        val avgFat = if (loggedCount > 0) round1(logged.sumOf { it.fatG } / loggedCount) else 0.0

        val daysIdealOrNear = logged.count {
            it.lightStatus == CalorieLightStatus.IDEAL_DEFICIT || it.lightStatus == CalorieLightStatus.NEAR_TARGET
        }
        val daysOverTarget = logged.count { it.lightStatus == CalorieLightStatus.OVER_TARGET }

        return PeriodEvaluationSummary(
            startDate = history.startDate,
            endDate = history.endDate,
            totalDaysInPeriod = history.days.size,
            loggedDaysCount = loggedCount,
            totalConsumedKcal = totalConsumed,
            totalTdeeLoggedDays = totalTdee,
            totalTargetLoggedDays = totalTarget,
            netDeficitVsTdee = netDeficitVsTdee,
            netDiffVsTarget = netDiffVsTarget,
            plannedDeficitLoggedDays = plannedDeficit,
            estimatedWeightChangeKg = estimatedWeightChangeKg,
            avgDailyConsumedKcal = avgConsumed,
            avgDailyTdee = avgTdee,
            avgDailyDeficitVsTdee = avgDeficit,
            avgProteinG = avgProtein,
            avgCarbsG = avgCarbs,
            avgFatG = avgFat,
            daysIdealOrNear = daysIdealOrNear,
            daysOverTarget = daysOverTarget,
            days = history.days,
        )
    }

    /** Groups a month's daily history items into Monday-anchored calendar weeks. */
    fun sliceMonthIntoWeeks(days: List<DayHistoryItem>): List<WeeklySliceSummary> {
        if (days.isEmpty()) return emptyList()
        val grouped = days.groupBy { it.logDate.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)) }
        return grouped.entries
            .sortedBy { it.key }
            .mapIndexed { idx, (_, weekDays) ->
                val sorted = weekDays.sortedBy { it.logDate }
                val logged = sorted.filter { it.mealCount > 0 }
                val totalConsumed = round1(logged.sumOf { it.consumedKcal })
                val totalTdee = round1(logged.sumOf { it.tdee })
                val netDeficit = round1(totalTdee - totalConsumed)
                val avgConsumed = if (logged.isNotEmpty()) round1(totalConsumed / logged.size) else 0.0
                val onTarget = logged.count {
                    it.lightStatus == CalorieLightStatus.IDEAL_DEFICIT ||
                        it.lightStatus == CalorieLightStatus.NEAR_TARGET
                }
                WeeklySliceSummary(
                    weekIndex = idx + 1,
                    startDate = sorted.first().logDate,
                    endDate = sorted.last().logDate,
                    totalDays = sorted.size,
                    loggedDays = logged.size,
                    totalConsumedKcal = totalConsumed,
                    totalTdeeLoggedDays = totalTdee,
                    netDeficitVsTdee = netDeficit,
                    avgConsumedKcal = avgConsumed,
                    daysOnTarget = onTarget,
                )
            }
    }
}
