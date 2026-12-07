package com.mizan.app.ui.screens.addmeal

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mizan.app.data.repository.IngredientSubmission
import com.mizan.app.data.repository.MizanRepository
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.AiCallUsage
import com.mizan.app.domain.model.AiUsageStats
import com.mizan.app.domain.model.FoodItem
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.model.SavedMealTemplate
import com.mizan.app.ui.components.GeminiKeySetupStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime
import kotlin.math.round

enum class AddMealTab(val labelTr: String) {
    QUICK_NL("Hızlı Yaz"),
    MANUAL("Manuel Ekle"),
    TEMPLATES("Tariflerim"),
}

enum class ManualSubMode(val labelTr: String) {
    SIMPLE("Tekil Besin"),
    COMPOSITE("Bileşik Yemek"),
}

data class EditableIngredientItem(
    val uid: Int,
    val foodItemId: Int?,
    val name: String,
    val iconKey: String,
    val quantity: Double,
    val unit: String,
    val gramsPerUnit: Double,
    val nutritionPer100g: NutritionTotals,
) {
    val grams: Double get() = (quantity * gramsPerUnit).coerceAtLeast(0.0)
    val nutrition: NutritionTotals get() = MetabolismCalculator.scaleNutrition(nutritionPer100g, grams)
}

data class EditableParsedMeal(
    val uid: Int,
    val name: String,
    val isComposite: Boolean,
    val iconKey: String,
    val foodItemId: Int?,
    val quantity: Double,
    val unit: String,
    val gramsPerUnit: Double,
    val nutritionPer100g: NutritionTotals,
    val ingredients: List<EditableIngredientItem>,
    val mealType: MealType = MealType.LUNCH,
) {
    val totalNutrition: NutritionTotals
        get() = if (isComposite) {
            MetabolismCalculator.sumNutrition(ingredients.map { it.nutrition })
        } else {
            MetabolismCalculator.scaleNutrition(nutritionPer100g, (quantity * gramsPerUnit).coerceAtLeast(0.0))
        }
}

data class AddMealUiState(
    val logDate: LocalDate = LocalDate.now(),
    val mealType: MealType = MealType.defaultForHour(LocalTime.now().hour),
    /** When true in Hızlı Yaz, Mizan distributes a full day's meals across Kahvaltı/Öğle/Akşam/Ara Öğün. */
    val autoDistributeMeals: Boolean = false,
    val selectedTab: AddMealTab = AddMealTab.QUICK_NL,
    val editingMealId: Int? = null,

    // Tab 1: Voice & Natural Language (Catalog first, Gemini fallback)
    val nlInput: String = "",
    val voiceRawText: String? = null,
    val correctedTextTr: String? = null,
    val geminiConfigured: Boolean = false,
    val selectedAiModel: String = "gemini-3.5-flash",
    val parserSource: String? = null,
    val aiNoteTr: String? = null,
    val aiUsage: AiCallUsage? = null,
    val aiUsageStats: AiUsageStats = AiUsageStats(),
    val aiErrorTr: String? = null,
    val showGeminiSetupDialog: Boolean = false,
    val geminiSetupStatus: GeminiKeySetupStatus = GeminiKeySetupStatus(),
    val mealMultipliers: Map<Int, Double> = emptyMap(),
    val isParsing: Boolean = false,
    val parsedMeals: List<EditableParsedMeal> = emptyList(),
    val unrecognizedItems: List<String> = emptyList(),
    val saveParsedAsTemplate: Boolean = false,
    val hasAttemptedParse: Boolean = false,

    // Tab 2: Manual Builder
    val manualSubMode: ManualSubMode = ManualSubMode.SIMPLE,
    val foodSearchQuery: String = "",
    val selectedCategory: String? = null,
    val foodResults: List<FoodItem> = emptyList(),
    val isSearchingFoods: Boolean = false,

    // Mode A: Simple Food selection
    val selectedSimpleFood: FoodItem? = null,
    val simpleQuantityInput: String = "1",
    val simpleUnit: String = "g",

    // Mode B: Composite Builder
    val compositeDishName: String = "",
    val compositeIngredients: List<EditableIngredientItem> = emptyList(),
    val showIngredientPicker: Boolean = false,
    val pickingForParsedMealUid: Int? = null,
    val saveManualAsTemplate: Boolean = false,

    // Tab 3: Saved Templates
    val templateSearchQuery: String = "",
    val templates: List<SavedMealTemplate> = emptyList(),
    val isLoadingTemplates: Boolean = false,

    // General submission
    val isSubmitting: Boolean = false,
    val errorMessage: String? = null,
) {
    val hasUnsavedWork: Boolean
        get() = nlInput.isNotBlank() ||
            parsedMeals.isNotEmpty() ||
            compositeDishName.isNotBlank() ||
            compositeIngredients.isNotEmpty() ||
            selectedSimpleFood != null
}

