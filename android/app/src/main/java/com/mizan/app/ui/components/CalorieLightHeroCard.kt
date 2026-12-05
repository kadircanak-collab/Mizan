package com.mizan.app.ui.components

import android.provider.Settings
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.CalorieStatus
import com.mizan.app.domain.model.MacroTargets
import com.mizan.app.domain.model.MicronutrientProgress
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MacroPalette
import com.mizan.app.ui.theme.MizanShapeTokens
import com.mizan.app.ui.theme.withTnum
import kotlin.math.roundToInt

/**
 * Mizan's signature ambient Calorie Light orb:
 * 2-layer Canvas with soft breathing radial glow (2800ms) and smooth 500ms semantic color transitions.
 * Respects system Reduce Motion / animator duration scale.
 */
@Composable
fun CalorieLightOrb(
    status: CalorieLightStatus,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    val mizanColors = LocalMizanColors.current
    val targetPalette = mizanColors.forStatus(status)
    val context = LocalContext.current

    val animationsEnabled = remember(context) {
        runCatching {
            Settings.Global.getFloat(
                context.contentResolver,
                Settings.Global.ANIMATOR_DURATION_SCALE,
                1f,
            ) > 0f
        }.getOrDefault(true)
    }

    val animatedCore by animateColorAsState(
        targetValue = targetPalette.orbCore,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "orb_core_color",
    )
    val animatedGlow by animateColorAsState(
        targetValue = targetPalette.orbGlow,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "orb_glow_color",
    )

    val breathScale: Float
    val breathAlpha: Float
    if (animationsEnabled) {
        val infiniteTransition = rememberInfiniteTransition(label = "calorie_orb_breath")
        val s by infiniteTransition.animateFloat(
            initialValue = 0.90f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "orb_scale",
        )
        val a by infiniteTransition.animateFloat(
            initialValue = 0.75f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "orb_alpha",
        )
        breathScale = s
        breathAlpha = a
    } else {
        breathScale = 1.0f
        breathAlpha = 0.90f
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxRadius = (this.size.minDimension / 2f) * breathScale
            val glowAlpha = (targetPalette.orbGlowMaxAlpha * breathAlpha).coerceIn(0f, 1f)

            // Outer radial breathing halo
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        animatedGlow.copy(alpha = glowAlpha),
                        animatedGlow.copy(alpha = glowAlpha * 0.45f),
                        Color.Transparent,
                    ),
                    center = center,
                    radius = maxRadius.coerceAtLeast(1f),
                ),
                radius = maxRadius,
                center = center,
            )

            // Inner core sphere (14.dp diameter -> 7.dp radius)
            val coreRadius = 7.dp.toPx()
            drawCircle(
                color = animatedCore,
                radius = coreRadius,
                center = center,
            )

            // Soft specular highlight (4.dp diameter -> 2.dp radius)
            drawCircle(
                color = Color.White.copy(alpha = 0.35f),
                radius = 2.dp.toPx(),
                center = Offset(center.x - 1.5.dp.toPx(), center.y - 1.5.dp.toPx()),
            )
        }
    }
}

/**
 * Dynamic calorie target progress bar with 600ms fill animation and overflow target marker.
 */
@Composable
fun CalorieDeficitProgressBar(
    consumedKcal: Double,
    targetKcal: Double,
    fillColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
    height: Dp = 10.dp,
) {
    val safeTarget = targetKcal.coerceAtLeast(1.0)
    val rawRatio = (consumedKcal / safeTarget).toFloat()
    val isOver = rawRatio > 1.0f

    val animatedFillColor by animateColorAsState(
        targetValue = fillColor,
        animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing),
        label = "bar_fill_color",
    )
    val animatedProgress by animateFloatAsState(
        targetValue = rawRatio.coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing),
        label = "bar_progress",
    )

    val markerFraction = if (isOver) {
        (safeTarget / consumedKcal.coerceAtLeast(safeTarget)).toFloat().coerceIn(0.45f, 0.92f)
    } else {
        1f
    }

    val markerColor = MaterialTheme.colorScheme.surface

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(height)
            .clip(MizanShapeTokens.ProgressBar),
    ) {
        val corner = CornerRadius(size.height / 2f, size.height / 2f)
        // Passive track
        drawRoundRect(
            color = trackColor,
            topLeft = Offset.Zero,
            size = size,
            cornerRadius = corner,
        )
        // Active fill
        if (animatedProgress > 0.005f) {
            val fillWidth = (size.width * animatedProgress).coerceAtLeast(size.height)
            drawRoundRect(
                color = animatedFillColor,
                topLeft = Offset.Zero,
                size = Size(width = fillWidth.coerceAtMost(size.width), height = size.height),
                cornerRadius = corner,
            )
        }
        // Target notch marker when user exceeded target
        if (isOver) {
            val markerX = size.width * markerFraction
            val markerW = 2.5.dp.toPx()
            drawRect(
                color = markerColor,
                topLeft = Offset(x = markerX - markerW / 2f, y = 0f),
                size = Size(width = markerW, height = size.height),
            )
        }
    }
}

