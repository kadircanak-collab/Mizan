package com.mizan.app.ui.screens.addmeal

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.FoodItem
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.SavedMealTemplate
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.components.AiUsageFooter
import com.mizan.app.ui.components.FoodIconBadge
import com.mizan.app.ui.components.GeminiKeySetupDialog
import com.mizan.app.ui.components.GeminiLinks
import com.mizan.app.ui.components.GeminiModelSelectorRow
import com.mizan.app.ui.components.MacroPill
import com.mizan.app.ui.components.MicroNutrientMiniGrid
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MizanShapeTokens

private val EXAMPLE_PROMPTS = listOf(
    "Sabah 2 yumurta ve beyaz peynir, öğlen 1 tabak kuru fasulye ve pilav, akşam mercimek çorbası, ara öğün 1 elma",
    "Etli kuru fasulyeli yemekten bir tabak yedim",
    "Sucuklu yumurta: 2 yumurta, 50g sucuk, 1 yk zeytinyağı",
    "Yarım tabak karnıyarık ve 1 kase cacık yedim",
)

private val FOOD_CATEGORIES = listOf(
    null to "Tümü",
    "dairy" to "Süt & Peynir",
    "protein" to "Et & Yumurta",
    "grain" to "Ekmek & Tahıl",
    "vegetable" to "Sebze",
    "fruit" to "Meyve",
    "fat_nut" to "Zeytin & Yağ",
    "legume" to "Bakliyat",
    "beverage" to "İçecek",
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddMealBottomSheet(
    viewModel: AddMealViewModel,
    onDismiss: () -> Unit,
    onMealSaved: (message: String) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val mizanColors = LocalMizanColors.current
    var showDiscardConfirm by remember { mutableStateOf(false) }

    fun requestClose() {
        when {
            state.showIngredientPicker -> viewModel.closeIngredientPicker()
            state.hasUnsavedWork -> showDiscardConfirm = true
            else -> onDismiss()
        }
    }

    Dialog(
        onDismissRequest = ::requestClose,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = true,
            dismissOnClickOutside = false,
            decorFitsSystemWindows = false,
        ),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = if (mizanColors.isDark) {
                MaterialTheme.colorScheme.surfaceContainer
            } else {
                MaterialTheme.colorScheme.background
            },
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .imePadding()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Full-Screen Header Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = if (state.editingMealId != null) "Yemeği Düzenle" else "Öğün Ekle",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    IconButton(onClick = ::requestClose) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Kapat",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                // 2. Meal Slot Selector Chips ("Tüm Gün" auto-distribute option in Quick NL tab)
                if (state.selectedTab == AddMealTab.QUICK_NL && state.editingMealId == null) {
                    LazyRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        item {
                            FilterChip(
                                selected = state.autoDistributeMeals,
                                onClick = viewModel::selectAutoDistributeMeals,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                },
                                label = {
                                    Text(
                                        text = "Tüm Gün",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                        items(MealType.entries) { slot ->
                            FilterChip(
                                selected = !state.autoDistributeMeals && state.mealType == slot,
                                onClick = { viewModel.selectMealType(slot) },
                                label = {
                                    Text(
                                        text = slot.labelTr,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                            )
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        MealType.entries.forEach { slot ->
                            FilterChip(
                                selected = state.mealType == slot,
                                onClick = { viewModel.selectMealType(slot) },
                                label = {
                                    Text(
                                        text = slot.labelTr,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                    )
                                },
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }

                // 3. 3-Tab Segmented Selector (hidden when editing existing composite)
                if (state.editingMealId == null) {
                    SegmentedTabRow(
                        selected = state.selectedTab,
                        onSelect = viewModel::selectTab,
                    )
                }

                // Optional inline error banner
                if (!state.errorMessage.isNullOrBlank()) {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Text(
                            text = state.errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }

                // 4. Tab Content or Inline Ingredient Picker Overlay
                if (state.showIngredientPicker) {
                    InlineIngredientPickerContent(
                        state = state,
                        onQueryChange = viewModel::onFoodSearchQueryChange,
                        onCategorySelect = viewModel::selectCategory,
                        onPickFood = { food, qty, unit -> viewModel.addFoodAsIngredient(food, qty, unit) },
                        onCancel = viewModel::closeIngredientPicker,
                        modifier = Modifier.weight(1f),
                    )
                } else {
                    when (state.selectedTab) {
                        AddMealTab.QUICK_NL -> QuickNaturalLanguageTab(
                            state = state,
                            viewModel = viewModel,
                            onMealSaved = onMealSaved,
                            modifier = Modifier.weight(1f),
                        )
                        AddMealTab.MANUAL -> ManualEntryTab(
                            state = state,
                            viewModel = viewModel,
                            onMealSaved = onMealSaved,
                            modifier = Modifier.weight(1f),
                        )
                        AddMealTab.TEMPLATES -> SavedTemplatesTab(
                            state = state,
                            viewModel = viewModel,
                            onMealSaved = onMealSaved,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }

    if (state.showGeminiSetupDialog) {
        GeminiKeySetupDialog(
            status = state.geminiSetupStatus,
            onVerify = viewModel::verifyAndSaveGeminiKey,
            onDismiss = viewModel::dismissGeminiSetupDialog,
        )
    }

    if (showDiscardConfirm) {
        AlertDialog(
            onDismissRequest = { showDiscardConfirm = false },
            title = {
                Text(
                    text = "Kapatmak istiyor musunuz?",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                )
            },
            text = {
                Text(
                    text = "Yazdıklarınız kaydedilmeden silinecektir.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDiscardConfirm = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError,
                    ),
                ) {
                    Text("Kapat")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDiscardConfirm = false }) {
                    Text("Yazmaya Devam Et")
                }
            },
        )
    }
}

@Composable
private fun SegmentedTabRow(
    selected: AddMealTab,
    onSelect: (AddMealTab) -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Input,
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            AddMealTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(tab) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Text(
                        text = tab.labelTr,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 9.dp),
                    )
                }
            }
        }
    }
}

// =========================================================================
// TAB 1: HIZLI YAZ (Natural Language / Keyboard-Mic Dictation — Catalog first, Gemini fallback)
// =========================================================================

@Composable
private fun QuickNaturalLanguageTab(
    state: AddMealUiState,
    viewModel: AddMealViewModel,
    onMealSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mizanColors = LocalMizanColors.current
    val haptics = LocalHapticFeedback.current
    val uriHandler = LocalUriHandler.current
    val totalParsedKcal = state.parsedMeals.sumOf { it.totalNutrition.calories }

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
    ) {
        item {
            OutlinedTextField(
                value = state.nlInput,
                onValueChange = viewModel::onNlInputChange,
                placeholder = {
                    Text(
                        text = if (state.autoDistributeMeals) {
                            "Tüm gün yediklerini tek seferde yaz: \"Sabah 2 yumurta ve peynir, öğlen kuru fasulye ve pilav, akşam çorba, ara öğün 1 elma\" — Mizan öğünlere otomatik dağıtır."
                        } else {
                            "Ne yedin? Elinle yaz ya da klavye mikrofonuyla söyle — öğün zamanı belirtirsen (sabah/öğlen/akşam/ara öğün) otomatik dağıtılır."
                        },
                        style = MaterialTheme.typography.bodySmall,
                    )
                },
                trailingIcon = {
                    if (state.nlInput.isNotEmpty()) {
                        IconButton(onClick = { viewModel.onNlInputChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Temizle",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                },
                minLines = 4,
                maxLines = 8,
                shape = MizanShapeTokens.Input,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        // Primary Analyze Button (user uses their own keyboard or keyboard mic freely)
        item {
            Button(
                onClick = { viewModel.analyzeNaturalLanguage() },
                enabled = state.nlInput.isNotBlank() && !state.isParsing,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = MizanShapeTokens.Button,
            ) {
                if (state.isParsing) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(16.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Analiz ediliyor...", style = MaterialTheme.typography.labelLarge)
                } else {
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Analiz Et", style = MaterialTheme.typography.labelLarge)
                }
            }
        }

        // Subtle explanation of automatic catalog -> Gemini flow + quick Gemini model picker
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (state.geminiConfigured) {
                        "Önce Mizan kataloğu taranır (ücretsiz); katalogda olmayanlar seçili Gemini modeliyle hesaplanır."
                    } else {
                        "Önce Mizan kataloğu taranır. Katalogda olmayan yemekler için ücretsiz Gemini bağlayabilirsin."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (state.geminiConfigured) {
                    GeminiModelSelectorRow(
                        selectedModelId = state.selectedAiModel,
                        onSelectModel = viewModel::selectAiModel,
                        label = "Model",
                    )
                }
            }
        }

        // Example Quick Chips
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(EXAMPLE_PROMPTS) { example ->
                    Surface(
                        modifier = Modifier
                            .clip(MizanShapeTokens.Chip)
                            .clickable { viewModel.fillExamplePrompt(example) },
                        shape = MizanShapeTokens.Chip,
                        color = MaterialTheme.colorScheme.tertiaryContainer,
                    ) {
                        Text(
                            text = example,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }

        // AI Dictation Correction Banner (e.g. "derya soslu tavuk" -> "Tereyağlı soslu tavuk")
        if (!state.correctedTextTr.isNullOrBlank()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(16.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Yazım / dikte düzeltildi",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            val rawPrefix = state.voiceRawText?.takeIf { it.isNotBlank() }?.let { "\"$it\" → " }.orEmpty()
                            Text(
                                text = "$rawPrefix${state.correctedTextTr}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }
                }
            }
        }

        // AI / Recipe Source Info Banner
        val sourceLabel = when (state.parserSource) {
            "gemini" -> "Gemini AI Tahmini"
            "ai_cache" -> "AI Tarif Önbelleği"
            "recipe_db" -> "Yerleşik Türk Tarifi"
            "hybrid" -> "Katalog + Gemini"
            "offline_deterministic", "deterministic" -> "Mizan Kataloğu"
            else -> null
        }
        if (state.aiNoteTr != null || (state.parsedMeals.isNotEmpty() && sourceLabel != null)) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        if (sourceLabel != null) {
                            Surface(
                                shape = MizanShapeTokens.Chip,
                                color = mizanColors.cardSurface,
                            ) {
                                Text(
                                    text = sourceLabel,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        if (!state.aiNoteTr.isNullOrBlank()) {
                            Text(
                                text = state.aiNoteTr,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                            )
                        }
                    }
                }
            }
        }

        // Gemini fallback error card (e.g., quota limit, invalid key, offline)
        if (!state.aiErrorTr.isNullOrBlank()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.errorContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = state.aiErrorTr,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            if (state.aiErrorTr.contains("limit", ignoreCase = true) ||
                                state.aiErrorTr.contains("kota", ignoreCase = true)
                            ) {
                                OutlinedButton(
                                    onClick = { runCatching { uriHandler.openUri(GeminiLinks.USAGE) } },
                                    shape = MizanShapeTokens.Input,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Kotayı Gör", style = MaterialTheme.typography.labelSmall)
                                }
                            } else if (state.aiErrorTr.contains("anahtar", ignoreCase = true)) {
                                OutlinedButton(
                                    onClick = viewModel::openGeminiSetupDialog,
                                    shape = MizanShapeTokens.Input,
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Key,
                                        contentDescription = null,
                                        modifier = Modifier.size(14.dp),
                                    )
                                    Spacer(Modifier.width(4.dp))
                                    Text("Anahtarı Güncelle", style = MaterialTheme.typography.labelSmall)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Unrecognized warning box (with 1-tap guided Gemini setup when not configured yet)
        if (state.unrecognizedItems.isNotEmpty() || (state.hasAttemptedParse && !state.isParsing && state.parsedMeals.isEmpty())) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.Top,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = if (!state.geminiConfigured) {
                                        "Bu yemek Mizan kataloğunda bulunamadı. Ücretsiz Gemini bağlantısıyla her yemeği otomatik hesaplatabilirsin."
                                    } else {
                                        "Bazı besinleri tam eşleştiremedik. Miktarları aşağıdan düzenleyebilir veya Manuel Ekle sekmesini kullanabilirsin."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                )
                                if (state.unrecognizedItems.isNotEmpty()) {
                                    Text(
                                        text = "Katalogda bulunmayan: ${state.unrecognizedItems.joinToString(", ")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    )
                                }
                            }
                        }
                        if (!state.geminiConfigured) {
                            Button(
                                onClick = viewModel::openGeminiSetupDialog,
                                shape = MizanShapeTokens.Input,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text("Gemini'yi Bağla (Ücretsiz, 1 dk)", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }
        }

        // Live Editable Parsed Preview Section
        items(state.parsedMeals, key = { it.uid }) { meal ->
            if (meal.isComposite) {
                ParsedCompositePreviewCard(
                    meal = meal,
                    selectedMultiplier = state.mealMultipliers[meal.uid] ?: 1.0,
                    saveAsTemplate = state.saveParsedAsTemplate,
                    onMealTypeChange = { slot -> viewModel.updateParsedMealType(meal.uid, slot) },
                    onNameChange = { viewModel.updateParsedMealName(meal.uid, it) },
                    onSelectMultiplier = { mult -> viewModel.applyParsedPortionMultiplier(meal.uid, mult) },
                    onQuantityDelta = { ingUid, delta -> viewModel.updateParsedIngredientQuantity(meal.uid, ingUid, delta) },
                    onRemoveIngredient = { ingUid -> viewModel.removeParsedIngredient(meal.uid, ingUid) },
                    onAddMissingIngredient = { viewModel.openPickerForParsedMeal(meal.uid) },
                    onToggleSaveTemplate = viewModel::toggleSaveParsedAsTemplate,
                )
            } else {
                ParsedSimplePreviewCard(
                    meal = meal,
                    onMealTypeChange = { slot -> viewModel.updateParsedMealType(meal.uid, slot) },
                    onQuantityDelta = { delta -> viewModel.updateParsedSimpleQuantity(meal.uid, delta) },
                    onRemove = { viewModel.removeParsedMeal(meal.uid) },
                )
            }
        }

        if (state.parsedMeals.isNotEmpty()) {
            val distinctSlots = state.parsedMeals.map { it.mealType }.distinct()
            val ctaLabel = if (distinctSlots.size >= 2) {
                "${distinctSlots.size} Öğüne Dağıt ve Kaydet (+${TurkishFormatter.formatKcal(totalParsedKcal)} kcal)"
            } else {
                "${distinctSlots.first().labelTr} Öğününe Ekle (+${TurkishFormatter.formatKcal(totalParsedKcal)} kcal)"
            }
            item {
                Button(
                    onClick = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        viewModel.submitParsedMeals(onSuccess = onMealSaved)
                    },
                    enabled = !state.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = MizanShapeTokens.Button,
                ) {
                    if (state.isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary,
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                    }
                    Text(
                        text = ctaLabel,
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Token & cost footer (always visible after an analysis so the user knows exact token usage)
        if (state.hasAttemptedParse && !state.isParsing && (state.parsedMeals.isNotEmpty() || state.aiUsage != null)) {
            item {
                AiUsageFooter(
                    parserSource = state.parserSource,
                    lastUsage = state.aiUsage,
                    stats = state.aiUsageStats,
                )
            }
        }
    }
}

@Composable
private fun MealSlotInlineSelector(
    selected: MealType,
    onSelect: (MealType) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        MealType.entries.forEach { slot ->
            val isSelected = slot == selected
            Surface(
                modifier = Modifier
                    .weight(1f)
                    .clip(MizanShapeTokens.Chip)
                    .clickable { onSelect(slot) },
                shape = MizanShapeTokens.Chip,
                color = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
            ) {
                Text(
                    text = slot.labelTr,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    ),
                    color = if (isSelected) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 4.dp, vertical = 4.dp),
                )
            }
        }
    }
}

@Composable
private fun ParsedCompositePreviewCard(
    meal: EditableParsedMeal,
    selectedMultiplier: Double,
    saveAsTemplate: Boolean,
    onMealTypeChange: (MealType) -> Unit,
    onNameChange: (String) -> Unit,
    onSelectMultiplier: (Double) -> Unit,
    onQuantityDelta: (Int, Double) -> Unit,
    onRemoveIngredient: (Int) -> Unit,
    onAddMissingIngredient: () -> Unit,
    onToggleSaveTemplate: (Boolean) -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    var showMicros by remember(meal.uid) { mutableStateOf(false) }
    val totals = meal.totalNutrition
    val totalGrams = meal.ingredients.sumOf { it.grams }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            MealSlotInlineSelector(
                selected = meal.mealType,
                onSelect = onMealTypeChange,
            )

            OutlinedTextField(
                value = meal.name,
                onValueChange = onNameChange,
                label = { Text("Bileşik Yemek Adı") },
                singleLine = true,
                shape = MizanShapeTokens.Input,
                modifier = Modifier.fillMaxWidth(),
            )

            // Quick Portion Multiplier (0.5x / 1x / 1.5x / 2x)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${TurkishFormatter.formatDecimal(meal.quantity, 1)} ${meal.unit} (${TurkishFormatter.formatKcal(totalGrams)} g)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    listOf(0.5, 1.0, 1.5, 2.0).forEach { mult ->
                        val active = kotlin.math.abs(selectedMultiplier - mult) < 0.01
                        Surface(
                            modifier = Modifier
                                .clip(MizanShapeTokens.Chip)
                                .clickable { onSelectMultiplier(mult) },
                            shape = MizanShapeTokens.Chip,
                            color = if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Text(
                                text = if (mult == mult.toInt().toDouble()) "${mult.toInt()}x" else "${mult}x",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (active) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    MacroPill("P", totals.proteinG, mizanColors.macroProtein)
                    MacroPill("K", totals.carbsG, mizanColors.macroCarb)
                    MacroPill("Y", totals.fatG, mizanColors.macroFat)
                }
                Text(
                    text = "${TurkishFormatter.formatKcal(totals.calories)} kcal",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            meal.ingredients.forEach { ing ->
                EditableIngredientRow(
                    ingredient = ing,
                    onDecrement = { onQuantityDelta(ing.uid, -1.0) },
                    onIncrement = { onQuantityDelta(ing.uid, 1.0) },
                    onRemove = { onRemoveIngredient(ing.uid) },
                )
            }

            TextButton(onClick = onAddMissingIngredient) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Eksik Malzeme Ekle", style = MaterialTheme.typography.labelMedium)
            }

            // Expandable 8 Micronutrients Preview
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { showMicros = !showMicros }
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "8 Mikro Besin Önizlemesi",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Icon(
                    imageVector = if (showMicros) Icons.Rounded.KeyboardArrowUp else Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            AnimatedVisibility(visible = showMicros) {
                MicroNutrientMiniGrid(
                    nutrition = totals,
                    containerColor = mizanColors.nestedSurface,
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Tariflerime kaydet",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Switch(
                    checked = saveAsTemplate,
                    onCheckedChange = onToggleSaveTemplate,
                )
            }
        }
    }
}

@Composable
private fun ParsedSimplePreviewCard(
    meal: EditableParsedMeal,
    onMealTypeChange: (MealType) -> Unit,
    onQuantityDelta: (Double) -> Unit,
    onRemove: () -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    val totals = meal.totalNutrition

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            MealSlotInlineSelector(
                selected = meal.mealType,
                onSelect = onMealTypeChange,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FoodIconBadge(iconKey = meal.iconKey, size = 38.dp, cornerRadius = 10.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = meal.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${TurkishFormatter.formatKcal(totals.calories)} kcal • P ${TurkishFormatter.formatMacroGrams(totals.proteinG)} · K ${TurkishFormatter.formatMacroGrams(totals.carbsG)} · Y ${TurkishFormatter.formatMacroGrams(totals.fatG)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { onQuantityDelta(-1.0) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Azalt", modifier = Modifier.size(18.dp))
                    }
                    Text(
                        text = TurkishFormatter.formatQuantityUnit(meal.quantity, meal.unit),
                        style = MaterialTheme.typography.labelMedium,
                    )
                    IconButton(onClick = { onQuantityDelta(1.0) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Artır", modifier = Modifier.size(18.dp))
                    }
                    IconButton(onClick = onRemove) {
                        Icon(
                            Icons.Rounded.Close,
                            contentDescription = "Kaldır",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EditableIngredientRow(
    ingredient: EditableIngredientItem,
    onDecrement: () -> Unit,
    onIncrement: () -> Unit,
    onRemove: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FoodIconBadge(iconKey = ingredient.iconKey, size = 32.dp, cornerRadius = 9.dp)
        Spacer(modifier = Modifier.width(8.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = ingredient.name,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${TurkishFormatter.formatKcal(ingredient.nutrition.calories)} kcal • ${TurkishFormatter.formatDecimal(ingredient.grams, 0)} g",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        IconButton(onClick = onDecrement) {
            Icon(Icons.Rounded.Remove, contentDescription = "Azalt", modifier = Modifier.size(18.dp))
        }
        Text(
            text = TurkishFormatter.formatQuantityUnit(ingredient.quantity, ingredient.unit),
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
        )
        IconButton(onClick = onIncrement) {
            Icon(Icons.Rounded.Add, contentDescription = "Artır", modifier = Modifier.size(18.dp))
        }
        IconButton(onClick = onRemove) {
            Icon(
                Icons.Rounded.Close,
                contentDescription = "Sil",
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

// =========================================================================
// TAB 2: MANUEL EKLE (Tekil Besin & Bileşik Yemek Oluşturucu)
// =========================================================================

@Composable
private fun ManualEntryTab(
    state: AddMealUiState,
    viewModel: AddMealViewModel,
    onMealSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mizanColors = LocalMizanColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (state.editingMealId == null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ManualSubMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.manualSubMode == mode,
                        onClick = { viewModel.selectManualSubMode(mode) },
                        label = { Text(mode.labelTr, style = MaterialTheme.typography.labelMedium) },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }

        if (state.manualSubMode == ManualSubMode.SIMPLE) {
            ManualSimpleFoodContent(
                state = state,
                viewModel = viewModel,
                onMealSaved = onMealSaved,
                modifier = Modifier.weight(1f, fill = false),
            )
        } else {
            ManualCompositeBuilderContent(
                state = state,
                viewModel = viewModel,
                onMealSaved = onMealSaved,
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

@Composable
private fun ManualSimpleFoodContent(
    state: AddMealUiState,
    viewModel: AddMealViewModel,
    onMealSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mizanColors = LocalMizanColors.current
    val selectedFood = state.selectedSimpleFood

    if (selectedFood != null) {
        val qty = state.simpleQuantityInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
        val grams = selectedFood.gramsFor(qty, state.simpleUnit)
        val previewNutrition = MetabolismCalculator.scaleNutrition(selectedFood.nutritionPer100g, grams)
        val availableUnits = remember(selectedFood.id) {
            (selectedFood.unitGramsMap.keys + listOf("g", "adet", "yemek kaşığı", "dilim", "porsiyon"))
                .distinct()
        }

        LazyColumn(
            modifier = modifier.fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(bottom = 12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    FoodIconBadge(iconKey = selectedFood.iconKey, size = 44.dp, cornerRadius = 12.dp)
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(selectedFood.nameTr, style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = "${TurkishFormatter.formatKcal(previewNutrition.calories)} kcal • ${TurkishFormatter.formatDecimal(grams, 0)} g",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                    TextButton(onClick = viewModel::clearSimpleFoodSelection) {
                        Text("Değiştir")
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = state.simpleQuantityInput,
                    onValueChange = viewModel::onSimpleQuantityChange,
                    label = { Text("Miktar") },
                    suffix = { Text(state.simpleUnit) },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = MizanShapeTokens.Input,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(availableUnits) { unit ->
                        FilterChip(
                            selected = state.simpleUnit == unit,
                            onClick = { viewModel.onSimpleUnitChange(unit) },
                            label = { Text(unit, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    MacroPill("P", previewNutrition.proteinG, mizanColors.macroProtein)
                    MacroPill("K", previewNutrition.carbsG, mizanColors.macroCarb)
                    MacroPill("Y", previewNutrition.fatG, mizanColors.macroFat)
                }
            }

            item {
                MicroNutrientMiniGrid(
                    nutrition = previewNutrition,
                    title = "8 Mikro Besin Önizlemesi",
                    containerColor = mizanColors.cardSurface,
                )
            }

            item {
                Button(
                    onClick = { viewModel.submitSimpleFood(onSuccess = onMealSaved) },
                    enabled = qty > 0.0 && !state.isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp),
                    shape = MizanShapeTokens.Button,
                ) {
                    Text(
                        text = "Günlüğe Ekle (+${TurkishFormatter.formatKcal(previewNutrition.calories)} kcal)",
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }
    } else {
        FoodSearchListContent(
            query = state.foodSearchQuery,
            selectedCategory = state.selectedCategory,
            foods = state.foodResults,
            isSearching = state.isSearchingFoods,
            onQueryChange = viewModel::onFoodSearchQueryChange,
            onCategorySelect = viewModel::selectCategory,
            onSelectFood = viewModel::selectSimpleFood,
            modifier = modifier,
        )
    }
}

@Composable
private fun ManualCompositeBuilderContent(
    state: AddMealUiState,
    viewModel: AddMealViewModel,
    onMealSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mizanColors = LocalMizanColors.current
    val totalNutrition = MetabolismCalculator.sumNutrition(state.compositeIngredients.map { it.nutrition })

    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 12.dp),
    ) {
        item {
            OutlinedTextField(
                value = state.compositeDishName,
                onValueChange = viewModel::onCompositeDishNameChange,
                label = { Text("Yemek Adı") },
                placeholder = { Text("Örn: Menemen, Tavuklu Salata") },
                singleLine = true,
                shape = MizanShapeTokens.Input,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        if (state.compositeIngredients.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MizanShapeTokens.Card,
                    color = mizanColors.cardSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Malzemeler (${state.compositeIngredients.size})",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        state.compositeIngredients.forEach { ing ->
                            EditableIngredientRow(
                                ingredient = ing,
                                onDecrement = { viewModel.updateCompositeIngredientQuantity(ing.uid, -1.0) },
                                onIncrement = { viewModel.updateCompositeIngredientQuantity(ing.uid, 1.0) },
                                onRemove = { viewModel.removeCompositeIngredient(ing.uid) },
                            )
                        }
                    }
                }
            }
        }

        item {
            OutlinedButton(
                onClick = viewModel::openCompositeIngredientPicker,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = MizanShapeTokens.Button,
            ) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("Malzeme Ara ve Ekle", style = MaterialTheme.typography.labelLarge)
            }
        }

        if (state.compositeIngredients.isNotEmpty()) {
            item {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = MizanShapeTokens.Card,
                    color = mizanColors.nestedSurface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Canlı Toplam", style = MaterialTheme.typography.titleSmall)
                            Text(
                                text = "${TurkishFormatter.formatKcal(totalNutrition.calories)} kcal",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            MacroPill("P", totalNutrition.proteinG, mizanColors.macroProtein)
                            MacroPill("K", totalNutrition.carbsG, mizanColors.macroCarb)
                            MacroPill("Y", totalNutrition.fatG, mizanColors.macroFat)
                        }
                        MicroNutrientMiniGrid(
                            nutrition = totalNutrition,
                            containerColor = mizanColors.cardSurface,
                        )
                    }
                }
            }

            if (state.editingMealId == null) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Tarif olarak kaydet",
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Switch(
                            checked = state.saveManualAsTemplate,
                            onCheckedChange = viewModel::toggleSaveManualAsTemplate,
                        )
                    }
                }
            }
        }

        item {
            Button(
                onClick = { viewModel.submitCompositeDish(onSuccess = onMealSaved) },
                enabled = state.compositeDishName.isNotBlank() && state.compositeIngredients.isNotEmpty() && !state.isSubmitting,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp),
                shape = MizanShapeTokens.Button,
            ) {
                Text(
                    text = if (state.editingMealId != null) {
                        "Değişiklikleri Kaydet"
                    } else {
                        "Günlüğe Ekle (+${TurkishFormatter.formatKcal(totalNutrition.calories)} kcal)"
                    },
                    style = MaterialTheme.typography.labelLarge,
                )
            }
        }
    }
}

@Composable
private fun InlineIngredientPickerContent(
    state: AddMealUiState,
    onQueryChange: (String) -> Unit,
    onCategorySelect: (String?) -> Unit,
    onPickFood: (FoodItem, Double, String) -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var pendingFood by remember { mutableStateOf<FoodItem?>(null) }
    var qtyInput by remember { mutableStateOf("1") }
    var unit by remember { mutableStateOf("g") }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Malzeme Seç",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            )
            TextButton(onClick = onCancel) {
                Text("Vazgeç")
            }
        }

        val chosen = pendingFood
        if (chosen != null) {
            val qty = qtyInput.replace(',', '.').toDoubleOrNull()?.coerceAtLeast(0.0) ?: 0.0
            val grams = chosen.gramsFor(qty, unit)
            val preview = MetabolismCalculator.scaleNutrition(chosen.nutritionPer100g, grams)
            val units = (chosen.unitGramsMap.keys + listOf("g", "adet", "yemek kaşığı", "dilim")).distinct()

            Row(verticalAlignment = Alignment.CenterVertically) {
                FoodIconBadge(iconKey = chosen.iconKey, size = 38.dp, cornerRadius = 10.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(chosen.nameTr, style = MaterialTheme.typography.titleSmall)
                    Text(
                        "${TurkishFormatter.formatKcal(preview.calories)} kcal • ${TurkishFormatter.formatDecimal(grams, 0)} g",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                TextButton(onClick = { pendingFood = null }) { Text("Değiştir") }
            }

            OutlinedTextField(
                value = qtyInput,
                onValueChange = { qtyInput = it.filter { c -> c.isDigit() || c == '.' || c == ',' }.take(6) },
                label = { Text("Miktar") },
                suffix = { Text(unit) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = MizanShapeTokens.Input,
                modifier = Modifier.fillMaxWidth(),
            )

            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(units) { u ->
                    FilterChip(
                        selected = unit == u,
                        onClick = {
                            unit = u
                            if (u == "g" && (qtyInput.toDoubleOrNull() ?: 0.0) <= 5.0) qtyInput = "50"
                        },
                        label = { Text(u, style = MaterialTheme.typography.labelSmall) },
                    )
                }
            }

            Button(
                onClick = { if (qty > 0.0) onPickFood(chosen, qty, unit) },
                enabled = qty > 0.0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp),
                shape = MizanShapeTokens.Button,
            ) {
                Text("Malzemeyi Ekle", style = MaterialTheme.typography.labelLarge)
            }
        } else {
            FoodSearchListContent(
                query = state.foodSearchQuery,
                selectedCategory = state.selectedCategory,
                foods = state.foodResults,
                isSearching = state.isSearchingFoods,
                onQueryChange = onQueryChange,
                onCategorySelect = onCategorySelect,
                onSelectFood = { food ->
                    pendingFood = food
                    unit = food.defaultUnit
                    qtyInput = if (food.defaultUnit == "g") "50" else "1"
                },
                modifier = Modifier.weight(1f, fill = false),
            )
        }
    }
}

@Composable
private fun FoodSearchListContent(
    query: String,
    selectedCategory: String?,
    foods: List<FoodItem>,
    isSearching: Boolean,
    onQueryChange: (String) -> Unit,
    onCategorySelect: (String?) -> Unit,
    onSelectFood: (FoodItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mizanColors = LocalMizanColors.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = query,
            onValueChange = onQueryChange,
            placeholder = { Text("Besin ara (ör. beyaz peynir, yumurta)...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = MizanShapeTokens.Input,
            modifier = Modifier.fillMaxWidth(),
        )

        LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            items(FOOD_CATEGORIES) { (catKey, catLabel) ->
                FilterChip(
                    selected = selectedCategory == catKey,
                    onClick = { onCategorySelect(catKey) },
                    label = { Text(catLabel, style = MaterialTheme.typography.labelSmall) },
                )
            }
        }

        if (isSearching && foods.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 320.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(bottom = 8.dp),
            ) {
                items(foods, key = { it.id }) { food ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectFood(food) },
                        shape = RoundedCornerShape(14.dp),
                        color = mizanColors.cardSurface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FoodIconBadge(iconKey = food.iconKey, size = 36.dp, cornerRadius = 10.dp)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = food.nameTr,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "100 g • ${TurkishFormatter.formatKcal(food.nutritionPer100g.calories)} kcal",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Seç",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }
    }
}

// =========================================================================
// TAB 3: KAYITLI TARİFLERİM (Saved Templates — One-Tap Add)
// =========================================================================

@Composable
private fun SavedTemplatesTab(
    state: AddMealUiState,
    viewModel: AddMealViewModel,
    onMealSaved: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val filtered = remember(state.templates, state.templateSearchQuery) {
        val q = TurkishFormatter.normalizeTurkish(state.templateSearchQuery)
        if (q.isBlank()) {
            state.templates
        } else {
            state.templates.filter { TurkishFormatter.normalizeTurkish(it.name).contains(q) }
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = state.templateSearchQuery,
            onValueChange = viewModel::onTemplateSearchChange,
            placeholder = { Text("Kayıtlı tariflerinde ara...") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
            singleLine = true,
            shape = MizanShapeTokens.Input,
            modifier = Modifier.fillMaxWidth(),
        )

        if (state.isLoadingTemplates) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(140.dp),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp))
            }
        } else if (filtered.isEmpty()) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 32.dp, horizontal = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.MenuBook,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(40.dp),
                )
                Text(
                    text = "Henüz kayıtlı tarifin yok",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Bileşik yemek eklerken 'Tarif olarak kaydet' seçeneğini açarak sık yediğin öğünleri tek dokunuşla ekleyebilirsin.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 12.dp),
            ) {
                items(filtered, key = { it.id }) { tpl ->
                    SavedTemplateCard(
                        template = tpl,
                        isSubmitting = state.isSubmitting,
                        onQuickAdd = { servings ->
                            viewModel.applyTemplate(tpl, servings, onSuccess = onMealSaved)
                        },
                        onDelete = { viewModel.deleteTemplate(tpl.id) },
                    )
                }
            }
        }
    }
}

@Composable
private fun SavedTemplateCard(
    template: SavedMealTemplate,
    isSubmitting: Boolean,
    onQuickAdd: (servings: Double) -> Unit,
    onDelete: () -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    var expanded by remember(template.id) { mutableStateOf(false) }
    var selectedServings by remember(template.id) { mutableDoubleStateOf(1.0) }
    val multipliers = listOf(0.5, 1.0, 1.5, 2.0)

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
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FoodIconBadge(iconKey = template.iconKey, size = 40.dp, cornerRadius = 12.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = template.name,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${template.ingredients.size} malzeme • ${TurkishFormatter.formatKcal(template.nutrition.calories)} kcal",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        MacroPill("P", template.nutrition.proteinG, mizanColors.macroProtein)
                        MacroPill("K", template.nutrition.carbsG, mizanColors.macroCarb)
                        MacroPill("Y", template.nutrition.fatG, mizanColors.macroFat)
                    }
                }
                Spacer(modifier = Modifier.width(8.dp))
                FilledTonalButton(
                    onClick = { onQuickAdd(1.0) },
                    enabled = !isSubmitting,
                    shape = CircleShape,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.height(36.dp),
                ) {
                    Text("+ Ekle", style = MaterialTheme.typography.labelMedium)
                }
            }

            AnimatedVisibility(visible = expanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    template.ingredients.forEach { ing ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "${TurkishFormatter.formatQuantityUnit(ing.quantity * selectedServings, ing.unit)} ${ing.name}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = "${TurkishFormatter.formatKcal(ing.nutrition.calories * selectedServings)} kcal",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        multipliers.forEach { m ->
                            FilterChip(
                                selected = selectedServings == m,
                                onClick = { selectedServings = m },
                                label = {
                                    Text(
                                        "${TurkishFormatter.formatDecimal(m, 1)}x",
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        IconButton(onClick = onDelete) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Tarifi sil",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    Button(
                        onClick = { onQuickAdd(selectedServings) },
                        enabled = !isSubmitting,
                        modifier = Modifier.fillMaxWidth(),
                        shape = MizanShapeTokens.Button,
                    ) {
                        Text(
                            text = "${TurkishFormatter.formatDecimal(selectedServings, 1)}x Porsiyon Ekle (+${TurkishFormatter.formatKcal(template.nutrition.calories * selectedServings)} kcal)",
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
            }
        }
    }
}
