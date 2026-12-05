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
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.FitnessCenter
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mizan.app.domain.model.DailyDashboard
import com.mizan.app.domain.model.DayHistoryItem
import com.mizan.app.domain.model.HistorySummary
import com.mizan.app.domain.model.MacroTargets
import com.mizan.app.domain.model.MicronutrientProgress
import com.mizan.app.domain.model.PeriodEvaluationSummary
import com.mizan.app.domain.model.UserProfile
import com.mizan.app.domain.model.WeeklySliceSummary
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.components.MizanLoadingSkeleton
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MacroPalette
import com.mizan.app.ui.theme.MizanShapeTokens
import java.time.LocalDate
import kotlin.math.abs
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
                            text = "Değerlendirme & Analiz",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = when (state.selectedTab) {
                                EvaluationTab.WEEKLY -> formatDateRangeTr(state.weekStart, state.weekEnd)
                                EvaluationTab.MONTHLY -> TurkishFormatter.formatMonthYearTr(state.selectedMonth.atDay(1))
                                EvaluationTab.MICROS -> TurkishFormatter.formatFullDateTr(state.selectedDate)
                            },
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
            // 3-Tab Segmented Selector: Haftalık | Aylık | Mikro Besin
            item(key = "eval_tab_selector") {
                EvaluationSegmentedTabs(
                    selected = state.selectedTab,
                    onSelect = viewModel::selectTab,
                )
            }

            if (!state.errorMessage.isNullOrBlank()) {
                item(key = "error_box") {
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
                                modifier = Modifier.weight(1f),
                            )
                            TextButton(onClick = viewModel::loadAll) {
                                Text("Yeniden Dene")
                            }
                        }
                    }
                }
            }

            if (state.isLoading && state.weeklyEval == null) {
                item(key = "loading_skeleton") { MizanLoadingSkeleton() }
            } else {
                when (state.selectedTab) {
                    EvaluationTab.WEEKLY -> {
                        item(key = "week_nav") {
                            PeriodNavigatorCard(
                                title = formatDateRangeTr(state.weekStart, state.weekEnd),
                                subtitle = "Pazartesi – Pazar",
                                canGoNext = state.canGoNextWeek,
                                onPrev = { viewModel.shiftWeek(-1) },
                                onNext = { viewModel.shiftWeek(1) },
                            )
                        }

                        state.profile?.let { profile ->
                            item(key = "week_profile_basis") {
                                ProfileBasisBanner(profile = profile)
                            }
                        }

                        state.weeklyEval?.let { eval ->
                            item(key = "week_balance_hero") {
                                PeriodBalanceHeroCard(
                                    periodLabel = "Haftalık",
                                    eval = eval,
                                )
                            }
                        }

                        state.weeklyHistory?.let { history ->
                            item(key = "weekly_adherence_chart") {
                                WeeklyAdherenceCard(
                                    history = history,
                                    selectedDate = state.selectedDate,
                                    selectedDayDashboard = state.selectedDayDashboard,
                                    onSelectDate = viewModel::selectDay,
                                    onOpenDayMicros = viewModel::openMicrosForDay,
                                )
                            }
                        }

                        val weekEval = state.weeklyEval
                        val macroTargets = state.profile?.metrics?.macroTargets
                        if (weekEval != null && macroTargets != null && weekEval.loggedDaysCount > 0) {
                            item(key = "weekly_macros") {
                                PeriodMacroAveragesCard(
                                    title = "Haftalık Günlük Ortalama Makrolar",
                                    eval = weekEval,
                                    targets = macroTargets,
                                )
                            }
                        }

                        if (weekEval != null) {
                            item(key = "weekly_daily_breakdown") {
                                WeeklyDailyBreakdownCard(
                                    days = weekEval.days,
                                    onSelectDayMicros = viewModel::openMicrosForDay,
                                )
                            }
                        }
                    }

                    EvaluationTab.MONTHLY -> {
                        item(key = "month_nav") {
                            PeriodNavigatorCard(
                                title = TurkishFormatter.formatMonthYearTr(state.selectedMonth.atDay(1)),
                                subtitle = "${state.selectedMonth.lengthOfMonth()} günlük aylık değerlendirme",
                                canGoNext = state.canGoNextMonth,
                                onPrev = { viewModel.shiftMonth(-1) },
                                onNext = { viewModel.shiftMonth(1) },
                            )
                        }

                        state.profile?.let { profile ->
                            item(key = "month_profile_basis") {
                                ProfileBasisBanner(profile = profile)
                            }
                        }

                        state.monthlyEval?.let { eval ->
                            item(key = "month_balance_hero") {
                                PeriodBalanceHeroCard(
                                    periodLabel = "Aylık",
                                    eval = eval,
                                )
                            }
                        }

                        if (state.monthlyWeeks.isNotEmpty()) {
                            item(key = "month_weeks_breakdown") {
                                MonthlyWeeksBreakdownCard(
                                    weeks = state.monthlyWeeks,
                                    onClickWeek = { slice -> viewModel.jumpToWeek(slice.startDate) },
                                )
                            }
                        }

                        val monthEval = state.monthlyEval
                        val macroTargets = state.profile?.metrics?.macroTargets
                        if (monthEval != null && macroTargets != null && monthEval.loggedDaysCount > 0) {
                            item(key = "monthly_macros") {
                                PeriodMacroAveragesCard(
                                    title = "Aylık Günlük Ortalama Makrolar",
                                    eval = monthEval,
                                    targets = macroTargets,
                                )
                            }
                        }
                    }

                    EvaluationTab.MICROS -> {
                        item(key = "day_nav") {
                            PeriodNavigatorCard(
                                title = TurkishFormatter.formatFullDateTr(state.selectedDate),
                                subtitle = "Günlük 8 temel mikro besin takibi",
                                canGoNext = state.canGoNextDay,
                                onPrev = { viewModel.shiftDay(-1) },
                                onNext = { viewModel.shiftDay(1) },
                            )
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
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }
        }
    }
}

