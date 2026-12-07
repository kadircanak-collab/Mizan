package com.mizan.app.data.local

import com.google.gson.GsonBuilder
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.DailyDashboard
import com.mizan.app.domain.model.DayHistoryItem
import com.mizan.app.domain.model.FoodItem
import com.mizan.app.domain.model.GoalType
import com.mizan.app.domain.model.HistorySummary
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.MealIngredient
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.model.ParseMealResult
import com.mizan.app.domain.model.ParsedIngredientPreview
import com.mizan.app.domain.model.ParsedMealPreview
import com.mizan.app.domain.model.SavedMealTemplate
import com.mizan.app.domain.model.Sex
import com.mizan.app.domain.model.UserProfile
import com.mizan.app.domain.util.TurkishFormatter
import java.time.Instant
import java.time.LocalDate
import kotlin.math.round

/**
 * Persistent on-device nutrition, meal log, recipe, and Turkish NLP store.
 * Powers 100% standalone operation on physical phones (Honor 400) as well as offline fallback.
 */
class OfflineMizanStore(private val prefs: PreferencesManager? = null) {

    private var profile: UserProfile = prefs?.getSavedProfile() ?: defaultProfile()
    private val foods = starterTurkishFoods().toMutableList()
    private val meals = mutableListOf<MealEntry>()
    private val templates = mutableListOf<SavedMealTemplate>()
    private var nextMealId = 100
    private var nextIngredientId = 1000
    private var nextTemplateId = 50

    init {
        val loadedMeals = prefs?.loadMeals()
        if (loadedMeals != null) {
            meals.addAll(loadedMeals)
            nextMealId = maxOf(nextMealId, (meals.maxOfOrNull { it.id } ?: 99) + 1)
            val maxIng = meals.flatMap { it.ingredients }.maxOfOrNull { it.id } ?: 999
            nextIngredientId = maxOf(nextIngredientId, maxIng + 1)
        }

        val loadedTemplates = prefs?.loadTemplates()
        if (loadedTemplates != null) {
            templates.addAll(loadedTemplates)
            nextTemplateId = maxOf(nextTemplateId, (templates.maxOfOrNull { it.id } ?: 49) + 1)
        } else {
            seedInitialTemplate()
        }
    }

    private fun persistMeals() {
        prefs?.saveMeals(meals.toList())
    }

    private fun persistTemplates() {
        prefs?.saveTemplates(templates.toList())
    }

    private fun defaultProfile(): UserProfile {
        val metrics = MetabolismCalculator.calculate(
            age = 28,
            heightCm = 175.0,
            weightKg = 78.0,
            sex = Sex.MALE,
            activityLevel = ActivityLevel.MODERATE,
            targetDeficitKcal = 500.0,
        )
        return UserProfile(
            id = 1,
            age = 28,
            heightCm = 175.0,
            weightKg = 78.0,
            sex = Sex.MALE,
            activityLevel = ActivityLevel.MODERATE,
            goalType = GoalType.LOSE_WEIGHT,
            isOnboarded = false,
            metrics = metrics,
        )
    }

    private fun seedInitialTemplate() {
        val egg = foods.first { it.id == 1 }
        val sucuk = foods.first { it.id == 3 }
        val oliveOil = foods.first { it.id == 26 }
        val ingredients = listOf(
            buildIngredient(egg, 2.0, "adet"),
            buildIngredient(sucuk, 50.0, "g"),
            buildIngredient(oliveOil, 1.0, "yemek kaşığı"),
        )
        templates.add(
            SavedMealTemplate(
                id = 1,
                name = "Sucuklu Yumurta",
                iconKey = "ic_food_egg",
                defaultMealType = MealType.BREAKFAST,
                grams = ingredients.sumOf { it.grams },
                nutrition = MetabolismCalculator.sumNutrition(ingredients.map { it.nutrition }),
                ingredients = ingredients,
                createdAt = Instant.now().toString(),
            )
        )
    }

    @Synchronized
    fun getProfile(): UserProfile = profile

    @Synchronized
    fun cacheProfile(updated: UserProfile) {
        profile = updated
        prefs?.saveProfile(updated)
    }

    @Synchronized
    fun updateProfile(
        age: Int,
        heightCm: Double,
        weightKg: Double,
        sex: Sex,
        activityLevel: ActivityLevel,
        targetDeficitKcal: Double,
    ): UserProfile {
        val metrics = MetabolismCalculator.calculate(
            age = age,
            heightCm = heightCm,
            weightKg = weightKg,
            sex = sex,
            activityLevel = activityLevel,
            targetDeficitKcal = targetDeficitKcal,
        )
        profile = UserProfile(
            id = 1,
            age = age,
            heightCm = heightCm,
            weightKg = weightKg,
            sex = sex,
            activityLevel = activityLevel,
            goalType = GoalType.fromDeficit(targetDeficitKcal),
            isOnboarded = true,
            updatedAt = Instant.now().toString(),
            metrics = metrics,
        )
        prefs?.saveProfile(profile)
        return profile
    }

    @Synchronized
    fun searchFoods(query: String?, category: String?): List<FoodItem> {
        val normQuery = query?.takeIf { it.isNotBlank() }?.let { TurkishFormatter.normalizeTurkish(it) }
        return foods.filter { food ->
            val catMatch = category.isNullOrBlank() || food.category.equals(category, ignoreCase = true)
            val queryMatch = if (normQuery == null) {
                true
            } else {
                val haystacks = listOf(food.nameTr) + food.aliases
                haystacks.any { TurkishFormatter.normalizeTurkish(it).contains(normQuery) }
            }
            catMatch && queryMatch
        }
    }

    @Synchronized
    fun findFoodById(id: Int?): FoodItem? = foods.firstOrNull { it.id == id }

    @Synchronized
    fun getDailyDashboard(date: LocalDate): DailyDashboard {
        val dayMeals = meals.filter { it.logDate == date }
        val grouped = MealType.entries.associateWith { type ->
            dayMeals.filter { it.mealType == type }
        }
        val mealTypeCalories = MealType.entries.associateWith { type ->
            round(grouped[type].orEmpty().sumOf { it.nutrition.calories } * 10.0) / 10.0
        }
        val totals = MetabolismCalculator.sumNutrition(dayMeals.map { it.nutrition })
        val calorieStatus = MetabolismCalculator.computeCalorieStatus(
            consumedKcal = totals.calories,
            dailyCalorieTarget = profile.metrics.dailyCalorieTarget,
            tdee = profile.metrics.tdee,
            targetDeficitKcal = profile.metrics.targetDeficitKcal,
        )
        val micros = MetabolismCalculator.buildMicronutrientProgress(
            totals = totals,
            sex = profile.sex,
            meals = dayMeals,
        )
        return DailyDashboard(
            logDate = date,
            calorieStatus = calorieStatus,
            totals = totals,
            macroTargets = profile.metrics.macroTargets,
            micronutrients = micros,
            mealsByType = grouped,
            mealTypeCalories = mealTypeCalories,
        )
    }

    @Synchronized
    fun getHistory(endDate: LocalDate, days: Int = 7): HistorySummary {
        val startDate = endDate.minusDays((days - 1).toLong())
        val items = (0 until days).map { offset ->
            val date = startDate.plusDays(offset.toLong())
            val dayMeals = meals.filter { it.logDate == date }
            val totals = MetabolismCalculator.sumNutrition(dayMeals.map { it.nutrition })
            val status = MetabolismCalculator.computeCalorieStatus(
                consumedKcal = totals.calories,
                dailyCalorieTarget = profile.metrics.dailyCalorieTarget,
                tdee = profile.metrics.tdee,
                targetDeficitKcal = profile.metrics.targetDeficitKcal,
            )
            DayHistoryItem(
                logDate = date,
                consumedKcal = status.consumedKcal,
                dailyCalorieTarget = status.dailyCalorieTarget,
                tdee = status.tdee,
                remainingKcal = status.remainingKcal,
                actualDeficitVsTdee = status.actualDeficitVsTdee,
                progressRatio = status.progressRatio,
                lightStatus = status.lightStatus,
                mealCount = dayMeals.size,
                proteinG = totals.proteinG,
                carbsG = totals.carbsG,
                fatG = totals.fatG,
            )
        }
        val avgConsumed = if (items.isEmpty()) 0.0 else items.map { it.consumedKcal }.average()
        val avgDeficit = if (items.isEmpty()) 0.0 else items.map { it.actualDeficitVsTdee }.average()
        val daysOnTarget = items.count {
            it.lightStatus == CalorieLightStatus.IDEAL_DEFICIT || it.lightStatus == CalorieLightStatus.NEAR_TARGET
        }
        return HistorySummary(
            startDate = startDate,
            endDate = endDate,
            daysCount = days,
            avgConsumedKcal = round(avgConsumed * 10.0) / 10.0,
            avgDeficitVsTdee = round(avgDeficit * 10.0) / 10.0,
            daysOnTarget = daysOnTarget,
            days = items,
        )
    }

