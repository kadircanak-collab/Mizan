package com.mizan.app.data.local

import android.content.Context
import android.content.SharedPreferences
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.mizan.app.BuildConfig
import com.mizan.app.data.remote.ApiClient
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.AiUsageStats
import com.mizan.app.domain.model.GoalType
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.MealIngredient
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.model.ParsedMealPreview
import com.mizan.app.domain.model.SavedMealTemplate
import com.mizan.app.domain.model.Sex
import com.mizan.app.domain.model.UserProfile
import java.io.File
import java.time.LocalDate

data class CachedAiRecipeRecord(
    val aiNoteTr: String,
    val meals: List<ParsedMealPreview>,
    val correctedTextTr: String? = null,
)

class PreferencesManager(context: Context) {

    private val appContext: Context = context.applicationContext
    private val prefs: SharedPreferences =
        appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val securePrefs: SharedPreferences =
        appContext.getSharedPreferences(SECURE_PREFS_NAME, Context.MODE_PRIVATE)
    private val gson = Gson()

    private data class StoredProfile(
        val age: Int,
        val heightCm: Double,
        val weightKg: Double,
        val sex: String,
        val activityLevel: String,
        val targetDeficitKcal: Double,
        val isOnboarded: Boolean,
    )

    private data class StoredMealEntry(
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

    private data class StoredTemplate(
        val id: Int,
        val name: String,
        val iconKey: String,
        val defaultMealType: String,
        val grams: Double,
        val nutrition: NutritionTotals,
        val ingredients: List<MealIngredient>,
        val createdAt: String? = null,
    )

    // --- Connection mode (default false = Standalone Phone Mode for Honor 400) ---

    fun isUseRemoteServer(): Boolean =
        prefs.getBoolean(KEY_USE_REMOTE_SERVER, false)

    fun setUseRemoteServer(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_USE_REMOTE_SERVER, enabled).apply()
    }

    fun getBaseUrl(): String =
        prefs.getString(KEY_BASE_URL, ApiClient.EXAMPLE_LAN_BASE_URL)
            ?: ApiClient.EXAMPLE_LAN_BASE_URL

    fun saveBaseUrl(url: String) {
        prefs.edit().putString(KEY_BASE_URL, ApiClient.normalizeBaseUrl(url)).apply()
    }

    // --- Direct On-Device Gemini AI Settings (AES-256-GCM Android Keystore encrypted) ---

    fun getAiApiKey(): String? {
        // 1. Read encrypted key from backup-excluded secure prefs
        val storedSecure = securePrefs.getString(KEY_AI_API_KEY_ENC, null)
        if (storedSecure != null) {
            if (storedSecure.isEmpty()) return null
            val decrypted = SecureKeyStore.decrypt(storedSecure)?.trim()
            if (!decrypted.isNullOrEmpty()) return decrypted
            // Fallback if stored unencrypted on a device whose Keystore was unavailable
            if (!storedSecure.startsWith("enc_v1:")) return storedSecure.trim().takeIf { it.isNotEmpty() }
            return null
        }

        // 2. Auto-migrate legacy plaintext key from mizan_prefs into encrypted storage
        if (prefs.contains(KEY_AI_API_KEY)) {
            val legacy = prefs.getString(KEY_AI_API_KEY, null)?.trim().orEmpty()
            saveAiApiKey(legacy)
            prefs.edit().remove(KEY_AI_API_KEY).apply()
            return legacy.takeIf { it.isNotEmpty() }
        }

        // 3. Only debug builds may carry a local dev fallback key; release builds are always empty
        return DEFAULT_PRECONFIGURED_GEMINI_KEY.takeIf { it.isNotBlank() }
    }

    fun saveAiApiKey(apiKey: String?) {
        val cleaned = apiKey?.trim().orEmpty()
        // Always scrub any legacy plaintext entry
        if (prefs.contains(KEY_AI_API_KEY)) {
            prefs.edit().remove(KEY_AI_API_KEY).apply()
        }
        val toStore = if (cleaned.isEmpty()) {
            ""
        } else {
            SecureKeyStore.encrypt(cleaned) ?: cleaned
        }
        securePrefs.edit().putString(KEY_AI_API_KEY_ENC, toStore).apply()
    }

    fun getAiModel(): String =
        prefs.getString(KEY_AI_MODEL, DEFAULT_GEMINI_MODEL)?.trim()?.takeIf { it.isNotEmpty() }
            ?: DEFAULT_GEMINI_MODEL

    fun saveAiModel(model: String) {
        val cleaned = model.trim()
        if (cleaned.isNotEmpty()) {
            prefs.edit().putString(KEY_AI_MODEL, cleaned).apply()
        }
    }