private fun formatDateRangeTr(start: LocalDate, end: LocalDate): String {
    return if (start.month == end.month) {
        "${start.dayOfMonth} – ${TurkishFormatter.formatShortDayMonthTr(end)}"
    } else {
        "${TurkishFormatter.formatShortDayMonthTr(start)} – ${TurkishFormatter.formatShortDayMonthTr(end)}"
    }
}

@Composable
private fun EvaluationSegmentedTabs(
    selected: EvaluationTab,
    onSelect: (EvaluationTab) -> Unit,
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
            EvaluationTab.entries.forEach { tab ->
                val isSelected = tab == selected
                Surface(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelect(tab) },
                    shape = RoundedCornerShape(10.dp),
                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                ) {
                    Text(
                        text = tab.labelTr,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        ),
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(vertical = 9.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PeriodNavigatorCard(
    title: String,
    subtitle: String,
    canGoNext: Boolean,
    onPrev: () -> Unit,
    onNext: () -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            IconButton(onClick = onPrev) {
                Icon(
                    imageVector = Icons.Rounded.ChevronLeft,
                    contentDescription = "Önceki",
                    tint = MaterialTheme.colorScheme.onSurface,
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onNext, enabled = canGoNext) {
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Sonraki",
                    tint = if (canGoNext) {
                        MaterialTheme.colorScheme.onSurface
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                    },
                )
            }
        }
    }
}

@Composable
private fun ProfileBasisBanner(profile: UserProfile) {
    val weightStr = TurkishFormatter.formatDecimal(profile.weightKg, 1)
    val tdeeStr = TurkishFormatter.formatKcal(profile.metrics.tdee)
    val targetStr = TurkishFormatter.formatKcal(profile.metrics.dailyCalorieTarget)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = LocalMizanColors.current.nestedSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.FitnessCenter,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp),
            )
            Text(
                text = "$weightStr kg • ${profile.activityLevel.labelTr} • TDEE $tdeeStr kcal • Hedef $targetStr kcal",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PeriodBalanceHeroCard(
    periodLabel: String,
    eval: PeriodEvaluationSummary,
) {
    val mizanColors = LocalMizanColors.current
    val hasLogs = eval.loggedDaysCount > 0
    val net = eval.netDeficitVsTdee // >0 deficit, <0 surplus

    val (badgeLabel, badgeBg, badgeText, trendIcon, accentColor) = when {
        !hasLogs -> StatusVisual(
            "Kayıt Bekleniyor",
            MaterialTheme.colorScheme.surfaceContainerHigh,
            MaterialTheme.colorScheme.onSurfaceVariant,
            Icons.AutoMirrored.Rounded.TrendingFlat,
            MaterialTheme.colorScheme.onSurfaceVariant,
        )
        net >= 150.0 -> StatusVisual(
            "Kalori Açığındasın",
            mizanColors.idealDeficit.badgeBg,
            mizanColors.idealDeficit.badgeText,
            Icons.AutoMirrored.Rounded.TrendingDown,
            mizanColors.idealDeficit.barFill,
        )
        net <= -150.0 -> StatusVisual(
            "Kalori Fazlasındasın",
            mizanColors.overTarget.badgeBg,
            mizanColors.overTarget.badgeText,
            Icons.AutoMirrored.Rounded.TrendingUp,
            mizanColors.overTarget.barFill,
        )
        else -> StatusVisual(
            "Dengedesin",
            mizanColors.nearTarget.badgeBg,
            mizanColors.nearTarget.badgeText,
            Icons.AutoMirrored.Rounded.TrendingFlat,
            mizanColors.nearTarget.barFill,
        )
    }

    val heroNumber = when {
        !hasLogs -> "0 kcal"
        net > 0 -> "-${TurkishFormatter.formatKcal(net)} kcal"
        net < 0 -> "+${TurkishFormatter.formatKcal(-net)} kcal"
        else -> "0 kcal"
    }
    val heroCaption = when {
        !hasLogs -> "Bu dönem için henüz öğün kaydı bulunmuyor"
        net >= 0 -> "$periodLabel net kalori açığı (${eval.loggedDaysCount} kayıtlı güne göre)"
        else -> "$periodLabel net kalori fazlası (${eval.loggedDaysCount} kayıtlı güne göre)"
    }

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
            // Top Status Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Surface(shape = CircleShape, color = badgeBg) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = trendIcon,
                            contentDescription = null,
                            tint = badgeText,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = badgeLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = badgeText,
                        )
                    }
                }
                Text(
                    text = "${eval.loggedDaysCount}/${eval.totalDaysInPeriod} gün kayıtlı",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Hero Number & Estimated Weight Impact
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = heroNumber,
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = accentColor,
                )
                Text(
                    text = heroCaption,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (hasLogs) {
                    val kg = eval.estimatedWeightChangeKg
                    val kgSign = if (kg > 0) "+" else ""
                    val kgText = "$kgSign${TurkishFormatter.formatDecimal(kg, 2)} kg"
                    val weightDesc = when {
                        kg < -0.01 -> "Tahmini yağ kaybı: $kgText (7.700 kcal ≈ 1 kg)"
                        kg > 0.01 -> "Tahmini kilo artışı: $kgText (7.700 kcal ≈ 1 kg)"
                        else -> "Kilo korunma dengesinde (≈ 0 kg)"
                    }
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = mizanColors.nestedSurface,
                    ) {
                        Text(
                            text = weightDesc,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        )
                    }
                }
            }

            // 3 KPI Metric Tiles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EvalMetricTile(
                    label = "Alınan",
                    value = "${TurkishFormatter.formatKcal(eval.totalConsumedKcal)} kcal",
                    sub = if (hasLogs) "Ort. ${TurkishFormatter.formatKcal(eval.avgDailyConsumedKcal)}/gün" else "-",
                    modifier = Modifier.weight(1f),
                )
                EvalMetricTile(
                    label = "TDEE (Yakılan)",
                    value = "${TurkishFormatter.formatKcal(eval.totalTdeeLoggedDays)} kcal",
                    sub = "Ort. ${TurkishFormatter.formatKcal(eval.avgDailyTdee)}/gün",
                    modifier = Modifier.weight(1f),
                )
                EvalMetricTile(
                    label = "Hedef Uyumu",
                    value = "${eval.daysIdealOrNear}/${eval.loggedDaysCount.coerceAtLeast(1)} gün",
                    sub = if (eval.daysOverTarget > 0) "${eval.daysOverTarget} gün aşım" else "Aşım yok",
                    modifier = Modifier.weight(1f),
                )
            }

            // Planned Deficit vs Actual Deficit Progress
            if (hasLogs && eval.plannedDeficitLoggedDays > 0.0) {
                val ratio = (eval.netDeficitVsTdee / eval.plannedDeficitLoggedDays).toFloat().coerceIn(0f, 1.25f)
                val barProgress by animateFloatAsState(
                    targetValue = ratio.coerceIn(0f, 1f),
                    animationSpec = tween(550, easing = FastOutSlowInEasing),
                    label = "deficit_goal_bar",
                )
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "Hedeflenen açık: ${TurkishFormatter.formatKcal(eval.plannedDeficitLoggedDays)} kcal",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        val pct = ((eval.netDeficitVsTdee / eval.plannedDeficitLoggedDays) * 100.0).roundToInt()
                        Text(
                            text = if (eval.netDeficitVsTdee >= 0) "%$pct gerçekleşti" else "Fazlada",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = accentColor,
                        )
                    }
                    Canvas(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(MizanShapeTokens.ProgressBar),
                    ) {
                        val r = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(color = trackColor, size = size, cornerRadius = r)
                        if (barProgress > 0.01f) {
                            drawRoundRect(
                                color = accentColor,
                                size = Size(size.width * barProgress, size.height),
                                cornerRadius = r,
                            )
                        }
                    }
                }
            }
        }
    }
}

