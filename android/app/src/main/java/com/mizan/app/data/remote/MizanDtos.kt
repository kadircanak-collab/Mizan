package com.mizan.app.data.remote

import com.google.gson.annotations.SerializedName
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.AiSettings
import com.mizan.app.domain.model.AiTestResult
import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.CalorieStatus
import com.mizan.app.domain.model.DailyDashboard
import com.mizan.app.domain.model.DayHistoryItem
import com.mizan.app.domain.model.FoodItem
import com.mizan.app.domain.model.GoalType
import com.mizan.app.domain.model.HistorySummary
import com.mizan.app.domain.model.MacroTargets
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.MealIngredient
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.MetabolismMetrics
import com.mizan.app.domain.model.MicronutrientProgress
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.model.ParseMealResult
import com.mizan.app.domain.model.ParsedIngredientPreview
import com.mizan.app.domain.model.ParsedMealPreview
import com.mizan.app.domain.model.SavedMealTemplate
import com.mizan.app.domain.model.Sex
import com.mizan.app.domain.model.UserProfile
import java.time.LocalDate

data class HealthResponseDto(
    @SerializedName("status") val status: String = "",
    @SerializedName("service") val service: String = "",
    @SerializedName("version") val version: String = "",
    @SerializedName("foods_seeded") val foodsSeeded: Int = 0,
)

data class NutritionTotalsDto(
    @SerializedName("calories") val calories: Double = 0.0,
    @SerializedName("protein_g") val proteinG: Double = 0.0,
    @SerializedName("carbs_g") val carbsG: Double = 0.0,
    @SerializedName("fat_g") val fatG: Double = 0.0,
    @SerializedName("fiber_g") val fiberG: Double = 0.0,
    @SerializedName("sugar_g") val sugarG: Double = 0.0,
    @SerializedName("sodium_mg") val sodiumMg: Double = 0.0,
    @SerializedName("calcium_mg") val calciumMg: Double = 0.0,
    @SerializedName("iron_mg") val ironMg: Double = 0.0,
    @SerializedName("vitamin_c_mg") val vitaminCMg: Double = 0.0,
    @SerializedName("vitamin_d_mcg") val vitaminDMcg: Double = 0.0,
    @SerializedName("vitamin_b12_mcg") val vitaminB12Mcg: Double = 0.0,
)

data class MacroTargetsDto(
    @SerializedName("protein_g") val proteinG: Double = 0.0,
    @SerializedName("carbs_g") val carbsG: Double = 0.0,
    @SerializedName("fat_g") val fatG: Double = 0.0,
)

data class ProfileRequestDto(
    @SerializedName("age") val age: Int,
    @SerializedName("height_cm") val heightCm: Double,
    @SerializedName("weight_kg") val weightKg: Double,
    @SerializedName("sex") val sex: String,
    @SerializedName("activity_level") val activityLevel: String,
    @SerializedName("target_deficit_kcal") val targetDeficitKcal: Double,
    @SerializedName("goal_type") val goalType: String? = null,
)

data class ProfileResponseDto(
    @SerializedName("id") val id: Int = 1,
    @SerializedName("age") val age: Int = 28,
    @SerializedName("height_cm") val heightCm: Double = 175.0,
    @SerializedName("weight_kg") val weightKg: Double = 78.0,
    @SerializedName("sex") val sex: String = "male",
    @SerializedName("activity_level") val activityLevel: String = "moderate",
    @SerializedName("goal_type") val goalType: String = "lose_weight",
    @SerializedName("is_onboarded") val isOnboarded: Boolean = false,
    @SerializedName("updated_at") val updatedAt: String? = null,
    @SerializedName("bmr") val bmr: Double = 0.0,
    @SerializedName("tdee") val tdee: Double = 0.0,
    @SerializedName("activity_multiplier") val activityMultiplier: Double = 1.55,
    @SerializedName("target_deficit_kcal") val targetDeficitKcal: Double = 500.0,
    @SerializedName("effective_deficit_kcal") val effectiveDeficitKcal: Double = 500.0,
    @SerializedName("raw_target") val rawTarget: Double = 0.0,
    @SerializedName("min_safe_kcal") val minSafeKcal: Double = 1500.0,
    @SerializedName("daily_calorie_target") val dailyCalorieTarget: Double = 1800.0,
    @SerializedName("safety_warning") val safetyWarning: Boolean = false,
    @SerializedName("safety_warning_message_tr") val safetyWarningMessageTr: String? = null,
    @SerializedName("macro_targets") val macroTargets: MacroTargetsDto = MacroTargetsDto(),
)

