package com.mizan.app.domain.calculator

import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.MealIngredient
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.model.Sex
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class MetabolismCalculatorTest {

    @Test
    fun `male BMR TDEE and macro targets match backend api contract exactly`() {
        val metrics = MetabolismCalculator.calculate(
            age = 28,
            heightCm = 175.0,
            weightKg = 78.0,
            sex = Sex.MALE,
            activityLevel = ActivityLevel.MODERATE,
            targetDeficitKcal = 500.0,
        )

        assertEquals(1738.8, metrics.bmr, 0.001)
        assertEquals(2695.1, metrics.tdee, 0.001)
        assertEquals(1.55, metrics.activityMultiplier, 0.0001)
        assertEquals(500.0, metrics.targetDeficitKcal, 0.001)
        assertEquals(500.0, metrics.effectiveDeficitKcal, 0.001)
        assertEquals(2195.1, metrics.rawTarget, 0.001)
        assertEquals(1500.0, metrics.minSafeKcal, 0.001)
        assertEquals(2195.1, metrics.dailyCalorieTarget, 0.001)
        assertFalse(metrics.safetyWarning)
        assertNull(metrics.safetyWarningMessageTr)
        assertEquals(137.2, metrics.macroTargets.proteinG, 0.001)
        assertEquals(246.9, metrics.macroTargets.carbsG, 0.001)
        assertEquals(73.2, metrics.macroTargets.fatG, 0.001)
    }

    @Test
    fun `all five activity multipliers calculate exact TDEE`() {
        // Male 30y, 176cm, 74.5kg -> BMR = 745 + 1100 - 150 + 5 = 1700.0
        val expected = listOf(
            ActivityLevel.SEDENTARY to (1.2 to 2040.0),
            ActivityLevel.LIGHT to (1.375 to 2337.5),
            ActivityLevel.MODERATE to (1.55 to 2635.0),
            ActivityLevel.ACTIVE to (1.725 to 2932.5),
            ActivityLevel.VERY_ACTIVE to (1.9 to 3230.0),
        )

        for ((level, pair) in expected) {
            val (mult, expectedTdee) = pair
            val res = MetabolismCalculator.calculate(
                age = 30,
                heightCm = 176.0,
                weightKg = 74.5,
                sex = Sex.MALE,
                activityLevel = level,
                targetDeficitKcal = 0.0,
            )
            assertEquals(1700.0, res.bmr, 0.001)
            assertEquals(mult, res.activityMultiplier, 0.0001)
            assertEquals(expectedTdee, res.tdee, 0.001)
        }
    }

    @Test
    fun `female safe floor clamps daily target to 1200 with safety warning`() {
        val metrics = MetabolismCalculator.calculate(
            age = 30,
            heightCm = 160.0,
            weightKg = 60.0,
            sex = Sex.FEMALE,
            activityLevel = ActivityLevel.SEDENTARY,
            targetDeficitKcal = 700.0,
        )

        assertEquals(1289.0, metrics.bmr, 0.001)
        assertEquals(1546.8, metrics.tdee, 0.001)
        assertEquals(846.8, metrics.rawTarget, 0.001)
        assertEquals(1200.0, metrics.minSafeKcal, 0.001)
        assertEquals(1200.0, metrics.dailyCalorieTarget, 0.001)
        assertEquals(346.8, metrics.effectiveDeficitKcal, 0.001)
        assertTrue(metrics.safetyWarning)
        assertNotNull(metrics.safetyWarningMessageTr)
        assertTrue(metrics.safetyWarningMessageTr!!.contains("1200 kcal"))
        assertEquals(75.0, metrics.macroTargets.proteinG, 0.001)
        assertEquals(135.0, metrics.macroTargets.carbsG, 0.001)
        assertEquals(40.0, metrics.macroTargets.fatG, 0.001)
    }

    @Test
    fun `male safe floor clamps daily target to 1500 with safety warning`() {
        val metrics = MetabolismCalculator.calculate(
            age = 60,
            heightCm = 160.0,
            weightKg = 55.0,
            sex = Sex.MALE,
            activityLevel = ActivityLevel.SEDENTARY,
            targetDeficitKcal = 500.0,
        )

        assertEquals(1255.0, metrics.bmr, 0.001)
        assertEquals(1506.0, metrics.tdee, 0.001)
        assertEquals(1006.0, metrics.rawTarget, 0.001)
        assertEquals(1500.0, metrics.dailyCalorieTarget, 0.001)
        assertEquals(6.0, metrics.effectiveDeficitKcal, 0.001)
        assertTrue(metrics.safetyWarning)
        assertTrue(metrics.safetyWarningMessageTr!!.contains("1500 kcal"))
    }

    @Test
    fun `calorie light status transitions cover all threshold boundaries`() {
        val target = 2000.0
        val tdee = 2500.0
        val deficit = 500.0

        val zero = MetabolismCalculator.computeCalorieStatus(0.0, target, tdee, deficit)
        assertEquals(CalorieLightStatus.UNDER_MINIMUM, zero.lightStatus)
        assertEquals("Henüz öğün eklemedin", zero.statusMessageTr)

        val underMin = MetabolismCalculator.computeCalorieStatus(1199.0, target, tdee, deficit)
        assertEquals(CalorieLightStatus.UNDER_MINIMUM, underMin.lightStatus)
        assertEquals(801.0, underMin.remainingKcal, 0.001)
        assertEquals(0.0, underMin.excessKcal, 0.001)

        val idealStart = MetabolismCalculator.computeCalorieStatus(1200.0, target, tdee, deficit)
        assertEquals(CalorieLightStatus.IDEAL_DEFICIT, idealStart.lightStatus)

        val idealEnd = MetabolismCalculator.computeCalorieStatus(1800.0, target, tdee, deficit)
        assertEquals(CalorieLightStatus.IDEAL_DEFICIT, idealEnd.lightStatus)

        val nearTarget = MetabolismCalculator.computeCalorieStatus(1802.0, target, tdee, deficit)
        assertEquals(CalorieLightStatus.NEAR_TARGET, nearTarget.lightStatus)
        assertEquals(198.0, nearTarget.remainingKcal, 0.001)

        val exactTarget = MetabolismCalculator.computeCalorieStatus(2000.0, target, tdee, deficit)
        assertEquals(CalorieLightStatus.NEAR_TARGET, exactTarget.lightStatus)
        assertEquals(0.0, exactTarget.remainingKcal, 0.001)
        assertEquals(0.0, exactTarget.excessKcal, 0.001)
        assertEquals("Günlük hedefine tam ulaştın!", exactTarget.statusMessageTr)

        val overTarget = MetabolismCalculator.computeCalorieStatus(2180.0, target, tdee, deficit)
        assertEquals(CalorieLightStatus.OVER_TARGET, overTarget.lightStatus)
        assertEquals(-180.0, overTarget.remainingKcal, 0.001)
        assertEquals(180.0, overTarget.excessKcal, 0.001)
        assertEquals("180 kcal fazla tükettin", overTarget.statusMessageTr)

        // Regression test for QA-FE-02: sub-1 kcal overflow must be OVER_TARGET and never print "0 kcal fazla"
        val tinyOverflow = MetabolismCalculator.computeCalorieStatus(2195.2, 2195.1, 2695.1, 500.0)
        assertEquals(CalorieLightStatus.OVER_TARGET, tinyOverflow.lightStatus)
        assertEquals(-0.1, tinyOverflow.remainingKcal, 0.001)
        assertEquals(0.1, tinyOverflow.excessKcal, 0.001)
        assertEquals("0,1 kcal fazla tükettin", tinyOverflow.statusMessageTr)
    }

    @Test
    fun `composite meal aggregation sums calories macros and all 8 micros accurately`() {
        val eggPer100 = NutritionTotals(143.0, 12.6, 0.7, 9.5, 0.0, 0.4, 142.0, 56.0, 1.75, 0.0, 2.0, 0.89)
        val sucukPer100 = NutritionTotals(332.0, 19.5, 1.5, 27.5, 0.0, 0.5, 1250.0, 18.0, 2.1, 0.0, 0.3, 1.8)
        val oliveOilPer100 = NutritionTotals(884.0, 0.0, 0.0, 100.0, 0.0, 0.0, 2.0, 1.0, 0.56, 0.0, 0.0, 0.0)

        val egg = MetabolismCalculator.scaleNutrition(eggPer100, 110.0)
        val sucuk = MetabolismCalculator.scaleNutrition(sucukPer100, 50.0)
        val oil = MetabolismCalculator.scaleNutrition(oliveOilPer100, 13.5)

        val total = MetabolismCalculator.sumNutrition(listOf(egg, sucuk, oil))

        assertEquals(442.6, total.calories, 0.001)
        assertEquals(23.7, total.proteinG, 0.001)
        assertEquals(1.6, total.carbsG, 0.001)
        assertEquals(37.8, total.fatG, 0.001)
        assertEquals(0.0, total.fiberG, 0.001)
        assertEquals(0.6, total.sugarG, 0.001)
        assertEquals(781.5, total.sodiumMg, 0.001)
        assertEquals(70.7, total.calciumMg, 0.001)
        assertEquals(3.06, total.ironMg, 0.001)
        assertEquals(0.0, total.vitaminCMg, 0.001)
        assertEquals(2.35, total.vitaminDMcg, 0.001)
        assertEquals(1.88, total.vitaminB12Mcg, 0.001)
    }

    @Test
    fun `buildMicronutrientProgress returns 8 micros with sex-specific iron and top source`() {
        val eggNutrition = NutritionTotals(157.3, 13.9, 0.8, 10.5, 0.0, 0.4, 156.2, 61.6, 1.93, 0.0, 2.2, 0.98)
        val sucukNutrition = NutritionTotals(166.0, 9.8, 0.8, 13.8, 0.0, 0.2, 625.0, 9.0, 1.05, 0.0, 0.15, 0.9)
        val dishTotals = MetabolismCalculator.sumNutrition(listOf(eggNutrition, sucukNutrition))

        val meal = MealEntry(
            id = 1,
            logDate = LocalDate.of(2026, 11, 26),
            mealType = MealType.BREAKFAST,
            name = "Sucuklu Yumurta",
            isComposite = true,
            iconKey = "ic_food_egg",
            foodItemId = null,
            quantity = 1.0,
            unit = "porsiyon",
            grams = 160.0,
            nutrition = dishTotals,
            ingredients = listOf(
                MealIngredient(1, 1, "Yumurta", "ic_food_egg", 2.0, "adet", 110.0, eggNutrition),
                MealIngredient(2, 3, "Dana Sucuk", "ic_food_meat", 50.0, "g", 50.0, sucukNutrition),
            ),
        )

        val maleMicros = MetabolismCalculator.buildMicronutrientProgress(dishTotals, Sex.MALE, listOf(meal))
            .associateBy { it.key }
        val femaleMicros = MetabolismCalculator.buildMicronutrientProgress(dishTotals, Sex.FEMALE, listOf(meal))
            .associateBy { it.key }

        assertEquals(8, maleMicros.size)
        assertEquals(30.0, maleMicros.getValue("fiber_g").dailyReference, 0.001)
        assertEquals(36.0, maleMicros.getValue("sugar_g").dailyReference, 0.001)
        assertEquals(90.0, maleMicros.getValue("vitamin_c_mg").dailyReference, 0.001)
        assertEquals(8.0, maleMicros.getValue("iron_mg").dailyReference, 0.001)

        // Regression test for QA-CROSS-01: female DRVs match backend & api-contract.md
        assertEquals(25.0, femaleMicros.getValue("fiber_g").dailyReference, 0.001)
        assertEquals(25.0, femaleMicros.getValue("sugar_g").dailyReference, 0.001)
        assertEquals(75.0, femaleMicros.getValue("vitamin_c_mg").dailyReference, 0.001)
        assertEquals(18.0, femaleMicros.getValue("iron_mg").dailyReference, 0.001)

        assertEquals("Dana Sucuk", maleMicros.getValue("sodium_mg").topSourceName)
        assertEquals(625.0, maleMicros.getValue("sodium_mg").topSourceValue!!, 0.01)
        assertEquals("Yumurta", maleMicros.getValue("iron_mg").topSourceName)
        assertTrue(maleMicros.getValue("sodium_mg").isUpperLimit)
        assertTrue(maleMicros.getValue("sugar_g").isUpperLimit)
        assertFalse(maleMicros.getValue("fiber_g").isUpperLimit)
    }

    @Test
    fun `estimated weekly weight change matches 7700 kcal per kg`() {
        assertEquals(0.45, MetabolismCalculator.estimatedWeeklyWeightChangeKg(500.0), 0.001)
        assertEquals(0.0, MetabolismCalculator.estimatedWeeklyWeightChangeKg(0.0), 0.001)
    }
}