class AddMealViewModel(
    private val repository: MizanRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AddMealUiState())
    val uiState: StateFlow<AddMealUiState> = _uiState.asStateFlow()

    private var nextUid = 1
    private var searchJob: Job? = null
    private var loadFoodsJob: Job? = null
    private var baseParsedMealsByUid: Map<Int, EditableParsedMeal> = emptyMap()

    fun prepareForNewEntry(logDate: LocalDate, preselectedMealType: MealType?) {
        val defaultSlot = preselectedMealType ?: MealType.defaultForHour(LocalTime.now().hour)
        baseParsedMealsByUid = emptyMap()
        _uiState.value = AddMealUiState(
            logDate = logDate,
            mealType = defaultSlot,
            selectedTab = AddMealTab.QUICK_NL,
        )
        loadFoods(query = null, category = null)
        loadTemplates()
        viewModelScope.launch {
            runCatching { repository.getAiSettings() }.onSuccess { ai ->
                _uiState.update {
                    it.copy(
                        geminiConfigured = ai.configured,
                        selectedAiModel = ai.model,
                        aiUsageStats = ai.usage,
                    )
                }
            }
        }
    }

    fun prepareForEditComposite(entry: MealEntry) {
        val editableIngredients = entry.ingredients.map { ing ->
            val gramsPerUnit = if (ing.quantity > 0.0) ing.grams / ing.quantity else 100.0
            val per100 = if (ing.grams > 0.0) ing.nutrition.scaledBy(100.0 / ing.grams) else NutritionTotals.ZERO
            EditableIngredientItem(
                uid = nextUid++,
                foodItemId = ing.foodItemId,
                name = ing.name,
                iconKey = ing.iconKey,
                quantity = ing.quantity,
                unit = ing.unit,
                gramsPerUnit = gramsPerUnit,
                nutritionPer100g = per100,
            )
        }
        _uiState.value = AddMealUiState(
            logDate = entry.logDate,
            mealType = entry.mealType,
            selectedTab = AddMealTab.MANUAL,
            editingMealId = entry.id,
            manualSubMode = ManualSubMode.COMPOSITE,
            compositeDishName = entry.name,
            compositeIngredients = editableIngredients,
        )
        loadFoods(query = null, category = null)
        loadTemplates()
    }

    fun selectMealType(type: MealType) {
        _uiState.update { state ->
            // When switching to a specific slot while previously in single-slot mode (all items on old slot),
            // keep unedited parsed items aligned with the newly selected slot.
            val prevSlot = state.mealType
            val shouldMoveParsed = !state.autoDistributeMeals &&
                state.parsedMeals.isNotEmpty() &&
                state.parsedMeals.all { it.mealType == prevSlot }
            state.copy(
                mealType = type,
                autoDistributeMeals = false,
                parsedMeals = if (shouldMoveParsed) {
                    state.parsedMeals.map { it.copy(mealType = type) }
                } else {
                    state.parsedMeals
                },
            )
        }
    }

    fun selectAutoDistributeMeals() {
        _uiState.update { it.copy(autoDistributeMeals = true) }
    }

    fun updateParsedMealType(mealUid: Int, mealType: MealType) {
        _uiState.update { state ->
            state.copy(
                parsedMeals = state.parsedMeals.map { meal ->
                    if (meal.uid == mealUid) meal.copy(mealType = mealType) else meal
                }
            )
        }
    }

    fun selectTab(tab: AddMealTab) {
        _uiState.update {
            it.copy(
                selectedTab = tab,
                autoDistributeMeals = if (tab == AddMealTab.QUICK_NL) it.autoDistributeMeals else false,
                errorMessage = null,
            )
        }
        if (tab == AddMealTab.TEMPLATES) loadTemplates()
        if (tab == AddMealTab.MANUAL && _uiState.value.foodResults.isEmpty()) {
            loadFoods(_uiState.value.foodSearchQuery, _uiState.value.selectedCategory)
        }
    }

    // --- Tab 1: Voice & Natural Language ---

    fun onNlInputChange(text: String) {
        _uiState.update {
            it.copy(
                nlInput = text,
                voiceRawText = null,
                correctedTextTr = null,
                errorMessage = null,
                aiErrorTr = null,
            )
        }
    }

    fun onVoiceRecognized(candidates: List<String>) {
        val cleanedList = candidates.map { it.trim() }.filter { it.isNotEmpty() }.distinct().take(5)
        val primary = cleanedList.firstOrNull() ?: return
        _uiState.update {
            it.copy(
                nlInput = primary,
                voiceRawText = primary,
                correctedTextTr = null,
                errorMessage = null,
                aiErrorTr = null,
            )
        }
        analyzeNaturalLanguage(isVoiceInput = true, voiceAlternatives = cleanedList)
    }

    fun onVoiceError(message: String) {
        _uiState.update { it.copy(errorMessage = message) }
    }

    fun selectAiModel(modelId: String) {
        val prev = _uiState.value
        _uiState.update { it.copy(selectedAiModel = modelId, aiErrorTr = null) }
        viewModelScope.launch {
            repository.updateAiSettings(model = modelId)
            // If user already parsed with Gemini/cache or hit an error, immediately re-analyze with the new model
            val usedAiOrFailed = prev.parserSource in setOf("gemini", "ai_cache", "hybrid") ||
                !prev.aiErrorTr.isNullOrBlank() ||
                prev.unrecognizedItems.isNotEmpty()
            if (prev.hasAttemptedParse && prev.nlInput.isNotBlank() && usedAiOrFailed) {
                analyzeNaturalLanguage()
            }
        }
    }

    fun openGeminiSetupDialog() {
        _uiState.update {
            it.copy(
                showGeminiSetupDialog = true,
                geminiSetupStatus = GeminiKeySetupStatus(),
            )
        }
    }

    fun dismissGeminiSetupDialog() {
        _uiState.update {
            it.copy(
                showGeminiSetupDialog = false,
                geminiSetupStatus = GeminiKeySetupStatus(),
            )
        }
    }

    fun verifyAndSaveGeminiKey(apiKey: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(geminiSetupStatus = GeminiKeySetupStatus(isVerifying = true))
            }
            val result = repository.saveAndVerifyGeminiKey(apiKey)
            if (result.ok) {
                val ai = runCatching { repository.getAiSettings() }.getOrNull()
                _uiState.update {
                    it.copy(
                        geminiConfigured = true,
                        aiUsageStats = ai?.usage ?: it.aiUsageStats,
                        aiErrorTr = null,
                        geminiSetupStatus = GeminiKeySetupStatus(
                            isVerifying = false,
                            message = result.messageTr,
                            success = true,
                        ),
                    )
                }
                if (_uiState.value.nlInput.isNotBlank()) {
                    analyzeNaturalLanguage()
                }
            } else {
                _uiState.update {
                    it.copy(
                        geminiSetupStatus = GeminiKeySetupStatus(
                            isVerifying = false,
                            message = result.messageTr,
                            success = false,
                        ),
                    )
                }
            }
        }
    }

    fun applyParsedPortionMultiplier(mealUid: Int, multiplier: Double) {
        val base = baseParsedMealsByUid[mealUid] ?: return
        _uiState.update { state ->
            state.copy(
                mealMultipliers = state.mealMultipliers + (mealUid to multiplier),
                parsedMeals = state.parsedMeals.map { meal ->
                    if (meal.uid != mealUid) {
                        meal
                    } else {
                        meal.copy(
                            quantity = round(base.quantity * multiplier * 100.0) / 100.0,
                            ingredients = base.ingredients.map { ing ->
                                ing.copy(quantity = round(ing.quantity * multiplier * 100.0) / 100.0)
                            },
                        )
                    }
                },
            )
        }
    }

    fun fillExamplePrompt(example: String) {
        _uiState.update { it.copy(nlInput = example, errorMessage = null) }
        analyzeNaturalLanguage()
    }

    fun analyzeNaturalLanguage(
        isVoiceInput: Boolean = false,
        voiceAlternatives: List<String> = emptyList(),
    ) {
        val text = _uiState.value.nlInput.trim()
        if (text.isEmpty()) return

        viewModelScope.launch {
            _uiState.update {
                it.copy(
                    isParsing = true,
                    errorMessage = null,
                    aiErrorTr = null,
                    correctedTextTr = null,
                    hasAttemptedParse = true,
                )
            }
            runCatching {
                repository.parseMealText(
                    text = text,
                    logDate = _uiState.value.logDate,
                    mealType = _uiState.value.mealType,
                    isVoiceInput = isVoiceInput,
                    voiceAlternatives = voiceAlternatives,
                    autoDistributeMeals = _uiState.value.autoDistributeMeals,
                )
            }.onSuccess { result ->
                val latestUsageStats = runCatching { repository.getAiSettings().usage }
                    .getOrDefault(_uiState.value.aiUsageStats)
                val fallbackSlot = _uiState.value.mealType
                val editableMeals = result.parsedMeals.map { meal ->
                    val mealGramsPerUnit = if (meal.quantity > 0.0) meal.grams / meal.quantity else 100.0
                    val mealPer100 = if (meal.grams > 0.0) meal.nutrition.scaledBy(100.0 / meal.grams) else NutritionTotals.ZERO
                    EditableParsedMeal(
                        uid = nextUid++,
                        name = meal.name,
                        isComposite = meal.isComposite,
                        iconKey = meal.iconKey,
                        foodItemId = meal.foodItemId,
                        quantity = meal.quantity,
                        unit = meal.unit,
                        gramsPerUnit = mealGramsPerUnit,
                        nutritionPer100g = mealPer100,
                        ingredients = meal.ingredients.map { ing ->
                            val ingGramsPerUnit = if (ing.quantity > 0.0) ing.grams / ing.quantity else 100.0
                            val ingPer100 = if (ing.grams > 0.0) ing.nutrition.scaledBy(100.0 / ing.grams) else NutritionTotals.ZERO
                            EditableIngredientItem(
                                uid = nextUid++,
                                foodItemId = ing.foodItemId,
                                name = ing.name,
                                iconKey = ing.iconKey,
                                quantity = ing.quantity,
                                unit = ing.unit,
                                gramsPerUnit = ingGramsPerUnit,
                                nutritionPer100g = ingPer100,
                            )
                        },
                        mealType = meal.mealType ?: fallbackSlot,
                    )
                }
                baseParsedMealsByUid = editableMeals.associateBy { it.uid }
                val corrected = result.correctedTextTr
                _uiState.update {
                    it.copy(
                        isParsing = false,
                        nlInput = if (corrected != null && result.parserSource != "hybrid") corrected else it.nlInput,
                        voiceRawText = if (corrected != null) (it.voiceRawText ?: text) else it.voiceRawText,
                        correctedTextTr = corrected,
                        parsedMeals = editableMeals,
                        mealMultipliers = editableMeals.associate { m -> m.uid to 1.0 },
                        unrecognizedItems = result.unrecognizedItems,
                        parserSource = result.parserSource,
                        aiNoteTr = result.aiNoteTr,
                        aiUsage = result.aiUsage,
                        aiUsageStats = latestUsageStats,
                        aiErrorTr = result.aiErrorTr,
                        geminiConfigured = result.geminiConfigured,
                    )
                }
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isParsing = false,
                        errorMessage = "Metin ayrıştırılamadı. Manuel Ekle sekmesini kullanabilirsin.",
                    )
                }
            }
        }
    }

    fun updateParsedMealName(mealUid: Int, newName: String) {
        _uiState.update { state ->
            state.copy(
                parsedMeals = state.parsedMeals.map { meal ->
                    if (meal.uid == mealUid) meal.copy(name = newName) else meal
                }
            )
        }
    }

    fun updateParsedSimpleQuantity(mealUid: Int, delta: Double) {
        _uiState.update { state ->
            state.copy(
                parsedMeals = state.parsedMeals.map { meal ->
                    if (meal.uid == mealUid) {
                        val step = if (meal.unit.lowercase() in setOf("g", "gr", "ml")) 10.0 else 0.5
                        val nextQty = round((meal.quantity + delta * step).coerceAtLeast(step) * 10.0) / 10.0
                        meal.copy(quantity = nextQty)
                    } else {
                        meal
                    }
                }
            )
        }
    }

    fun removeParsedMeal(mealUid: Int) {
        _uiState.update { state ->
            state.copy(parsedMeals = state.parsedMeals.filterNot { it.uid == mealUid })
        }
    }

    fun updateParsedIngredientQuantity(mealUid: Int, ingUid: Int, delta: Double) {
        _uiState.update { state ->
            state.copy(
                parsedMeals = state.parsedMeals.map { meal ->
                    if (meal.uid != mealUid) {
                        meal
                    } else {
                        meal.copy(
                            ingredients = meal.ingredients.map { ing ->
                                if (ing.uid != ingUid) {
                                    ing
                                } else {
                                    val step = if (ing.unit.lowercase() in setOf("g", "gr", "ml")) 10.0 else 0.5
                                    val nextQty = round((ing.quantity + delta * step).coerceAtLeast(step) * 10.0) / 10.0
                                    ing.copy(quantity = nextQty)
                                }
                            }
                        )
                    }
                }
            )
        }
    }

    fun removeParsedIngredient(mealUid: Int, ingUid: Int) {
        _uiState.update { state ->
            state.copy(
                parsedMeals = state.parsedMeals.mapNotNull { meal ->
                    if (meal.uid != mealUid) {
                        meal
                    } else {
                        val remaining = meal.ingredients.filterNot { it.uid == ingUid }
                        if (remaining.isEmpty()) null else meal.copy(ingredients = remaining)
                    }
                }
            )
        }
    }

    fun openPickerForParsedMeal(mealUid: Int) {
        _uiState.update {
            it.copy(
                showIngredientPicker = true,
                pickingForParsedMealUid = mealUid,
            )
        }
        if (_uiState.value.foodResults.isEmpty()) loadFoods(null, null)
    }

    fun toggleSaveParsedAsTemplate(checked: Boolean) {
        _uiState.update { it.copy(saveParsedAsTemplate = checked) }
    }

    fun submitParsedMeals(onSuccess: (String) -> Unit) {
        val state = _uiState.value
        if (state.parsedMeals.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            runCatching {
                for (meal in state.parsedMeals) {
                    val targetSlot = meal.mealType
                    if (meal.isComposite) {
                        val submissions = meal.ingredients.map { ing ->
                            IngredientSubmission(
                                foodItemId = ing.foodItemId,
                                name = ing.name,
                                iconKey = ing.iconKey,
                                quantity = ing.quantity,
                                unit = ing.unit,
                                grams = ing.grams,
                                nutrition = ing.nutrition,
                            )
                        }
                        val created = repository.createCompositeMeal(
                            logDate = state.logDate,
                            mealType = targetSlot,
                            name = meal.name.ifBlank { "Bileşik Yemek" },
                            ingredients = submissions,
                            iconKey = meal.iconKey,
                            quantity = meal.quantity,
                            unit = meal.unit,
                        )
                        if (state.saveParsedAsTemplate) {
                            repository.saveMealAsTemplate(created.id, created.name)
                        }
                    } else {
                        repository.createSimpleMeal(
                            logDate = state.logDate,
                            mealType = targetSlot,
                            foodItemId = meal.foodItemId,
                            quantity = meal.quantity,
                            unit = meal.unit,
                            grams = meal.quantity * meal.gramsPerUnit,
                            name = meal.name,
                            iconKey = meal.iconKey,
                            nutrition = if (meal.foodItemId == null) meal.totalNutrition else null,
                        )
                    }
                }
            }.onSuccess {
                _uiState.update { it.copy(isSubmitting = false) }
                val distinctSlots = state.parsedMeals.map { it.mealType }.distinct()
                val summaryMsg = when {
                    distinctSlots.size >= 2 ->
                        "${state.parsedMeals.size} besin ${distinctSlots.size} öğüne dağıtıldı (${distinctSlots.joinToString(", ") { it.labelTr }})"
                    state.parsedMeals.size == 1 ->
                        "${state.parsedMeals.first().name}, ${distinctSlots.first().labelTr} öğününe eklendi"
                    else ->
                        "${state.parsedMeals.size} besin ${distinctSlots.first().labelTr} öğününe eklendi"
                }
                onSuccess(summaryMsg)
            }.onFailure {
                _uiState.update {
                    it.copy(isSubmitting = false, errorMessage = "Kayıt eklenirken bir sorun oluştu.")
                }
            }
        }
    }

    // --- Tab 2: Manual Entry ---

    fun selectManualSubMode(mode: ManualSubMode) {
        _uiState.update { it.copy(manualSubMode = mode, showIngredientPicker = false, pickingForParsedMealUid = null) }
    }

    fun onFoodSearchQueryChange(query: String) {
        _uiState.update { it.copy(foodSearchQuery = query) }
        searchJob?.cancel()
        searchJob = viewModelScope.launch {
            delay(200)
            loadFoods(query, _uiState.value.selectedCategory)
        }
    }

    fun selectCategory(category: String?) {
        val next = if (_uiState.value.selectedCategory == category) null else category
        _uiState.update { it.copy(selectedCategory = next) }
        loadFoods(_uiState.value.foodSearchQuery, next)
    }

    private fun loadFoods(query: String?, category: String?) {
        loadFoodsJob?.cancel()
        loadFoodsJob = viewModelScope.launch {
            _uiState.update { it.copy(isSearchingFoods = true) }
            val items = runCatching { repository.searchFoods(query, category) }.getOrDefault(emptyList())
            _uiState.update { it.copy(foodResults = items, isSearchingFoods = false) }
        }
    }

    fun selectSimpleFood(food: FoodItem) {
        val defaultQty = if (food.defaultUnit == "g") "100" else "1"
        _uiState.update {
            it.copy(
                selectedSimpleFood = food,
                simpleUnit = food.defaultUnit,
                simpleQuantityInput = defaultQty,
            )
        }
    }

    fun clearSimpleFoodSelection() {
        _uiState.update { it.copy(selectedSimpleFood = null) }
    }

    fun onSimpleQuantityChange(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
        _uiState.update { it.copy(simpleQuantityInput = cleaned) }
    }

    fun onSimpleUnitChange(unit: String) {
        val currentQty = _uiState.value.simpleQuantityInput.replace(',', '.').toDoubleOrNull() ?: 1.0
        val adjustedQty = if (unit == "g" && currentQty <= 5.0) "100" else if (unit != "g" && currentQty >= 20.0) "1" else _uiState.value.simpleQuantityInput
        _uiState.update { it.copy(simpleUnit = unit, simpleQuantityInput = adjustedQty) }
    }

    fun submitSimpleFood(onSuccess: (String) -> Unit) {
        val state = _uiState.value
        val food = state.selectedSimpleFood ?: return
        val qty = state.simpleQuantityInput.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 } ?: return
        val grams = food.gramsFor(qty, state.simpleUnit)

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            runCatching {
                repository.createSimpleMeal(
                    logDate = state.logDate,
                    mealType = state.mealType,
                    foodItemId = food.id,
                    quantity = qty,
                    unit = state.simpleUnit,
                    grams = grams,
                )
            }.onSuccess {
                _uiState.update { it.copy(isSubmitting = false) }
                onSuccess("${food.nameTr}, ${state.mealType.labelTr} öğününe eklendi")
            }.onFailure {
                _uiState.update { it.copy(isSubmitting = false, errorMessage = "Besin eklenemedi.") }
            }
        }
    }

    // --- Mode B: Composite Builder ---

    fun onCompositeDishNameChange(name: String) {
        _uiState.update { it.copy(compositeDishName = name) }
    }

    fun openCompositeIngredientPicker() {
        _uiState.update { it.copy(showIngredientPicker = true, pickingForParsedMealUid = null) }
        if (_uiState.value.foodResults.isEmpty()) loadFoods(null, null)
    }

    fun closeIngredientPicker() {
        _uiState.update { it.copy(showIngredientPicker = false, pickingForParsedMealUid = null) }
    }

    fun addFoodAsIngredient(food: FoodItem, quantity: Double, unit: String) {
        val grams = food.gramsFor(quantity, unit)
        val gramsPerUnit = if (quantity > 0.0) grams / quantity else 1.0
        val newItem = EditableIngredientItem(
            uid = nextUid++,
            foodItemId = food.id,
            name = food.nameTr,
            iconKey = food.iconKey,
            quantity = quantity,
            unit = unit,
            gramsPerUnit = gramsPerUnit,
            nutritionPer100g = food.nutritionPer100g,
        )
        val targetParsedUid = _uiState.value.pickingForParsedMealUid
        if (targetParsedUid != null) {
            _uiState.update { state ->
                state.copy(
                    parsedMeals = state.parsedMeals.map { meal ->
                        if (meal.uid == targetParsedUid) {
                            meal.copy(ingredients = meal.ingredients + newItem)
                        } else {
                            meal
                        }
                    },
                    showIngredientPicker = false,
                    pickingForParsedMealUid = null,
                )
            }
        } else {
            _uiState.update { state ->
                state.copy(
                    compositeIngredients = state.compositeIngredients + newItem,
                    showIngredientPicker = false,
                )
            }
        }
    }

    fun updateCompositeIngredientQuantity(ingUid: Int, delta: Double) {
        _uiState.update { state ->
            state.copy(
                compositeIngredients = state.compositeIngredients.map { ing ->
                    if (ing.uid != ingUid) {
                        ing
                    } else {
                        val step = if (ing.unit.lowercase() in setOf("g", "gr", "ml")) 10.0 else 0.5
                        val nextQty = round((ing.quantity + delta * step).coerceAtLeast(step) * 10.0) / 10.0
                        ing.copy(quantity = nextQty)
                    }
                }
            )
        }
    }

    fun removeCompositeIngredient(ingUid: Int) {
        _uiState.update { state ->
            state.copy(compositeIngredients = state.compositeIngredients.filterNot { it.uid == ingUid })
        }
    }

    fun toggleSaveManualAsTemplate(checked: Boolean) {
        _uiState.update { it.copy(saveManualAsTemplate = checked) }
    }

    fun submitCompositeDish(onSuccess: (String) -> Unit) {
        val state = _uiState.value
        if (state.compositeDishName.isBlank() || state.compositeIngredients.isEmpty()) return

        val submissions = state.compositeIngredients.map { ing ->
            IngredientSubmission(
                foodItemId = ing.foodItemId,
                name = ing.name,
                quantity = ing.quantity,
                unit = ing.unit,
                grams = ing.grams,
            )
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            runCatching {
                val editId = state.editingMealId
                if (editId != null) {
                    repository.updateCompositeMeal(
                        mealId = editId,
                        name = state.compositeDishName.trim(),
                        mealType = state.mealType,
                        ingredients = submissions,
                    )
                    "${state.compositeDishName.trim()} güncellendi"
                } else {
                    val created = repository.createCompositeMeal(
                        logDate = state.logDate,
                        mealType = state.mealType,
                        name = state.compositeDishName.trim(),
                        ingredients = submissions,
                    )
                    if (state.saveManualAsTemplate) {
                        repository.saveMealAsTemplate(created.id, created.name)
                    }
                    "${created.name}, ${state.mealType.labelTr} öğününe eklendi"
                }
            }.onSuccess { msg ->
                _uiState.update { it.copy(isSubmitting = false) }
                onSuccess(msg)
            }.onFailure {
                _uiState.update { it.copy(isSubmitting = false, errorMessage = "Bileşik yemek kaydedilemedi.") }
            }
        }
    }

    // --- Tab 3: Saved Templates ---

    fun onTemplateSearchChange(query: String) {
        _uiState.update { it.copy(templateSearchQuery = query) }
    }

    private fun loadTemplates() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoadingTemplates = true) }
            val list = runCatching { repository.getTemplates() }.getOrDefault(emptyList())
            _uiState.update { it.copy(templates = list, isLoadingTemplates = false) }
        }
    }

    fun applyTemplate(template: SavedMealTemplate, servings: Double = 1.0, onSuccess: (String) -> Unit) {
        val state = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isSubmitting = true, errorMessage = null) }
            runCatching {
                repository.applyTemplate(
                    templateId = template.id,
                    logDate = state.logDate,
                    mealType = state.mealType,
                    servings = servings,
                )
            }.onSuccess {
                _uiState.update { it.copy(isSubmitting = false) }
                onSuccess("${template.name}, ${state.mealType.labelTr} öğününe eklendi")
            }.onFailure {
                _uiState.update { it.copy(isSubmitting = false, errorMessage = "Tarif eklenemedi.") }
            }
        }
    }

    fun deleteTemplate(templateId: Int) {
        viewModelScope.launch {
            runCatching { repository.deleteTemplate(templateId) }
                .onSuccess { loadTemplates() }
        }
    }

    class Factory(private val repository: MizanRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            AddMealViewModel(repository) as T
    }
}