data class ProfilePreviewResponseDto(
    @SerializedName("bmr") val bmr: Double = 0.0,
    @SerializedName("tdee") val tdee: Double = 0.0,
    @SerializedName("activity_multiplier") val activityMultiplier: Double = 1.55,
    @SerializedName("target_deficit_kcal") val targetDeficitKcal: Double = 500.0,
    @SerializedName("effective_deficit_kcal") val effectiveDeficitKcal: Double = 500.0,
    @SerializedName("raw_target") val rawTarget: Double = 0.0,
    @SerializedName("min_safe_kcal") val minSafeKcal: Double = 1500.0,
    @SerializedName("daily_calorie_target") val dailyCalorieTarget: Double = 1800.0,
    @SerializedName("safety_warning") val safetyWarning: Boolean = false,
    @SerializedName("safety_warning_message_tr") val safetyWarningMessageTr: String? = null,
    @SerializedName("macro_targets") val macroTargets: MacroTargetsDto = MacroTargetsDto(),
)

data class FoodItemDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name_tr") val nameTr: String = "",
    @SerializedName("aliases") val aliases: List<String> = emptyList(),
    @SerializedName("category") val category: String = "other",
    @SerializedName("icon_key") val iconKey: String = "ic_food_default",
    @SerializedName("is_custom") val isCustom: Boolean = false,
    @SerializedName("nutrition_per_100g") val nutritionPer100g: NutritionTotalsDto = NutritionTotalsDto(),
    @SerializedName("default_unit") val defaultUnit: String = "g",
    @SerializedName("unit_grams_map") val unitGramsMap: Map<String, Double> = emptyMap(),
)

data class FoodListResponseDto(
    @SerializedName("items") val items: List<FoodItemDto> = emptyList(),
    @SerializedName("total") val total: Int = 0,
)

data class CreateFoodRequestDto(
    @SerializedName("name_tr") val nameTr: String,
    @SerializedName("aliases") val aliases: List<String> = emptyList(),
    @SerializedName("category") val category: String = "other",
    @SerializedName("icon_key") val iconKey: String = "ic_food_default",
    @SerializedName("nutrition_per_100g") val nutritionPer100g: NutritionTotalsDto,
    @SerializedName("default_unit") val defaultUnit: String = "g",
    @SerializedName("unit_grams_map") val unitGramsMap: Map<String, Double> = mapOf("g" to 1.0),
)

data class CalorieStatusDto(
    @SerializedName("consumed_kcal") val consumedKcal: Double = 0.0,
    @SerializedName("daily_calorie_target") val dailyCalorieTarget: Double = 1800.0,
    @SerializedName("tdee") val tdee: Double = 2300.0,
    @SerializedName("target_deficit_kcal") val targetDeficitKcal: Double = 500.0,
    @SerializedName("remaining_kcal") val remainingKcal: Double = 1800.0,
    @SerializedName("excess_kcal") val excessKcal: Double = 0.0,
    @SerializedName("actual_deficit_vs_tdee") val actualDeficitVsTdee: Double = 2300.0,
    @SerializedName("progress_ratio") val progressRatio: Double = 0.0,
    @SerializedName("light_status") val lightStatus: String = "under_minimum",
    @SerializedName("status_message_tr") val statusMessageTr: String = "",
)