private data class StatusVisual(
    val label: String,
    val badgeBg: Color,
    val badgeText: Color,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val accent: Color,
)

@Composable
private fun EvalMetricTile(
    label: String,
    value: String,
    sub: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = LocalMizanColors.current.nestedSurface,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = sub,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun PeriodMacroAveragesCard(
    title: String,
    eval: PeriodEvaluationSummary,
    targets: MacroTargets,
) {
    val mizanColors = LocalMizanColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MacroAvgColumn(
                    label = "Protein",
                    avg = eval.avgProteinG,
                    target = targets.proteinG,
                    palette = mizanColors.macroProtein,
                    modifier = Modifier.weight(1f),
                )
                MacroAvgColumn(
                    label = "Karb",
                    avg = eval.avgCarbsG,
                    target = targets.carbsG,
                    palette = mizanColors.macroCarb,
                    modifier = Modifier.weight(1f),
                )
                MacroAvgColumn(
                    label = "Yağ",
                    avg = eval.avgFatG,
                    target = targets.fatG,
                    palette = mizanColors.macroFat,
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun MacroAvgColumn(
    label: String,
    avg: Double,
    target: Double,
    palette: MacroPalette,
    modifier: Modifier = Modifier,
) {
    val ratio = if (target > 0.0) (avg / target).toFloat().coerceIn(0f, 1f) else 0f
    val anim by animateFloatAsState(
        targetValue = ratio,
        animationSpec = tween(500, easing = FastOutSlowInEasing),
        label = "macro_avg_$label",
    )
    Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = "${TurkishFormatter.formatMacroGrams(avg)} / ${TurkishFormatter.formatMacroGrams(target)}",
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(6.dp)
                .clip(MizanShapeTokens.ProgressBar),
        ) {
            val r = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = palette.container, size = size, cornerRadius = r)
            if (anim > 0.01f) {
                drawRoundRect(
                    color = palette.accent,
                    size = Size(size.width * anim, size.height),
                    cornerRadius = r,
                )
            }
        }
    }
}

