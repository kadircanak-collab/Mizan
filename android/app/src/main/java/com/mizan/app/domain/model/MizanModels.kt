package com.mizan.app.domain.model

import java.time.LocalDate

enum class Sex(
    val apiValue: String,
    val labelTr: String,
    val minSafeKcal: Double,
) {
    FEMALE("female", "Kadın", 1200.0),
    MALE("male", "Erkek", 1500.0);

    companion object {
        fun fromApi(value: String?): Sex =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: MALE
    }
}

enum class ActivityLevel(
    val apiValue: String,
    val labelTr: String,
    val descriptionTr: String,
    val multiplier: Double,
) {
    SEDENTARY(
        apiValue = "sedentary",
        labelTr = "Hareketsiz",
        descriptionTr = "Masa başı çalışma, düzenli egzersiz yok",
        multiplier = 1.2,
    ),
    LIGHT(
        apiValue = "light",
        labelTr = "Hafif Aktif",
        descriptionTr = "Haftada 1–3 gün hafif yürüyüş veya egzersiz",
        multiplier = 1.375,
    ),
    MODERATE(
        apiValue = "moderate",
        labelTr = "Orta Aktif",
        descriptionTr = "Haftada 3–5 gün düzenli orta tempolu spor",
        multiplier = 1.55,
    ),
    ACTIVE(
        apiValue = "active",
        labelTr = "Çok Aktif",
        descriptionTr = "Haftada 6–7 gün yoğun antrenman veya hareketli iş",
        multiplier = 1.725,
    ),
    VERY_ACTIVE(
        apiValue = "very_active",
        labelTr = "Ekstra Aktif",
        descriptionTr = "Günde çift antrenman veya yüksek fiziksel eforlu iş",
        multiplier = 1.9,
    );

    companion object {
        fun fromApi(value: String?): ActivityLevel =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: MODERATE
    }
}

enum class GoalType(val apiValue: String, val labelTr: String) {
    LOSE_WEIGHT("lose_weight", "Kilo Verme"),
    MAINTAIN("maintain", "Kilo Koruma"),
    GAIN_WEIGHT("gain_weight", "Kilo Alma");

    companion object {
        fun fromApi(value: String?): GoalType =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: LOSE_WEIGHT

        fun fromDeficit(targetDeficitKcal: Double): GoalType = when {
            targetDeficitKcal > 0.0 -> LOSE_WEIGHT
            targetDeficitKcal < 0.0 -> GAIN_WEIGHT
            else -> MAINTAIN
        }
    }
}

enum class MealType(val apiValue: String, val labelTr: String) {
    BREAKFAST("breakfast", "Sabah"),
    SNACK("snack", "Ara Öğün"),
    LUNCH("lunch", "Öğle"),
    DINNER("dinner", "Akşam");

    companion object {
        fun fromApi(value: String?): MealType =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: BREAKFAST

        fun defaultForHour(hourOfDay: Int): MealType = when (hourOfDay) {
            in 5..10 -> BREAKFAST
            in 11..15 -> LUNCH
            in 16..20 -> DINNER
            else -> SNACK
        }
    }
}

enum class CalorieLightStatus(val apiValue: String) {
    UNDER_MINIMUM("under_minimum"),
    IDEAL_DEFICIT("ideal_deficit"),
    NEAR_TARGET("near_target"),
    OVER_TARGET("over_target");

    companion object {
        fun fromApi(value: String?): CalorieLightStatus =
            entries.firstOrNull { it.apiValue.equals(value, ignoreCase = true) } ?: UNDER_MINIMUM
    }
}

data class MacroTargets(
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
)

