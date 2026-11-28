package com.mizan.app.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.mizan.app.domain.model.NutritionTotals
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.theme.CalorieLightPalette
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MacroPalette
import com.mizan.app.ui.theme.MizanShapeTokens

@Composable
fun MacroPill(
    label: String,
    grams: Double,
    palette: MacroPalette,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = palette.container,
        shape = MizanShapeTokens.Chip,
    ) {
        Text(
            text = "$label ${TurkishFormatter.formatMacroGrams(grams)}",
            style = MaterialTheme.typography.labelMedium,
            color = palette.onContainer,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
        )
    }
}

@Composable
fun StatusBadgePill(
    text: String,
    palette: CalorieLightPalette,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = palette.badgeBg,
        shape = MizanShapeTokens.Chip,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
            color = palette.badgeText,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        )
    }
}

@Composable
fun OfflineStatusChip(
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        color = MaterialTheme.colorScheme.tertiaryContainer,
        shape = MizanShapeTokens.Chip,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.CloudOff,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = "Çevrimdışı mod",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer,
            )
        }
    }
}

/**
 * Reusable 2x4 grid displaying all 8 key micronutrients for a dish, ingredient, or simple food.
 */
@Composable
fun MicroNutrientMiniGrid(
    nutrition: NutritionTotals,
    title: String? = null,
    modifier: Modifier = Modifier,
    containerColor: Color = LocalMizanColors.current.cardSurface,
    dailyReferences: Map<String, Double>? = null,
) {
    val rows = listOf(
        Pair("Lif", "${TurkishFormatter.formatDecimal(nutrition.fiberG, 1)} g" to "fiber_g"),
        Pair("Şeker", "${TurkishFormatter.formatDecimal(nutrition.sugarG, 1)} g" to "sugar_g"),
        Pair("Sodyum", "${TurkishFormatter.formatDecimal(nutrition.sodiumMg, 0)} mg" to "sodium_mg"),
        Pair("Kalsiyum", "${TurkishFormatter.formatDecimal(nutrition.calciumMg, 0)} mg" to "calcium_mg"),
        Pair("Demir", "${TurkishFormatter.formatDecimal(nutrition.ironMg, 2)} mg" to "iron_mg"),
        Pair("C Vit", "${TurkishFormatter.formatDecimal(nutrition.vitaminCMg, 1)} mg" to "vitamin_c_mg"),
        Pair("D Vit", "${TurkishFormatter.formatDecimal(nutrition.vitaminDMcg, 2)} mcg" to "vitamin_d_mcg"),
        Pair("B12 Vit", "${TurkishFormatter.formatDecimal(nutrition.vitaminB12Mcg, 2)} mcg" to "vitamin_b12_mcg"),
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = containerColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!title.isNullOrBlank()) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            rows.chunked(2).forEach { pair ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    pair.forEach { (label, valAndKey) ->
                        val (valueStr, key) = valAndKey
                        val pctText = dailyReferences?.get(key)?.let { ref ->
                            if (ref > 0.0) {
                                val pct = ((nutrition.valueForMicroKey(key) / ref) * 100.0).toInt()
                                " (%$pct)"
                            } else {
                                ""
                            }
                        } ?: ""
                        Row(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Text(
                                text = "$valueStr$pctText",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MizanLoadingSkeleton(
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "mizan_shimmer")
    val alpha by transition.animateFloat(
        initialValue = 0.45f,
        targetValue = 0.85f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "skeleton_alpha",
    )
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = alpha)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(MizanShapeTokens.HeroCard)
                .background(baseColor),
        )
        repeat(3) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(74.dp)
                    .clip(MizanShapeTokens.Card)
                    .background(baseColor),
            )
        }
    }
}
