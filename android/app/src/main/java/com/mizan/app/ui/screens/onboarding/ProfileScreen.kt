package com.mizan.app.ui.screens.onboarding

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.app.BuildConfig
import com.mizan.app.data.local.ImportCoordinator
import com.mizan.app.data.local.MizanJsonImporter
import com.mizan.app.data.remote.ApiClient
import com.mizan.app.data.remote.AppUpdateChecker
import com.mizan.app.data.remote.UpdateUiState
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.ActivityLevel
import com.mizan.app.domain.model.AiUsageStats
import com.mizan.app.domain.model.MetabolismMetrics
import com.mizan.app.domain.model.Sex
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.components.GeminiKeySetupDialog
import com.mizan.app.ui.components.GeminiLinks
import com.mizan.app.ui.components.GeminiModelSelectorRow
import com.mizan.app.ui.components.formatTokens
import com.mizan.app.ui.components.formatUsd
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MizanShapeTokens
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfileScreen(
    viewModel: ProfileViewModel,
    importCoordinator: ImportCoordinator,
    appUpdateChecker: AppUpdateChecker,
    isOnboarding: Boolean,
    onCompleted: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val updateUiState by appUpdateChecker.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val haptics = LocalHapticFeedback.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var backupStatusMsg by remember { mutableStateOf<String?>(null) }

    val exportBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = runCatching {
                    val json = viewModel.exportBackupJson()
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Dosya yazılamadı")
                    }
                }.isSuccess
                backupStatusMsg = if (ok) {
                    "Yedek dosyası kaydedildi! Yeni kurulumda bu dosyadan verilerini geri yükleyebilirsin."
                } else {
                    "Yedek dosyası kaydedilemedi."
                }
            }
        }
    }

    val restoreBackupLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val readResult = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                            ?: error("Dosya okunamadı")
                    }
                }
                backupStatusMsg = readResult.fold(
                    onSuccess = { raw ->
                        viewModel.restoreBackupJson(raw).fold(
                            onSuccess = { it },
                            onFailure = { it.message ?: "Geçersiz yedek dosyası." },
                        )
                    },
                    onFailure = { "Yedek dosyası okunamadı." },
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshAiSettings()
    }

    LaunchedEffect(state.errorMessage) {
        state.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearError()
        }
    }

    if (state.showGeminiSetupDialog) {
        GeminiKeySetupDialog(
            status = state.geminiSetupStatus,
            onVerify = viewModel::verifyAndSaveGeminiKey,
            onDismiss = viewModel::dismissGeminiSetupDialog,
        )
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (!isOnboarding) {
                TopAppBar(
                    title = {
                        Text(
                            text = "Profil ve Hedefler",
                            style = MaterialTheme.typography.headlineSmall,
                        )
                    },
                    navigationIcon = {
                        if (onBack != null) {
                            IconButton(onClick = onBack) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                    contentDescription = "Geri",
                                )
                            }
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.background,
                    ),
                )
            }
        },
        bottomBar = {
            Surface(
                color = MaterialTheme.colorScheme.background,
                modifier = Modifier.imePadding(),
            ) {
                Column(modifier = Modifier.navigationBarsPadding()) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                    Button(
                        onClick = {
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                            viewModel.saveProfile(onSuccess = onCompleted)
                        },
                        enabled = state.isFormValid && !state.isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                            .height(52.dp),
                        shape = MizanShapeTokens.Button,
                    ) {
                        if (state.isSaving) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.onPrimary,
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = if (isOnboarding) "Başla" else "Değişiklikleri Kaydet",
                            style = MaterialTheme.typography.labelLarge,
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (isOnboarding) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "Mizan'a Hoş Geldin",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Günlük kalori hedefini birlikte belirleyelim.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            item {
                LiveTargetPreviewCard(metrics = state.previewMetrics)
            }

            item {
                BiologicalSexSelector(
                    selected = state.sex,
                    onSelect = viewModel::onSexChange,
                )
            }

            item {
                BodyMetricsRow(
                    ageInput = state.ageInput,
                    heightInput = state.heightInput,
                    weightInput = state.weightInput,
                    ageError = state.ageError,
                    heightError = state.heightError,
                    weightError = state.weightError,
                    onAgeChange = viewModel::onAgeChange,
                    onHeightChange = viewModel::onHeightChange,
                    onWeightChange = viewModel::onWeightChange,
                )
            }

            item {
                ActivityLevelSelector(
                    selected = state.activityLevel,
                    onSelect = viewModel::onActivityLevelChange,
                )
            }

            item {
                CalorieDeficitSelector(
                    targetDeficitKcal = state.targetDeficitKcal,
                    deficitInput = state.deficitInput,
                    effectiveDeficitKcal = state.previewMetrics?.effectiveDeficitKcal ?: state.targetDeficitKcal,
                    onDeficitChange = {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        viewModel.onDeficitChange(it)
                    },
                    onDeficitInputChange = viewModel::onDeficitInputChange,
                )
            }

            item {
                GeminiAiSettingsCard(
                    configured = state.aiConfigured,
                    maskedKey = state.aiMaskedKey,
                    modelName = state.aiModel,
                    searchGrounding = state.aiSearchGrounding,
                    cachedRecipesCount = state.aiCachedRecipesCount,
                    usage = state.aiUsage,
                    isTesting = state.isTestingAi,
                    statusMessage = state.aiStatusMessage,
                    onOpenSetup = viewModel::openGeminiSetupDialog,
                    onModelChange = viewModel::onAiModelChange,
                    onSearchGroundingChange = viewModel::onAiSearchGroundingChange,
                    onTest = viewModel::testAiSettings,
                    onRemoveKey = viewModel::removeGeminiKey,
                )
            }

            item {
                DataBackupRestoreCard(
                    statusMessage = backupStatusMsg,
                    onExportBackup = {
                        exportBackupLauncher.launch("mizan-yedek-${LocalDate.now()}.json")
                    },
                    onRestoreBackup = {
                        restoreBackupLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                )
            }

            if (BuildConfig.DEBUG || state.useRemoteServer) {
                item {
                    ServerConnectionSettingsCard(
                        useRemoteServer = state.useRemoteServer,
                        baseUrlInput = state.baseUrlInput,
                        isTesting = state.isTestingServer,
                        testStatus = state.serverTestStatus,
                        onUseRemoteServerChange = viewModel::onUseRemoteServerChange,
                        onBaseUrlChange = viewModel::onBaseUrlChange,
                        onTestAndSave = viewModel::saveAndTestBaseUrl,
                    )
                }
            }

            item {
                AppUpdateSettingsCard(
                    currentVersion = appUpdateChecker.currentVersionName,
                    updateState = updateUiState,
                    onCheckUpdates = {
                        scope.launch {
                            appUpdateChecker.checkForUpdates(silent = false)
                        }
                    },
                )
            }

            item {
                HealthAndAiDisclaimerCard()
            }

            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun LiveTargetPreviewCard(
    metrics: MetabolismMetrics?,
) {
    val mizanColors = LocalMizanColors.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.HeroCard,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (mizanColors.isDark) 0.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "GÜNLÜK HEDEF KALORİ",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = if (metrics != null) {
                        "${TurkishFormatter.formatKcal(metrics.dailyCalorieTarget)} kcal"
                    } else {
                        "— kcal"
                    },
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            // 3-column BMR / TDEE / Deficit strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MizanShapeTokens.Input,
                color = mizanColors.nestedSurface,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    MetricStatItem(
                        label = "BMR (Bazal)",
                        value = metrics?.let { "${TurkishFormatter.formatKcal(it.bmr)} kcal" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    MetricStatItem(
                        label = "Günlük (TDEE)",
                        value = metrics?.let { "${TurkishFormatter.formatKcal(it.tdee)} kcal" } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                    MetricStatItem(
                        label = "Seçilen Açık",
                        value = metrics?.let {
                            val d = it.effectiveDeficitKcal.roundToInt()
                            if (d > 0) "-${TurkishFormatter.formatInt(d)} kcal" else "0 kcal"
                        } ?: "—",
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            if (metrics != null) {
                Text(
                    text = "Önerilen dağılım: Protein ${metrics.macroTargets.proteinG.roundToInt()}g • " +
                        "Karb ${metrics.macroTargets.carbsG.roundToInt()}g • " +
                        "Yağ ${metrics.macroTargets.fatG.roundToInt()}g",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Conditional safety warning banner
            AnimatedVisibility(visible = metrics?.safetyWarning == true) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = mizanColors.nearTarget.badgeBg,
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.WarningAmber,
                            contentDescription = null,
                            tint = mizanColors.nearTarget.badgeText,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = metrics?.safetyWarningMessageTr
                                ?: "Sağlıklı minimum alımın altındasın; daha dengeli bir açık seçmeni öneririz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = mizanColors.nearTarget.badgeText,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MetricStatItem(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun BiologicalSexSelector(
    selected: Sex,
    onSelect: (Sex) -> Unit,
) {
    val mizanColors = LocalMizanColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Biyolojik Cinsiyet",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Sex.entries.forEach { sex ->
                val isSelected = sex == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .clip(MizanShapeTokens.Input)
                        .clickable { onSelect(sex) },
                    shape = MizanShapeTokens.Input,
                    color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else mizanColors.cardSurface,
                    border = BorderStroke(
                        width = if (isSelected) 1.5.dp else 1.dp,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    ),
                ) {
                    Row(
                        modifier = Modifier.fillMaxSize(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center,
                    ) {
                        Text(
                            text = sex.labelTr,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BodyMetricsRow(
    ageInput: String,
    heightInput: String,
    weightInput: String,
    ageError: String?,
    heightError: String?,
    weightError: String?,
    onAgeChange: (String) -> Unit,
    onHeightChange: (String) -> Unit,
    onWeightChange: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Temel Ölçüler",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = ageInput,
                onValueChange = onAgeChange,
                label = { Text("Yaş") },
                suffix = { Text("yıl", style = MaterialTheme.typography.labelSmall) },
                isError = ageError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MizanShapeTokens.Input,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = heightInput,
                onValueChange = onHeightChange,
                label = { Text("Boy") },
                suffix = { Text("cm", style = MaterialTheme.typography.labelSmall) },
                isError = heightError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MizanShapeTokens.Input,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = weightInput,
                onValueChange = onWeightChange,
                label = { Text("Kilo") },
                suffix = { Text("kg", style = MaterialTheme.typography.labelSmall) },
                isError = weightError != null,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MizanShapeTokens.Input,
                modifier = Modifier.weight(1f),
            )
        }
        val firstError = ageError ?: heightError ?: weightError
        if (firstError != null) {
            Text(
                text = firstError,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
            )
        }
    }
}

@Composable
private fun ActivityLevelSelector(
    selected: ActivityLevel,
    onSelect: (ActivityLevel) -> Unit,
) {
    val mizanColors = LocalMizanColors.current

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = "Günlük Aktivite Seviyesi",
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
        )
        ActivityLevel.entries.forEach { level ->
            val isSelected = level == selected
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MizanShapeTokens.Input)
                    .clickable { onSelect(level) },
                shape = MizanShapeTokens.Input,
                color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f) else mizanColors.cardSurface,
                border = BorderStroke(
                    width = if (isSelected) 1.5.dp else 1.dp,
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                ),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = level.labelTr,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${level.multiplier}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = level.descriptionTr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    RadioButton(
                        selected = isSelected,
                        onClick = { onSelect(level) },
                    )
                }
            }
        }
    }
}

@Composable
private fun CalorieDeficitSelector(
    targetDeficitKcal: Double,
    deficitInput: String,
    effectiveDeficitKcal: Double,
    onDeficitChange: (Double) -> Unit,
    onDeficitInputChange: (String) -> Unit,
) {
    val presets = listOf(
        0.0 to "Koruma (0)",
        300.0 to "-300",
        500.0 to "-500",
        700.0 to "-700",
    )
    val weeklyChangeKg = MetabolismCalculator.estimatedWeeklyWeightChangeKg(effectiveDeficitKcal)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Hedef Kalori Açığı",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = MizanShapeTokens.Chip,
            ) {
                Text(
                    text = if (targetDeficitKcal > 0) "-${targetDeficitKcal.roundToInt()} kcal/gün" else "Koruma",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            presets.forEach { (value, label) ->
                FilterChip(
                    selected = targetDeficitKcal.roundToInt() == value.roundToInt(),
                    onClick = { onDeficitChange(value) },
                    label = {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                        )
                    },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Slider(
                value = targetDeficitKcal.toFloat().coerceIn(0f, 1000f),
                onValueChange = { raw ->
                    val snapped = ((raw / 50f).roundToInt() * 50).toDouble()
                    onDeficitChange(snapped)
                },
                valueRange = 0f..1000f,
                steps = 19,
                modifier = Modifier.weight(1f),
            )
            OutlinedTextField(
                value = deficitInput,
                onValueChange = onDeficitInputChange,
                singleLine = true,
                suffix = { Text("kcal", style = MaterialTheme.typography.labelSmall) },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = MizanShapeTokens.Input,
                modifier = Modifier.width(104.dp),
            )
        }

        Text(
            text = if (weeklyChangeKg > 0.0) {
                "Tahmini haftalık değişim: ~${TurkishFormatter.formatDecimal(weeklyChangeKg, 2)} kg / hafta"
            } else {
                "Mevcut kilonu korumaya yönelik dengeli hedef"
            },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun GeminiImportFolderCard(
    watchedFolderLabel: String?,
    statusMessage: String?,
    onPickFolder: () -> Unit,
    onScanNow: () -> Unit,
    onPickFile: () -> Unit,
    onCopyGemPrompt: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val mizanColors = LocalMizanColors.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderOpen,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Gemini Uygulamasından İçe Aktar",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (!watchedFolderLabel.isNullOrBlank()) {
                            "İzlenen klasör: $watchedFolderLabel • Paylaş & Pano aktif"
                        } else {
                            "Klasör seç, Paylaş → Mizan yap veya Kopyala"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (!watchedFolderLabel.isNullOrBlank()) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Text(
                        text = "Gemini uygulamasına gün boyu yediklerini söyle, sonunda \"Mizan çıktısı ver\" de. Çıktıyı izlenen klasöre kaydet, \"Paylaş → Mizan\" yap ya da Kopyalayıp Mizan'ı aç; önizleme onay ekranı otomatik açılır.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = onPickFolder,
                            shape = MizanShapeTokens.Input,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = if (watchedFolderLabel != null) "Klasörü Değiştir" else "Klasör Seç",
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                        OutlinedButton(
                            onClick = onScanNow,
                            enabled = watchedFolderLabel != null,
                            shape = MizanShapeTokens.Input,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Şimdi Tara", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedButton(
                            onClick = onPickFile,
                            shape = MizanShapeTokens.Input,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text("Dosya Seç (.json)", style = MaterialTheme.typography.labelSmall)
                        }
                        OutlinedButton(
                            onClick = onCopyGemPrompt,
                            shape = MizanShapeTokens.Input,
                            modifier = Modifier.weight(1.2f),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Gem Talimatı", style = MaterialTheme.typography.labelSmall)
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GeminiAiSettingsCard(
    configured: Boolean,
    maskedKey: String?,
    modelName: String,
    searchGrounding: Boolean,
    cachedRecipesCount: Int,
    usage: AiUsageStats,
    isTesting: Boolean,
    statusMessage: String?,
    onOpenSetup: () -> Unit,
    onModelChange: (String) -> Unit,
    onSearchGroundingChange: (Boolean) -> Unit,
    onTest: () -> Unit,
    onRemoveKey: () -> Unit,
) {
    var expanded by remember(configured) { mutableStateOf(!configured) }
    val mizanColors = LocalMizanColors.current
    val uriHandler = LocalUriHandler.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Yapay Zeka (Gemini)",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (configured) {
                            "Bağlı (${maskedKey.orEmpty()}) • $cachedRecipesCount tarif önbellekte"
                        } else {
                            "Katalogda olmayan yemekler için ücretsiz bağla (1 dk)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (configured) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                    if (!configured) {
                        Text(
                            text = "Sesli veya yazılı eklediğin yemek önce Mizan kataloğunda aranır (ücretsiz). " +
                                "Katalogda yoksa kendi ücretsiz Google Gemini anahtarınla otomatik hesaplanır.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(
                            onClick = onOpenSetup,
                            shape = MizanShapeTokens.Button,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Key,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Adım Adım Bağla (Ücretsiz)", style = MaterialTheme.typography.labelMedium)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = { runCatching { uriHandler.openUri(GeminiLinks.CREATE_KEY) } },
                                shape = MizanShapeTokens.Input,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("AI Studio'yu Aç", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { runCatching { uriHandler.openUri(GeminiLinks.PRICING) } },
                                shape = MizanShapeTokens.Input,
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Ücret & Kota Bilgisi", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    } else {
                        // Model selector dropdown
                        GeminiModelSelectorRow(
                            selectedModelId = modelName,
                            onSelectModel = onModelChange,
                            label = "Varsayılan Model",
                        )

                        // Usage & Quota Summary Box
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(
                                        text = "Token Kullanımı ($modelName)",
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                }
                                Text(
                                    text = "Bugün: ${usage.todayRequests} istek • ${formatTokens(usage.todayTokens)} token",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Bu ay: ${usage.monthRequests} istek • ${formatTokens(usage.monthTokens)} token " +
                                        "(ücretli katmanda ≈ ${formatUsd(usage.monthEstimatedCostUsd)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Text(
                                    text = "Ücretsiz katmanda $0 ödersin; kalan günlük kotanı Google AI Studio panelinden takip edebilirsin.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    FilledTonalButton(
                                        onClick = { runCatching { uriHandler.openUri(GeminiLinks.USAGE) } },
                                        shape = MizanShapeTokens.Input,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Kalan Kotamı Gör", style = MaterialTheme.typography.labelSmall)
                                    }
                                    OutlinedButton(
                                        onClick = { runCatching { uriHandler.openUri(GeminiLinks.PRICING) } },
                                        shape = MizanShapeTokens.Input,
                                        modifier = Modifier.weight(1f),
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Fiyatlar", style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Google Arama destekli tahmin",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "Ek kota tüketebilir; kişisel kullanımda kapalı önerilir.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = searchGrounding,
                                onCheckedChange = onSearchGroundingChange,
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            OutlinedButton(
                                onClick = onTest,
                                enabled = !isTesting,
                                shape = MizanShapeTokens.Input,
                                modifier = Modifier.weight(1f),
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text("Test Et", style = MaterialTheme.typography.labelSmall)
                            }
                            FilledTonalButton(
                                onClick = onOpenSetup,
                                enabled = !isTesting,
                                shape = MizanShapeTokens.Input,
                                modifier = Modifier.weight(1f),
                            ) {
                                Text("Anahtarı Değiştir", style = MaterialTheme.typography.labelSmall)
                            }
                        }

                        TextButton(
                            onClick = onRemoveKey,
                            enabled = !isTesting,
                            modifier = Modifier.align(Alignment.End),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                                tint = MaterialTheme.colorScheme.error,
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "API Anahtarını Kaldır",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    }

                    if (!statusMessage.isNullOrBlank()) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ServerConnectionSettingsCard(
    useRemoteServer: Boolean,
    baseUrlInput: String,
    isTesting: Boolean,
    testStatus: String?,
    onUseRemoteServerChange: (Boolean) -> Unit,
    onBaseUrlChange: (String) -> Unit,
    onTestAndSave: () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val mizanColors = LocalMizanColors.current

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Dns,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Çalışma Modu ve Sunucu",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = if (useRemoteServer) {
                            "PC Sunucusu: $baseUrlInput"
                        } else {
                            "Bağımsız telefon modu • Veriler cihazda saklanır"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (useRemoteServer) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.primary,
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Uzak PC Sunucusu Kullan",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "Kapalıyken telefon tamamen bağımsız çalışır (önerilen).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Switch(
                            checked = useRemoteServer,
                            onCheckedChange = onUseRemoteServerChange,
                        )
                    }
                    if (useRemoteServer) {
                        OutlinedTextField(
                            value = baseUrlInput,
                            onValueChange = onBaseUrlChange,
                            label = { Text("Backend Adresi") },
                            placeholder = { Text(ApiClient.EXAMPLE_LAN_BASE_URL) },
                            singleLine = true,
                            shape = MizanShapeTokens.Input,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onBaseUrlChange(ApiClient.EXAMPLE_LAN_BASE_URL) },
                                shape = MizanShapeTokens.Input,
                            ) {
                                Text("Yerel Ağ", style = MaterialTheme.typography.labelSmall)
                            }
                            OutlinedButton(
                                onClick = { onBaseUrlChange(ApiClient.DEFAULT_EMULATOR_BASE_URL) },
                                shape = MizanShapeTokens.Input,
                            ) {
                                Text("Emülatör", style = MaterialTheme.typography.labelSmall)
                            }
                            Spacer(modifier = Modifier.weight(1f))
                            Button(
                                onClick = onTestAndSave,
                                enabled = !isTesting,
                                shape = MizanShapeTokens.Input,
                            ) {
                                if (isTesting) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(14.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                }
                                Text("Test Et", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                    }
                    if (!testStatus.isNullOrBlank()) {
                        Text(
                            text = testStatus,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DataBackupRestoreCard(
    statusMessage: String?,
    onExportBackup: () -> Unit,
    onRestoreBackup: () -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Backup,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Verileri Yedekle ve Geri Yükle",
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "Profilin, tüm öğün kayıtların ve tariflerin tek .json dosyasında",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onExportBackup,
                    shape = MizanShapeTokens.Input,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Yedek Al", style = MaterialTheme.typography.labelSmall)
                }
                OutlinedButton(
                    onClick = onRestoreBackup,
                    shape = MizanShapeTokens.Input,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Restore,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Geri Yükle", style = MaterialTheme.typography.labelSmall)
                }
            }
            if (!statusMessage.isNullOrBlank()) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
private fun AppUpdateSettingsCard(
    currentVersion: String,
    updateState: UpdateUiState,
    onCheckUpdates: () -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    val isChecking = updateState is UpdateUiState.Checking
    val statusText = when (updateState) {
        is UpdateUiState.Checking -> "Güncellemeler kontrol ediliyor..."
        is UpdateUiState.UpToDate -> "En güncel sürümü kullanıyorsun (v${updateState.currentVersion})"
        is UpdateUiState.Available -> "Yeni sürüm bulundu: v${updateState.release.versionName}"
        is UpdateUiState.Error -> updateState.messageTr
        UpdateUiState.Idle -> "Yeni sürüm kontrolü"
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Uygulama Güncellemesi (v$currentVersion)",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = if (updateState is UpdateUiState.Error) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                )
            }
            OutlinedButton(
                onClick = onCheckUpdates,
                enabled = !isChecking,
                shape = MizanShapeTokens.Input,
            ) {
                if (isChecking) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                    )
                } else {
                    Text("Kontrol Et", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

@Composable
private fun HealthAndAiDisclaimerCard() {
    val mizanColors = LocalMizanColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.nestedSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.Top,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "Beslenme, Yapay Zeka ve Gizlilik Bilgilendirmesi",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Mizan'daki kalori, makro ve mikro besin değerleri USDA/TürKomp referanslarına ve yapay zeka tahminlerine dayalı bilgilendirme amaçlıdır; tıbbi tanı, tedavi veya uzman diyetisyen tavsiyesi yerine geçmez.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "Beslenme verilerin yalnızca cihazında saklanır. Gemini API anahtarın Android Keystore (AES-256-GCM) ile şifrelenir ve bulut yedeğine dahil edilmez.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
