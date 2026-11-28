package com.mizan.app.ui.components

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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.MealIngredient
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MizanShapeTokens

@Composable
fun CompositeDishCard(
    entry: MealEntry,
    onSaveAsTemplate: (MealEntry) -> Unit,
    onEdit: (MealEntry) -> Unit,
    onDelete: (MealEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mizanColors = LocalMizanColors.current
    val haptics = LocalHapticFeedback.current
    var expanded by remember(entry.id) { mutableStateOf(false) }

    // Expanded -> points DOWN (0°); Collapsed -> points UP (180°)
    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 0f else 180f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMediumLow,
        ),
        label = "composite_chevron",
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow,
                ),
            ),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // --- Collapsed Header Row ---
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        expanded = !expanded
                    }
                    .padding(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FoodIconBadge(
                    iconKey = entry.iconKey,
                    size = 40.dp,
                    cornerRadius = 12.dp,
                )

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = entry.name,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = CircleShape,
                        ) {
                            Text(
                                text = "${entry.ingredients.size} malzeme",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        MacroPill("P", entry.nutrition.proteinG, mizanColors.macroProtein)
                        MacroPill("K", entry.nutrition.carbsG, mizanColors.macroCarb)
                        MacroPill("Y", entry.nutrition.fatG, mizanColors.macroFat)
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${TurkishFormatter.formatKcal(entry.nutrition.calories)} kcal",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) "Malzemeleri gizle" else "Malzemeleri göster",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(20.dp)
                            .rotate(chevronRotation),
                    )
                }
            }

            // --- Expanded Accordion Content ---
            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) + fadeIn(tween(200)),
                exit = shrinkVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioNoBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                ) + fadeOut(tween(150)),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(mizanColors.nestedSurface),
                ) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )

                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // 1. Per-ingredient rows with vertical guide line
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            entry.ingredients.forEach { ingredient ->
                                IngredientBreakdownRow(ingredient = ingredient)
                            }
                        }

                        // 2. Dish Total 8 Micronutrients Box
                        MicroNutrientMiniGrid(
                            nutrition = entry.nutrition,
                            title = "Yemeğin Toplam Mikro Besinleri",
                            containerColor = mizanColors.cardSurface,
                        )

                        // 3. Action Buttons Row
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            TextButton(onClick = { onSaveAsTemplate(entry) }) {
                                Icon(
                                    imageVector = Icons.Rounded.BookmarkBorder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Tarife Kaydet",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.primary,
                                )
                            }
                            TextButton(onClick = { onEdit(entry) }) {
                                Icon(
                                    imageVector = Icons.Rounded.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Düzenle",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            TextButton(onClick = { onDelete(entry) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Sil",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun IngredientBreakdownRow(
    ingredient: MealIngredient,
) {
    var showFullMicros by remember(ingredient.id) { mutableStateOf(false) }
    val mizanColors = LocalMizanColors.current

    val microHighlights = remember(ingredient.nutrition) {
        buildList {
            val n = ingredient.nutrition
            if (n.fiberG > 0.05) add("Lif ${TurkishFormatter.formatDecimal(n.fiberG, 1)} g")
            if (n.ironMg > 0.05) add("Demir ${TurkishFormatter.formatDecimal(n.ironMg, 2)} mg")
            if (n.calciumMg > 5.0) add("Kalsiyum ${TurkishFormatter.formatDecimal(n.calciumMg, 0)} mg")
            if (n.vitaminDMcg > 0.05) add("D Vit ${TurkishFormatter.formatDecimal(n.vitaminDMcg, 1)} mcg")
            if (n.vitaminB12Mcg > 0.05) add("B12 ${TurkishFormatter.formatDecimal(n.vitaminB12Mcg, 2)} mcg")
            if (n.vitaminCMg > 0.5) add("C Vit ${TurkishFormatter.formatDecimal(n.vitaminCMg, 1)} mg")
            if (n.sodiumMg > 20.0) add("Sodyum ${TurkishFormatter.formatDecimal(n.sodiumMg, 0)} mg")
        }.take(4).joinToString(" • ")
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .clip(RoundedCornerShape(10.dp))
            .clickable { showFullMicros = !showFullMicros }
            .padding(start = 6.dp, top = 2.dp, bottom = 2.dp),
    ) {
        // Vertical 2dp guide line
        Box(
            modifier = Modifier
                .width(2.dp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.outlineVariant),
        )
        Spacer(modifier = Modifier.width(10.dp))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "${TurkishFormatter.formatQuantityUnit(ingredient.quantity, ingredient.unit)} ${ingredient.name}",
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${TurkishFormatter.formatKcal(ingredient.nutrition.calories)} kcal",
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Text(
                text = "P ${TurkishFormatter.formatDecimal(ingredient.nutrition.proteinG, 1)}g • " +
                    "K ${TurkishFormatter.formatDecimal(ingredient.nutrition.carbsG, 1)}g • " +
                    "Y ${TurkishFormatter.formatDecimal(ingredient.nutrition.fatG, 1)}g" +
                    " (${TurkishFormatter.formatDecimal(ingredient.grams, 0)} g)",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (microHighlights.isNotEmpty() && !showFullMicros) {
                Text(
                    text = microHighlights,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.tertiary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            AnimatedVisibility(visible = showFullMicros) {
                MicroNutrientMiniGrid(
                    nutrition = ingredient.nutrition,
                    title = "${ingredient.name} — 8 Mikro Besin",
                    containerColor = mizanColors.cardSurface,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}