data class MicronutrientProgressDto(
    @SerializedName("key") val key: String = "",
    @SerializedName("label_tr") val labelTr: String = "",
    @SerializedName("unit") val unit: String = "",
    @SerializedName("consumed") val consumed: Double = 0.0,
    @SerializedName("daily_reference") val dailyReference: Double = 1.0,
    @SerializedName("percent_of_daily") val percentOfDaily: Double = 0.0,
    @SerializedName("is_upper_limit") val isUpperLimit: Boolean = false,
)

data class MealIngredientDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("food_item_id") val foodItemId: Int? = null,
    @SerializedName("name") val name: String = "",
    @SerializedName("icon_key") val iconKey: String = "ic_food_default",
    @SerializedName("quantity") val quantity: Double = 1.0,
    @SerializedName("unit") val unit: String = "g",
    @SerializedName("grams") val grams: Double = 0.0,
    @SerializedName("nutrition") val nutrition: NutritionTotalsDto = NutritionTotalsDto(),
)

data class MealEntryDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("log_date") val logDate: String = "",
    @SerializedName("meal_type") val mealType: String = "breakfast",
    @SerializedName("name") val name: String = "",
    @SerializedName("is_composite") val isComposite: Boolean = false,
    @SerializedName("icon_key") val iconKey: String = "ic_food_default",
    @SerializedName("food_item_id") val foodItemId: Int? = null,
    @SerializedName("quantity") val quantity: Double = 1.0,
    @SerializedName("unit") val unit: String = "porsiyon",
    @SerializedName("grams") val grams: Double = 0.0,
    @SerializedName("nutrition") val nutrition: NutritionTotalsDto = NutritionTotalsDto(),
    @SerializedName("ingredients") val ingredients: List<MealIngredientDto> = emptyList(),
    @SerializedName("created_at") val createdAt: String? = null,
)

data class DailySummaryResponseDto(
    @SerializedName("log_date") val logDate: String = "",
    @SerializedName("calorie_status") val calorieStatus: CalorieStatusDto = CalorieStatusDto(),
    @SerializedName("totals") val totals: NutritionTotalsDto = NutritionTotalsDto(),
    @SerializedName("macro_targets") val macroTargets: MacroTargetsDto = MacroTargetsDto(),
    @SerializedName("micronutrients") val micronutrients: List<MicronutrientProgressDto> = emptyList(),
    @SerializedName("meals_by_type") val mealsByType: Map<String, List<MealEntryDto>> = emptyMap(),
    @SerializedName("meal_type_calories") val mealTypeCalories: Map<String, Double> = emptyMap(),
)

data class DayHistoryItemDto(
    @SerializedName("log_date") val logDate: String = "",
    @SerializedName("consumed_kcal") val consumedKcal: Double = 0.0,
    @SerializedName("daily_calorie_target") val dailyCalorieTarget: Double = 1800.0,
    @SerializedName("tdee") val tdee: Double = 2300.0,
    @SerializedName("remaining_kcal") val remainingKcal: Double = 1800.0,
    @SerializedName("actual_deficit_vs_tdee") val actualDeficitVsTdee: Double = 2300.0,
    @SerializedName("progress_ratio") val progressRatio: Double = 0.0,
    @SerializedName("light_status") val lightStatus: String = "under_minimum",
    @SerializedName("meal_count") val mealCount: Int = 0,
    @SerializedName("protein_g") val proteinG: Double = 0.0,
    @SerializedName("carbs_g") val carbsG: Double = 0.0,
    @SerializedName("fat_g") val fatG: Double = 0.0,
)