data class NutritionTotals(
    val calories: Double = 0.0,
    val proteinG: Double = 0.0,
    val carbsG: Double = 0.0,
    val fatG: Double = 0.0,
    val fiberG: Double = 0.0,
    val sugarG: Double = 0.0,
    val sodiumMg: Double = 0.0,
    val calciumMg: Double = 0.0,
    val ironMg: Double = 0.0,
    val vitaminCMg: Double = 0.0,
    val vitaminDMcg: Double = 0.0,
    val vitaminB12Mcg: Double = 0.0,
) {
    operator fun plus(other: NutritionTotals): NutritionTotals = NutritionTotals(
        calories = calories + other.calories,
        proteinG = proteinG + other.proteinG,
        carbsG = carbsG + other.carbsG,
        fatG = fatG + other.fatG,
        fiberG = fiberG + other.fiberG,
        sugarG = sugarG + other.sugarG,
        sodiumMg = sodiumMg + other.sodiumMg,
        calciumMg = calciumMg + other.calciumMg,
        ironMg = ironMg + other.ironMg,
        vitaminCMg = vitaminCMg + other.vitaminCMg,
        vitaminDMcg = vitaminDMcg + other.vitaminDMcg,
        vitaminB12Mcg = vitaminB12Mcg + other.vitaminB12Mcg,
    )

    fun scaledBy(factor: Double): NutritionTotals = NutritionTotals(
        calories = calories * factor,
        proteinG = proteinG * factor,
        carbsG = carbsG * factor,
        fatG = fatG * factor,
        fiberG = fiberG * factor,
        sugarG = sugarG * factor,
        sodiumMg = sodiumMg * factor,
        calciumMg = calciumMg * factor,
        ironMg = ironMg * factor,
        vitaminCMg = vitaminCMg * factor,
        vitaminDMcg = vitaminDMcg * factor,
        vitaminB12Mcg = vitaminB12Mcg * factor,
    )

    fun valueForMicroKey(key: String): Double = when (key) {
        "fiber_g" -> fiberG
        "sugar_g" -> sugarG
        "sodium_mg" -> sodiumMg
        "calcium_mg" -> calciumMg
        "iron_mg" -> ironMg
        "vitamin_c_mg" -> vitaminCMg
        "vitamin_d_mcg" -> vitaminDMcg
        "vitamin_b12_mcg" -> vitaminB12Mcg
        else -> 0.0
    }

    companion object {
        val ZERO = NutritionTotals()
    }
}

data class MetabolismMetrics(
    val bmr: Double,
    val tdee: Double,
    val activityMultiplier: Double,
    val targetDeficitKcal: Double,
    val effectiveDeficitKcal: Double,
    val rawTarget: Double,
    val minSafeKcal: Double,
    val dailyCalorieTarget: Double,
    val safetyWarning: Boolean,
    val safetyWarningMessageTr: String?,
    val macroTargets: MacroTargets,
)

data class UserProfile(
    val id: Int = 1,
    val age: Int = 28,
    val heightCm: Double = 175.0,
    val weightKg: Double = 78.0,
    val sex: Sex = Sex.MALE,
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val goalType: GoalType = GoalType.LOSE_WEIGHT,
    val isOnboarded: Boolean = false,
    val updatedAt: String? = null,
    val metrics: MetabolismMetrics,
)

data class MicronutrientProgress(
    val key: String,
    val labelTr: String,
    val unit: String,
    val consumed: Double,
    val dailyReference: Double,
    val percentOfDaily: Double,
    val isUpperLimit: Boolean,
    val topSourceName: String? = null,
    val topSourceValue: Double? = null,
)

data class CalorieStatus(
    val consumedKcal: Double,
    val dailyCalorieTarget: Double,
    val tdee: Double,
    val targetDeficitKcal: Double,
    val remainingKcal: Double,
    val excessKcal: Double,
    val actualDeficitVsTdee: Double,
    val progressRatio: Double,
    val lightStatus: CalorieLightStatus,
    val statusMessageTr: String,
)

