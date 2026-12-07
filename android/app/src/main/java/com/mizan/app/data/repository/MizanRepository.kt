package com.mizan.app.data.repository

import com.mizan.app.data.local.OfflineMizanStore
import com.mizan.app.data.local.PreferencesManager
import com.mizan.app.data.remote.AiSettingsUpdateRequestDto
import com.mizan.app.data.remote.ApiClient
import com.mizan.app.data.remote.ApplyTemplateRequestDto
import com.mizan.app.data.remote.CreateMealRequestDto
import com.mizan.app.data.remote.CreateTemplateRequestDto
import com.mizan.app.data.remote.DirectGeminiService
import com.mizan.app.data.remote.IngredientInputDto
import com.mizan.app.data.remote.ParseMealRequestDto
import com.mizan.app.data.remote.ProfileRequestDto
import com.mizan.app.data.remote.UpdateMealRequestDto
import com.mizan.app.data.remote.toDomain
import com.mizan.app.data.remote.toDto
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.AiSettings
import com.mizan.app.domain.model.AiTestResult
import com.mizan.app.domain.model.ConnectionMode
import com.mizan.app.domain.model.DailyDashboard
import com.mizan.app.domain.model.FoodItem
import com.mizan.app.domain.model.GoalType
import com.mizan.app.domain.model.HistorySummary
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.MetabolismMetrics
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.model.ParseMealResult
import com.mizan.app.domain.model.ParsedIngredientPreview
import com.mizan.app.domain.model.SavedMealTemplate
import com.mizan.app.domain.model.Sex
import com.mizan.app.domain.model.UserProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.LocalDate

data class IngredientSubmission(
    val foodItemId: Int? = null,
    val name: String? = null,
    val iconKey: String? = null,
    val quantity: Double,
    val unit: String,
    val grams: Double? = null,
    val nutrition: NutritionTotals? = null,
)

