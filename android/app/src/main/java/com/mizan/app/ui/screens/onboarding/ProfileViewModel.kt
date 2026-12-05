package com.mizan.app.ui.screens.onboarding

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.mizan.app.data.repository.MizanRepository
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.AiUsageStats
import com.mizan.app.domain.model.ConnectionMode
import com.mizan.app.domain.model.MetabolismMetrics
import com.mizan.app.domain.model.Sex
import com.mizan.app.ui.components.GeminiKeySetupStatus
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ProfileUiState(
    val sex: Sex = Sex.MALE,
    val ageInput: String = "28",
    val heightInput: String = "175",
    val weightInput: String = "78",
    val activityLevel: ActivityLevel = ActivityLevel.MODERATE,
    val targetDeficitKcal: Double = 500.0,
    val deficitInput: String = "500",
    val ageError: String? = null,
    val heightError: String? = null,
    val weightError: String? = null,
    val previewMetrics: MetabolismMetrics? = MetabolismCalculator.calculate(
        age = 28,
        heightCm = 175.0,
        weightKg = 78.0,
        sex = Sex.MALE,
        activityLevel = ActivityLevel.MODERATE,
        targetDeficitKcal = 500.0,
    ),
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val errorMessage: String? = null,
    val baseUrlInput: String = "",
    val useRemoteServer: Boolean = false,
    val serverTestStatus: String? = null,
    val isTestingServer: Boolean = false,
    // Gemini AI settings
    val aiConfigured: Boolean = false,
    val aiMaskedKey: String? = null,
    val aiModel: String = "gemini-3.5-flash-lite",
    val aiSearchGrounding: Boolean = false,
    val aiCachedRecipesCount: Int = 0,
    val aiUsage: AiUsageStats = AiUsageStats(),
    val aiStatusMessage: String? = null,
    val isTestingAi: Boolean = false,
    val showGeminiSetupDialog: Boolean = false,
    val geminiSetupStatus: GeminiKeySetupStatus = GeminiKeySetupStatus(),
) {
    val isFormValid: Boolean
        get() = ageError == null && heightError == null && weightError == null && previewMetrics != null
}