@Composable
private fun WeeklyDailyBreakdownCard(
    days: List<DayHistoryItem>,
    onSelectDayMicros: (LocalDate) -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Text(
                text = "Gün Gün Kalori Bilançosu",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            days.forEachIndexed { idx, day ->
                val palette = mizanColors.forStatus(day.lightStatus)
                val hasLog = day.mealCount > 0
                val deficit = day.actualDeficitVsTdee
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onSelectDayMicros(day.logDate) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(9.dp)
                            .clip(CircleShape)
                            .background(
                                if (hasLog) palette.orbCore else MaterialTheme.colorScheme.outlineVariant,
                            ),
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${TurkishFormatter.weekdayFullTr(day.logDate.dayOfWeek)} • ${TurkishFormatter.formatShortDayMonthTr(day.logDate)}",
                            style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (hasLog) {
                                "${TurkishFormatter.formatKcal(day.consumedKcal)} / TDEE ${TurkishFormatter.formatKcal(day.tdee)} kcal (${day.mealCount} kayıt)"
                            } else {
                                "Öğün kaydı yok"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (hasLog) {
                        val isDeficit = deficit >= 0
                        val chipBg = if (isDeficit) mizanColors.idealDeficit.badgeBg else mizanColors.overTarget.badgeBg
                        val chipTxt = if (isDeficit) mizanColors.idealDeficit.badgeText else mizanColors.overTarget.badgeText
                        val label = if (isDeficit) {
                            "-${TurkishFormatter.formatKcal(deficit)} açık"
                        } else {
                            "+${TurkishFormatter.formatKcal(-deficit)} fazla"
                        }
                        Surface(shape = CircleShape, color = chipBg) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = chipTxt,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    } else {
                        Text(
                            text = "—",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                if (idx < days.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
                }
            }
        }
    }
}

@Composable
private fun MonthlyWeeksBreakdownCard(
    weeks: List<WeeklySliceSummary>,
    onClickWeek: (WeeklySliceSummary) -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    val maxAbsNet = max(
        500.0,
        weeks.maxOfOrNull { abs(it.netDeficitVsTdee) } ?: 500.0,
    )

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Hafta Hafta Aylık Dağılım",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "Detayını görmek için herhangi bir haftaya dokun",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            weeks.forEachIndexed { idx, slice ->
                val hasLogs = slice.loggedDays > 0
                val isDeficit = slice.netDeficitVsTdee >= 0
                val fillRatio = if (hasLogs) {
                    (abs(slice.netDeficitVsTdee) / maxAbsNet).toFloat().coerceIn(0.08f, 1f)
                } else {
                    0f
                }
                val barColor = if (isDeficit) mizanColors.idealDeficit.barFill else mizanColors.overTarget.barFill
                val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable { onClickWeek(slice) }
                        .padding(vertical = 6.dp, horizontal = 4.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "${slice.weekIndex}. Hafta • ${formatDateRangeTr(slice.startDate, slice.endDate)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = if (hasLogs) {
                                    "${slice.loggedDays}/${slice.totalDays} gün • Ort. ${TurkishFormatter.formatKcal(slice.avgConsumedKcal)} kcal/gün"
                                } else {
                                    "Bu hafta kayıt yok"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (hasLogs) {
                            val badgeBg = if (isDeficit) mizanColors.idealDeficit.badgeBg else mizanColors.overTarget.badgeBg
                            val badgeTxt = if (isDeficit) mizanColors.idealDeficit.badgeText else mizanColors.overTarget.badgeText
                            val netText = if (isDeficit) {
                                "-${TurkishFormatter.formatKcal(slice.netDeficitVsTdee)} kcal"
                            } else {
                                "+${TurkishFormatter.formatKcal(-slice.netDeficitVsTdee)} kcal"
                            }
                            Surface(shape = CircleShape, color = badgeBg) {
                                Text(
                                    text = netText,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = badgeTxt,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp),
                                )
                            }
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }

                    if (hasLogs) {
                        Canvas(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(MizanShapeTokens.ProgressBar),
                        ) {
                            val r = CornerRadius(size.height / 2f, size.height / 2f)
                            drawRoundRect(color = trackColor, size = size, cornerRadius = r)
                            drawRoundRect(
                                color = barColor,
                                size = Size(size.width * fillRatio, size.height),
                                cornerRadius = r,
                            )
                        }
                    }
                }

                if (idx < weeks.lastIndex) {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                    )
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
    onOpenDayMicros: (LocalDate) -> Unit,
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Text(
                    text = "7 Günlük Grafik",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Surface(
                    color = mizanColors.idealDeficit.badgeBg,
                    shape = CircleShape,
                ) {
                    Text(
                        text = "${history.daysOnTarget}/${history.daysCount} gün hedefte",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = mizanColors.idealDeficit.badgeText,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Selected Day Summary Strip
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpenDayMicros(selectedDate) },
                shape = RoundedCornerShape(12.dp),
                color = mizanColors.nestedSurface,
            ) {
                val dashboardMealCount = selectedDayDashboard?.mealsByType?.values?.sumOf { it.size } ?: 0
                val summaryText = when {
                    selectedDayItem != null && selectedDayItem.mealCount > 0 -> {
                        val dayName = TurkishFormatter.weekdayFullTr(selectedDayItem.logDate.dayOfWeek)
                        val consumedStr = TurkishFormatter.formatKcal(selectedDayItem.consumedKcal)
                        val tdeeStr = TurkishFormatter.formatKcal(selectedDayItem.tdee)
                        val diff = selectedDayItem.actualDeficitVsTdee
                        val diffStr = if (diff >= 0) {
                            "${TurkishFormatter.formatKcal(diff)} kcal açık"
                        } else {
                            "${TurkishFormatter.formatKcal(-diff)} kcal fazla"
                        }
                        "$dayName • $consumedStr / TDEE $tdeeStr • $diffStr"
                    }
                    selectedDayItem == null && selectedDayDashboard != null && dashboardMealCount > 0 -> {
                        val dayName = TurkishFormatter.weekdayFullTr(selectedDate.dayOfWeek)
                        val status = selectedDayDashboard.calorieStatus
                        val consumedStr = TurkishFormatter.formatKcal(status.consumedKcal)
                        val tdeeStr = TurkishFormatter.formatKcal(status.tdee)
                        val diff = status.actualDeficitVsTdee
                        val diffStr = if (diff >= 0) {
                            "${TurkishFormatter.formatKcal(diff)} kcal açık"
                        } else {
                            "${TurkishFormatter.formatKcal(-diff)} kcal fazla"
                        }
                        "$dayName • $consumedStr / TDEE $tdeeStr • $diffStr"
                    }
                    else -> "${TurkishFormatter.weekdayFullTr(selectedDate.dayOfWeek)} • Henüz öğün kaydı yok"
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.weight(1f),
                    )
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = "Mikro besinler",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }

            // 7-Day Bar Chart with Dashed Target Line
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp),
            ) {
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

                Text(
                    text = "Hedef ${TurkishFormatter.formatKcal(targetKcal)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp),
                )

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