    @Synchronized
    fun createSimpleMeal(
        logDate: LocalDate,
        mealType: MealType,
        foodItemId: Int?,
        quantity: Double,
        unit: String,
        grams: Double? = null,
        name: String? = null,
        iconKey: String? = null,
        nutrition: NutritionTotals? = null,
    ): MealEntry {
        val food = foodItemId?.let { findFoodById(it) }
        val resolvedGrams = grams?.takeIf { it > 0.0 }
            ?: food?.gramsFor(quantity, unit)
            ?: (quantity * 100.0).coerceAtLeast(1.0)
        val resolvedNutrition = when {
            nutrition != null -> MetabolismCalculator.roundNutrition(nutrition)
            food != null -> MetabolismCalculator.scaleNutrition(food.nutritionPer100g, resolvedGrams)
            else -> NutritionTotals.ZERO
        }
        val resolvedName = name?.trim()?.takeIf { it.isNotEmpty() } ?: food?.nameTr ?: "Besin"
        val resolvedIcon = iconKey?.takeIf { it.isNotBlank() } ?: food?.iconKey ?: "ic_food_default"

        val entry = MealEntry(
            id = nextMealId++,
            logDate = logDate,
            mealType = mealType,
            name = resolvedName,
            isComposite = false,
            iconKey = resolvedIcon,
            foodItemId = food?.id,
            quantity = quantity,
            unit = unit,
            grams = round(resolvedGrams * 10.0) / 10.0,
            nutrition = resolvedNutrition,
            ingredients = emptyList(),
            createdAt = Instant.now().toString(),
        )
        meals.add(entry)
        persistMeals()
        return entry
    }

    data class OfflineIngredientSpec(
        val foodItemId: Int?,
        val name: String?,
        val quantity: Double,
        val unit: String,
        val iconKey: String? = null,
        val grams: Double? = null,
        val nutrition: NutritionTotals? = null,
    )

    private fun buildIngredientFromSpec(spec: OfflineIngredientSpec): MealIngredient? {
        val food = spec.foodItemId?.let { findFoodById(it) }
            ?: if (spec.nutrition == null) spec.name?.let { findBestFoodMatch(it) } else null

        if (food != null && spec.nutrition == null) {
            return buildIngredient(food, spec.quantity, spec.unit)
        }
        if (spec.nutrition != null) {
            val g = spec.grams?.takeIf { it > 0.0 }
                ?: food?.gramsFor(spec.quantity, spec.unit)
                ?: spec.quantity.coerceAtLeast(1.0)
            return MealIngredient(
                id = nextIngredientId++,
                foodItemId = food?.id ?: spec.foodItemId,
                name = spec.name?.trim()?.takeIf { it.isNotEmpty() } ?: food?.nameTr ?: "Malzeme",
                iconKey = spec.iconKey?.takeIf { it.isNotBlank() } ?: food?.iconKey ?: "ic_food_default",
                quantity = round(spec.quantity * 100.0) / 100.0,
                unit = spec.unit,
                grams = round(g * 10.0) / 10.0,
                nutrition = MetabolismCalculator.roundNutrition(spec.nutrition),
            )
        }
        return null
    }

    @Synchronized
    fun createCompositeMeal(
        logDate: LocalDate,
        mealType: MealType,
        name: String,
        ingredientSpecs: List<OfflineIngredientSpec>,
        iconKey: String? = null,
        quantity: Double = 1.0,
        unit: String = "porsiyon",
    ): MealEntry {
        val builtIngredients = ingredientSpecs.mapNotNull { buildIngredientFromSpec(it) }
        val totalNutrition = MetabolismCalculator.sumNutrition(builtIngredients.map { it.nutrition })
        val totalGrams = round(builtIngredients.sumOf { it.grams } * 10.0) / 10.0
        val dominantIcon = iconKey?.takeIf { it.isNotBlank() && it != "ic_food_default" }
            ?: pickDominantIcon(name, builtIngredients)
        val entry = MealEntry(
            id = nextMealId++,
            logDate = logDate,
            mealType = mealType,
            name = name.trim().ifBlank { "Bileşik Yemek" },
            isComposite = true,
            iconKey = dominantIcon,
            foodItemId = null,
            quantity = quantity,
            unit = unit,
            grams = totalGrams,
            nutrition = totalNutrition,
            ingredients = builtIngredients,
            createdAt = Instant.now().toString(),
        )
        meals.add(entry)
        persistMeals()
        return entry
    }

    @Synchronized
    fun updateSimpleMeal(mealId: Int, quantity: Double, unit: String): MealEntry? {
        val idx = meals.indexOfFirst { it.id == mealId }
        if (idx < 0) return null
        val existing = meals[idx]
        val food = findFoodById(existing.foodItemId)
        val grams = food?.gramsFor(quantity, unit) ?: if (existing.quantity > 0) {
            existing.grams * (quantity / existing.quantity)
        } else {
            quantity
        }
        val nutrition = if (food != null) {
            MetabolismCalculator.scaleNutrition(food.nutritionPer100g, grams)
        } else {
            val scale = if (existing.grams > 0) grams / existing.grams else 1.0
            MetabolismCalculator.roundNutrition(existing.nutrition.scaledBy(scale))
        }
        val updated = existing.copy(
            quantity = quantity,
            unit = unit,
            grams = round(grams * 10.0) / 10.0,
            nutrition = nutrition,
        )
        meals[idx] = updated
        persistMeals()
        return updated
    }

    @Synchronized
    fun updateCompositeMeal(
        mealId: Int,
        name: String,
        mealType: MealType,
        ingredientSpecs: List<OfflineIngredientSpec>,
    ): MealEntry? {
        val idx = meals.indexOfFirst { it.id == mealId }
        if (idx < 0) return null
        val existing = meals[idx]
        val builtIngredients = ingredientSpecs.mapNotNull { buildIngredientFromSpec(it) }
        val updated = existing.copy(
            name = name.trim().ifBlank { existing.name },
            mealType = mealType,
            iconKey = pickDominantIcon(name, builtIngredients),
            grams = round(builtIngredients.sumOf { it.grams } * 10.0) / 10.0,
            nutrition = MetabolismCalculator.sumNutrition(builtIngredients.map { it.nutrition }),
            ingredients = builtIngredients,
        )
        meals[idx] = updated
        persistMeals()
        return updated
    }

    @Synchronized
    fun deleteMeal(mealId: Int): Boolean {
        val removed = meals.removeAll { it.id == mealId }
        if (removed) persistMeals()
        return removed
    }

    @Synchronized
    fun getTemplates(): List<SavedMealTemplate> = templates.toList()

    @Synchronized
    fun createTemplateFromMeal(mealId: Int, nameOverride: String?): SavedMealTemplate? {
        val meal = meals.firstOrNull { it.id == mealId } ?: return null
        val template = SavedMealTemplate(
            id = nextTemplateId++,
            name = nameOverride?.takeIf { it.isNotBlank() } ?: meal.name,
            iconKey = meal.iconKey,
            defaultMealType = meal.mealType,
            grams = meal.grams,
            nutrition = meal.nutrition,
            ingredients = meal.ingredients,
            createdAt = Instant.now().toString(),
        )
        templates.add(0, template)
        persistTemplates()
        return template
    }

    @Synchronized
    fun createTemplateFromIngredients(
        name: String,
        defaultMealType: MealType,
        ingredientSpecs: List<OfflineIngredientSpec>,
    ): SavedMealTemplate {
        val built = ingredientSpecs.mapNotNull { buildIngredientFromSpec(it) }
        val template = SavedMealTemplate(
            id = nextTemplateId++,
            name = name.trim(),
            iconKey = pickDominantIcon(name, built),
            defaultMealType = defaultMealType,
            grams = round(built.sumOf { it.grams } * 10.0) / 10.0,
            nutrition = MetabolismCalculator.sumNutrition(built.map { it.nutrition }),
            ingredients = built,
            createdAt = Instant.now().toString(),
        )
        templates.add(0, template)
        persistTemplates()
        return template
    }

    @Synchronized
    fun applyTemplate(templateId: Int, logDate: LocalDate, mealType: MealType, servings: Double): MealEntry? {
        val tpl = templates.firstOrNull { it.id == templateId } ?: return null
        val scaledIngredients = tpl.ingredients.map { ing ->
            ing.copy(
                id = nextIngredientId++,
                quantity = round(ing.quantity * servings * 10.0) / 10.0,
                grams = round(ing.grams * servings * 10.0) / 10.0,
                nutrition = MetabolismCalculator.roundNutrition(ing.nutrition.scaledBy(servings)),
            )
        }
        val entry = MealEntry(
            id = nextMealId++,
            logDate = logDate,
            mealType = mealType,
            name = tpl.name,
            isComposite = true,
            iconKey = tpl.iconKey,
            foodItemId = null,
            quantity = servings,
            unit = "porsiyon",
            grams = round(tpl.grams * servings * 10.0) / 10.0,
            nutrition = MetabolismCalculator.sumNutrition(scaledIngredients.map { it.nutrition }),
            ingredients = scaledIngredients,
            createdAt = Instant.now().toString(),
        )
        meals.add(entry)
        persistMeals()
        return entry
    }

    @Synchronized
    fun deleteTemplate(templateId: Int): Boolean {
        val removed = templates.removeAll { it.id == templateId }
        if (removed) persistTemplates()
        return removed
    }

    // --- Full JSON Backup & Restore (`mizan_backup_v1`) ---

