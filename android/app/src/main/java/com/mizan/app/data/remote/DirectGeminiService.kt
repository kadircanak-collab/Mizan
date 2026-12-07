package com.mizan.app.data.remote

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.mizan.app.data.local.CachedAiRecipeRecord
import com.mizan.app.data.local.PreferencesManager
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.AiCallUsage
import com.mizan.app.domain.model.AiSettings
import com.mizan.app.domain.model.AiTestResult
import com.mizan.app.domain.model.GeminiModelOption
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.model.ParsedIngredientPreview
import com.mizan.app.domain.model.ParsedMealPreview
import com.mizan.app.domain.util.TurkishFormatter
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.max
import kotlin.math.round

data class DirectGeminiParseResult(
    val meals: List<ParsedMealPreview>,
    val source: String, // "gemini" | "ai_cache"
    val aiNoteTr: String,
    val usage: AiCallUsage? = null, // null for cache hits (no tokens spent)
    val correctedTextTr: String? = null,
)

/**
 * Direct on-device Gemini REST client with persistent local recipe caching.
 * Allows Mizan on physical Android phones (Honor 400) to estimate any mixed Turkish or
 * international dish over Wi-Fi / 4G / 5G without needing a PC backend server.
 */
class DirectGeminiService(
    private val prefs: PreferencesManager? = null,
) {
    private data class HttpCallOutcome(
        val code: Int,
        val body: String?,
        val isTimeout: Boolean = false,
        val errorDetail: String? = null,
    )

    private val gson = Gson()
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    private val memoryCache: MutableMap<String, CachedAiRecipeRecord> =
        prefs?.loadAiRecipeCache() ?: mutableMapOf()

    fun isConfigured(): Boolean = !prefs?.getAiApiKey().isNullOrBlank()

    fun getSettings(): AiSettings {
        val key = prefs?.getAiApiKey()
        return AiSettings(
            configured = !key.isNullOrBlank(),
            maskedApiKey = maskApiKey(key),
            model = prefs?.getAiModel() ?: PreferencesManager.DEFAULT_GEMINI_MODEL,
            enableSearchGrounding = prefs?.isAiSearchGroundingEnabled() ?: false,
            cachedRecipesCount = synchronized(memoryCache) { memoryCache.size },
            usage = prefs?.getAiUsageStats() ?: com.mizan.app.domain.model.AiUsageStats(),
        )
    }

    /**
     * Turkish, user-facing reason for the most recent failed [parseWithGemini] call
     * (rate limit, invalid key, no internet...). Null when the last call succeeded.
     */
    @Volatile
    var lastFailureTr: String? = null
        private set

    fun updateSettings(
        apiKey: String? = null,
        model: String? = null,
        enableSearchGrounding: Boolean? = null,
    ): AiSettings {
        if (apiKey != null) prefs?.saveAiApiKey(apiKey)
        if (!model.isNullOrBlank()) prefs?.saveAiModel(model)
        if (enableSearchGrounding != null) prefs?.setAiSearchGroundingEnabled(enableSearchGrounding)
        return getSettings()
    }

    fun parseWithGemini(
        userText: String,
        bypassCache: Boolean = false,
        isVoiceInput: Boolean = false,
        voiceAlternatives: List<String> = emptyList(),
        autoDistributeMeals: Boolean = false,
    ): DirectGeminiParseResult? {
        lastFailureTr = null
        val apiKey = prefs?.getAiApiKey() ?: return null
        val configuredModel = prefs.getAiModel()
        val useSearch = prefs.isAiSearchGroundingEnabled()

        val cleanedAlts = voiceAlternatives
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(5)

        val normKey = normalizeCacheKey(userText)
        val modeTag = if (autoDistributeMeals) "day" else "slot"
        val modelCacheKey = if (normKey.isNotEmpty()) "$configuredModel::$modeTag::$normKey" else ""
        if (!bypassCache && modelCacheKey.isNotEmpty()) {
            val cached = synchronized(memoryCache) { memoryCache[modelCacheKey] }
            if (cached != null && cached.meals.isNotEmpty()) {
                return DirectGeminiParseResult(
                    meals = cached.meals,
                    source = "ai_cache",
                    aiNoteTr = cached.aiNoteTr,
                    correctedTextTr = resolveMeaningfulCorrection(userText, cached.correctedTextTr),
                )
            }
        }

        val selectedOption = findModelOption(configuredModel)
        // Try the user's chosen model first. If a free-tier model is deprecated (404),
        // temporarily overloaded (503/500), timed out, or hits per-model RPM/RPD limit (429),
        // automatically fail over to healthy free models without changing the user's saved setting.
        val candidateModels = (listOf(configuredModel) + FALLBACK_MODELS).distinct()
        var responseJson: String? = null
        var usedModel = configuredModel
        var lastOutcome = HttpCallOutcome(code = -1, body = null)

        for (modelName in candidateModels) {
            usedModel = modelName
            var outcome = executeGenerateWithRetries(
                apiKey = apiKey,
                modelName = modelName,
                userText = userText,
                useSearch = useSearch,
                isVoiceInput = isVoiceInput,
                voiceAlternatives = cleanedAlts,
                autoDistributeMeals = autoDistributeMeals,
            )
            lastOutcome = outcome
            if (outcome.code == 200 && outcome.body != null) {
                responseJson = outcome.body
                break
            }
            // Retry without Google Search grounding if unsupported/rate-limited on free tier
            if (useSearch && outcome.code in setOf(400, 403, 429)) {
                outcome = executeGenerateWithRetries(
                    apiKey = apiKey,
                    modelName = modelName,
                    userText = userText,
                    useSearch = false,
                    isVoiceInput = isVoiceInput,
                    voiceAlternatives = cleanedAlts,
                    autoDistributeMeals = autoDistributeMeals,
                )
                lastOutcome = outcome
                if (outcome.code == 200 && outcome.body != null) {
                    responseJson = outcome.body
                    break
                }
            }
            if (!shouldFallbackToNextModel(outcome, findModelOption(modelName))) {
                lastFailureTr = failureMessageFor(outcome, selectedOption)
                return null
            }
        }

        val rawResponse = responseJson ?: run {
            lastFailureTr = failureMessageFor(lastOutcome, selectedOption)
            return null
        }
        val usage = extractUsage(rawResponse, usedModel)
        if (usage != null) {
            prefs.recordAiUsage(usage.totalTokens, usage.estimatedCostUsd)
        }

        val textContent = extractCandidateText(rawResponse)
        val parsedObj = extractJsonObject(textContent)
        val mealsArray = parsedObj?.getAsJsonArray("meals")
        val meals = mealsArray?.let { convertMeals(it) }.orEmpty()
        if (parsedObj == null || meals.isEmpty()) {
            lastFailureTr = "Gemini bu girişten bir yemek çıkaramadı. Daha açık yazmayı dene (örn. \"1 tabak mercimek çorbası\")."
            return null
        }

        val rawCorrected = parsedObj.get("corrected_text_tr")
            ?.takeIf { !it.isJsonNull }
            ?.asString
            ?.trim()
            ?.takeIf { it.isNotEmpty() }
        val meaningfulCorrection = resolveMeaningfulCorrection(userText, rawCorrected)

        val usedDisplayName = findModelOption(usedModel).displayName
        val baseAiNote = parsedObj.get("ai_note_tr")?.takeIf { !it.isJsonNull }?.asString?.trim()
            ?.takeIf { it.isNotEmpty() }
            ?: "$usedDisplayName tarafından standart porsiyon ve malzemelere göre tahmin edildi. Onaylamadan önce düzenleyebilirsin."
        val aiNote = if (!usedModel.equals(configuredModel, ignoreCase = true)) {
            "${selectedOption.displayName} şu an yoğun olduğu için otomatik olarak $usedDisplayName kullanıldı. $baseAiNote"
        } else {
            baseAiNote
        }

        if (modelCacheKey.isNotEmpty()) {
            synchronized(memoryCache) {
                memoryCache[modelCacheKey] = CachedAiRecipeRecord(
                    aiNoteTr = aiNote,
                    meals = meals,
                    correctedTextTr = meaningfulCorrection,
                )
                prefs.saveAiRecipeCache(memoryCache)
            }
        }

        return DirectGeminiParseResult(
            meals = meals,
            source = "gemini",
            aiNoteTr = aiNote,
            usage = usage,
            correctedTextTr = meaningfulCorrection,
        )
    }

    private fun shouldFallbackToNextModel(outcome: HttpCallOutcome, model: GeminiModelOption): Boolean {
        if (outcome.code == 404) return true
        // Never hide invalid API key, auth failure, no-internet, or paid-tier billing errors
        if (outcome.code in setOf(401, 403, -1)) return false
        val detail = outcome.errorDetail.orEmpty()
        val isPaidLimitZero = !model.isFreeTier ||
            detail.contains("limit: 0", ignoreCase = true) ||
            detail.contains("billing", ignoreCase = true)
        if (outcome.code == 429 && isPaidLimitZero) return false
        // For free-tier models, automatically fail over on overload (503/500), timeout (-2), or per-model rate limit (429)
        return model.isFreeTier && (outcome.code in setOf(503, 500, 429) || outcome.isTimeout)
    }

    private fun failureMessageFor(outcome: HttpCallOutcome, model: GeminiModelOption): String {
        val detail = outcome.errorDetail.orEmpty()
        val isPaidLimitZero = !model.isFreeTier ||
            detail.contains("limit: 0", ignoreCase = true) ||
            detail.contains("billing", ignoreCase = true)
        return when {
            outcome.isTimeout ->
                "${model.displayName} yanıtı zaman aşımına uğradı. Tekrar deneyebilir veya daha hızlı bir model (Gemini 3.5 Flash-Lite / 3.8 Flash) seçebilirsin."
            outcome.code == 401 ->
                "Gemini API anahtarı geçersiz görünüyor. Profil → Yapay Zeka bölümünden anahtarını kontrol et."
            outcome.code == 403 && !model.isFreeTier ->
                "${model.displayName} ücretli katman gerektiriyor. Ücretsiz kullanım için Gemini 3.8 Flash veya 3.5 Flash-Lite seçebilirsin."
            outcome.code == 403 ->
                "Gemini API anahtarı yetkisiz görünüyor. Profil → Yapay Zeka bölümünden anahtarını kontrol et."
            outcome.code == 429 && isPaidLimitZero ->
                "${model.displayName} ücretsiz katmanda kullanılamıyor (faturalı hesap gerekir). Ücretsiz modellerden Gemini 3.8 Flash veya 3.5 Flash-Lite seçebilirsin."
            outcome.code == 429 ->
                "${model.displayName} anlık kullanım sınırına ulaştı (429). Kısa süre sonra tekrar dene veya farklı bir ücretsiz modele geç (örn. 3.5 Flash-Lite ↔ 3.8 Flash)."
            outcome.code == 503 ->
                "${model.displayName} şu an yoğun (HTTP 503). Birkaç saniye sonra tekrar dene veya menüden başka bir model seç."
            outcome.code == -1 ->
                "İnternet bağlantısı kurulamadı. Wi-Fi veya mobil verini kontrol et."
            else ->
                "${model.displayName} şu an yanıt vermedi (HTTP ${outcome.code}). Farklı bir model seçip tekrar deneyebilirsin."
        }
    }

    /** Reads `usageMetadata` (prompt + output + thinking tokens) and estimates the cost. */
    private fun extractUsage(rawResponse: String, model: String): AiCallUsage? = runCatching {
        val meta = JsonParser.parseString(rawResponse).asJsonObject.getAsJsonObject("usageMetadata")
            ?: return null
        fun int(key: String) = meta.get(key)?.takeIf { !it.isJsonNull }?.asInt ?: 0
        val input = int("promptTokenCount")
        // Thinking tokens are billed as output tokens.
        val output = int("candidatesTokenCount") + int("thoughtsTokenCount")
        AiCallUsage(
            model = model,
            inputTokens = input,
            outputTokens = output,
            estimatedCostUsd = estimateCostUsd(model, input, output),
        )
    }.getOrNull()

    /** Tests [apiKeyOverride] (a key the user has not saved yet) or, if null, the saved key. */
    fun testConnection(apiKeyOverride: String? = null): AiTestResult {
        val apiKey = apiKeyOverride?.trim()?.takeIf { it.isNotEmpty() } ?: prefs?.getAiApiKey()
        val configuredModel = prefs?.getAiModel() ?: PreferencesManager.DEFAULT_GEMINI_MODEL
        if (apiKey.isNullOrBlank()) {
            return AiTestResult(
                ok = false,
                model = configuredModel,
                messageTr = "Gemini API anahtarı henüz girilmedi. aistudio.google.com/apikey adresinden ücretsiz anahtar alıp kaydedebilirsin.",
            )
        }

        val selectedOption = findModelOption(configuredModel)
        val candidateModels = (listOf(configuredModel) + FALLBACK_MODELS).distinct()
        var lastOutcome = HttpCallOutcome(code = -1, body = null)

        for (modelName in candidateModels) {
            val outcome = executePingWithRetries(apiKey, modelName)
            lastOutcome = outcome
            if (outcome.code == 200) {
                val displayName = findModelOption(modelName).displayName
                val msg = if (!modelName.equals(configuredModel, ignoreCase = true)) {
                    "Gemini bağlantısı başarılı! (${selectedOption.displayName} şu an yoğun; otomatik olarak $displayName yedeği kullanılacak)"
                } else {
                    "Gemini bağlantısı başarılı! ($displayName)"
                }
                return AiTestResult(
                    ok = true,
                    model = modelName,
                    messageTr = msg,
                )
            }
            val currentOption = findModelOption(modelName)
            if (!shouldFallbackToNextModel(outcome, currentOption)) {
                return AiTestResult(
                    ok = false,
                    model = modelName,
                    messageTr = failureMessageFor(outcome, currentOption),
                )
            }
        }

        return AiTestResult(
            ok = false,
            model = configuredModel,
            messageTr = failureMessageFor(lastOutcome, selectedOption),
        )
    }

    private fun executePingWithRetries(apiKey: String, modelName: String): HttpCallOutcome {
        var outcome = executePingCall(apiKey, modelName, includeThinkingConfig = true)
        if (outcome.code == 400 && outcome.errorDetail?.contains("thinking", ignoreCase = true) == true) {
            outcome = executePingCall(apiKey, modelName, includeThinkingConfig = false)
        }
        if (outcome.code == 503 || outcome.code == 500) {
            runCatching { Thread.sleep(1500) }
            outcome = executePingCall(apiKey, modelName, includeThinkingConfig = true)
        }
        return outcome
    }

    private fun executePingCall(
        apiKey: String,
        modelName: String,
        includeThinkingConfig: Boolean,
    ): HttpCallOutcome {
        val genConfig = mutableMapOf<String, Any>(
            "maxOutputTokens" to 64,
            "temperature" to 0.0,
        )
        if (includeThinkingConfig) {
            thinkingLevelForModel(modelName)?.let { level ->
                genConfig["thinkingConfig"] = mapOf("thinkingLevel" to level)
            }
        }
        val payload = gson.toJson(
            mapOf(
                "contents" to listOf(
                    mapOf("role" to "user", "parts" to listOf(mapOf("text" to "Sadece OK yaz.")))
                ),
                "generationConfig" to genConfig,
            )
        )
        return postJson(buildGenerateUrl(modelName, apiKey), payload)
    }

    private fun executeGenerateWithRetries(
        apiKey: String,
        modelName: String,
        userText: String,
        useSearch: Boolean,
        isVoiceInput: Boolean,
        voiceAlternatives: List<String>,
        autoDistributeMeals: Boolean,
    ): HttpCallOutcome {
        var outcome = executeGenerateCall(
            apiKey = apiKey,
            modelName = modelName,
            userText = userText,
            useSearch = useSearch,
            includeThinkingConfig = true,
            isVoiceInput = isVoiceInput,
            voiceAlternatives = voiceAlternatives,
            autoDistributeMeals = autoDistributeMeals,
        )
        if (outcome.code == 400 && outcome.errorDetail?.contains("thinking", ignoreCase = true) == true) {
            outcome = executeGenerateCall(
                apiKey = apiKey,
                modelName = modelName,
                userText = userText,
                useSearch = useSearch,
                includeThinkingConfig = false,
                isVoiceInput = isVoiceInput,
                voiceAlternatives = voiceAlternatives,
                autoDistributeMeals = autoDistributeMeals,
            )
        }
        // Transient server load spike (HTTP 503/500): wait briefly and retry once automatically
        if (outcome.code == 503 || outcome.code == 500) {
            runCatching { Thread.sleep(1000) }
            outcome = executeGenerateCall(
                apiKey = apiKey,
                modelName = modelName,
                userText = userText,
                useSearch = useSearch,
                includeThinkingConfig = true,
                isVoiceInput = isVoiceInput,
                voiceAlternatives = voiceAlternatives,
                autoDistributeMeals = autoDistributeMeals,
            )
        }
        return outcome
    }

    private fun executeGenerateCall(
        apiKey: String,
        modelName: String,
        userText: String,
        useSearch: Boolean,
        includeThinkingConfig: Boolean,
        isVoiceInput: Boolean,
        voiceAlternatives: List<String>,
        autoDistributeMeals: Boolean,
    ): HttpCallOutcome {
        val genConfig = mutableMapOf<String, Any>(
            "temperature" to 0.2,
            "maxOutputTokens" to 4096,
        )
        if (includeThinkingConfig) {
            thinkingLevelForModel(modelName)?.let { level ->
                genConfig["thinkingConfig"] = mapOf("thinkingLevel" to level)
            }
        }
        val promptText = buildUserPrompt(userText, isVoiceInput, voiceAlternatives, autoDistributeMeals)
        val bodyMap = mutableMapOf<String, Any>(
            "systemInstruction" to mapOf("parts" to listOf(mapOf("text" to SYSTEM_PROMPT))),
            "contents" to listOf(
                mapOf(
                    "role" to "user",
                    "parts" to listOf(mapOf("text" to promptText)),
                )
            ),
            "generationConfig" to genConfig,
        )
        if (useSearch) {
            bodyMap["tools"] = listOf(mapOf("google_search" to emptyMap<String, Any>()))
        } else {
            genConfig["responseMimeType"] = "application/json"
        }

        return postJson(buildGenerateUrl(modelName, apiKey), gson.toJson(bodyMap))
    }

    private fun postJson(url: String, jsonBody: String): HttpCallOutcome {
        return try {
            val req = Request.Builder()
                .url(url)
                .post(jsonBody.toRequestBody(jsonMediaType))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                val rawBody = resp.body?.string()
                val errDetail = if (resp.code != 200) extractApiErrorMessage(rawBody) else null
                HttpCallOutcome(code = resp.code, body = rawBody, errorDetail = errDetail)
            }
        } catch (_: SocketTimeoutException) {
            HttpCallOutcome(code = -2, body = null, isTimeout = true)
        } catch (e: Exception) {
            HttpCallOutcome(code = -1, body = null, errorDetail = e.localizedMessage)
        }
    }

    private fun extractApiErrorMessage(rawBody: String?): String? {
        if (rawBody.isNullOrBlank()) return null
        return runCatching {
            JsonParser.parseString(rawBody).asJsonObject
                .getAsJsonObject("error")
                ?.get("message")
                ?.takeIf { !it.isJsonNull }
                ?.asString
        }.getOrNull()
    }

    private fun buildGenerateUrl(modelName: String, apiKey: String): String {
        val encodedKey = URLEncoder.encode(apiKey.trim(), "UTF-8")
        return "https://generativelanguage.googleapis.com/v1beta/models/$modelName:generateContent?key=$encodedKey"
    }

    private fun extractCandidateText(rawResponse: String): String {
        return runCatching {
            val root = JsonParser.parseString(rawResponse).asJsonObject
            val candidates = root.getAsJsonArray("candidates") ?: return ""
            if (candidates.size() == 0) return ""
            val content = candidates[0].asJsonObject.getAsJsonObject("content") ?: return ""
            val parts = content.getAsJsonArray("parts") ?: return ""
            buildString {
                for (p in parts) {
                    val partObj = p.asJsonObject
                    if (partObj.get("thought")?.takeIf { !it.isJsonNull }?.asBoolean == true) continue
                    val txt = partObj.get("text")?.takeIf { !it.isJsonNull }?.asString
                    if (!txt.isNullOrBlank()) {
                        if (isNotEmpty()) append('\n')
                        append(txt)
                    }
                }
            }.trim()
        }.getOrDefault("")
    }

    private fun extractJsonObject(raw: String): JsonObject? {
        var cleaned = raw.trim()
        if (cleaned.startsWith("```")) {
            cleaned = cleaned.replace(Regex("""^```(?:json)?\s*""", RegexOption.IGNORE_CASE), "")
            cleaned = cleaned.replace(Regex("""\s*```$"""), "")
        }
        runCatching {
            val el = JsonParser.parseString(cleaned)
            if (el.isJsonObject) return el.asJsonObject
        }
        val start = cleaned.indexOf('{')
        val end = cleaned.lastIndexOf('}')
        if (start >= 0 && end > start) {
            return runCatching {
                val el = JsonParser.parseString(cleaned.substring(start, end + 1))
                if (el.isJsonObject) el.asJsonObject else null
            }.getOrNull()
        }
        return null
    }

    private fun convertMeals(array: Iterable<JsonElement>): List<ParsedMealPreview> {
        val result = mutableListOf<ParsedMealPreview>()
        for (el in array) {
            if (!el.isJsonObject) continue
            val obj = el.asJsonObject
            val name = obj.optString("name").trim()
            if (name.isEmpty()) continue

            var isComposite = obj.optBoolean("is_composite", false)
            var iconKey = sanitizeIconKey(obj.optString("icon_key"), name)
            val quantity = max(0.1, round(obj.optDouble("quantity", 1.0) * 100.0) / 100.0)
            val unit = obj.optString("unit").ifBlank { if (isComposite) "tabak" else "porsiyon" }
            var grams = max(1.0, round(obj.optDouble("grams", 200.0) * 10.0) / 10.0)

            val ingredients = mutableListOf<ParsedIngredientPreview>()
            val rawIngs = obj.get("ingredients")?.takeIf { it.isJsonArray }?.asJsonArray
            if (isComposite && rawIngs != null) {
                for (ingEl in rawIngs) {
                    if (!ingEl.isJsonObject) continue
                    val ingObj = ingEl.asJsonObject
                    val ingName = ingObj.optString("name").trim()
                    if (ingName.isEmpty()) continue
                    val ingIcon = sanitizeIconKey(ingObj.optString("icon_key"), ingName)
                    val ingQty = max(0.1, round(ingObj.optDouble("quantity", 1.0) * 100.0) / 100.0)
                    val ingUnit = ingObj.optString("unit").ifBlank { "g" }
                    val ingGrams = max(1.0, round(ingObj.optDouble("grams", ingQty) * 10.0) / 10.0)
                    val ingNutrition = parseNutrition(ingObj.get("nutrition"))
                    ingredients.add(
                        ParsedIngredientPreview(
                            foodItemId = null,
                            name = ingName,
                            iconKey = ingIcon,
                            quantity = ingQty,
                            unit = ingUnit,
                            grams = ingGrams,
                            confidence = 0.85,
                            nutrition = ingNutrition,
                        )
                    )
                }
            }

            val nutrition = if (isComposite && ingredients.isNotEmpty()) {
                grams = round(ingredients.sumOf { it.grams } * 10.0) / 10.0
                if (iconKey == "ic_food_default") {
                    iconKey = ingredients.firstOrNull { it.iconKey != "ic_food_oil" }?.iconKey ?: iconKey
                }
                MetabolismCalculator.sumNutrition(ingredients.map { it.nutrition })
            } else {
                isComposite = false
                parseNutrition(obj.get("nutrition"))
            }

            val mealType = parseMealTypeHint(obj.optString("meal_type"))

            result.add(
                ParsedMealPreview(
                    name = name,
                    isComposite = isComposite,
                    iconKey = iconKey,
                    foodItemId = null,
                    quantity = quantity,
                    unit = unit,
                    grams = grams,
                    confidence = 0.85,
                    nutrition = nutrition,
                    ingredients = ingredients,
                    mealType = mealType,
                )
            )
        }
        return result
    }

    private fun parseMealTypeHint(raw: String): MealType? {
        val norm = TurkishFormatter.normalizeTurkish(raw).trim()
        if (norm.isEmpty()) return null
        return when (norm) {
            "breakfast", "kahvalti", "sabah" -> MealType.BREAKFAST
            "lunch", "ogle", "oglen" -> MealType.LUNCH
            "dinner", "aksam" -> MealType.DINNER
            "snack", "ara", "ara ogun", "ara_ogun", "atistirmalik", "gece" -> MealType.SNACK
            else -> null
        }
    }

    private fun parseNutrition(el: JsonElement?): NutritionTotals {
        if (el == null || !el.isJsonObject) return NutritionTotals.ZERO
        val obj = el.asJsonObject
        return MetabolismCalculator.roundNutrition(
            NutritionTotals(
                calories = max(0.0, obj.optDouble("calories", 0.0)),
                proteinG = max(0.0, obj.optDouble("protein_g", 0.0)),
                carbsG = max(0.0, obj.optDouble("carbs_g", 0.0)),
                fatG = max(0.0, obj.optDouble("fat_g", 0.0)),
                fiberG = max(0.0, obj.optDouble("fiber_g", 0.0)),
                sugarG = max(0.0, obj.optDouble("sugar_g", 0.0)),
                sodiumMg = max(0.0, obj.optDouble("sodium_mg", 0.0)),
                calciumMg = max(0.0, obj.optDouble("calcium_mg", 0.0)),
                ironMg = max(0.0, obj.optDouble("iron_mg", 0.0)),
                vitaminCMg = max(0.0, obj.optDouble("vitamin_c_mg", 0.0)),
                vitaminDMcg = max(0.0, obj.optDouble("vitamin_d_mcg", 0.0)),
                vitaminB12Mcg = max(0.0, obj.optDouble("vitamin_b12_mcg", 0.0)),
            )
        )
    }

    private fun sanitizeIconKey(raw: String, name: String): String {
        if (raw in ALLOWED_ICON_KEYS) return raw
        val norm = TurkishFormatter.normalizeTurkish(name)
        return when {
            norm.contains("yumurta") || norm.contains("menemen") || norm.contains("omlet") -> "ic_food_egg"
            norm.contains("peynir") -> "ic_food_cheese"
            norm.contains("zeytin") -> "ic_food_olive"
            norm.contains("yogurt") || norm.contains("sut") || norm.contains("ayran") -> "ic_food_dairy"
            norm.contains("cay") || norm.contains("kahve") || norm.contains("su") -> "ic_food_drink"
            norm.contains("et") || norm.contains("tavuk") || norm.contains("kofte") || norm.contains("kebap") || norm.contains("balik") -> "ic_food_meat"
            norm.contains("salata") || norm.contains("sebze") || norm.contains("domates") || norm.contains("patlican") -> "ic_food_vegetable"
            norm.contains("elma") || norm.contains("muz") || norm.contains("meyve") -> "ic_food_fruit"
            norm.contains("yag") -> "ic_food_oil"
            norm.contains("ekmek") || norm.contains("pilav") || norm.contains("makarna") || norm.contains("borek") || norm.contains("pide") -> "ic_food_bread"
            else -> "ic_food_default"
        }
    }

    private fun normalizeCacheKey(text: String): String =
        TurkishFormatter.normalizeTurkish(text)
            .replace(Regex("""[^a-z0-9\s.,]+"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(250)

    private fun JsonObject.optString(key: String): String =
        get(key)?.takeIf { !it.isJsonNull }?.asString ?: ""

    private fun JsonObject.optBoolean(key: String, default: Boolean): Boolean =
        runCatching { get(key)?.takeIf { !it.isJsonNull }?.asBoolean ?: default }.getOrDefault(default)

    private fun JsonObject.optDouble(key: String, default: Double): Double =
        runCatching { get(key)?.takeIf { !it.isJsonNull }?.asDouble ?: default }.getOrDefault(default)

    companion object {
        val AVAILABLE_MODELS: List<GeminiModelOption> = listOf(
            GeminiModelOption(
                id = "gemini-3.5-flash",
                displayName = "Gemini 3.5 Flash",
                isFreeTier = true,
                tierLabelTr = "Ücretsiz",
                descriptionTr = "Önerilen • ~1 sn hızında en kararlı ve güçlü ücretsiz model",
            ),
            GeminiModelOption(
                id = "gemini-3.5-flash-lite",
                displayName = "Gemini 3.5 Flash-Lite",
                isFreeTier = true,
                tierLabelTr = "Ücretsiz",
                descriptionTr = "Hafif ve ekonomik • hızlı günlük kayıtlar için ideal",
            ),
            GeminiModelOption(
                id = "gemini-3.6-flash",
                displayName = "Gemini 3.6 Flash",
                isFreeTier = true,
                tierLabelTr = "Ücretsiz",
                descriptionTr = "Dengeli tarif ayrıştırma • yoğunlukta otomatik yedekli",
            ),
            GeminiModelOption(
                id = "gemini-3.8-flash",
                displayName = "Gemini 3.8 Flash",
                isFreeTier = true,
                tierLabelTr = "Ücretsiz",
                descriptionTr = "En gelişmiş ücretsiz model • yoğunlukta otomatik yedekli",
            ),
            GeminiModelOption(
                id = "gemini-4-hydrogen",
                displayName = "Gemini 4 Hydrogen",
                isFreeTier = false,
                tierLabelTr = "Ücretli",
                descriptionTr = "Üst seviye hızlı akıl yürütme (faturalı hesap)",
            ),
            GeminiModelOption(
                id = "gemini-4-neon",
                displayName = "Gemini 4 Neon",
                isFreeTier = false,
                tierLabelTr = "Ücretli",
                descriptionTr = "En yüksek hassasiyet ve detaylı analiz (faturalı hesap)",
            ),
        )

        fun findModelOption(modelId: String): GeminiModelOption =
            AVAILABLE_MODELS.firstOrNull { it.id == modelId }
                ?: GeminiModelOption(
                    id = modelId,
                    displayName = modelId,
                    isFreeTier = modelId.contains("flash", ignoreCase = true),
                    tierLabelTr = if (modelId.contains("flash", ignoreCase = true)) "Ücretsiz" else "Ücretli",
                    descriptionTr = "Özel Gemini modeli",
                )

        /**
         * Selects a fast thinking level for structured JSON nutrition extraction so models
         * with medium/high default thinking answer in ~1–3s instead of burning thinking tokens.
         * Note: 3.7/3.8 Flash do not support "minimal" (only "low"/"medium"/"high").
         */
        fun thinkingLevelForModel(modelId: String): String? {
            val m = modelId.lowercase()
            return when {
                m.contains("3.5-flash") || m.contains("3.6-flash") || m.contains("3.1-flash-lite") -> "minimal"
                m.contains("3.8-flash") || m.contains("3.7-flash") || m.startsWith("gemini-4") || m.startsWith("gemini-3") -> "low"
                else -> null
            }
        }

        val FALLBACK_MODELS = listOf(
            "gemini-3.5-flash",
            "gemini-3.5-flash-lite",
            "gemini-flash-lite-latest",
            "gemini-3.6-flash",
        )

        private val ALLOWED_ICON_KEYS = setOf(
            "ic_food_cheese", "ic_food_olive", "ic_food_egg", "ic_food_bread",
            "ic_food_vegetable", "ic_food_fruit", "ic_food_dairy", "ic_food_drink",
            "ic_food_meat", "ic_food_oil", "ic_food_default",
        )

        fun maskApiKey(key: String?): String? {
            val k = key?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            return if (k.length <= 8) "****" else "${k.take(4)}...${k.takeLast(4)}"
        }

        /**
         * Approximate paid-tier list prices (USD per 1M tokens). Used only for the
         * "tahmini maliyet" hint; on the free tier the real cost is $0.
         */
        fun estimateCostUsd(model: String, inputTokens: Int, outputTokens: Int): Double {
            val m = model.lowercase()
            val (inPrice, outPrice) = when {
                m.contains("lite") -> 0.30 to 2.50
                m.contains("flash") -> 0.75 to 3.75
                m.contains("hydrogen") -> 1.50 to 7.50
                else -> 3.00 to 15.00
            }
            return inputTokens / 1_000_000.0 * inPrice + outputTokens / 1_000_000.0 * outPrice
        }

        fun buildUserPrompt(
            userText: String,
            isVoiceInput: Boolean,
            voiceAlternatives: List<String>,
            autoDistributeMeals: Boolean = false,
        ): String = buildString {
            if (isVoiceInput) {
                append("Kullanıcı sesli dikte girişi (Android STT): \"$userText\"\n")
                val extras = voiceAlternatives
                    .map { it.trim() }
                    .filter { it.isNotEmpty() && !it.equals(userText.trim(), ignoreCase = true) }
                    .distinct()
                    .take(4)
                if (extras.isNotEmpty()) {
                    append("Alternatif sesli tanıma adayları: ")
                    append(extras.joinToString(" | ") { "\"$it\"" })
                    append('\n')
                }
                append(
                    "ÖNCE sesli diktede fonetik olarak yanlış yazılmış kelimeleri gerçek Türk yemek ve malzeme adlarına düzelt " +
                        "(`corrected_text_tr` alanına yaz), ARDINDAN düzeltilmiş yemeğin kalori, makro ve 8 mikro besin dökümünü " +
                        "sadece geçerli JSON olarak döndür."
                )
            } else {
                append("Kullanıcı öğün girişi (elle veya klavye mikrofonuyla dikte edilmiş olabilir): \"$userText\"\n")
                append(
                    "ÖNCE sesli dikteden kaynaklı fonetik hataları veya yazım yanlışlarını gerçek Türk mutfağı yemek/malzeme adlarına düzelt " +
                        "(`corrected_text_tr`), ARDINDAN düzeltilmiş yemeğin kalori, makro ve 8 mikro besin dökümünü sadece geçerli JSON olarak döndür."
                )
            }
            if (autoDistributeMeals) {
                append(
                    "\nTÜM GÜN MODU AKTİF: Kullanıcı gün boyunca yediklerini tek seferde yazdı. " +
                        "Her bir yemek/besin için `meal_type` alanını mutlaka \"breakfast\", \"lunch\", \"dinner\" veya \"snack\" olarak doldur " +
                        "(metindeki sabah/kahvaltı, öğle/öğlen, akşam, ara öğün/gece ipuçlarına veya Türk beslenme alışkanlıklarına göre uygun öğüne dağıt)."
                )
            }
        }

        /**
         * Returns [corrected] only when it fixes an actual word/spelling difference compared to [rawInput]
         * (ignoring mere case or whitespace changes so unchanged inputs don't trigger a correction banner).
         */
        fun resolveMeaningfulCorrection(rawInput: String, corrected: String?): String? {
            val clean = corrected?.trim()?.takeIf { it.isNotEmpty() } ?: return null
            val normRaw = TurkishFormatter.normalizeTurkish(rawInput)
                .replace(Regex("""[^a-z0-9\s]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            val normCorrected = TurkishFormatter.normalizeTurkish(clean)
                .replace(Regex("""[^a-z0-9\s]"""), " ")
                .replace(Regex("""\s+"""), " ")
                .trim()
            return if (normCorrected.isNotEmpty() && normCorrected != normRaw) clean else null
        }

        private const val SYSTEM_PROMPT = """Sen uzman bir Türk diyetisyen, beslenme veritabanı asistanı ve Türkçe sesli dikte düzelticisisin.
Kullanıcı Türkçe olarak yediği yemeği, tarifi veya öğünü sesli dikteyle (speech-to-text) ya da yazılı olarak anlatacak.

Görevin:
1. SESLİ DİKTE VE YAZIM SÜZGECİ (ÇOK ÖNEMLİ):
   - Telefon sesli tanıma servisi yemek adlarını fonetik olarak yanlış yazabilir. ÖNCE cümleyi Türk mutfağı ve beslenme bağlamında mantıklı bir süzgeçten geçir ve gerçek yemek/malzeme adına düzelt.
   - Örnek sesli dikte hataları:
     • "derya soslu tavuk" / "terya soslu tavuk" / "derya tavuk" -> "Tereyağlı soslu tavuk"
     • "derya yumurta" / "teryağı yumurta" -> "Tereyağlı yumurta"
     • "kuru fasülye" / "kuru fasulya" -> "Kuru fasulye"
     • "melemen" -> "Menemen", "şeriye" -> "Şehriye", "çacık" -> "Cacık", "yort" -> "Yoğurt"
     • "merçimek" -> "Mercimek", "bulgor" -> "Bulgur", "karnı yarık" -> "Karnıyarık"
     • Yemek bağlamıyla alakasız özel isim veya anlamsız kelimeler (örn. "derya", "ali", "kaya", "sarı" vb.) sese en yakın gerçek yemek/malzeme kelimesine (örn. "tereyağlı", "acılı", "kaşarlı", "sarımsaklı") akıllıca dönüştürülmelidir.
   - Düzeltilmiş, temiz Türkçe cümleyi JSON'daki `corrected_text_tr` alanına yaz (düzeltme gerekmediyse orijinal temiz halini yaz).
2. Düzeltilmiş yemek(ler) için gerçekçi, bilimsel (USDA / TürKomp / Türk mutfağı standart porsiyonları) kalori, makro ve 8 mikro besin değerini hesapla.
3. Ev yemeği, tencere yemeği, restoran yemeği veya birden fazla malzemeden oluşan her yemeği `is_composite: true` yap ve içindeki gerçekçi malzemeleri (`ingredients`) gramaj + birim + makro + 8 mikro besin değerleriyle tek tek dök.
   - Örnek porsiyon rehberi: 1 normal tabak tencere yemeği ~250-280g, 1 küçük tabak ~180g, 1 büyük tabak ~330g, 1 kepçe ~120g, 1 kase çorba ~220-250g.
4. Peynir, zeytin, meyve, çay gibi tek bileşenli besinler için `is_composite: false` ve `ingredients: []` döndür.
5. `meal_type` alanı: Kullanıcı öğün zamanı belirttiyse (sabah/kahvaltı -> "breakfast", öğle/öğlen -> "lunch", akşam -> "dinner", ara öğün/gece/atıştırmalık -> "snack") veya tüm gün yediklerini tek seferde yazdıysa, HER yemek nesnesine mutlaka uygun `meal_type` değerini ekle.
6. `icon_key` SADECE şu 11 değerden biri olmalıdır:
   ic_food_cheese, ic_food_olive, ic_food_egg, ic_food_bread, ic_food_vegetable, ic_food_fruit, ic_food_dairy, ic_food_drink, ic_food_meat, ic_food_oil, ic_food_default.
7. YANITIN YALNIZCA GEÇERLİ JSON OLMALIDIR (markdown açıklaması veya ekstra metin ekleme).

JSON şeması:
{
  "corrected_text_tr": "Etli kuru fasulye (1 tabak)",
  "ai_note_tr": "Kısa Türkçe açıklama (örn: Standart 1 tabak ev yapımı tarife göre tahmin edildi.)",
  "meals": [
    {
      "name": "Etli Kuru Fasulye",
      "meal_type": "lunch",
      "is_composite": true,
      "icon_key": "ic_food_meat",
      "quantity": 1.0,
      "unit": "tabak",
      "grams": 275.0,
      "nutrition": {
        "calories": 395.0, "protein_g": 31.2, "carbs_g": 41.8, "fat_g": 11.4,
        "fiber_g": 10.6, "sugar_g": 3.8, "sodium_mg": 380.0, "calcium_mg": 155.0,
        "iron_mg": 7.65, "vitamin_c_mg": 5.5, "vitamin_d_mcg": 0.06, "vitamin_b12_mcg": 1.44
      },
      "ingredients": [
        {
          "name": "Kuru Fasulye (Haşlanmış)",
          "icon_key": "ic_food_bread",
          "quantity": 150.0,
          "unit": "g",
          "grams": 150.0,
          "nutrition": {
            "calories": 208.5, "protein_g": 14.6, "carbs_g": 37.7, "fat_g": 0.8,
            "fiber_g": 9.5, "sugar_g": 0.6, "sodium_mg": 3.0, "calcium_mg": 135.0,
            "iron_mg": 5.55, "vitamin_c_mg": 0.0, "vitamin_d_mcg": 0.0, "vitamin_b12_mcg": 0.0
          }
        }
      ]
    }
  ]
}"""
    }
}