data class FoodItem(
    val id: Int,
    val nameTr: String,
    val aliases: List<String>,
    val category: String,
    val iconKey: String,
    val isCustom: Boolean,
    val nutritionPer100g: NutritionTotals,
    val defaultUnit: String,
    val unitGramsMap: Map<String, Double>,
) {
    fun gramsFor(quantity: Double, unit: String): Double {
        val normalized = unit.trim().lowercase()
        val unitWeight = unitGramsMap.entries.firstOrNull {
            it.key.lowercase() == normalized
        }?.value ?: when (normalized) {
            "g", "gr", "gram" -> 1.0
            "ml" -> 1.0
            "yk", "yemek kaşığı" -> unitGramsMap["yemek kaşığı"] ?: 15.0
            "tk", "tatlı kaşığı" -> unitGramsMap["tatlı kaşığı"] ?: 5.0
            "çk", "çay kaşığı" -> unitGramsMap["çay kaşığı"] ?: 3.0
            "su bardağı", "bardak" -> unitGramsMap["su bardağı"] ?: 200.0
            "dilim" -> unitGramsMap["dilim"] ?: 30.0
            "kase" -> unitGramsMap["kase"] ?: 220.0
            "tabak", "orta tabak", "çukur tabak" -> unitGramsMap["tabak"] ?: 250.0
            "küçük tabak", "kucuk tabak" -> unitGramsMap["küçük tabak"] ?: 180.0
            "büyük tabak", "buyuk tabak" -> unitGramsMap["büyük tabak"] ?: 330.0
            "kepçe", "kepce" -> unitGramsMap["kepçe"] ?: 120.0
            "porsiyon" -> unitGramsMap["porsiyon"] ?: 220.0
            "adet" -> unitGramsMap["adet"] ?: 50.0
            else -> unitGramsMap[defaultUnit] ?: 100.0
        }
        return (quantity * unitWeight).coerceAtLeast(0.0)
    }
}

data class MealIngredient(
    val id: Int,
    val foodItemId: Int?,
    val name: String,
    val iconKey: String,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val nutrition: NutritionTotals,
)

data class MealEntry(
    val id: Int,
    val logDate: LocalDate,
    val mealType: MealType,
    val name: String,
    val isComposite: Boolean,
    val iconKey: String,
    val foodItemId: Int?,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val nutrition: NutritionTotals,
    val ingredients: List<MealIngredient>,
    val createdAt: String? = null,
)

data class DailyDashboard(
    val logDate: LocalDate,
    val calorieStatus: CalorieStatus,
    val totals: NutritionTotals,
    val macroTargets: MacroTargets,
    val micronutrients: List<MicronutrientProgress>,
    val mealsByType: Map<MealType, List<MealEntry>>,
    val mealTypeCalories: Map<MealType, Double>,
)

data class DayHistoryItem(
    val logDate: LocalDate,
    val consumedKcal: Double,
    val dailyCalorieTarget: Double,
    val tdee: Double,
    val remainingKcal: Double,
    val actualDeficitVsTdee: Double,
    val progressRatio: Double,
    val lightStatus: CalorieLightStatus,
    val mealCount: Int,
    val proteinG: Double,
    val carbsG: Double,
    val fatG: Double,
)

data class HistorySummary(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val daysCount: Int,
    val avgConsumedKcal: Double,
    val avgDeficitVsTdee: Double,
    val daysOnTarget: Int,
    val days: List<DayHistoryItem>,
)

/**
 * Aggregated weekly or monthly diet evaluation computed over logged days
 * (days with at least one meal recorded) against the user's BMR/TDEE & target.
 */
data class PeriodEvaluationSummary(
    val startDate: LocalDate,
    val endDate: LocalDate,
    val totalDaysInPeriod: Int,
    val loggedDaysCount: Int,
    val totalConsumedKcal: Double,
    val totalTdeeLoggedDays: Double,
    val totalTargetLoggedDays: Double,
    /** Positive = net calorie deficit (burned more than eaten); Negative = calorie surplus. */
    val netDeficitVsTdee: Double,
    /** Positive = stayed under daily target; Negative = exceeded target. */
    val netDiffVsTarget: Double,
    /** Planned cumulative deficit across logged days (totalTdee - totalTarget). */
    val plannedDeficitLoggedDays: Double,
    /** Estimated fat/weight change in kg (7700 kcal ≈ 1 kg; negative = weight loss). */
    val estimatedWeightChangeKg: Double,
    val avgDailyConsumedKcal: Double,
    val avgDailyTdee: Double,
    val avgDailyDeficitVsTdee: Double,
    val avgProteinG: Double,
    val avgCarbsG: Double,
    val avgFatG: Double,
    val daysIdealOrNear: Int,
    val daysOverTarget: Int,
    val days: List<DayHistoryItem>,
)