    private data class BackupProfileDto(
        val age: Int,
        val heightCm: Double,
        val weightKg: Double,
        val sex: String,
        val activityLevel: String,
        val targetDeficitKcal: Double,
        val isOnboarded: Boolean,
    )

    private data class BackupMealDto(
        val id: Int,
        val logDate: String,
        val mealType: String,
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

    private data class BackupTemplateDto(
        val id: Int,
        val name: String,
        val iconKey: String,
        val defaultMealType: String,
        val grams: Double,
        val nutrition: NutritionTotals,
        val ingredients: List<MealIngredient>,
        val createdAt: String? = null,
    )

    private data class MizanBackupEnvelope(
        val format: String = "mizan_backup_v1",
        val exportedAt: String = Instant.now().toString(),
        val profile: BackupProfileDto? = null,
        val meals: List<BackupMealDto> = emptyList(),
        val templates: List<BackupTemplateDto> = emptyList(),
        val aiModel: String? = null,
    )

    @Synchronized
    fun exportBackupJson(): String {
        val envelope = MizanBackupEnvelope(
            profile = BackupProfileDto(
                age = profile.age,
                heightCm = profile.heightCm,
                weightKg = profile.weightKg,
                sex = profile.sex.apiValue,
                activityLevel = profile.activityLevel.apiValue,
                targetDeficitKcal = profile.metrics.targetDeficitKcal,
                isOnboarded = profile.isOnboarded,
            ),
            meals = meals.map { m ->
                BackupMealDto(
                    id = m.id,
                    logDate = m.logDate.toString(),
                    mealType = m.mealType.apiValue,
                    name = m.name,
                    isComposite = m.isComposite,
                    iconKey = m.iconKey,
                    foodItemId = m.foodItemId,
                    quantity = m.quantity,
                    unit = m.unit,
                    grams = m.grams,
                    nutrition = m.nutrition,
                    ingredients = m.ingredients,
                    createdAt = m.createdAt,
                )
            },
            templates = templates.map { t ->
                BackupTemplateDto(
                    id = t.id,
                    name = t.name,
                    iconKey = t.iconKey,
                    defaultMealType = t.defaultMealType.apiValue,
                    grams = t.grams,
                    nutrition = t.nutrition,
                    ingredients = t.ingredients,
                    createdAt = t.createdAt,
                )
            },
            aiModel = prefs?.getAiModel(),
        )
        return GsonBuilder().setPrettyPrinting().create().toJson(envelope)
    }

    @Synchronized
    fun importBackupJson(rawJson: String): Result<String> = runCatching {
        val envelope = GsonBuilder().create().fromJson(rawJson, MizanBackupEnvelope::class.java)
            ?: throw IllegalArgumentException("Yedek dosyası okunamadı.")
        if (envelope.format != "mizan_backup_v1") {
            throw IllegalArgumentException("Geçersiz yedek formatı. Mizan yedek dosyası (.json) seçmelisin.")
        }

        envelope.profile?.let { bp ->
            val sex = Sex.fromApi(bp.sex)
            val activity = ActivityLevel.fromApi(bp.activityLevel)
            val metrics = MetabolismCalculator.calculate(
                age = bp.age,
                heightCm = bp.heightCm,
                weightKg = bp.weightKg,
                sex = sex,
                activityLevel = activity,
                targetDeficitKcal = bp.targetDeficitKcal,
            )
            profile = UserProfile(
                id = 1,
                age = bp.age,
                heightCm = bp.heightCm,
                weightKg = bp.weightKg,
                sex = sex,
                activityLevel = activity,
                goalType = GoalType.fromDeficit(bp.targetDeficitKcal),
                isOnboarded = bp.isOnboarded,
                metrics = metrics,
            )
            prefs?.saveProfile(profile)
        }

        val restoredMeals = envelope.meals.map { dto ->
            MealEntry(
                id = dto.id,
                logDate = runCatching { LocalDate.parse(dto.logDate) }.getOrElse { LocalDate.now() },
                mealType = MealType.fromApi(dto.mealType),
                name = dto.name,
                isComposite = dto.isComposite,
                iconKey = dto.iconKey,
                foodItemId = dto.foodItemId,
                quantity = dto.quantity,
                unit = dto.unit,
                grams = dto.grams,
                nutrition = dto.nutrition,
                ingredients = dto.ingredients,
                createdAt = dto.createdAt,
            )
        }
        meals.clear()
        meals.addAll(restoredMeals)
        nextMealId = maxOf(100, (meals.maxOfOrNull { it.id } ?: 99) + 1)
        nextIngredientId = maxOf(1000, (meals.flatMap { it.ingredients }.maxOfOrNull { it.id } ?: 999) + 1)
        persistMeals()

        val restoredTemplates = envelope.templates.map { dto ->
            SavedMealTemplate(
                id = dto.id,
                name = dto.name,
                iconKey = dto.iconKey,
                defaultMealType = MealType.fromApi(dto.defaultMealType),
                grams = dto.grams,
                nutrition = dto.nutrition,
                ingredients = dto.ingredients,
                createdAt = dto.createdAt,
            )
        }
        templates.clear()
        templates.addAll(restoredTemplates)
        nextTemplateId = maxOf(50, (templates.maxOfOrNull { it.id } ?: 49) + 1)
        persistTemplates()

        envelope.aiModel?.takeIf { it.isNotBlank() }?.let { prefs?.saveAiModel(it) }

        "Yedek geri yüklendi: ${restoredMeals.size} öğün ve ${restoredTemplates.size} tarif aktarıldı!"
    }

    data class LocalParseWithSlots(
        val result: ParseMealResult,
        val unrecognizedWithSlots: List<Pair<String, MealType?>>,
        val hasExplicitSlotCues: Boolean,
    )

    /**
     * On-device Turkish natural language meal + recipe parser.
     * Handles explicit composites ("Sucuklu yumurta: ..."), full-day multi-slot descriptions
     * ("Sabah 2 yumurta, öğlen kuru fasulye, akşam çorba, ara öğün elma"), Turkish cooked
     * dishes ("etli kuru fasulyeli yemekten bir tabak yedim"), and single foods.
     */
    @Synchronized
    fun parseMealText(text: String): ParseMealResult = parseMealTextDetailed(text).result

    @Synchronized
    fun parseMealTextDetailed(text: String): LocalParseWithSlots {
        val cleaned = text.trim()
        if (cleaned.isEmpty()) {
            return LocalParseWithSlots(
                result = ParseMealResult(cleaned, "offline_deterministic", emptyList(), emptyList(), false, emptyList()),
                unrecognizedWithSlots = emptyList(),
                hasExplicitSlotCues = false,
            )
        }

        // Check if input contains explicit meal-slot sections/cues (e.g. "Sabah ..., öğlen ..., akşam ..."
        // or multi-line "Kahvaltı: ...\nÖğle: ..."). If so, NEVER collapse it into a single composite dish!
        val sections = splitIntoMealSlotSections(cleaned)
        val hasExplicitSlotCues = sections.any { it.mealType != null }

        // Detect explicit composite pattern ONLY when there are no meal-slot headers:
        // "Dish Name: ing1, ing2" or "Dish Name (ing1, ing2)"
        if (!hasExplicitSlotCues) {
            val colonIdx = cleaned.indexOf(':')
            val parenRegex = Regex("""^(.+?)\s*\((.+)\)$""")
            val parenMatch = parenRegex.find(cleaned)

            val dishName: String?
            val body: String
            when {
                colonIdx in 2..60 -> {
                    dishName = cleaned.substring(0, colonIdx).trim()
                    body = cleaned.substring(colonIdx + 1).trim()
                }
                parenMatch != null -> {
                    dishName = parenMatch.groupValues[1].trim()
                    body = parenMatch.groupValues[2].trim()
                }
                else -> {
                    dishName = null
                    body = cleaned
                }
            }

            if (dishName != null) {
                val segments = splitMealSegments(body)
                val matchedIngredients = mutableListOf<ParsedIngredientPreview>()
                val unrecognized = mutableListOf<String>()
                for (seg in segments) {
                    val parsed = parseSingleFoodSegment(seg)
                    if (parsed != null) matchedIngredients.add(parsed) else unrecognized.add(seg)
                }
                val parsedMeals = if (matchedIngredients.isEmpty()) {
                    emptyList()
                } else {
                    val totalNutrition = MetabolismCalculator.sumNutrition(matchedIngredients.map { it.nutrition })
                    val totalGrams = round(matchedIngredients.sumOf { it.grams } * 10.0) / 10.0
                    val icon = matchedIngredients.firstOrNull { it.iconKey != "ic_food_oil" }?.iconKey
                        ?: "ic_food_default"
                    listOf(
                        ParsedMealPreview(
                            name = titleCaseTr(dishName),
                            isComposite = true,
                            iconKey = icon,
                            foodItemId = null,
                            quantity = 1.0,
                            unit = "porsiyon",
                            grams = totalGrams,
                            confidence = 0.95,
                            nutrition = totalNutrition,
                            ingredients = matchedIngredients,
                        )
                    )
                }
                return LocalParseWithSlots(
                    result = ParseMealResult(
                        rawText = cleaned,
                        parserSource = "offline_deterministic",
                        parsedMeals = parsedMeals,
                        unrecognizedItems = unrecognized,
                        saved = false,
                        savedMealIds = emptyList(),
                    ),
                    unrecognizedWithSlots = unrecognized.map { it to null },
                    hasExplicitSlotCues = false,
                )
            }
        }

        // General natural-language segments across all meal-slot sections:
        // check Built-in Turkish Recipes first, then single foods.
        val parsedMeals = mutableListOf<ParsedMealPreview>()
        val unrecognizedWithSlots = mutableListOf<Pair<String, MealType?>>()
        var usedRecipeDb = false

        for (section in sections) {
            val segments = splitMealSegments(section.body)
            for (seg in segments) {
                val recipeMeal = parseRecipeSegment(seg)
                if (recipeMeal != null) {
                    parsedMeals.add(recipeMeal.copy(mealType = section.mealType))
                    usedRecipeDb = true
                    continue
                }
                val simpleIng = parseSingleFoodSegment(seg)
                if (simpleIng != null) {
                    parsedMeals.add(
                        ParsedMealPreview(
                            name = simpleIng.name,
                            isComposite = false,
                            iconKey = simpleIng.iconKey,
                            foodItemId = simpleIng.foodItemId,
                            quantity = simpleIng.quantity,
                            unit = simpleIng.unit,
                            grams = simpleIng.grams,
                            confidence = simpleIng.confidence,
                            nutrition = simpleIng.nutrition,
                            ingredients = emptyList(),
                            mealType = section.mealType,
                        )
                    )
                } else {
                    unrecognizedWithSlots.add(seg to section.mealType)
                }
            }
        }

        val distinctSlots = parsedMeals.mapNotNull { it.mealType }.distinct()
        val source = if (usedRecipeDb) "recipe_db" else "offline_deterministic"
        val note = when {
            distinctSlots.size >= 2 ->
                "Yediklerin ${distinctSlots.size} farklı öğüne otomatik dağıtıldı (${distinctSlots.joinToString(", ") { it.labelTr }}). Kaydetmeden önce öğünleri düzenleyebilirsin."
            usedRecipeDb ->
                "Türk mutfağı tarif veritabanından standart 1 tabak/porsiyon malzemelerine göre hesaplandı. Onaylamadan önce miktarları düzenleyebilirsin."
            else -> null
        }

        return LocalParseWithSlots(
            result = ParseMealResult(
                rawText = cleaned,
                parserSource = source,
                parsedMeals = parsedMeals,
                unrecognizedItems = unrecognizedWithSlots.map { it.first },
                saved = false,
                savedMealIds = emptyList(),
                aiNoteTr = note,
            ),
            unrecognizedWithSlots = unrecognizedWithSlots,
            hasExplicitSlotCues = hasExplicitSlotCues,
        )
    }

    /** Offline fallback heuristic for "Tüm Gün" mode when neither explicit time words nor Gemini are available. */
    fun inferMealTypeOffline(meal: ParsedMealPreview): MealType {
        val norm = TurkishFormatter.normalizeTurkish(meal.name)
        return when {
            norm.contains("yumurta") || norm.contains("menemen") || norm.contains("omlet") ||
                norm.contains("sucuk") || norm.contains("peynir") || norm.contains("zeytin") ||
                norm.contains("simit") || norm.contains("yulaf") || norm.contains("bal") ||
                norm.contains("tost") || norm.contains("borek") -> MealType.BREAKFAST
            norm.contains("elma") || norm.contains("muz") || norm.contains("portakal") ||
                norm.contains("mandalina") || norm.contains("badem") || norm.contains("ceviz") ||
                norm.contains("kahve") || norm.contains("cay") || norm.contains("baklava") ||
                norm.contains("sutlac") || norm.contains("sut") -> MealType.SNACK
            norm.contains("corba") || norm.contains("salata") || norm.contains("cacik") -> MealType.DINNER
            else -> MealType.LUNCH
        }
    }

    private data class MealSlotSection(
        val mealType: MealType?,
        val body: String,
    )

    private fun splitIntoMealSlotSections(rawText: String): List<MealSlotSection> {
        // First break on explicit clause separators (newlines, periods, semicolons, commas not inside decimals)
        // AND inline Turkish meal-time cues (e.g. "Sabah 2 yumurta öğlen kuru fasulye akşam çorba")
        val rawClauses = rawText
            .split(Regex("""[\n;]+|(?<!\d)\.(?=\s|$)|\.(?!\d)(?=\s|$)"""))
            .flatMap { it.split(Regex("""(?<!\d),|,(?!\d)""")) }
            .flatMap { it.split(INLINE_MEAL_SLOT_SPLIT_REGEX) }
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val sections = mutableListOf<MealSlotSection>()
        var currentSlot: MealType? = null

        for (clause in rawClauses) {
            val (detectedSlot, remaining) = extractLeadingMealSlot(clause)
            if (detectedSlot != null) {
                currentSlot = detectedSlot
            }
            val cleanedClause = remaining.trim()
            if (cleanedClause.isNotEmpty()) {
                sections.add(MealSlotSection(mealType = currentSlot, body = cleanedClause))
            }
        }
        return if (sections.isEmpty()) listOf(MealSlotSection(null, rawText)) else sections
    }

    private fun extractLeadingMealSlot(clause: String): Pair<MealType?, String> {
        val m = LEADING_MEAL_SLOT_REGEX.find(clause.trim()) ?: return null to clause
        val cue = TurkishFormatter.normalizeTurkish(m.groupValues[1])
        val slot = when {
            cue.startsWith("sabah") || cue.startsWith("kahvalti") -> MealType.BREAKFAST
            cue.startsWith("ogle") -> MealType.LUNCH
            cue.startsWith("aksam") -> MealType.DINNER
            cue.startsWith("ara") || cue.startsWith("atistirmalik") ||
                cue.startsWith("ikindi") || cue.startsWith("gece") || cue.startsWith("kusluk") -> MealType.SNACK
            else -> null
        }
        val remainder = clause.trim().substring(m.range.last + 1).trim()
        return slot to remainder
    }

    private data class ExtractedQtyUnit(
        val quantity: Double,
        val unit: String?,
        val remainingText: String,
    )

    private fun splitMealSegments(rawBody: String): List<String> {
        val primaryChunks = rawBody
            .split(
                Regex(
                    """(?<!\d),|,(?!\d)|(?<!\d)\.(?=\s|$)|\.(?!\d)(?=\s|$)|[;\n]+|\s*\+\s*|\s+(?:ve|artı|arti|ayrıca|ayrica|bir\s+de|bi\s+de|yanında|yaninda|ile)\s+""",
                    RegexOption.IGNORE_CASE,
                )
            )
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        val result = mutableListOf<String>()
        for (chunk in primaryChunks) {
            result.addAll(splitByRepeatedQuantityBoundaries(chunk))
        }
        return result
    }

    /**
     * Splits natural Turkish / voice-dictated multi-item phrases that omit commas, e.g.
     * "bir adet fasulye yemeği bir adet pilav bir adet pizza yedim" or
     * "1 tabak kuru fasulye 1 tabak pilav 2 dilim pizza", while preserving trailing
     * single-item quantities like "etli kuru fasulyeli yemekten bir tabak yedim".
     */
    private fun splitByRepeatedQuantityBoundaries(chunk: String): List<String> {
        val matches = REPEATED_QTY_BOUNDARY_REGEX.findAll(chunk).toList()
        if (matches.isEmpty()) return listOf(chunk)

        val parts = mutableListOf<String>()
        var cursor = 0
        for (match in matches) {
            val splitAt = match.range.first
            val candidateLeft = chunk.substring(cursor, splitAt).trim()
            if (candidateLeft.isNotEmpty() && containsNonQuantityWord(candidateLeft)) {
                parts.add(candidateLeft)
                cursor = splitAt
            }
        }
        val tail = chunk.substring(cursor).trim()
        if (tail.isNotEmpty()) parts.add(tail)
        return if (parts.isEmpty()) listOf(chunk) else parts
    }

    private fun containsNonQuantityWord(text: String): Boolean {
        val stripped = extractQtyAndUnit(text).remainingText
        return stripped.any { it.isLetter() }
    }

    private fun stripConversationalFillers(raw: String): String {
        var text = raw.trim()
        // Strip leading meal-time preambles
        text = text.replace(
            Regex(
                """^(?:(?:bugün|bugun|dün|dun)\s+)?(?:sabah|öğle|ogle|öğlen|oglen|akşam|aksam|gece|kahvaltı|kahvalti|ara\s+öğün|ara\s+ogun)(?:\s+yemeği|\s+yemegi|\s+yemeğinde|\s+yemeginde|\s+için|\s+icin|da|de|ta|te)?\s+""",
                RegexOption.IGNORE_CASE,
            ),
            "",
        )
        // Strip trailing Turkish consumption verbs
        text = text.replace(
            Regex("""\s+(?:yedim|içtim|ictim|tükettim|tukettim|aldım|aldim|yaptım|yaptim|hazırladım|hazirladim|oldu|var|kadar)\.?$""", RegexOption.IGNORE_CASE),
            "",
        )
        return text.trim()
    }

    private fun extractQtyAndUnit(segment: String): ExtractedQtyUnit {
        var work = stripConversationalFillers(segment)
        var quantity = 1.0
        var unit: String? = null

        val wordQtyMap = mapOf(
            "yarım" to 0.5, "yarim" to 0.5,
            "çeyrek" to 0.25, "ceyrek" to 0.25,
            "bir" to 1.0, "iki" to 2.0, "üç" to 3.0, "uc" to 3.0,
            "dört" to 4.0, "dort" to 4.0, "beş" to 5.0, "bes" to 5.0,
            "altı" to 6.0, "alti" to 6.0, "yedi" to 7.0, "sekiz" to 8.0,
            "dokuz" to 9.0, "on" to 10.0,
        )

        val unitPatterns = listOf(
            "küçük tabak" to "küçük tabak",
            "kucuk tabak" to "küçük tabak",
            "büyük tabak" to "büyük tabak",
            "buyuk tabak" to "büyük tabak",
            "çukur tabak" to "çukur tabak",
            "cukur tabak" to "çukur tabak",
            "orta tabak" to "tabak",
            "yemek kaşığı" to "yemek kaşığı",
            "yemek kasigi" to "yemek kaşığı",
            "yk" to "yemek kaşığı",
            "tatlı kaşığı" to "tatlı kaşığı",
            "tatli kasigi" to "tatlı kaşığı",
            "tk" to "tatlı kaşığı",
            "çay kaşığı" to "çay kaşığı",
            "cay kasigi" to "çay kaşığı",
            "su bardağı" to "su bardağı",
            "su bardagi" to "su bardağı",
            "bardak" to "su bardağı",
            "tabak" to "tabak",
            "kepçe" to "kepçe",
            "kepce" to "kepçe",
            "kase" to "kase",
            "porsiyon" to "porsiyon",
            "dilim" to "dilim",
            "fincan" to "fincan",
            "adet" to "adet",
            "tane" to "adet",
            "gram" to "g",
            "gr" to "g",
            "g" to "g",
            "ml" to "ml",
        )

        // 1. Check trailing quantity + unit: e.g. "etli kuru fasulyeli yemekten bir tabak" or "karnıyarık 1,5 tabak"
        val unitAlternation = unitPatterns.joinToString("|") { Regex.escape(it.first) }
        val trailingRegex = Regex(
            """^(.+?)\s+(\d+(?:[.,]\d+)?(?:\s*(?:buçuk|bucuk))?|yarım|yarim|çeyrek|ceyrek|bir|iki|üç|uc|dört|dort|beş|bes|altı|alti)\s+($unitAlternation)$""",
            RegexOption.IGNORE_CASE,
        )
        val trailingMatch = trailingRegex.find(work)
        val leadingStartsWithQty = Regex("""^(\d|yarım\b|yarim\b|çeyrek\b|ceyrek\b|bir\b|iki\b|üç\b|uc\b|dört\b|dort\b|beş\b|bes\b)""", RegexOption.IGNORE_CASE).containsMatchIn(work)
        if (!leadingStartsWithQty && trailingMatch != null) {
            val dishPart = trailingMatch.groupValues[1].trim()
            val qtyToken = trailingMatch.groupValues[2].trim().lowercase()
            val unitToken = trailingMatch.groupValues[3].trim().lowercase()
            quantity = parseQtyToken(qtyToken, wordQtyMap)
            unit = unitPatterns.firstOrNull { it.first == unitToken }?.second ?: unitToken
            return ExtractedQtyUnit(quantity, unit, cleanTurkishDishTail(dishPart))
        }

        // 2. Leading numeric or word quantity
        val numRegex = Regex("""^(\d+(?:[.,]\d+)?)\s*(?:(buçuk|bucuk)\s*)?(.*)$""", RegexOption.IGNORE_CASE)
        val numMatch = numRegex.find(work)
        if (numMatch != null) {
            val base = numMatch.groupValues[1].replace(',', '.').toDoubleOrNull() ?: 1.0
            val hasHalf = numMatch.groupValues[2].isNotBlank()
            quantity = if (hasHalf) base + 0.5 else base
            work = numMatch.groupValues[3].trim()
        } else {
            val firstWord = work.substringBefore(' ').lowercase()
            if (wordQtyMap.containsKey(firstWord)) {
                quantity = wordQtyMap.getValue(firstWord)
                work = work.substringAfter(' ', "").trim()
            }
        }

        // 3. Leading unit after quantity
        val lowerWork = work.lowercase()
        for ((pattern, canonical) in unitPatterns) {
            if (lowerWork.startsWith("$pattern ") || lowerWork == pattern) {
                unit = canonical
                work = work.drop(pattern.length).trim()
                break
            }
        }

        return ExtractedQtyUnit(quantity, unit, cleanTurkishDishTail(work))
    }

    private fun parseQtyToken(token: String, wordQtyMap: Map<String, Double>): Double {
        if (wordQtyMap.containsKey(token)) return wordQtyMap.getValue(token)
        val hasHalf = token.contains("buçuk") || token.contains("bucuk")
        val numStr = token.replace(Regex("""\s*(buçuk|bucuk)"""), "").replace(',', '.').trim()
        val base = numStr.toDoubleOrNull() ?: 1.0
        return if (hasHalf) base + 0.5 else base
    }

    private fun cleanTurkishDishTail(raw: String): String {
        var text = raw.trim()
        // "etli kuru fasulyeli yemekten" -> "etli kuru fasulyeli yemek"
        text = text.replace(Regex("""yemekten$""", RegexOption.IGNORE_CASE), "yemek")
        text = text.replace(Regex("""yemeğinden$""", RegexOption.IGNORE_CASE), "yemeği")
        text = text.replace(Regex("""yemeginden$""", RegexOption.IGNORE_CASE), "yemegi")
        text = text.replace(Regex("""çorbasından$""", RegexOption.IGNORE_CASE), "çorbası")
        text = text.replace(Regex("""corbasindan$""", RegexOption.IGNORE_CASE), "corbasi")
        text = text.replace(Regex("""pilavından$""", RegexOption.IGNORE_CASE), "pilavı")
        text = text.replace(Regex("""pilavindan$""", RegexOption.IGNORE_CASE), "pilavi")
        return text.trim()
    }

    private fun parseRecipeSegment(segment: String): ParsedMealPreview? {
        val extracted = extractQtyAndUnit(segment)
        val candidateText = extracted.remainingText.ifBlank { segment }
        val recipe = findBestRecipeMatch(candidateText) ?: return null

        val unit = extracted.unit ?: recipe.defaultUnit
        val unitMult = recipe.unitMultipliers[unit] ?: 1.0
        val factor = (extracted.quantity * unitMult).coerceAtLeast(0.1)

        val previewIngredients = recipe.ingredients.map { spec ->
            val scaledGrams = round(spec.grams * factor * 10.0) / 10.0
            val scaledQty = round(spec.quantity * factor * 100.0) / 100.0
            val nutrition = MetabolismCalculator.scaleNutrition(spec.per100g, scaledGrams)
            val catalogFood = findBestFoodMatch(spec.name)
            ParsedIngredientPreview(
                foodItemId = catalogFood?.id,
                name = spec.name,
                iconKey = spec.iconKey,
                quantity = scaledQty,
                unit = spec.unit,
                grams = scaledGrams,
                confidence = 0.92,
                nutrition = nutrition,
            )
        }
        val totalNutrition = MetabolismCalculator.sumNutrition(previewIngredients.map { it.nutrition })
        val totalGrams = round(previewIngredients.sumOf { it.grams } * 10.0) / 10.0

        return ParsedMealPreview(
            name = recipe.nameTr,
            isComposite = true,
            iconKey = recipe.iconKey,
            foodItemId = null,
            quantity = round(extracted.quantity * 100.0) / 100.0,
            unit = unit,
            grams = totalGrams,
            confidence = 0.92,
            nutrition = totalNutrition,
            ingredients = previewIngredients,
        )
    }

    private fun findBestRecipeMatch(rawName: String): TurkishRecipeSpec? {
        val norm = TurkishFormatter.normalizeTurkish(rawName)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (norm.isBlank()) return null
        val qTokens = norm.split(' ').filter { it.isNotBlank() }.toSet()

        // 1. Exact match on name or aliases
        TurkishRecipesCatalog.recipes.firstOrNull { recipe ->
            val names = listOf(recipe.nameTr) + recipe.aliases
            names.any { TurkishFormatter.normalizeTurkish(it) == norm }
        }?.let { return it }

        // 2. Strict token-coverage scoring: EVERY token in the segment must be accounted for
        //    by the matched recipe so extra foods (e.g. "kuru fasulye pilav pizza") or custom
        //    modifiers ("tereyağlı soslu ...") are NEVER silently swallowed instead of going to Gemini.
        var bestRecipe: TurkishRecipeSpec? = null
        var bestScore = 0
        for (recipe in TurkishRecipesCatalog.recipes) {
            val candidates = listOf(recipe.nameTr) + recipe.aliases
            for (cand in candidates) {
                val nc = TurkishFormatter.normalizeTurkish(cand)
                val cTokens = nc.split(' ').filter { it.isNotBlank() }.toSet()
                val extraTokens = qTokens - cTokens
                val score = when {
                    nc == norm -> 100
                    extraTokens.isEmpty() && cTokens == qTokens -> 95
                    extraTokens.isEmpty() && qTokens.size >= 2 && qTokens.all { it in cTokens } -> 75 + norm.length
                    else -> 0
                }
                if (score > bestScore) {
                    bestScore = score
                    bestRecipe = recipe
                }
            }
        }
        return if (bestScore >= 75) bestRecipe else null
    }

    private fun parseSingleFoodSegment(segment: String): ParsedIngredientPreview? {
        val extracted = extractQtyAndUnit(segment)
        val matchedFood = findBestFoodMatch(extracted.remainingText.ifBlank { segment }) ?: return null
        val finalUnit = extracted.unit ?: matchedFood.defaultUnit
        val grams = matchedFood.gramsFor(extracted.quantity, finalUnit)
        val nutrition = MetabolismCalculator.scaleNutrition(matchedFood.nutritionPer100g, grams)

        return ParsedIngredientPreview(
            foodItemId = matchedFood.id,
            name = matchedFood.nameTr,
            iconKey = matchedFood.iconKey,
            quantity = extracted.quantity,
            unit = finalUnit,
            grams = round(grams * 10.0) / 10.0,
            confidence = 0.92,
            nutrition = nutrition,
        )
    }

    private fun findBestFoodMatch(rawName: String): FoodItem? {
        val norm = TurkishFormatter.normalizeTurkish(rawName)
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (norm.isBlank()) return null
        val qTokens = norm.split(' ').filter { it.isNotBlank() }.toSet()

        // Exact name/alias match first
        foods.firstOrNull { food ->
            TurkishFormatter.normalizeTurkish(food.nameTr) == norm ||
                food.aliases.any { TurkishFormatter.normalizeTurkish(it) == norm }
        }?.let { return it }

        // Strict token-coverage match: never lets a known food swallow extra foods or modifiers
        // in the same segment (e.g. "beyaz peynir pizza" or "tereyağlı soslu tavuk göğsü").
        var bestFood: FoodItem? = null
        var bestScore = 0
        for (food in foods) {
            val candidates = listOf(food.nameTr) + food.aliases
            for (cand in candidates) {
                val nc = TurkishFormatter.normalizeTurkish(cand)
                val cTokens = nc.split(' ').filter { it.isNotBlank() }.toSet()
                val extraTokens = qTokens - cTokens
                val score = when {
                    nc == norm -> 100
                    extraTokens.isEmpty() && cTokens == qTokens -> 95
                    extraTokens.isEmpty() && qTokens.size >= 2 && qTokens.all { it in cTokens } -> 72 + norm.length
                    qTokens.size == 1 && norm in cTokens && norm.length >= 4 && norm !in GENERIC_FOOD_MODIFIERS -> 65 + norm.length
                    else -> 0
                }
                if (score > bestScore) {
                    bestScore = score
                    bestFood = food
                }
            }
        }
        return if (bestScore >= 65) bestFood else null
    }

    private fun buildIngredient(food: FoodItem, quantity: Double, unit: String): MealIngredient {
        val grams = food.gramsFor(quantity, unit)
        val nutrition = MetabolismCalculator.scaleNutrition(food.nutritionPer100g, grams)
        return MealIngredient(
            id = nextIngredientId++,
            foodItemId = food.id,
            name = food.nameTr,
            iconKey = food.iconKey,
            quantity = quantity,
            unit = unit,
            grams = round(grams * 10.0) / 10.0,
            nutrition = nutrition,
        )
    }

    private fun pickDominantIcon(dishName: String, ingredients: List<MealIngredient>): String {
        val norm = TurkishFormatter.normalizeTurkish(dishName)
        return when {
            norm.contains("yumurta") || norm.contains("menemen") || norm.contains("omlet") -> "ic_food_egg"
            norm.contains("corba") -> "ic_cat_soup"
            norm.contains("salata") -> "ic_food_vegetable"
            norm.contains("tavuk") || norm.contains("kofte") || norm.contains("et") || norm.contains("kebap") -> "ic_food_meat"
            norm.contains("yulaf") || norm.contains("pilav") || norm.contains("makarna") || norm.contains("pide") -> "ic_food_bread"
            else -> ingredients.firstOrNull { it.iconKey != "ic_food_oil" }?.iconKey ?: "ic_cat_composite"
        }
    }

    private fun titleCaseTr(text: String): String =
        text.trim().split(Regex("\\s+")).joinToString(" ") { word ->
            word.replaceFirstChar { it.uppercase() }
        }

    companion object {
        private val GENERIC_FOOD_MODIFIERS = setOf(
            "beyaz", "siyah", "yesil", "kirmizi", "taze", "kuru", "tam", "yarim",
            "yagli", "yagsiz", "haslanmis", "izgara", "sade", "tuzlu", "sekersiz",
            "cig", "ev", "koy", "kasap", "sulu", "etli", "peynirli", "soslu",
            "tereyagli", "sebzeli", "kiymali", "orta", "buyuk", "kucuk",
            "yemek", "yemegi", "corba", "corbasi", "salata", "salatasi", "dana",
        )

        private val LEADING_MEAL_SLOT_REGEX = Regex(
            """^(?:(?:bugün|bugun|dün|dun)\s+)?(sabah(?:leyin)?(?:\s+kahvaltı(?:da|sında|sinda)?|\s+kahvalti(?:da)?)?|kahvaltı(?:da|ya|lık|lik|\s+için|\s+icin)?|kahvalti(?:da|ya|lik|\s+icin)?|öğle(?:n)?(?:\s+yemeği|\s+yemegi|\s+yemeğinde|\s+yemeginde|\s+için|\s+icin)?|ogle(?:n)?(?:\s+yemegi|\s+yemeginde|\s+icin)?|akşam(?:leyin)?(?:\s+yemeği|\s+yemegi|\s+yemeğinde|\s+yemeginde|\s+için|\s+icin)?|aksam(?:leyin)?(?:\s+yemegi|\s+yemeginde|\s+icin)?|ara\s+öğün(?:de|lerde|\s+için)?|ara\s+ogun(?:de|lerde|\s+icin)?|aralarda|arada|atıştırmalık(?:ta)?|atistirmalik(?:ta)?|ikindi(?:de)?|kuşluk(?:ta)?|kusluk(?:ta)?|gece(?:leyin)?)(?:\s*[:\-]\s*|\s+|$)""",
            RegexOption.IGNORE_CASE,
        )

        private val INLINE_MEAL_SLOT_SPLIT_REGEX = Regex(
            """(?<=\S)\s+(?=(?:(?:bugün|bugun|dün|dun)\s+)?(?:sabah(?:leyin)?(?:\s+kahvaltı(?:da|sında|sinda)?|\s+kahvalti(?:da)?)?|kahvaltı(?:da|ya|lık|lik|\s+için|\s+icin)?|kahvalti(?:da|ya|lik|\s+icin)?|öğle(?:n)?(?:\s+yemeği|\s+yemegi|\s+yemeğinde|\s+yemeginde|\s+için|\s+icin)?|ogle(?:n)?(?:\s+yemegi|\s+yemeginde|\s+icin)?|akşam(?:leyin)?(?:\s+yemeği|\s+yemegi|\s+yemeğinde|\s+yemeginde|\s+için|\s+icin)?|aksam(?:leyin)?(?:\s+yemegi|\s+yemeginde|\s+icin)?|ara\s+öğün(?:de|lerde|\s+için)?|ara\s+ogun(?:de|lerde|\s+icin)?|aralarda|atıştırmalık(?:ta)?|atistirmalik(?:ta)?|ikindi(?:de)?|kuşluk(?:ta)?|kusluk(?:ta)?|gece(?:leyin)?)(?:\s*[:\-]\s*|\s+)(?=\S))""",
            RegexOption.IGNORE_CASE,
        )

        private val REPEATED_QTY_BOUNDARY_REGEX = Regex(
            """(?<=\S)\s+(?=(?:(?:\d+(?:[.,]\d+)?(?:\s*(?:buçuk|bucuk))?|yarım|yarim|çeyrek|ceyrek|bir|iki|üç|uc|dört|dort|beş|bes|altı|alti|yedi|sekiz|dokuz|on)\s+(?:küçük\s+tabak|kucuk\s+tabak|büyük\s+tabak|buyuk\s+tabak|çukur\s+tabak|cukur\s+tabak|orta\s+tabak|yemek\s+kaşığı|yemek\s+kasigi|tatlı\s+kaşığı|tatli\s+kasigi|çay\s+kaşığı|cay\s+kasigi|su\s+bardağı|su\s+bardagi|bardak|tabak|kepçe|kepce|kase|porsiyon|dilim|fincan|adet|tane|gram|gr|yk|tk|g|ml)|\d+(?:[.,]\d+)?(?:gram|gr|g|ml))\s+(?!(?:yedim|içtim|ictim|tükettim|tukettim|aldım|aldim|yaptım|yaptim|hazırladım|hazirladim|oldu|var|kadar)(?:\s|$|\.))(?=\S))""",
            RegexOption.IGNORE_CASE,
        )

        private fun starterTurkishFoods(): List<FoodItem> = listOf(
            FoodItem(
                id = 1, nameTr = "Yumurta", aliases = listOf("haşlanmış yumurta", "yumurta", "bütün yumurta"),
                category = "protein", iconKey = "ic_food_egg", isCustom = false,
                nutritionPer100g = NutritionTotals(143.0, 12.6, 0.7, 9.5, 0.0, 0.4, 142.0, 56.0, 1.75, 0.0, 2.0, 0.89),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 55.0, "porsiyon" to 110.0),
            ),
            FoodItem(
                id = 3, nameTr = "Dana Sucuk", aliases = listOf("sucuk", "kasap sucuk", "fermente sucuk"),
                category = "protein", iconKey = "ic_food_meat", isCustom = false,
                nutritionPer100g = NutritionTotals(332.0, 19.6, 1.6, 27.6, 0.0, 0.4, 1250.0, 18.0, 2.1, 0.0, 0.3, 1.8),
                defaultUnit = "g", unitGramsMap = mapOf("g" to 1.0, "dilim" to 10.0, "porsiyon" to 50.0),
            ),
            FoodItem(
                id = 5, nameTr = "Dana Kıyma", aliases = listOf("kıyma", "dana kıyması", "orta yağlı kıyma"),
                category = "protein", iconKey = "ic_food_meat", isCustom = false,
                nutritionPer100g = NutritionTotals(254.0, 26.1, 0.0, 15.8, 0.0, 0.0, 75.0, 18.0, 2.5, 0.0, 0.1, 2.6),
                defaultUnit = "g", unitGramsMap = mapOf("g" to 1.0, "porsiyon" to 100.0),
            ),
            FoodItem(
                id = 6, nameTr = "Izgara Köfte", aliases = listOf("köfte", "dana köfte", "kasap köfte"),
                category = "protein", iconKey = "ic_food_meat", isCustom = false,
                nutritionPer100g = NutritionTotals(245.0, 18.5, 7.2, 15.6, 0.6, 0.8, 490.0, 24.0, 2.1, 1.2, 0.1, 1.9),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 35.0, "porsiyon" to 140.0),
            ),
            FoodItem(
                id = 7, nameTr = "Ton Balığı (Süzülmüş)", aliases = listOf("ton balığı", "konserve ton"),
                category = "protein", iconKey = "ic_food_meat", isCustom = false,
                nutritionPer100g = NutritionTotals(116.0, 25.5, 0.0, 0.8, 0.0, 0.0, 247.0, 11.0, 1.53, 0.0, 1.7, 2.99),
                defaultUnit = "porsiyon", unitGramsMap = mapOf("g" to 1.0, "porsiyon" to 80.0, "adet" to 80.0),
            ),
            FoodItem(
                id = 8, nameTr = "Izgara Somon", aliases = listOf("somon", "somon balığı"),
                category = "protein", iconKey = "ic_food_meat", isCustom = false,
                nutritionPer100g = NutritionTotals(206.0, 22.1, 0.0, 12.4, 0.0, 0.0, 61.0, 15.0, 0.34, 0.0, 11.0, 3.2),
                defaultUnit = "porsiyon", unitGramsMap = mapOf("g" to 1.0, "porsiyon" to 150.0),
            ),
            FoodItem(
                id = 15, nameTr = "Beyaz Peynir", aliases = listOf("peynir", "ezine peyniri", "feta"),
                category = "dairy", iconKey = "ic_food_cheese", isCustom = false,
                nutritionPer100g = NutritionTotals(264.0, 14.2, 4.1, 21.3, 0.0, 4.1, 917.0, 493.0, 0.65, 0.0, 0.4, 1.69),
                defaultUnit = "dilim", unitGramsMap = mapOf("g" to 1.0, "dilim" to 30.0, "porsiyon" to 40.0, "adet" to 30.0),
            ),
            FoodItem(
                id = 16, nameTr = "Kaşar Peyniri", aliases = listOf("kaşar", "kasar", "taze kaşar"),
                category = "dairy", iconKey = "ic_food_cheese", isCustom = false,
                nutritionPer100g = NutritionTotals(353.0, 25.0, 2.0, 27.0, 0.0, 1.5, 650.0, 700.0, 0.4, 0.0, 0.5, 1.4),
                defaultUnit = "dilim", unitGramsMap = mapOf("g" to 1.0, "dilim" to 25.0, "porsiyon" to 30.0),
            ),
            FoodItem(
                id = 17, nameTr = "Lor Peyniri", aliases = listOf("lor", "yağsız lor"),
                category = "dairy", iconKey = "ic_food_cheese", isCustom = false,
                nutritionPer100g = NutritionTotals(132.0, 15.5, 3.4, 6.2, 0.0, 3.2, 180.0, 220.0, 0.2, 0.0, 0.2, 0.8),
                defaultUnit = "yemek kaşığı", unitGramsMap = mapOf("g" to 1.0, "yemek kaşığı" to 25.0, "porsiyon" to 50.0),
            ),
            FoodItem(
                id = 20, nameTr = "Siyah Zeytin", aliases = listOf("zeytin", "gemlik zeytin"),
                category = "fat_nut", iconKey = "ic_food_olive", isCustom = false,
                nutritionPer100g = NutritionTotals(115.0, 0.8, 6.3, 10.7, 3.2, 0.0, 735.0, 88.0, 3.3, 0.9, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 4.0, "porsiyon" to 24.0),
            ),
            FoodItem(
                id = 21, nameTr = "Yeşil Zeytin", aliases = listOf("kırma zeytin", "yeşil zeytin"),
                category = "fat_nut", iconKey = "ic_food_olive", isCustom = false,
                nutritionPer100g = NutritionTotals(145.0, 1.0, 3.8, 15.3, 3.3, 0.5, 1556.0, 52.0, 0.5, 0.0, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 4.0, "porsiyon" to 24.0),
            ),
            FoodItem(
                id = 26, nameTr = "Zeytinyağı", aliases = listOf("sızma zeytinyağı", "sıvı yağ", "yağ"),
                category = "fat_nut", iconKey = "ic_food_oil", isCustom = false,
                nutritionPer100g = NutritionTotals(884.0, 0.0, 0.0, 100.0, 0.0, 0.0, 2.0, 1.0, 0.56, 0.0, 0.0, 0.0),
                defaultUnit = "yemek kaşığı", unitGramsMap = mapOf("g" to 1.0, "yemek kaşığı" to 13.5, "tatlı kaşığı" to 4.5, "çay kaşığı" to 3.0),
            ),
            FoodItem(
                id = 27, nameTr = "Tereyağı", aliases = listOf("tereyag", "köy tereyağı"),
                category = "dairy", iconKey = "ic_food_oil", isCustom = false,
                nutritionPer100g = NutritionTotals(717.0, 0.9, 0.1, 81.1, 0.0, 0.1, 11.0, 24.0, 0.02, 0.0, 1.5, 0.17),
                defaultUnit = "yemek kaşığı", unitGramsMap = mapOf("g" to 1.0, "yemek kaşığı" to 14.0, "tatlı kaşığı" to 5.0),
            ),
            FoodItem(
                id = 30, nameTr = "Tam Buğday Ekmek", aliases = listOf("ekmek", "tam bugday ekmegi", "kepekli ekmek"),
                category = "grain", iconKey = "ic_food_bread", isCustom = false,
                nutritionPer100g = NutritionTotals(247.0, 13.0, 41.3, 3.4, 7.0, 5.6, 400.0, 107.0, 2.5, 0.0, 0.0, 0.0),
                defaultUnit = "dilim", unitGramsMap = mapOf("g" to 1.0, "dilim" to 30.0, "adet" to 30.0),
            ),
            FoodItem(
                id = 31, nameTr = "Simit", aliases = listOf("susamlı simit", "sokak simidi"),
                category = "grain", iconKey = "ic_food_bread", isCustom = false,
                nutritionPer100g = NutritionTotals(298.0, 9.8, 53.5, 5.2, 3.1, 3.5, 480.0, 62.0, 2.2, 0.0, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 100.0, "porsiyon" to 100.0),
            ),
            FoodItem(
                id = 32, nameTr = "Yulaf Ezmesi", aliases = listOf("yulaf", "oatmeal"),
                category = "grain", iconKey = "ic_food_bread", isCustom = false,
                nutritionPer100g = NutritionTotals(389.0, 16.9, 66.3, 6.9, 10.6, 0.0, 2.0, 54.0, 4.72, 0.0, 0.0, 0.0),
                defaultUnit = "yemek kaşığı", unitGramsMap = mapOf("g" to 1.0, "yemek kaşığı" to 10.0, "kase" to 50.0, "porsiyon" to 40.0),
            ),
            FoodItem(
                id = 33, nameTr = "Beyaz Ekmek", aliases = listOf("somun ekmek", "francala"),
                category = "grain", iconKey = "ic_food_bread", isCustom = false,
                nutritionPer100g = NutritionTotals(266.0, 8.9, 49.4, 3.3, 2.7, 5.0, 490.0, 140.0, 3.6, 0.0, 0.0, 0.0),
                defaultUnit = "dilim", unitGramsMap = mapOf("g" to 1.0, "dilim" to 25.0, "adet" to 25.0),
            ),
            FoodItem(
                id = 40, nameTr = "Domates", aliases = listOf("çeri domates", "taze domates"),
                category = "vegetable", iconKey = "ic_food_vegetable", isCustom = false,
                nutritionPer100g = NutritionTotals(18.0, 0.9, 3.9, 0.2, 1.2, 2.6, 5.0, 10.0, 0.27, 13.7, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 120.0, "porsiyon" to 120.0),
            ),
            FoodItem(
                id = 41, nameTr = "Salatalık", aliases = listOf("hıyar", "çengelköy salatalık"),
                category = "vegetable", iconKey = "ic_food_vegetable", isCustom = false,
                nutritionPer100g = NutritionTotals(15.0, 0.7, 3.6, 0.1, 0.5, 1.7, 2.0, 16.0, 0.28, 2.8, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 110.0, "porsiyon" to 110.0),
            ),
            FoodItem(
                id = 42, nameTr = "Yeşil Biber", aliases = listOf("sivri biber", "çarliston biber", "biber"),
                category = "vegetable", iconKey = "ic_food_vegetable", isCustom = false,
                nutritionPer100g = NutritionTotals(20.0, 0.9, 4.6, 0.2, 1.7, 2.4, 3.0, 10.0, 0.34, 80.4, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 35.0),
            ),
            FoodItem(
                id = 43, nameTr = "Kuru Soğan", aliases = listOf("soğan"),
                category = "vegetable", iconKey = "ic_food_vegetable", isCustom = false,
                nutritionPer100g = NutritionTotals(40.0, 1.1, 9.3, 0.1, 1.7, 4.2, 4.0, 23.0, 0.21, 7.4, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 100.0),
            ),
            FoodItem(
                id = 44, nameTr = "Haşlanmış Patates", aliases = listOf("patates"),
                category = "vegetable", iconKey = "ic_food_vegetable", isCustom = false,
                nutritionPer100g = NutritionTotals(87.0, 1.9, 20.1, 0.1, 1.8, 0.9, 5.0, 5.0, 0.31, 13.0, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 150.0, "porsiyon" to 150.0),
            ),
            FoodItem(
                id = 50, nameTr = "Yoğurt", aliases = listOf("ev yoğurdu", "tam yağlı yoğurt"),
                category = "dairy", iconKey = "ic_food_dairy", isCustom = false,
                nutritionPer100g = NutritionTotals(61.0, 3.5, 4.7, 3.3, 0.0, 4.7, 46.0, 121.0, 0.05, 0.5, 0.1, 0.37),
                defaultUnit = "kase", unitGramsMap = mapOf("g" to 1.0, "kase" to 200.0, "yemek kaşığı" to 25.0),
            ),
            FoodItem(
                id = 51, nameTr = "Süt", aliases = listOf("yarım yağlı süt", "inek sütü"),
                category = "dairy", iconKey = "ic_food_dairy", isCustom = false,
                nutritionPer100g = NutritionTotals(50.0, 3.3, 4.8, 1.8, 0.0, 4.8, 44.0, 120.0, 0.03, 0.0, 1.1, 0.45),
                defaultUnit = "su bardağı", unitGramsMap = mapOf("g" to 1.0, "ml" to 1.0, "su bardağı" to 200.0),
            ),
            FoodItem(
                id = 52, nameTr = "Ayran", aliases = listOf("tuzlu ayran", "ev ayranı"),
                category = "beverage", iconKey = "ic_food_dairy", isCustom = false,
                nutritionPer100g = NutritionTotals(38.0, 2.0, 3.0, 2.0, 0.0, 2.8, 220.0, 75.0, 0.05, 0.3, 0.05, 0.2),
                defaultUnit = "su bardağı", unitGramsMap = mapOf("g" to 1.0, "ml" to 1.0, "su bardağı" to 200.0, "adet" to 200.0),
            ),
            FoodItem(
                id = 60, nameTr = "Elma", aliases = listOf("yeşil elma", "kırmızı elma"),
                category = "fruit", iconKey = "ic_food_fruit", isCustom = false,
                nutritionPer100g = NutritionTotals(52.0, 0.3, 13.8, 0.2, 2.4, 10.4, 1.0, 6.0, 0.12, 4.6, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 160.0),
            ),
            FoodItem(
                id = 61, nameTr = "Muz", aliases = listOf("yerli muz", "ithal muz"),
                category = "fruit", iconKey = "ic_food_fruit", isCustom = false,
                nutritionPer100g = NutritionTotals(89.0, 1.1, 22.8, 0.3, 2.6, 12.2, 1.0, 5.0, 0.26, 8.7, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 120.0),
            ),
            FoodItem(
                id = 62, nameTr = "Avokado", aliases = listOf("avocado"),
                category = "fruit", iconKey = "ic_food_fruit", isCustom = false,
                nutritionPer100g = NutritionTotals(160.0, 2.0, 8.5, 14.7, 6.7, 0.7, 7.0, 12.0, 0.55, 10.0, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 150.0, "porsiyon" to 75.0),
            ),
            FoodItem(
                id = 63, nameTr = "Portakal", aliases = listOf("mandalina"),
                category = "fruit", iconKey = "ic_food_fruit", isCustom = false,
                nutritionPer100g = NutritionTotals(47.0, 0.9, 11.8, 0.1, 2.4, 9.4, 0.0, 40.0, 0.1, 53.2, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 160.0),
            ),
            FoodItem(
                id = 70, nameTr = "Izgara Tavuk Göğsü", aliases = listOf("tavuk göğsü", "tavuk", "haşlanmış tavuk"),
                category = "protein", iconKey = "ic_food_meat", isCustom = false,
                nutritionPer100g = NutritionTotals(165.0, 31.0, 0.0, 3.6, 0.0, 0.0, 74.0, 15.0, 1.04, 0.0, 0.1, 0.34),
                defaultUnit = "porsiyon", unitGramsMap = mapOf("g" to 1.0, "porsiyon" to 150.0),
            ),
            FoodItem(
                id = 75, nameTr = "Mercimek Çorbası", aliases = listOf("kırmızı mercimek çorbası", "mercimek çorbası"),
                category = "legume", iconKey = "ic_cat_soup", isCustom = false,
                nutritionPer100g = NutritionTotals(64.0, 3.4, 9.2, 1.5, 2.2, 0.9, 280.0, 18.0, 1.25, 2.1, 0.0, 0.0),
                defaultUnit = "kase", unitGramsMap = mapOf("g" to 1.0, "kase" to 250.0, "porsiyon" to 250.0),
            ),
            FoodItem(
                id = 80, nameTr = "Türk Çayı", aliases = listOf("siyah çay", "çay", "şekersiz çay"),
                category = "beverage", iconKey = "ic_food_drink", isCustom = false,
                nutritionPer100g = NutritionTotals(1.0, 0.0, 0.3, 0.0, 0.0, 0.0, 3.0, 0.0, 0.02, 0.0, 0.0, 0.0),
                defaultUnit = "bardak", unitGramsMap = mapOf("g" to 1.0, "ml" to 1.0, "bardak" to 100.0, "su bardağı" to 200.0),
            ),
            FoodItem(
                id = 81, nameTr = "Türk Kahvesi", aliases = listOf("sade türk kahvesi", "kahve"),
                category = "beverage", iconKey = "ic_food_drink", isCustom = false,
                nutritionPer100g = NutritionTotals(7.0, 0.3, 1.2, 0.1, 0.0, 0.0, 2.0, 2.0, 0.1, 0.0, 0.0, 0.0),
                defaultUnit = "fincan", unitGramsMap = mapOf("g" to 1.0, "ml" to 1.0, "fincan" to 70.0, "adet" to 70.0),
            ),
            FoodItem(
                id = 85, nameTr = "Çiğ Badem", aliases = listOf("badem"),
                category = "fat_nut", iconKey = "ic_cat_legume", isCustom = false,
                nutritionPer100g = NutritionTotals(579.0, 21.2, 21.6, 49.9, 12.5, 4.4, 1.0, 269.0, 3.71, 0.0, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 1.2, "porsiyon" to 25.0),
            ),
            FoodItem(
                id = 86, nameTr = "Ceviz İçi", aliases = listOf("ceviz"),
                category = "fat_nut", iconKey = "ic_cat_legume", isCustom = false,
                nutritionPer100g = NutritionTotals(654.0, 15.2, 13.7, 65.2, 6.7, 2.6, 2.0, 98.0, 2.91, 1.3, 0.0, 0.0),
                defaultUnit = "adet", unitGramsMap = mapOf("g" to 1.0, "adet" to 5.0, "porsiyon" to 30.0),
            ),
            FoodItem(
                id = 87, nameTr = "Bal", aliases = listOf("çiçek balı", "süzme bal"),
                category = "other", iconKey = "ic_food_default", isCustom = false,
                nutritionPer100g = NutritionTotals(304.0, 0.3, 82.4, 0.0, 0.2, 82.1, 4.0, 6.0, 0.42, 0.5, 0.0, 0.0),
                defaultUnit = "tatlı kaşığı", unitGramsMap = mapOf("g" to 1.0, "tatlı kaşığı" to 7.0, "yemek kaşığı" to 21.0),
            ),
        )
    }
}