data class HistorySummaryResponseDto(
    @SerializedName("start_date") val startDate: String = "",
    @SerializedName("end_date") val endDate: String = "",
    @SerializedName("days_count") val daysCount: Int = 7,
    @SerializedName("avg_consumed_kcal") val avgConsumedKcal: Double = 0.0,
    @SerializedName("avg_deficit_vs_tdee") val avgDeficitVsTdee: Double = 0.0,
    @SerializedName("days_on_target") val daysOnTarget: Int = 0,
    @SerializedName("days") val days: List<DayHistoryItemDto> = emptyList(),
)

data class IngredientInputDto(
    @SerializedName("food_item_id") val foodItemId: Int? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("icon_key") val iconKey: String? = null,
    @SerializedName("quantity") val quantity: Double,
    @SerializedName("unit") val unit: String,
    @SerializedName("grams") val grams: Double? = null,
    @SerializedName("nutrition") val nutrition: NutritionTotalsDto? = null,
)

data class CreateMealRequestDto(
    @SerializedName("log_date") val logDate: String,
    @SerializedName("meal_type") val mealType: String,
    @SerializedName("is_composite") val isComposite: Boolean,
    @SerializedName("name") val name: String? = null,
    @SerializedName("food_item_id") val foodItemId: Int? = null,
    @SerializedName("quantity") val quantity: Double? = null,
    @SerializedName("unit") val unit: String? = null,
    @SerializedName("grams") val grams: Double? = null,
    @SerializedName("icon_key") val iconKey: String? = null,
    @SerializedName("nutrition") val nutrition: NutritionTotalsDto? = null,
    @SerializedName("ingredients") val ingredients: List<IngredientInputDto>? = null,
)

data class UpdateMealRequestDto(
    @SerializedName("name") val name: String? = null,
    @SerializedName("meal_type") val mealType: String? = null,
    @SerializedName("quantity") val quantity: Double? = null,
    @SerializedName("unit") val unit: String? = null,
    @SerializedName("grams") val grams: Double? = null,
    @SerializedName("ingredients") val ingredients: List<IngredientInputDto>? = null,
)

data class DeleteResponseDto(
    @SerializedName("deleted") val deleted: Boolean = false,
    @SerializedName("id") val id: Int = 0,
)

data class ParseMealRequestDto(
    @SerializedName("text") val text: String,
    @SerializedName("log_date") val logDate: String? = null,
    @SerializedName("meal_type") val mealType: String? = null,
    @SerializedName("save") val save: Boolean = false,
    @SerializedName("use_ai") val useAi: Boolean? = null,
)

data class ParsedIngredientPreviewDto(
    @SerializedName("food_item_id") val foodItemId: Int? = null,
    @SerializedName("name") val name: String = "",
    @SerializedName("icon_key") val iconKey: String = "ic_food_default",
    @SerializedName("quantity") val quantity: Double = 1.0,
    @SerializedName("unit") val unit: String = "g",
    @SerializedName("grams") val grams: Double = 0.0,
    @SerializedName("confidence") val confidence: Double = 1.0,
    @SerializedName("nutrition") val nutrition: NutritionTotalsDto = NutritionTotalsDto(),
)

data class ParsedMealPreviewDto(
    @SerializedName("name") val name: String = "",
    @SerializedName("is_composite") val isComposite: Boolean = false,
    @SerializedName("icon_key") val iconKey: String = "ic_food_default",
    @SerializedName("food_item_id") val foodItemId: Int? = null,
    @SerializedName("quantity") val quantity: Double = 1.0,
    @SerializedName("unit") val unit: String = "porsiyon",
    @SerializedName("grams") val grams: Double = 0.0,
    @SerializedName("confidence") val confidence: Double = 1.0,
    @SerializedName("nutrition") val nutrition: NutritionTotalsDto = NutritionTotalsDto(),
    @SerializedName("ingredients") val ingredients: List<ParsedIngredientPreviewDto> = emptyList(),
)