class MizanRepository(
    private val apiClient: ApiClient,
    private val offlineStore: OfflineMizanStore,
    private val prefs: PreferencesManager,
    private val directGeminiService: DirectGeminiService = DirectGeminiService(prefs),
) {
    private val _connectionMode = MutableStateFlow(ConnectionMode.ONLINE)
    val connectionMode: StateFlow<ConnectionMode> = _connectionMode.asStateFlow()

    private val _useRemoteServer = MutableStateFlow(prefs.isUseRemoteServer())
    val useRemoteServer: StateFlow<Boolean> = _useRemoteServer.asStateFlow()

    private val _baseUrl = MutableStateFlow(apiClient.baseUrl)
    val baseUrl: StateFlow<String> = _baseUrl.asStateFlow()

    private suspend fun <T> withFallback(
        remoteCall: suspend () -> T,
        fallbackCall: () -> T,
    ): T = withContext(Dispatchers.IO) {
        if (!_useRemoteServer.value) {
            _connectionMode.value = ConnectionMode.ONLINE
            return@withContext fallbackCall()
        }
        try {
            val result = remoteCall()
            _connectionMode.value = ConnectionMode.ONLINE
            result
        } catch (e: CancellationException) {
            throw e
        } catch (_: IOException) {
            _connectionMode.value = ConnectionMode.OFFLINE_FALLBACK
            fallbackCall()
        }
    }

    fun setUseRemoteServer(enabled: Boolean) {
        prefs.setUseRemoteServer(enabled)
        _useRemoteServer.value = enabled
        if (!enabled) {
            _connectionMode.value = ConnectionMode.ONLINE
        }
    }

    fun updateBaseUrl(newUrl: String): String {
        val normalized = apiClient.updateBaseUrl(newUrl)
        prefs.saveBaseUrl(normalized)
        _baseUrl.value = normalized
        return normalized
    }

    suspend fun testServerHealth(): Result<String> = withContext(Dispatchers.IO) {
        try {
            val res = apiClient.service.getHealth()
            _connectionMode.value = ConnectionMode.ONLINE
            Result.success("Bağlantı başarılı (${res.foodsSeeded} besin hazır)")
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            if (_useRemoteServer.value) {
                _connectionMode.value = ConnectionMode.OFFLINE_FALLBACK
            }
            Result.failure(e)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun getProfile(): UserProfile = withFallback(
        remoteCall = {
            val profile = apiClient.service.getProfile().toDomain()
            offlineStore.cacheProfile(profile)
            profile
        },
        fallbackCall = { offlineStore.getProfile() },
    )

    suspend fun updateProfile(
        age: Int,
        heightCm: Double,
        weightKg: Double,
        sex: Sex,
        activityLevel: ActivityLevel,
        targetDeficitKcal: Double,
    ): UserProfile = withFallback(
        remoteCall = {
            val request = ProfileRequestDto(
                age = age,
                heightCm = heightCm,
                weightKg = weightKg,
                sex = sex.apiValue,
                activityLevel = activityLevel.apiValue,
                targetDeficitKcal = targetDeficitKcal,
                goalType = GoalType.fromDeficit(targetDeficitKcal).apiValue,
            )
            val updated = apiClient.service.updateProfile(request).toDomain()
            offlineStore.cacheProfile(updated)
            updated
        },
        fallbackCall = {
            offlineStore.updateProfile(
                age = age,
                heightCm = heightCm,
                weightKg = weightKg,
                sex = sex,
                activityLevel = activityLevel,
                targetDeficitKcal = targetDeficitKcal,
            )
        },
    )

    fun previewProfileLocal(
        age: Int,
        heightCm: Double,
        weightKg: Double,
        sex: Sex,
        activityLevel: ActivityLevel,
        targetDeficitKcal: Double,
    ): MetabolismMetrics = MetabolismCalculator.calculate(
        age = age,
        heightCm = heightCm,
        weightKg = weightKg,
        sex = sex,
        activityLevel = activityLevel,
        targetDeficitKcal = targetDeficitKcal,
    )

    suspend fun getDailyDashboard(date: LocalDate): DailyDashboard = withFallback(
        remoteCall = { apiClient.service.getDailySummary(date.toString()).toDomain() },
        fallbackCall = { offlineStore.getDailyDashboard(date) },
    )

    suspend fun getHistory(endDate: LocalDate, days: Int = 7): HistorySummary = withFallback(
        remoteCall = { apiClient.service.getHistory(endDate = endDate.toString(), days = days).toDomain() },
        fallbackCall = { offlineStore.getHistory(endDate, days) },
    )

    suspend fun searchFoods(query: String? = null, category: String? = null): List<FoodItem> = withFallback(
        remoteCall = {
            apiClient.service.searchFoods(
                query = query?.takeIf { it.isNotBlank() },
                category = category?.takeIf { it.isNotBlank() },
                limit = 80,
            ).items.map { it.toDomain() }
        },
        fallbackCall = { offlineStore.searchFoods(query, category) },
    )

    suspend fun parseMealText(
        text: String,
        logDate: LocalDate,
        mealType: MealType,
        useAi: Boolean? = null,
        isVoiceInput: Boolean = false,
        voiceAlternatives: List<String> = emptyList(),
        autoDistributeMeals: Boolean = false,
    ): ParseMealResult = withContext(Dispatchers.IO) {
        if (_useRemoteServer.value) {
            try {
                val remote = apiClient.service.parseMeal(
                    ParseMealRequestDto(
                        text = text,
                        logDate = logDate.toString(),
                        mealType = mealType.apiValue,
                        save = false,
                        useAi = useAi,
                    )
                ).toDomain()
                _connectionMode.value = ConnectionMode.ONLINE
                return@withContext remote
            } catch (e: CancellationException) {
                throw e
            } catch (_: IOException) {
                _connectionMode.value = ConnectionMode.OFFLINE_FALLBACK
            }
        } else {
            _connectionMode.value = ConnectionMode.ONLINE
        }

        // On-device hybrid pipeline:
        // 1. Try built-in Turkish recipe DB + food catalog first (with full-day meal-slot detection)
        // 2. If anything is unrecognized — or full-day mode needs AI slot assignment — call Gemini
        // 3. Merge & return clean corrected text + editable meal preview with per-meal slots
        val aiConfigured = directGeminiService.isConfigured()
        var detailedLocal = offlineStore.parseMealTextDetailed(text)
        var localResult = detailedLocal.result
        var localCorrectedFromNBest: String? = null

        // If primary voice transcript didn't match cleanly, check alternative STT hypotheses for a free exact catalog hit
        if (voiceAlternatives.isNotEmpty() &&
            (localResult.parsedMeals.isEmpty() || localResult.unrecognizedItems.isNotEmpty())
        ) {
            for (alt in voiceAlternatives) {
                if (alt.equals(text.trim(), ignoreCase = true)) continue
                val altDetailed = offlineStore.parseMealTextDetailed(alt)
                if (altDetailed.result.parsedMeals.isNotEmpty() && altDetailed.result.unrecognizedItems.isEmpty()) {
                    detailedLocal = altDetailed
                    localResult = altDetailed.result
                    localCorrectedFromNBest = DirectGeminiService.resolveMeaningfulCorrection(text, alt)
                    break
                }
            }
        }

        val nothingMatched = localResult.parsedMeals.isEmpty()
        val hasUnknownParts = localResult.unrecognizedItems.isNotEmpty()
        // In "Tüm Gün (Otomatik Dağıt)" mode, if the user didn't write explicit "sabah/öğlen/akşam" words,
        // let Gemini see the whole day so it can distribute each food into the best meal slot.
        val needsFullDayAiDistribution = autoDistributeMeals && !detailedLocal.hasExplicitSlotCues && localResult.parsedMeals.size >= 2

        if (useAi == false || !aiConfigured || (!nothingMatched && !hasUnknownParts && !needsFullDayAiDistribution)) {
            val resolvedLocalMeals = if (autoDistributeMeals) {
                localResult.parsedMeals.map { m ->
                    if (m.mealType != null) m else m.copy(mealType = offlineStore.inferMealTypeOffline(m))
                }
            } else {
                localResult.parsedMeals
            }
            return@withContext localResult.copy(
                parsedMeals = resolvedLocalMeals,
                geminiConfigured = aiConfigured,
                correctedTextTr = localCorrectedFromNBest,
            )
        }

        // Explicit "Dish: ing1, ing2" recipe: keep the dish together and let Gemini fill in only
        // the ingredients the catalog does not know (never trigger for meal-slot headers like "Öğle yemeği: ...").
        val explicitRecipe = localResult.parsedMeals.singleOrNull()?.takeIf {
            it.isComposite &&
                localResult.parserSource == "offline_deterministic" &&
                !detailedLocal.hasExplicitSlotCues &&
                (text.contains(':') || text.trim().endsWith(")"))
        }
        val sendWholeText = nothingMatched ||
            needsFullDayAiDistribution ||
            (isVoiceInput && explicitRecipe == null)
        val unknownWithSlots = detailedLocal.unrecognizedWithSlots
        val distinctUnknownSlots = unknownWithSlots.mapNotNull { it.second }.distinct()
        val aiShouldAssignSlots = autoDistributeMeals || detailedLocal.hasExplicitSlotCues || distinctUnknownSlots.isNotEmpty()
        val aiQuery = if (sendWholeText) {
            text.trim()
        } else if (distinctUnknownSlots.isNotEmpty()) {
            unknownWithSlots.joinToString("; ") { (seg, slot) ->
                if (slot != null) "${slot.labelTr}: $seg" else seg
            }
        } else {
            localResult.unrecognizedItems.joinToString(", ")
        }

        val aiRes = directGeminiService.parseWithGemini(
            userText = aiQuery,
            bypassCache = false,
            isVoiceInput = isVoiceInput,
            voiceAlternatives = if (sendWholeText) voiceAlternatives else emptyList(),
            autoDistributeMeals = aiShouldAssignSlots,
        )
        if (aiRes == null || aiRes.meals.isEmpty()) {
            val fallbackLocalMeals = if (autoDistributeMeals) {
                localResult.parsedMeals.map { m ->
                    if (m.mealType != null) m else m.copy(mealType = offlineStore.inferMealTypeOffline(m))
                }
            } else {
                localResult.parsedMeals
            }
            return@withContext localResult.copy(
                parsedMeals = fallbackLocalMeals,
                geminiConfigured = true,
                aiErrorTr = directGeminiService.lastFailureTr,
            )
        }

        val singleUnknownSlotHint = distinctUnknownSlots.singleOrNull()
        val resolvedAiMeals = aiRes.meals.map { m ->
            when {
                m.mealType != null -> m
                singleUnknownSlotHint != null -> m.copy(mealType = singleUnknownSlotHint)
                autoDistributeMeals -> m.copy(mealType = offlineStore.inferMealTypeOffline(m))
                else -> m
            }
        }

        if (sendWholeText) {
            return@withContext ParseMealResult(
                rawText = text.trim(),
                parserSource = aiRes.source,
                parsedMeals = resolvedAiMeals,
                unrecognizedItems = emptyList(),
                saved = false,
                savedMealIds = emptyList(),
                aiNoteTr = aiRes.aiNoteTr,
                geminiConfigured = true,
                aiUsage = aiRes.usage,
                correctedTextTr = aiRes.correctedTextTr,
            )
        }

        val unknownLabel = localResult.unrecognizedItems.joinToString(", ")
        val mergedMeals = if (explicitRecipe != null) {
            val aiIngredients = resolvedAiMeals.flatMap { meal ->
                if (meal.isComposite && meal.ingredients.isNotEmpty()) {
                    meal.ingredients
                } else {
                    listOf(
                        ParsedIngredientPreview(
                            foodItemId = null,
                            name = meal.name,
                            iconKey = meal.iconKey,
                            quantity = meal.quantity,
                            unit = meal.unit,
                            grams = meal.grams,
                            confidence = meal.confidence,
                            nutrition = meal.nutrition,
                        )
                    )
                }
            }
            val allIngredients = explicitRecipe.ingredients + aiIngredients
            listOf(
                explicitRecipe.copy(
                    ingredients = allIngredients,
                    grams = Math.round(allIngredients.sumOf { it.grams } * 10.0) / 10.0,
                    nutrition = MetabolismCalculator.sumNutrition(allIngredients.map { it.nutrition }),
                )
            )
        } else {
            val resolvedLocal = if (autoDistributeMeals) {
                localResult.parsedMeals.map { m ->
                    if (m.mealType != null) m else m.copy(mealType = offlineStore.inferMealTypeOffline(m))
                }
            } else {
                localResult.parsedMeals
            }
            resolvedLocal + resolvedAiMeals
        }

        val aiSourceLabel = if (aiRes.source == "ai_cache") "AI önbelleğinden" else "Gemini ile"
        val distinctMergedSlots = mergedMeals.mapNotNull { it.mealType }.distinct()
        val distributionSuffix = if (distinctMergedSlots.size >= 2) {
            " Öğeler ${distinctMergedSlots.size} öğüne dağıtıldı (${distinctMergedSlots.joinToString(", ") { it.labelTr }})."
        } else {
            ""
        }
        ParseMealResult(
            rawText = text.trim(),
            parserSource = "hybrid",
            parsedMeals = mergedMeals,
            unrecognizedItems = emptyList(),
            saved = false,
            savedMealIds = emptyList(),
            aiNoteTr = "Bilinen öğeler Mizan kataloğundan, katalogda olmayanlar ($unknownLabel) $aiSourceLabel hesaplandı.$distributionSuffix",
            geminiConfigured = true,
            aiUsage = aiRes.usage,
            correctedTextTr = aiRes.correctedTextTr,
        )
    }

    /**
     * Verifies [apiKey] against Gemini first and only stores it when it works,
     * so a mistyped key never replaces a working one.
     */
    suspend fun saveAndVerifyGeminiKey(apiKey: String): AiTestResult = withContext(Dispatchers.IO) {
        val cleaned = apiKey.trim()
        val test = directGeminiService.testConnection(apiKeyOverride = cleaned)
        if (test.ok) {
            updateAiSettings(apiKey = cleaned)
        }
        test
    }

    suspend fun removeGeminiKey(): AiSettings = withContext(Dispatchers.IO) {
        directGeminiService.updateSettings(apiKey = "")
    }

    suspend fun exportBackupJson(): String = withContext(Dispatchers.IO) {
        offlineStore.exportBackupJson()
    }

    suspend fun importBackupJson(rawJson: String): Result<String> = withContext(Dispatchers.IO) {
        offlineStore.importBackupJson(rawJson)
    }

    suspend fun getAiSettings(): AiSettings = withFallback(
        remoteCall = { apiClient.service.getAiSettings().toDomain() },
        fallbackCall = { directGeminiService.getSettings() },
    )

    suspend fun updateAiSettings(
        apiKey: String? = null,
        model: String? = null,
        enableSearchGrounding: Boolean? = null,
    ): Result<AiSettings> = withContext(Dispatchers.IO) {
        // Always persist locally on the phone so standalone mode & offline fallback stay in sync
        val localUpdated = directGeminiService.updateSettings(
            apiKey = apiKey,
            model = model,
            enableSearchGrounding = enableSearchGrounding,
        )
        if (!_useRemoteServer.value) {
            return@withContext Result.success(localUpdated)
        }
        try {
            val res = apiClient.service.updateAiSettings(
                AiSettingsUpdateRequestDto(
                    apiKey = apiKey,
                    model = model,
                    enableSearchGrounding = enableSearchGrounding,
                )
            ).toDomain()
            _connectionMode.value = ConnectionMode.ONLINE
            Result.success(res)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(localUpdated)
        }
    }

    suspend fun testAiSettings(): Result<AiTestResult> = withContext(Dispatchers.IO) {
        if (!_useRemoteServer.value) {
            return@withContext Result.success(directGeminiService.testConnection())
        }
        try {
            val res = apiClient.service.testAiSettings().toDomain()
            _connectionMode.value = ConnectionMode.ONLINE
            Result.success(res)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            Result.success(directGeminiService.testConnection())
        }
    }

    suspend fun createSimpleMeal(
        logDate: LocalDate,
        mealType: MealType,
        foodItemId: Int?,
        quantity: Double,
        unit: String,
        grams: Double? = null,
        name: String? = null,
        iconKey: String? = null,
        nutrition: NutritionTotals? = null,
    ): MealEntry = withFallback(
        remoteCall = {
            apiClient.service.createMeal(
                CreateMealRequestDto(
                    logDate = logDate.toString(),
                    mealType = mealType.apiValue,
                    isComposite = false,
                    name = name,
                    foodItemId = foodItemId,
                    quantity = quantity,
                    unit = unit,
                    grams = grams,
                    iconKey = iconKey,
                    nutrition = nutrition?.toDto(),
                )
            ).toDomain()
        },
        fallbackCall = {
            offlineStore.createSimpleMeal(
                logDate = logDate,
                mealType = mealType,
                foodItemId = foodItemId,
                quantity = quantity,
                unit = unit,
                grams = grams,
                name = name,
                iconKey = iconKey,
                nutrition = nutrition,
            )
        },
    )

    suspend fun createCompositeMeal(
        logDate: LocalDate,
        mealType: MealType,
        name: String,
        ingredients: List<IngredientSubmission>,
        iconKey: String? = null,
        quantity: Double = 1.0,
        unit: String = "porsiyon",
    ): MealEntry = withFallback(
        remoteCall = {
            apiClient.service.createMeal(
                CreateMealRequestDto(
                    logDate = logDate.toString(),
                    mealType = mealType.apiValue,
                    isComposite = true,
                    name = name,
                    iconKey = iconKey,
                    quantity = quantity,
                    unit = unit,
                    ingredients = ingredients.map {
                        IngredientInputDto(
                            foodItemId = it.foodItemId,
                            name = it.name,
                            iconKey = it.iconKey,
                            quantity = it.quantity,
                            unit = it.unit,
                            grams = it.grams,
                            nutrition = it.nutrition?.toDto(),
                        )
                    },
                )
            ).toDomain()
        },
        fallbackCall = {
            offlineStore.createCompositeMeal(
                logDate = logDate,
                mealType = mealType,
                name = name,
                ingredientSpecs = ingredients.map {
                    OfflineMizanStore.OfflineIngredientSpec(
                        foodItemId = it.foodItemId,
                        name = it.name,
                        quantity = it.quantity,
                        unit = it.unit,
                        iconKey = it.iconKey,
                        grams = it.grams,
                        nutrition = it.nutrition,
                    )
                },
                iconKey = iconKey,
                quantity = quantity,
                unit = unit,
            )
        },
    )

    suspend fun updateSimpleMeal(
        mealId: Int,
        quantity: Double,
        unit: String,
        grams: Double? = null,
    ): MealEntry? = withFallback(
        remoteCall = {
            apiClient.service.updateMeal(
                mealId = mealId,
                request = UpdateMealRequestDto(
                    quantity = quantity,
                    unit = unit,
                    grams = grams,
                ),
            ).toDomain()
        },
        fallbackCall = { offlineStore.updateSimpleMeal(mealId, quantity, unit) },
    )

    suspend fun updateCompositeMeal(
        mealId: Int,
        name: String,
        mealType: MealType,
        ingredients: List<IngredientSubmission>,
    ): MealEntry? = withFallback(
        remoteCall = {
            apiClient.service.updateMeal(
                mealId = mealId,
                request = UpdateMealRequestDto(
                    name = name,
                    mealType = mealType.apiValue,
                    ingredients = ingredients.map {
                        IngredientInputDto(
                            foodItemId = it.foodItemId,
                            name = it.name,
                            iconKey = it.iconKey,
                            quantity = it.quantity,
                            unit = it.unit,
                            grams = it.grams,
                            nutrition = it.nutrition?.toDto(),
                        )
                    },
                ),
            ).toDomain()
        },
        fallbackCall = {
            offlineStore.updateCompositeMeal(
                mealId = mealId,
                name = name,
                mealType = mealType,
                ingredientSpecs = ingredients.map {
                    OfflineMizanStore.OfflineIngredientSpec(
                        foodItemId = it.foodItemId,
                        name = it.name,
                        quantity = it.quantity,
                        unit = it.unit,
                        iconKey = it.iconKey,
                        grams = it.grams,
                        nutrition = it.nutrition,
                    )
                },
            )
        },
    )

    suspend fun deleteMeal(mealId: Int): Boolean = withFallback(
        remoteCall = { apiClient.service.deleteMeal(mealId).deleted },
        fallbackCall = { offlineStore.deleteMeal(mealId) },
    )

    suspend fun getTemplates(): List<SavedMealTemplate> = withFallback(
        remoteCall = { apiClient.service.getTemplates().map { it.toDomain() } },
        fallbackCall = { offlineStore.getTemplates() },
    )

    suspend fun saveMealAsTemplate(mealId: Int, name: String): SavedMealTemplate? = withFallback(
        remoteCall = {
            apiClient.service.createTemplate(
                CreateTemplateRequestDto(
                    name = name,
                    sourceMealId = mealId,
                )
            ).toDomain()
        },
        fallbackCall = { offlineStore.createTemplateFromMeal(mealId, name) },
    )

    suspend fun createTemplateFromIngredients(
        name: String,
        defaultMealType: MealType,
        ingredients: List<IngredientSubmission>,
    ): SavedMealTemplate = withFallback(
        remoteCall = {
            apiClient.service.createTemplate(
                CreateTemplateRequestDto(
                    name = name,
                    defaultMealType = defaultMealType.apiValue,
                    ingredients = ingredients.map {
                        IngredientInputDto(
                            foodItemId = it.foodItemId,
                            name = it.name,
                            iconKey = it.iconKey,
                            quantity = it.quantity,
                            unit = it.unit,
                            grams = it.grams,
                            nutrition = it.nutrition?.toDto(),
                        )
                    },
                )
            ).toDomain()
        },
        fallbackCall = {
            offlineStore.createTemplateFromIngredients(
                name = name,
                defaultMealType = defaultMealType,
                ingredientSpecs = ingredients.map {
                    OfflineMizanStore.OfflineIngredientSpec(
                        foodItemId = it.foodItemId,
                        name = it.name,
                        quantity = it.quantity,
                        unit = it.unit,
                        iconKey = it.iconKey,
                        grams = it.grams,
                        nutrition = it.nutrition,
                    )
                },
            )
        },
    )

    suspend fun applyTemplate(
        templateId: Int,
        logDate: LocalDate,
        mealType: MealType,
        servings: Double = 1.0,
    ): MealEntry? = withFallback(
        remoteCall = {
            apiClient.service.applyTemplate(
                templateId = templateId,
                request = ApplyTemplateRequestDto(
                    logDate = logDate.toString(),
                    mealType = mealType.apiValue,
                    servings = servings,
                ),
            ).toDomain()
        },
        fallbackCall = { offlineStore.applyTemplate(templateId, logDate, mealType, servings) },
    )

    suspend fun deleteTemplate(templateId: Int): Boolean = withFallback(
        remoteCall = { apiClient.service.deleteTemplate(templateId).deleted },
        fallbackCall = { offlineStore.deleteTemplate(templateId) },
    )
}