    fun isAiSearchGroundingEnabled(): Boolean =
        prefs.getBoolean(KEY_AI_SEARCH_GROUNDING, false)

    fun setAiSearchGroundingEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_AI_SEARCH_GROUNDING, enabled).apply()
    }

    // --- Gemini usage counters (local, since the API does not report remaining quota) ---

    private data class StoredAiUsage(
        val day: String = "",
        val dayRequests: Int = 0,
        val dayTokens: Long = 0,
        val month: String = "",
        val monthRequests: Int = 0,
        val monthTokens: Long = 0,
        val monthCostUsd: Double = 0.0,
    )

    private fun readStoredAiUsage(): StoredAiUsage {
        val raw = prefs.getString(KEY_AI_USAGE, null) ?: return StoredAiUsage()
        return runCatching { gson.fromJson(raw, StoredAiUsage::class.java) }.getOrNull() ?: StoredAiUsage()
    }

    /** Returns counters, rolling over automatically when the day or month changes. */
    @Synchronized
    fun getAiUsageStats(today: LocalDate = LocalDate.now()): AiUsageStats {
        val s = rolledOver(readStoredAiUsage(), today)
        return AiUsageStats(
            todayRequests = s.dayRequests,
            todayTokens = s.dayTokens,
            monthRequests = s.monthRequests,
            monthTokens = s.monthTokens,
            monthEstimatedCostUsd = s.monthCostUsd,
        )
    }

    @Synchronized
    fun recordAiUsage(totalTokens: Int, costUsd: Double, today: LocalDate = LocalDate.now()) {
        val s = rolledOver(readStoredAiUsage(), today)
        val updated = s.copy(
            dayRequests = s.dayRequests + 1,
            dayTokens = s.dayTokens + totalTokens,
            monthRequests = s.monthRequests + 1,
            monthTokens = s.monthTokens + totalTokens,
            monthCostUsd = s.monthCostUsd + costUsd,
        )
        prefs.edit().putString(KEY_AI_USAGE, gson.toJson(updated)).apply()
    }

    private fun rolledOver(s: StoredAiUsage, today: LocalDate): StoredAiUsage {
        val day = today.toString()
        val month = day.take(7)
        var r = s
        if (r.month != month) r = r.copy(month = month, monthRequests = 0, monthTokens = 0, monthCostUsd = 0.0)
        if (r.day != day) r = r.copy(day = day, dayRequests = 0, dayTokens = 0)
        return r
    }

    // --- Watched Gemini Import Folder & Processed Fingerprints ---

    fun getWatchedFolderUri(): String? =
        prefs.getString(KEY_WATCHED_FOLDER_URI, null)?.takeIf { it.isNotBlank() }

    fun getWatchedFolderLabel(): String? =
        prefs.getString(KEY_WATCHED_FOLDER_LABEL, null)?.takeIf { it.isNotBlank() }

    fun saveWatchedFolder(uri: String?, label: String?) {
        prefs.edit()
            .putString(KEY_WATCHED_FOLDER_URI, uri)
            .putString(KEY_WATCHED_FOLDER_LABEL, label)
            .apply()
    }

    fun getProcessedImportFingerprints(): Set<String> =
        prefs.getStringSet(KEY_PROCESSED_IMPORTS, emptySet())?.toSet() ?: emptySet()

    fun markImportFingerprintProcessed(fingerprint: String) {
        val updated = getProcessedImportFingerprints().toMutableSet()
        updated.add(fingerprint)
        // Cap history to last 200 hashes so SharedPreferences stays tiny
        val capped = if (updated.size > 200) updated.toList().takeLast(200).toSet() else updated
        prefs.edit().putStringSet(KEY_PROCESSED_IMPORTS, capped).apply()
    }

    // --- User Profile Persistence ---

    fun getSavedProfile(): UserProfile? {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return null
        return runCatching {
            val stored = gson.fromJson(raw, StoredProfile::class.java)
            val sex = Sex.fromApi(stored.sex)
            val activity = ActivityLevel.fromApi(stored.activityLevel)
            val metrics = MetabolismCalculator.calculate(
                age = stored.age,
                heightCm = stored.heightCm,
                weightKg = stored.weightKg,
                sex = sex,
                activityLevel = activity,
                targetDeficitKcal = stored.targetDeficitKcal,
            )
            UserProfile(
                id = 1,
                age = stored.age,
                heightCm = stored.heightCm,
                weightKg = stored.weightKg,
                sex = sex,
                activityLevel = activity,
                goalType = GoalType.fromDeficit(stored.targetDeficitKcal),
                isOnboarded = stored.isOnboarded,
                metrics = metrics,
            )
        }.getOrNull()
    }

    fun saveProfile(profile: UserProfile) {
        val stored = StoredProfile(
            age = profile.age,
            heightCm = profile.heightCm,
            weightKg = profile.weightKg,
            sex = profile.sex.apiValue,
            activityLevel = profile.activityLevel.apiValue,
            targetDeficitKcal = profile.metrics.targetDeficitKcal,
            isOnboarded = profile.isOnboarded,
        )
        prefs.edit().putString(KEY_PROFILE, gson.toJson(stored)).apply()
    }

    // --- Persistent On-Device Meals, Templates & AI Cache (JSON in filesDir) ---

    fun loadMeals(): List<MealEntry>? {
        val file = File(appContext.filesDir, FILE_MEALS)
        if (!file.exists()) return null
        return runCatching {
            val type = object : TypeToken<List<StoredMealEntry>>() {}.type
            val raw: List<StoredMealEntry> = gson.fromJson(file.readText(), type) ?: emptyList()
            raw.map { dto ->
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
        }.getOrNull()
    }

    fun saveMeals(meals: List<MealEntry>) {
        runCatching {
            val stored = meals.map { m ->
                StoredMealEntry(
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
            }
            writeFileSafely(FILE_MEALS, gson.toJson(stored))
        }
    }

    fun loadTemplates(): List<SavedMealTemplate>? {
        val file = File(appContext.filesDir, FILE_TEMPLATES)
        if (!file.exists()) return null
        return runCatching {
            val type = object : TypeToken<List<StoredTemplate>>() {}.type
            val raw: List<StoredTemplate> = gson.fromJson(file.readText(), type) ?: emptyList()
            raw.map { dto ->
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
        }.getOrNull()
    }

    fun saveTemplates(templates: List<SavedMealTemplate>) {
        runCatching {
            val stored = templates.map { t ->
                StoredTemplate(
                    id = t.id,
                    name = t.name,
                    iconKey = t.iconKey,
                    defaultMealType = t.defaultMealType.apiValue,
                    grams = t.grams,
                    nutrition = t.nutrition,
                    ingredients = t.ingredients,
                    createdAt = t.createdAt,
                )
            }
            writeFileSafely(FILE_TEMPLATES, gson.toJson(stored))
        }
    }

    fun loadAiRecipeCache(): MutableMap<String, CachedAiRecipeRecord> {
        val file = File(appContext.filesDir, FILE_AI_CACHE)
        if (!file.exists()) return mutableMapOf()
        return runCatching {
            val type = object : TypeToken<MutableMap<String, CachedAiRecipeRecord>>() {}.type
            gson.fromJson<MutableMap<String, CachedAiRecipeRecord>>(file.readText(), type)
                ?: mutableMapOf()
        }.getOrElse { mutableMapOf() }
    }

    fun saveAiRecipeCache(cache: Map<String, CachedAiRecipeRecord>) {
        runCatching {
            writeFileSafely(FILE_AI_CACHE, gson.toJson(cache))
        }
    }

    private fun writeFileSafely(fileName: String, content: String) {
        val target = File(appContext.filesDir, fileName)
        val tmp = File(appContext.filesDir, "$fileName.tmp")
        tmp.writeText(content)
        if (!tmp.renameTo(target)) {
            target.writeText(content)
            tmp.delete()
        }
    }

    companion object {
        private const val PREFS_NAME = "mizan_prefs"
        private const val SECURE_PREFS_NAME = "mizan_secure_prefs"
        private const val KEY_USE_REMOTE_SERVER = "use_remote_server_v1"
        private const val KEY_BASE_URL = "api_base_url"
        private const val KEY_PROFILE = "cached_profile_v1"
        private const val KEY_AI_API_KEY = "gemini_api_key_v1"
        private const val KEY_AI_API_KEY_ENC = "gemini_api_key_enc_v2"
        private const val KEY_AI_MODEL = "gemini_model_v1"
        private const val KEY_AI_SEARCH_GROUNDING = "gemini_search_grounding_v1"
        private const val KEY_AI_USAGE = "gemini_usage_v1"
        private const val KEY_WATCHED_FOLDER_URI = "watched_import_folder_uri_v1"
        private const val KEY_WATCHED_FOLDER_LABEL = "watched_import_folder_label_v1"
        private const val KEY_PROCESSED_IMPORTS = "processed_import_fingerprints_v1"

        private const val FILE_MEALS = "mizan_meals_v1.json"
        private const val FILE_TEMPLATES = "mizan_templates_v1.json"
        private const val FILE_AI_CACHE = "mizan_ai_cache_v1.json"

        const val DEFAULT_GEMINI_MODEL = "gemini-3.5-flash-lite"
        private val DEFAULT_PRECONFIGURED_GEMINI_KEY: String
            get() = BuildConfig.DEFAULT_GEMINI_API_KEY
    }
}