data class ParseMealResponseDto(
    @SerializedName("raw_text") val rawText: String = "",
    @SerializedName("parser_source") val parserSource: String = "deterministic",
    @SerializedName("parsed_meals") val parsedMeals: List<ParsedMealPreviewDto> = emptyList(),
    @SerializedName("unrecognized_items") val unrecognizedItems: List<String> = emptyList(),
    @SerializedName("saved") val saved: Boolean = false,
    @SerializedName("saved_meal_ids") val savedMealIds: List<Int> = emptyList(),
    @SerializedName("ai_note_tr") val aiNoteTr: String? = null,
    @SerializedName("gemini_configured") val geminiConfigured: Boolean = false,
)

data class AiSettingsResponseDto(
    @SerializedName("configured") val configured: Boolean = false,
    @SerializedName("masked_api_key") val maskedApiKey: String? = null,
    @SerializedName("model") val model: String = "gemini-3.5-flash-lite",
    @SerializedName("enable_search_grounding") val enableSearchGrounding: Boolean = false,
    @SerializedName("cached_recipes_count") val cachedRecipesCount: Int = 0,
)

data class AiSettingsUpdateRequestDto(
    @SerializedName("api_key") val apiKey: String? = null,
    @SerializedName("model") val model: String? = null,
    @SerializedName("enable_search_grounding") val enableSearchGrounding: Boolean? = null,
)

data class AiTestResponseDto(
    @SerializedName("ok") val ok: Boolean = false,
    @SerializedName("model") val model: String = "gemini-3.5-flash-lite",
    @SerializedName("message_tr") val messageTr: String = "",
)

data class SavedMealTemplateDto(
    @SerializedName("id") val id: Int = 0,
    @SerializedName("name") val name: String = "",
    @SerializedName("icon_key") val iconKey: String = "ic_food_default",
    @SerializedName("default_meal_type") val defaultMealType: String? = null,
    @SerializedName("grams") val grams: Double = 0.0,
    @SerializedName("nutrition") val nutrition: NutritionTotalsDto = NutritionTotalsDto(),
    @SerializedName("ingredients") val ingredients: List<MealIngredientDto> = emptyList(),
    @SerializedName("created_at") val createdAt: String? = null,
)

data class CreateTemplateRequestDto(
    @SerializedName("name") val name: String,
    @SerializedName("default_meal_type") val defaultMealType: String? = null,
    @SerializedName("source_meal_id") val sourceMealId: Int? = null,
    @SerializedName("ingredients") val ingredients: List<IngredientInputDto>? = null,
)

data class ApplyTemplateRequestDto(
    @SerializedName("log_date") val logDate: String,
    @SerializedName("meal_type") val mealType: String,
    @SerializedName("servings") val servings: Double = 1.0,
)

// --- Domain Mappers ---

fun NutritionTotalsDto.toDomain(): NutritionTotals = NutritionTotals(
    calories = calories,
    proteinG = proteinG,
    carbsG = carbsG,
    fatG = fatG,
    fiberG = fiberG,
    sugarG = sugarG,
    sodiumMg = sodiumMg,
    calciumMg = calciumMg,
    ironMg = ironMg,
    vitaminCMg = vitaminCMg,
    vitaminDMcg = vitaminDMcg,
    vitaminB12Mcg = vitaminB12Mcg,
)

fun NutritionTotals.toDto(): NutritionTotalsDto = NutritionTotalsDto(
    calories = calories,
    proteinG = proteinG,
    carbsG = carbsG,
    fatG = fatG,
    fiberG = fiberG,
    sugarG = sugarG,
    sodiumMg = sodiumMg,
    calciumMg = calciumMg,
    ironMg = ironMg,
    vitaminCMg = vitaminCMg,
    vitaminDMcg = vitaminDMcg,
    vitaminB12Mcg = vitaminB12Mcg,
)

fun MacroTargetsDto.toDomain(): MacroTargets = MacroTargets(
    proteinG = proteinG,
    carbsG = carbsG,
    fatG = fatG,
)

