package com.mizan.app.ui.screens.history

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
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
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.app.domain.model.DailyDashboard
import com.mizan.app.domain.model.DayHistoryItem
import com.mizan.app.domain.model.HistorySummary
import com.mizan.app.domain.model.MicronutrientProgress
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.components.MizanLoadingSkeleton
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MizanShapeTokens
import java.time.LocalDate
import kotlin.math.max
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MicroHistoryScreen(
    viewModel: MicroHistoryViewModel,
    onBack: () -> Unit,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Geri",
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Mikro Besin & Geçmiş",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = TurkishFormatter.formatFullDateTr(state.selectedDate),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                },
            )
        },
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            if (!state.errorMessage.isNullOrBlank()) {
                item {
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
                            TextButton(onClick = viewModel::loadAll) {
                                Text("Yeniden Dene")
                            }
                        }
                    }
                }
            }

            if (state.isLoading && state.history == null) {
                item { MizanLoadingSkeleton() }
            } else {
                state.history?.let { history ->
                    item(key = "weekly_adherence") {
                        WeeklyAdherenceCard(
                            history = history,
                            selectedDate = state.selectedDate,
                            selectedDayDashboard = state.selectedDayDashboard,
                            onSelectDate = viewModel::selectDay,
                        )
                    }
                }

                item(key = "micro_header") {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Günlük 8 Temel Mikro Besin",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Referans değerler günlük yetişkin ortalamalarına göre hesaplanır.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                val micros = state.selectedDayDashboard?.micronutrients.orEmpty()
                val selectedDayMealCount = state.selectedDayDashboard
                    ?.mealsByType
                    ?.values
                    ?.sumOf { it.size }
                    ?: 0
                if (state.selectedDayDashboard != null && selectedDayMealCount == 0) {
                    item(key = "empty_day_notice") {
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            shape = MizanShapeTokens.Input,
                            color = LocalMizanColors.current.nestedSurface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        ) {
                            Text(
                                text = "Bu gün için henüz öğün kaydı yok.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }

                items(micros, key = { it.key }) { micro ->
                    MicroNutrientRowCard(micro = micro)
                }

                item {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

@Composable
private fun WeeklyAdherenceCard(
    history: HistorySummary,
    selectedDate: LocalDate,
    selectedDayDashboard: DailyDashboard?,
    onSelectDate: (LocalDate) -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    val selectedDayItem = history.days.firstOrNull { it.logDate == selectedDate }
    val targetKcal = history.days.lastOrNull()?.dailyCalorieTarget ?: 1800.0
    val maxChartKcal = max(
        targetKcal * 1.25,
        history.days.maxOfOrNull { it.consumedKcal } ?: targetKcal,
    ).coerceAtLeast(1.0)
    val targetLineRatio = (targetKcal / maxChartKcal).toFloat().coerceIn(0.2f, 0.9f)
    val outlineColor = MaterialTheme.colorScheme.outline

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.HeroCard,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (mizanColors.isDark) 0.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "Son 7 Gün",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    color = mizanColors.idealDeficit.badgeBg,
                    shape = CircleShape,
                ) {
                    Text(
                        text = "${history.daysOnTarget}/${history.daysCount} gün ideal açıkta",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = mizanColors.idealDeficit.badgeText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Selected Day Summary Strip
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = mizanColors.nestedSurface,
            ) {
                val dashboardMealCount = selectedDayDashboard?.mealsByType?.values?.sumOf { it.size } ?: 0
                val summaryText = when {
                    selectedDayItem != null && selectedDayItem.mealCount > 0 -> {
                        val dayName = TurkishFormatter.weekdayFullTr(selectedDayItem.logDate.dayOfWeek)
                        val consumedStr = TurkishFormatter.formatKcal(selectedDayItem.consumedKcal)
                        val targetStr = TurkishFormatter.formatKcal(selectedDayItem.dailyCalorieTarget)
                        val diff = selectedDayItem.dailyCalorieTarget - selectedDayItem.consumedKcal
                        val diffStr = if (diff >= 0) {
                            "${TurkishFormatter.formatKcal(diff)} kcal açık"
                        } else {
                            "${TurkishFormatter.formatKcal(-diff)} kcal fazla"
                        }
                        "$dayName • $consumedStr / $targetStr kcal • $diffStr"
                    }
                    selectedDayItem == null && selectedDayDashboard != null && dashboardMealCount > 0 -> {
                        val dayName = TurkishFormatter.weekdayFullTr(selectedDate.dayOfWeek)
                        val status = selectedDayDashboard.calorieStatus
                        val consumedStr = TurkishFormatter.formatKcal(status.consumedKcal)
                        val targetStr = TurkishFormatter.formatKcal(status.dailyCalorieTarget)
                        val diff = status.dailyCalorieTarget - status.consumedKcal
                        val diffStr = if (diff >= 0) {
                            "${TurkishFormatter.formatKcal(diff)} kcal açık"
                        } else {
                            "${TurkishFormatter.formatKcal(-diff)} kcal fazla"
                        }
                        "$dayName • $consumedStr / $targetStr kcal • $diffStr"
                    }
                    else -> "${TurkishFormatter.weekdayFullTr(selectedDate.dayOfWeek)} • Henüz öğün kaydı yok"
                }
                Text(
                    text = summaryText,
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            // 7-Day Bar Chart with Dashed Target Line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
            ) {
                // Dashed target reference line across the chart bar area (top 100dp)
                Canvas(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp),
                ) {
                    val y = size.height * (1f - targetLineRatio)
                    drawLine(
                        color = outlineColor,
                        start = Offset(0f, y),
                        end = Offset(size.width, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                    )
                }

                // Target kcal label on top-right near dashed line
                Text(
                    text = TurkishFormatter.formatKcal(targetKcal),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp),
                )

                // 7 Tappable Day Columns
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.Bottom,
                ) {
                    history.days.forEach { day ->
                        DayAdherenceBarColumn(
                            day = day,
                            maxChartKcal = maxChartKcal,
                            isSelected = day.logDate == selectedDate,
                            onClick = { onSelectDate(day.logDate) },
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DayAdherenceBarColumn(
    day: DayHistoryItem,
    maxChartKcal: Double,
    isSelected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mizanColors = LocalMizanColors.current
    val palette = mizanColors.forStatus(day.lightStatus)
    val barFraction = if (day.mealCount > 0) {
        (day.consumedKcal / maxChartKcal).toFloat().coerceIn(0.06f, 1f)
    } else {
        0.04f
    }
    val animatedHeight by animateFloatAsState(
        targetValue = barFraction,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "bar_${day.logDate}",
    )

    val barColor = if (day.mealCount > 0) palette.barFill else MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Bottom,
    ) {
        Box(
            modifier = Modifier
                .width(16.dp)
                .height(104.dp),
            contentAlignment = Alignment.BottomCenter,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .fillMaxHeight(animatedHeight)
                    .clip(RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp))
                    .background(barColor),
            )
        }
        Spacer(modifier = Modifier.height(8.dp))
        Box(
            modifier = Modifier
                .size(6.dp)
                .clip(CircleShape)
                .background(if (day.mealCount > 0) palette.orbCore else Color.Transparent),
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = TurkishFormatter.weekdayShortTr(day.logDate.dayOfWeek),
            style = MaterialTheme.typography.labelSmall.copy(
                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
            ),
            color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun MicroNutrientRowCard(
    micro: MicronutrientProgress,
) {
    val mizanColors = LocalMizanColors.current
    val pct = micro.percentOfDaily
    val progressRatio = (pct / 100.0).toFloat().coerceIn(0f, 1f)
    val animatedProgress by animateFloatAsState(
        targetValue = progressRatio,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "micro_bar_${micro.key}",
    )

    val fillColor = if (micro.isUpperLimit) {
        when {
            pct > 100.0 -> mizanColors.overTarget.barFill
            pct > 80.0 -> mizanColors.nearTarget.barFill
            else -> MaterialTheme.colorScheme.primary.copy(alpha = 0.75f)
        }
    } else {
        if (pct >= 100.0) mizanColors.idealDeficit.barFill else MaterialTheme.colorScheme.primary
    }

    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val decimals = when (micro.key) {
        "iron_mg", "vitamin_d_mcg", "vitamin_b12_mcg" -> 2
        "sodium_mg", "calcium_mg" -> 0
        else -> 1
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.MicroCard,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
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
                ) {
                    Text(
                        text = micro.labelTr,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    if (micro.isUpperLimit) {
                        Surface(
                            color = if (pct > 100.0) mizanColors.overTarget.badgeBg else MaterialTheme.colorScheme.surfaceContainer,
                            shape = CircleShape,
                        ) {
                            Text(
                                text = "Üst Sınır",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (pct > 100.0) mizanColors.overTarget.badgeText else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "${TurkishFormatter.formatDecimal(micro.consumed, decimals)} / ${TurkishFormatter.formatDecimal(micro.dailyReference, decimals)} ${micro.unit}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = "%${pct.roundToInt()}",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                        color = fillColor,
                    )
                }
            }

            // 6dp rounded progress bar
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(MizanShapeTokens.ProgressBar),
            ) {
                val r = CornerRadius(size.height / 2f, size.height / 2f)
                drawRoundRect(color = trackColor, size = size, cornerRadius = r)
                if (animatedProgress > 0.01f) {
                    drawRoundRect(
                        color = fillColor,
                        size = Size(size.width * animatedProgress, size.height),
                        cornerRadius = r,
                    )
                }
            }

            if (!micro.topSourceName.isNullOrBlank() && (micro.topSourceValue ?: 0.0) > 0.0) {
                Text(
                    text = "En yüksek kaynak: ${micro.topSourceName} (${TurkishFormatter.formatDecimal(micro.topSourceValue ?: 0.0, decimals)} ${micro.unit})",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