/** One calendar week slice (Mon–Sun clipped to the month) inside a monthly evaluation. */
data class WeeklySliceSummary(
    val weekIndex: Int,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val totalDays: Int,
    val loggedDays: Int,
    val totalConsumedKcal: Double,
    val totalTdeeLoggedDays: Double,
    val netDeficitVsTdee: Double,
    val avgConsumedKcal: Double,
    val daysOnTarget: Int,
)

data class ParsedIngredientPreview(
    val foodItemId: Int?,
    val name: String,
    val iconKey: String,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val confidence: Double,
    val nutrition: NutritionTotals,
)

data class ParsedMealPreview(
    val name: String,
    val isComposite: Boolean,
    val iconKey: String,
    val foodItemId: Int?,
    val quantity: Double,
    val unit: String,
    val grams: Double,
    val confidence: Double,
    val nutrition: NutritionTotals,
    val ingredients: List<ParsedIngredientPreview>,
    val mealType: MealType? = null,
)

data class ParseMealResult(
    val rawText: String,
    val parserSource: String,
    val parsedMeals: List<ParsedMealPreview>,
    val unrecognizedItems: List<String>,
    val saved: Boolean,
    val savedMealIds: List<Int>,
    val aiNoteTr: String? = null,
    val geminiConfigured: Boolean = false,
    /** Token usage of the Gemini call made for this parse (null = no paid call: catalog / cache). */
    val aiUsage: AiCallUsage? = null,
    /** Human readable reason when Gemini was needed but could not answer (limit, invalid key, network). */
    val aiErrorTr: String? = null,
    /** Clean Turkish food text after AI / N-best voice dictation correction (when changed). */
    val correctedTextTr: String? = null,
)

/** Token usage reported by Gemini API `usageMetadata` for a single request. */
data class AiCallUsage(
    val model: String,
    val inputTokens: Int,
    val outputTokens: Int,
    val estimatedCostUsd: Double,
) {
    val totalTokens: Int get() = inputTokens + outputTokens
}

/** Locally accumulated Gemini usage counters (Google does not expose remaining quota via the API). */
data class AiUsageStats(
    val todayRequests: Int = 0,
    val todayTokens: Long = 0,
    val monthRequests: Int = 0,
    val monthTokens: Long = 0,
    val monthEstimatedCostUsd: Double = 0.0,
)

/** Selectable Gemini model shown in Profile and Voice Entry menus. */
data class GeminiModelOption(
    val id: String,
    val displayName: String,
    val isFreeTier: Boolean,
    val tierLabelTr: String,
    val descriptionTr: String,
)

data class AiSettings(
    val configured: Boolean = false,
    val maskedApiKey: String? = null,
    val model: String = "gemini-3.5-flash",
    val enableSearchGrounding: Boolean = false,
    val cachedRecipesCount: Int = 0,
    val usage: AiUsageStats = AiUsageStats(),
)

data class AiTestResult(
    val ok: Boolean,
    val model: String,
    val messageTr: String,
)

data class SavedMealTemplate(
    val id: Int,
    val name: String,
    val iconKey: String,
    val defaultMealType: MealType,
    val grams: Double,
    val nutrition: NutritionTotals,
    val ingredients: List<MealIngredient>,
    val createdAt: String? = null,
)

enum class ConnectionMode {
    ONLINE,
    OFFLINE_FALLBACK,
}