fun ProfileResponseDto.toDomain(): UserProfile = UserProfile(
    id = id,
    age = age,
    heightCm = heightCm,
    weightKg = weightKg,
    sex = Sex.fromApi(sex),
    activityLevel = ActivityLevel.fromApi(activityLevel),
    goalType = GoalType.fromApi(goalType),
    isOnboarded = isOnboarded,
    updatedAt = updatedAt,
    metrics = MetabolismMetrics(
        bmr = bmr,
        tdee = tdee,
        activityMultiplier = activityMultiplier,
        targetDeficitKcal = targetDeficitKcal,
        effectiveDeficitKcal = effectiveDeficitKcal,
        rawTarget = rawTarget,
        minSafeKcal = minSafeKcal,
        dailyCalorieTarget = dailyCalorieTarget,
        safetyWarning = safetyWarning,
        safetyWarningMessageTr = safetyWarningMessageTr,
        macroTargets = macroTargets.toDomain(),
    ),
)

fun ProfilePreviewResponseDto.toDomain(): MetabolismMetrics = MetabolismMetrics(
    bmr = bmr,
    tdee = tdee,
    activityMultiplier = activityMultiplier,
    targetDeficitKcal = targetDeficitKcal,
    effectiveDeficitKcal = effectiveDeficitKcal,
    rawTarget = rawTarget,
    minSafeKcal = minSafeKcal,
    dailyCalorieTarget = dailyCalorieTarget,
    safetyWarning = safetyWarning,
    safetyWarningMessageTr = safetyWarningMessageTr,
    macroTargets = macroTargets.toDomain(),
)

fun FoodItemDto.toDomain(): FoodItem = FoodItem(
    id = id,
    nameTr = nameTr,
    aliases = aliases,
    category = category,
    iconKey = iconKey,
    isCustom = isCustom,
    nutritionPer100g = nutritionPer100g.toDomain(),
    defaultUnit = defaultUnit,
    unitGramsMap = unitGramsMap,
)

fun CalorieStatusDto.toDomain(): CalorieStatus = CalorieStatus(
    consumedKcal = consumedKcal,
    dailyCalorieTarget = dailyCalorieTarget,
    tdee = tdee,
    targetDeficitKcal = targetDeficitKcal,
    remainingKcal = remainingKcal,
    excessKcal = excessKcal,
    actualDeficitVsTdee = actualDeficitVsTdee,
    progressRatio = progressRatio,
    lightStatus = CalorieLightStatus.fromApi(lightStatus),
    statusMessageTr = statusMessageTr,
)

fun MicronutrientProgressDto.toDomain(): MicronutrientProgress = MicronutrientProgress(
    key = key,
    labelTr = labelTr,
    unit = unit,
    consumed = consumed,
    dailyReference = dailyReference,
    percentOfDaily = percentOfDaily,
    isUpperLimit = isUpperLimit,
)

fun MealIngredientDto.toDomain(): MealIngredient = MealIngredient(
    id = id,
    foodItemId = foodItemId,
    name = name,
    iconKey = iconKey,
    quantity = quantity,
    unit = unit,
    grams = grams,
    nutrition = nutrition.toDomain(),
)

fun MealEntryDto.toDomain(): MealEntry = MealEntry(
    id = id,
    logDate = runCatching { LocalDate.parse(logDate) }.getOrElse { LocalDate.now() },
    mealType = MealType.fromApi(mealType),
    name = name,
    isComposite = isComposite,
    iconKey = iconKey,
    foodItemId = foodItemId,
    quantity = quantity,
    unit = unit,
    grams = grams,
    nutrition = nutrition.toDomain(),
    ingredients = ingredients.map { it.toDomain() },
    createdAt = createdAt,
)