class ProfileViewModel(
    private val repository: MizanRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(
        ProfileUiState(
            baseUrlInput = repository.baseUrl.value,
            useRemoteServer = repository.useRemoteServer.value,
        ),
    )
    val uiState: StateFlow<ProfileUiState> = _uiState.asStateFlow()

    val connectionMode: StateFlow<ConnectionMode> = repository.connectionMode

    init {
        loadProfile()
        loadAiSettings()
    }

    fun refreshAiSettings() {
        loadAiSettings()
    }

    private fun loadAiSettings() {
        viewModelScope.launch {
            runCatching { repository.getAiSettings() }.onSuccess { ai ->
                _uiState.update {
                    it.copy(
                        aiConfigured = ai.configured,
                        aiMaskedKey = ai.maskedApiKey,
                        aiModel = ai.model,
                        aiSearchGrounding = ai.enableSearchGrounding,
                        aiCachedRecipesCount = ai.cachedRecipesCount,
                        aiUsage = ai.usage,
                    )
                }
            }
        }
    }

    private fun loadProfile() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            runCatching { repository.getProfile() }
                .onSuccess { profile ->
                    val deficit = profile.metrics.targetDeficitKcal.coerceIn(0.0, 1000.0)
                    _uiState.update {
                        it.copy(
                            sex = profile.sex,
                            ageInput = profile.age.toString(),
                            heightInput = trimTrailingZero(profile.heightCm),
                            weightInput = trimTrailingZero(profile.weightKg),
                            activityLevel = profile.activityLevel,
                            targetDeficitKcal = deficit,
                            deficitInput = deficit.toInt().toString(),
                            isLoading = false,
                            baseUrlInput = repository.baseUrl.value,
                        )
                    }
                    recomputePreview()
                }
                .onFailure {
                    _uiState.update { it.copy(isLoading = false) }
                    recomputePreview()
                }
        }
    }

    fun onSexChange(sex: Sex) {
        _uiState.update { it.copy(sex = sex) }
        recomputePreview()
    }

    fun onAgeChange(raw: String) {
        val cleaned = raw.filter { it.isDigit() }.take(3)
        _uiState.update { it.copy(ageInput = cleaned) }
        recomputePreview()
    }

    fun onHeightChange(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
        _uiState.update { it.copy(heightInput = cleaned) }
        recomputePreview()
    }

    fun onWeightChange(raw: String) {
        val cleaned = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(6)
        _uiState.update { it.copy(weightInput = cleaned) }
        recomputePreview()
    }

    fun onActivityLevelChange(level: ActivityLevel) {
        _uiState.update { it.copy(activityLevel = level) }
        recomputePreview()
    }

    fun onDeficitChange(deficit: Double) {
        val clamped = deficit.coerceIn(0.0, 1000.0)
        _uiState.update {
            it.copy(
                targetDeficitKcal = clamped,
                deficitInput = clamped.toInt().toString(),
            )
        }
        recomputePreview()
    }

    fun onDeficitInputChange(raw: String) {
        val cleaned = raw.filter { it.isDigit() }.take(4)
        val parsed = cleaned.toDoubleOrNull()?.coerceIn(0.0, 1000.0) ?: 0.0
        _uiState.update {
            it.copy(
                deficitInput = cleaned,
                targetDeficitKcal = parsed,
            )
        }
        recomputePreview()
    }

    fun onUseRemoteServerChange(enabled: Boolean) {
        repository.setUseRemoteServer(enabled)
        _uiState.update {
            it.copy(
                useRemoteServer = enabled,
                serverTestStatus = if (!enabled) {
                    "Bağımsız telefon modu aktif. Veriler cihazında saklanır."
                } else {
                    null
                },
            )
        }
    }

    fun onBaseUrlChange(url: String) {
        _uiState.update { it.copy(baseUrlInput = url, serverTestStatus = null) }
    }

    fun saveAndTestBaseUrl() {
        val normalized = repository.updateBaseUrl(_uiState.value.baseUrlInput)
        _uiState.update {
            it.copy(
                baseUrlInput = normalized,
                isTestingServer = true,
                serverTestStatus = null,
            )
        }
        viewModelScope.launch {
            val result = repository.testServerHealth()
            _uiState.update {
                it.copy(
                    isTestingServer = false,
                    serverTestStatus = result.fold(
                        onSuccess = { msg -> msg },
                        onFailure = { "Sunucuya ulaşılamadı. Bağımsız telefon modunda devam edebilirsin." },
                    ),
                )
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
                it.copy(
                    geminiSetupStatus = GeminiKeySetupStatus(isVerifying = true),
                    aiStatusMessage = null,
                )
            }
            val result = repository.saveAndVerifyGeminiKey(apiKey)
            if (result.ok) {
                loadAiSettings()
                _uiState.update {
                    it.copy(
                        geminiSetupStatus = GeminiKeySetupStatus(
                            isVerifying = false,
                            message = result.messageTr,
                            success = true,
                        ),
                        aiStatusMessage = "Gemini bağlandı! (${result.model})",
                    )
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

    fun removeGeminiKey() {
        viewModelScope.launch {
            val updated = repository.removeGeminiKey()
            _uiState.update {
                it.copy(
                    aiConfigured = updated.configured,
                    aiMaskedKey = updated.maskedApiKey,
                    aiCachedRecipesCount = updated.cachedRecipesCount,
                    aiUsage = updated.usage,
                    aiStatusMessage = "Gemini API anahtarı kaldırıldı. Mizan yerleşik kataloğu kullanmaya devam eder.",
                )
            }
        }
    }

    fun onAiModelChange(modelId: String) {
        _uiState.update { it.copy(aiModel = modelId, aiStatusMessage = null) }
        viewModelScope.launch {
            repository.updateAiSettings(model = modelId)
        }
    }

    fun onAiSearchGroundingChange(enabled: Boolean) {
        _uiState.update { it.copy(aiSearchGrounding = enabled, aiStatusMessage = null) }
        viewModelScope.launch {
            repository.updateAiSettings(enableSearchGrounding = enabled)
        }
    }

    fun testAiSettings() {
        viewModelScope.launch {
            _uiState.update { it.copy(isTestingAi = true, aiStatusMessage = null) }
            val res = repository.testAiSettings()
            _uiState.update { cur ->
                res.fold(
                    onSuccess = { test ->
                        cur.copy(isTestingAi = false, aiStatusMessage = test.messageTr)
                    },
                    onFailure = {
                        cur.copy(isTestingAi = false, aiStatusMessage = "Gemini bağlantısı test edilemedi. İnternet bağlantını kontrol et.")
                    },
                )
            }
        }
    }

    suspend fun exportBackupJson(): String = repository.exportBackupJson()

    suspend fun restoreBackupJson(rawJson: String): Result<String> {
        val result = repository.importBackupJson(rawJson)
        if (result.isSuccess) {
            loadProfile()
            loadAiSettings()
        }
        return result
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun saveProfile(onSuccess: () -> Unit) {
        val s = _uiState.value
        val age = s.ageInput.toIntOrNull()
        val height = s.heightInput.replace(',', '.').toDoubleOrNull()
        val weight = s.weightInput.replace(',', '.').toDoubleOrNull()

        if (!s.isFormValid || age == null || height == null || weight == null) {
            recomputePreview()
            return
        }

        viewModelScope.launch {
            _uiState.update { it.copy(isSaving = true, errorMessage = null) }
            runCatching {
                repository.updateProfile(
                    age = age,
                    heightCm = height,
                    weightKg = weight,
                    sex = s.sex,
                    activityLevel = s.activityLevel,
                    targetDeficitKcal = s.targetDeficitKcal,
                )
            }.onSuccess {
                _uiState.update { it.copy(isSaving = false) }
                onSuccess()
            }.onFailure {
                _uiState.update {
                    it.copy(
                        isSaving = false,
                        errorMessage = "Profil kaydedilemedi. Lütfen tekrar dene.",
                    )
                }
            }
        }
    }

    private fun recomputePreview() {
        val s = _uiState.value
        val age = s.ageInput.toIntOrNull()
        val height = s.heightInput.replace(',', '.').toDoubleOrNull()
        val weight = s.weightInput.replace(',', '.').toDoubleOrNull()

        val ageErr = when {
            age == null || age !in 15..99 -> "Geçerli bir yaş girin (15–99)"
            else -> null
        }
        val heightErr = when {
            height == null || height !in 120.0..230.0 -> "Geçerli bir boy girin (120–230 cm)"
            else -> null
        }
        val weightErr = when {
            weight == null || weight !in 35.0..250.0 -> "Geçerli bir kilo girin (35–250 kg)"
            else -> null
        }

        val preview = if (ageErr == null && heightErr == null && weightErr == null && age != null && height != null && weight != null) {
            repository.previewProfileLocal(
                age = age,
                heightCm = height,
                weightKg = weight,
                sex = s.sex,
                activityLevel = s.activityLevel,
                targetDeficitKcal = s.targetDeficitKcal,
            )
        } else {
            null
        }

        _uiState.update {
            it.copy(
                ageError = ageErr,
                heightError = heightErr,
                weightError = weightErr,
                previewMetrics = preview,
            )
        }
    }

    private fun trimTrailingZero(value: Double): String {
        val i = value.toInt()
        return if (value == i.toDouble()) i.toString() else value.toString()
    }

    class Factory(private val repository: MizanRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            ProfileViewModel(repository) as T
    }
}
