package com.mizan.app.ui.screens.dashboard

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.FileDownload
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PersonOutline
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.app.data.local.ImportCoordinator
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.ConnectionMode
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.MealType
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.components.CalorieLightHeroCard
import com.mizan.app.ui.components.CompositeDishCard
import com.mizan.app.ui.components.MacroPill
import com.mizan.app.ui.components.MizanLoadingSkeleton
import com.mizan.app.ui.components.OfflineStatusChip
import com.mizan.app.ui.components.SimpleFoodCard
import com.mizan.app.ui.components.SimpleFoodDetailSheet
import com.mizan.app.ui.components.WeeklyDateStrip
import com.mizan.app.ui.screens.addmeal.AddMealBottomSheet
import com.mizan.app.ui.screens.addmeal.AddMealViewModel
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MizanShapeTokens
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    viewModel: DashboardViewModel,
    addMealViewModel: AddMealViewModel,
    importCoordinator: ImportCoordinator,
    onOpenProfile: () -> Unit,
    onOpenHistory: (LocalDate) -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val connectionMode by viewModel.connectionMode.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val openImportFileLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = importCoordinator.offerFileUri(uri)
                if (!ok) {
                    viewModel.showMessage("Dosyada geçerli Mizan/Gemini çıktısı bulunamadı.")
                }
            }
        }
    }

    var showAddMealSheet by remember { mutableStateOf(false) }
    var selectedSimpleFoodEntry by remember { mutableStateOf<MealEntry?>(null) }
    var showDatePicker by remember { mutableStateOf(false) }
    var expandedMealSlots by remember(state.selectedDate) { mutableStateOf<Set<MealType>>(emptySet()) }
    val haptics = LocalHapticFeedback.current

    LaunchedEffect(state.snackbarMessage) {
        state.snackbarMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeSnackbar()
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Mizan",
                            style = MaterialTheme.typography.headlineSmall,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = TurkishFormatter.formatMonthYearTr(state.selectedDate),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        if (connectionMode == ConnectionMode.OFFLINE_FALLBACK) {
                            OfflineStatusChip()
                        }
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            scope.launch {
                                val found = importCoordinator.scanWatchedFolder()
                                if (!found) {
                                    openImportFileLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                                }
                            }
                        },
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FileDownload,
                            contentDescription = "Gemini çıktısı içe aktar",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    IconButton(onClick = { showDatePicker = true }) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarToday,
                            contentDescription = "Tarih seç",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp),
                        )
                    }
                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .clickable(onClick = onOpenProfile),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PersonOutline,
                            contentDescription = "Profil ve Hedefler",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    addMealViewModel.prepareForNewEntry(
                        logDate = state.selectedDate,
                        preselectedMealType = null,
                    )
                    showAddMealSheet = true
                },
                shape = MizanShapeTokens.Fab,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                    )
                },
                text = {
                    Text(
                        text = "Öğün Ekle",
                        style = MaterialTheme.typography.labelLarge,
                    )
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 16.dp,
                end = 16.dp,
                top = innerPadding.calculateTopPadding() + 8.dp,
                bottom = innerPadding.calculateBottomPadding() + 96.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Optional error banner
            if (!state.errorMessage.isNullOrBlank()) {
                item(key = "error_banner") {
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.errorContainer,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = state.errorMessage.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                            )
                            TextButton(onClick = viewModel::refresh) {
                                Text("Yeniden Dene", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                }
            }

            // 1. Weekly Date Strip
            item(key = "weekly_strip") {
                WeeklyDateStrip(
                    selectedDate = state.selectedDate,
                    dayStatuses = state.weekDayStatuses,
                    onSelectDate = viewModel::selectDate,
                )
            }

            val dashboard = state.dashboard
            if (state.isLoading && dashboard == null) {
                item(key = "loading_skeleton") {
                    MizanLoadingSkeleton()
                }
            } else if (dashboard != null) {
                // 2. Hero Card: Calorie Light + Deficit Progress Bar + Macros + Micro Summary Link
                item(key = "hero_calorie_card") {
                    CalorieLightHeroCard(
                        calorieStatus = dashboard.calorieStatus,
                        totals = dashboard.totals,
                        macroTargets = dashboard.macroTargets,
                        micronutrients = dashboard.micronutrients,
                        onOpenMicroSummary = { onOpenHistory(state.selectedDate) },
                    )
                }

                // 3. 4 Smooth Collapsible Meal Sections: Sabah, Öğle, Akşam, Ara Öğün
                MealType.entries.forEach { slot ->
                    val slotEntries = dashboard.mealsByType[slot].orEmpty()
                    val slotTotals = MetabolismCalculator.sumNutrition(slotEntries.map { it.nutrition })
                    val slotCalories = dashboard.mealTypeCalories[slot] ?: slotTotals.calories
                    val isSlotExpanded = slot in expandedMealSlots

                    item(key = "section_${slot.apiValue}") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            CollapsibleMealSectionCard(
                                mealType = slot,
                                entryCount = slotEntries.size,
                                totalKcal = slotCalories,
                                totals = slotTotals,
                                isExpanded = isSlotExpanded,
                                onToggleExpand = {
                                    if (slotEntries.isNotEmpty()) {
                                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        expandedMealSlots = if (isSlotExpanded) {
                                            expandedMealSlots - slot
                                        } else {
                                            expandedMealSlots + slot
                                        }
                                    }
                                },
                                onAddClick = {
                                    addMealViewModel.prepareForNewEntry(
                                        logDate = state.selectedDate,
                                        preselectedMealType = slot,
                                    )
                                    showAddMealSheet = true
                                },
                            )

                            if (slotEntries.isEmpty()) {
                                EmptyMealSlotCard(
                                    onClick = {
                                        addMealViewModel.prepareForNewEntry(
                                            logDate = state.selectedDate,
                                            preselectedMealType = slot,
                                        )
                                        showAddMealSheet = true
                                    },
                                )
                            } else {
                                AnimatedVisibility(
                                    visible = isSlotExpanded,
                                    enter = expandVertically(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                        expandFrom = Alignment.Top,
                                    ) + fadeIn(animationSpec = tween(durationMillis = 200)),
                                    exit = shrinkVertically(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow,
                                        ),
                                        shrinkTowards = Alignment.Top,
                                    ) + fadeOut(animationSpec = tween(durationMillis = 150)),
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        slotEntries.forEach { entry ->
                                            key(entry.id) {
                                                if (entry.isComposite) {
                                                    CompositeDishCard(
                                                        entry = entry,
                                                        onSaveAsTemplate = viewModel::saveCompositeAsTemplate,
                                                        onEdit = { dish ->
                                                            addMealViewModel.prepareForEditComposite(dish)
                                                            showAddMealSheet = true
                                                        },
                                                        onDelete = viewModel::deleteMeal,
                                                    )
                                                } else {
                                                    SimpleFoodCard(
                                                        entry = entry,
                                                        onClick = { selectedSimpleFoodEntry = it },
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Simple Food Detail Sheet (8 Micronutrients + Portion Stepper)
    selectedSimpleFoodEntry?.let { entry ->
        SimpleFoodDetailSheet(
            entry = entry,
            userSex = state.userSex,
            onDismiss = { selectedSimpleFoodEntry = null },
            onUpdateQuantity = { mealId, qty, unit ->
                viewModel.updateSimpleFoodQuantity(mealId, qty, unit)
            },
            onDelete = { mealId ->
                viewModel.deleteMealById(mealId)
            },
        )
    }

    // Hybrid Add Meal Bottom Sheet (Natural Language / Manual / Saved Templates)
    if (showAddMealSheet) {
        AddMealBottomSheet(
            viewModel = addMealViewModel,
            onDismiss = { showAddMealSheet = false },
            onMealSaved = { msg ->
                showAddMealSheet = false
                viewModel.showMessage(msg)
                viewModel.refresh()
            },
        )
    }

    // Material 3 Date Picker Dialog
    if (showDatePicker) {
        val initialMillis = state.selectedDate
            .atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        val datePickerState = rememberDatePickerState(initialSelectedDateMillis = initialMillis)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val picked = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            viewModel.selectDate(picked)
                        }
                        showDatePicker = false
                    },
                ) {
                    Text("Seç")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Vazgeç")
                }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun CollapsibleMealSectionCard(
    mealType: MealType,
    entryCount: Int,
    totalKcal: Double,
    totals: NutritionTotals,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit,
    onAddClick: () -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    val hasEntries = entryCount > 0
    // Expanded (open) -> points DOWN (0°); Collapsed (closed) -> points UP (180°)
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else 180f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "meal_slot_chevron_${mealType.apiValue}",
    )

    if (!hasEntries) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = mealType.labelTr,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
            )
            AddMealPillButton(onClick = onAddClick)
        }
        return
    }

    // Single compact card: collapsed shows total kcal + inline macros & micros with NO extra inner box;
    // expanded flips arrow downward and reveals individual meal cards smoothly below.
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp)
            .clip(MizanShapeTokens.Card)
            .clickable(onClick = onToggleExpand)
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        shape = MizanShapeTokens.Card,
        color = if (isExpanded) MaterialTheme.colorScheme.surfaceContainerLow else mizanColors.cardSurface,
        border = BorderStroke(
            width = 1.dp,
            color = if (isExpanded) MaterialTheme.colorScheme.primary.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
        ),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.weight(1f),
                ) {
                    Text(
                        text = mealType.labelTr,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = CircleShape,
                    ) {
                        Text(
                            text = "$entryCount",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Öğünü kapat" else "Öğünü aç",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation),
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${TurkishFormatter.formatKcal(totalKcal)} kcal",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary,
                    )
                    AddMealPillButton(onClick = onAddClick)
                }
            }

            // Collapsed inline summary right inside the meal card (no extra nested box)
            AnimatedVisibility(
                visible = !isExpanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) + fadeIn(tween(180)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) + fadeOut(tween(120)),
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        MacroPill("P", totals.proteinG, mizanColors.macroProtein)
                        MacroPill("K", totals.carbsG, mizanColors.macroCarb)
                        MacroPill("Y", totals.fatG, mizanColors.macroFat)
                    }

                    Text(
                        text = "Lif ${TurkishFormatter.formatDecimal(totals.fiberG, 1)}g • " +
                            "Şeker ${TurkishFormatter.formatDecimal(totals.sugarG, 1)}g • " +
                            "Sodyum ${TurkishFormatter.formatDecimal(totals.sodiumMg, 0)}mg • " +
                            "Kalsiyum ${TurkishFormatter.formatDecimal(totals.calciumMg, 0)}mg",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "Demir ${TurkishFormatter.formatDecimal(totals.ironMg, 1)}mg • " +
                            "C Vit ${TurkishFormatter.formatDecimal(totals.vitaminCMg, 1)}mg • " +
                            "D Vit ${TurkishFormatter.formatDecimal(totals.vitaminDMcg, 1)}mcg • " +
                            "B12 ${TurkishFormatter.formatDecimal(totals.vitaminB12Mcg, 1)}mcg",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun AddMealPillButton(
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .height(30.dp)
            .clip(CircleShape)
            .clickable(onClick = onClick),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = CircleShape,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = "Ekle",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
private fun EmptyMealSlotCard(
    onClick: () -> Unit,
) {
    val mizanColors = LocalMizanColors.current

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(MizanShapeTokens.Input)
            .clickable(onClick = onClick),
        shape = MizanShapeTokens.Input,
        color = mizanColors.nestedSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "Henüz kayıt yok",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "+ Ekle",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.primary,
            )
        }
    }
}