fun DailySummaryResponseDto.toDomain(): DailyDashboard {
    val parsedMealsByType = MealType.entries.associateWith { type ->
        mealsByType[type.apiValue].orEmpty().map { it.toDomain() }
    }
    val allMeals = parsedMealsByType.values.flatten()
    val enrichedMicros = MetabolismCalculator.enrichMicrosWithTopSources(
        micros = micronutrients.map { it.toDomain() },
        meals = allMeals,
    )
    return DailyDashboard(
        logDate = runCatching { LocalDate.parse(logDate) }.getOrElse { LocalDate.now() },
        calorieStatus = calorieStatus.toDomain(),
        totals = totals.toDomain(),
        macroTargets = macroTargets.toDomain(),
        micronutrients = enrichedMicros,
        mealsByType = parsedMealsByType,
        mealTypeCalories = MealType.entries.associateWith { type ->
            mealTypeCalories[type.apiValue] ?: 0.0
        },
    )
}

fun DayHistoryItemDto.toDomain(): DayHistoryItem = DayHistoryItem(
    logDate = runCatching { LocalDate.parse(logDate) }.getOrElse { LocalDate.now() },
    consumedKcal = consumedKcal,
    dailyCalorieTarget = dailyCalorieTarget,
    tdee = tdee,
    remainingKcal = remainingKcal,
    actualDeficitVsTdee = actualDeficitVsTdee,
    progressRatio = progressRatio,
    lightStatus = CalorieLightStatus.fromApi(lightStatus),
    mealCount = mealCount,
    proteinG = proteinG,
    carbsG = carbsG,
    fatG = fatG,
)

fun HistorySummaryResponseDto.toDomain(): HistorySummary = HistorySummary(
    startDate = runCatching { LocalDate.parse(startDate) }.getOrElse { LocalDate.now().minusDays(6) },
    endDate = runCatching { LocalDate.parse(endDate) }.getOrElse { LocalDate.now() },
    daysCount = daysCount,
    avgConsumedKcal = avgConsumedKcal,
    avgDeficitVsTdee = avgDeficitVsTdee,
    daysOnTarget = daysOnTarget,
    days = days.map { it.toDomain() },
)

fun ParsedIngredientPreviewDto.toDomain(): ParsedIngredientPreview = ParsedIngredientPreview(
    foodItemId = foodItemId,
    name = name,
    iconKey = iconKey,
    quantity = quantity,
    unit = unit,
    grams = grams,
    confidence = confidence,
    nutrition = nutrition.toDomain(),
)

fun ParsedMealPreviewDto.toDomain(): ParsedMealPreview = ParsedMealPreview(
    name = name,
    isComposite = isComposite,
    iconKey = iconKey,
    foodItemId = foodItemId,
    quantity = quantity,
    unit = unit,
    grams = grams,
    confidence = confidence,
    nutrition = nutrition.toDomain(),
    ingredients = ingredients.map { it.toDomain() },
)

fun ParseMealResponseDto.toDomain(): ParseMealResult = ParseMealResult(
    rawText = rawText,
    parserSource = parserSource,
    parsedMeals = parsedMeals.map { it.toDomain() },
    unrecognizedItems = unrecognizedItems,
    saved = saved,
    savedMealIds = savedMealIds,
    aiNoteTr = aiNoteTr,
    geminiConfigured = geminiConfigured,
)

fun AiSettingsResponseDto.toDomain(): AiSettings = AiSettings(
    configured = configured,
    maskedApiKey = maskedApiKey,
    model = model,
    enableSearchGrounding = enableSearchGrounding,
    cachedRecipesCount = cachedRecipesCount,
)

fun AiTestResponseDto.toDomain(): AiTestResult = AiTestResult(
    ok = ok,
    model = model,
    messageTr = messageTr,
)

fun SavedMealTemplateDto.toDomain(): SavedMealTemplate = SavedMealTemplate(
    id = id,
    name = name,
    iconKey = iconKey,
    defaultMealType = MealType.fromApi(defaultMealType),
    grams = grams,
    nutrition = nutrition.toDomain(),
    ingredients = ingredients.map { it.toDomain() },
    createdAt = createdAt,
)