@Composable
private fun MacroCompactColumn(
    label: String,
    consumed: Double,
    target: Double,
    palette: MacroPalette,
    modifier: Modifier = Modifier,
) {
    val progress = if (target > 0.0) (consumed / target).toFloat().coerceIn(0f, 1f) else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progress,
        animationSpec = tween(durationMillis = 550, easing = FastOutSlowInEasing),
        label = "macro_$label",
    )
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHighest

    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "${consumed.roundToInt()}/${target.roundToInt()}g",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(MizanShapeTokens.ProgressBar),
        ) {
            val r = CornerRadius(size.height / 2f, size.height / 2f)
            drawRoundRect(color = trackColor, size = size, cornerRadius = r)
            if (animatedProgress > 0.01f) {
                drawRoundRect(
                    color = palette.accent,
                    size = Size(size.width * animatedProgress, size.height),
                    cornerRadius = r,
                )
            }
        }
    }
}

@Composable
fun CalorieLightHeroCard(
    calorieStatus: CalorieStatus,
    totals: NutritionTotals,
    macroTargets: MacroTargets,
    micronutrients: List<MicronutrientProgress>,
    onOpenMicroSummary: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val mizanColors = LocalMizanColors.current
    val statusPalette = mizanColors.forStatus(calorieStatus.lightStatus)

    val animatedConsumed by animateIntAsState(
        targetValue = calorieStatus.consumedKcal.roundToInt(),
        animationSpec = tween(durationMillis = 450, easing = FastOutSlowInEasing),
        label = "hero_consumed_kcal",
    )

    val feedbackText = TurkishFormatter.calorieFeedbackMessage(calorieStatus)
    val badgeLabel = TurkishFormatter.calorieBadgeLabel(calorieStatus)

    val fiberPct = micronutrients.firstOrNull { it.key == "fiber_g" }?.percentOfDaily?.roundToInt() ?: 0
    val ironPct = micronutrients.firstOrNull { it.key == "iron_mg" }?.percentOfDaily?.roundToInt() ?: 0

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MizanShapeTokens.HeroCard,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = if (mizanColors.isDark) 0.dp else 1.dp,
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Top row: Breathing Calorie Light Orb + Consumed/Target + Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CalorieLightOrb(
                    status = calorieStatus.lightStatus,
                    size = 44.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text(
                            text = TurkishFormatter.formatInt(animatedConsumed),
                            style = MaterialTheme.typography.displayMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text(
                            text = "/ ${TurkishFormatter.formatKcal(calorieStatus.dailyCalorieTarget)} kcal",
                            style = MaterialTheme.typography.bodyMedium.withTnum(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(bottom = 5.dp),
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = feedbackText,
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                        color = statusPalette.badgeText,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                StatusBadgePill(
                    text = badgeLabel,
                    palette = statusPalette,
                )
            }

            // 2. Dynamic Calorie Deficit Progress Bar
            CalorieDeficitProgressBar(
                consumedKcal = calorieStatus.consumedKcal,
                targetKcal = calorieStatus.dailyCalorieTarget,
                fillColor = statusPalette.barFill,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                height = 10.dp,
            )

            // 3. 3-Column Compact Macro Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                MacroCompactColumn(
                    label = "Protein",
                    consumed = totals.proteinG,
                    target = macroTargets.proteinG,
                    palette = mizanColors.macroProtein,
                    modifier = Modifier.weight(1f),
                )
                MacroCompactColumn(
                    label = "Karb",
                    consumed = totals.carbsG,
                    target = macroTargets.carbsG,
                    palette = mizanColors.macroCarb,
                    modifier = Modifier.weight(1f),
                )
                MacroCompactColumn(
                    label = "Yağ",
                    consumed = totals.fatG,
                    target = macroTargets.fatG,
                    palette = mizanColors.macroFat,
                    modifier = Modifier.weight(1f),
                )
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
            )

            // 4. Daily 8 Micronutrients & 7-Day Summary Link
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MizanShapeTokens.Thumbnail)
                    .clickable(onClick = onOpenMicroSummary)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Haftalık / Aylık Analiz & Mikro",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.weight(1f))
                Text(
                    text = "Lif %$fiberPct • Demir %$ironPct",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Rounded.ChevronRight,
                    contentDescription = "Mikro besin detayına git",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
