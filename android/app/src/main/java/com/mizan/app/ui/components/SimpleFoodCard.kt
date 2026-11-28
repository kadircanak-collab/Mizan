package com.mizan.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.mizan.app.domain.calculator.MetabolismCalculator
import com.mizan.app.domain.model.MealEntry
import com.mizan.app.domain.model.Sex
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MacroPalette
import com.mizan.app.ui.theme.MizanShapeTokens

@Composable
fun SimpleFoodCard(
    entry: MealEntry,
    onClick: (MealEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val mizanColors = LocalMizanColors.current

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MizanShapeTokens.Card,
        color = mizanColors.cardSurface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onClick(entry) }
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            FoodIconBadge(
                iconKey = entry.iconKey,
                size = 40.dp,
                cornerRadius = 12.dp,
            )

            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = entry.name,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = TurkishFormatter.formatQuantityUnit(entry.quantity, entry.unit),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${TurkishFormatter.formatKcal(entry.nutrition.calories)} kcal",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = mizanColors.macroProtein.accent, fontWeight = FontWeight.SemiBold)) {
                            append("P ")
                        }
                        append("${TurkishFormatter.formatMacroGrams(entry.nutrition.proteinG)} · ")
                        withStyle(SpanStyle(color = mizanColors.macroCarb.accent, fontWeight = FontWeight.SemiBold)) {
                            append("K ")
                        }
                        append("${TurkishFormatter.formatMacroGrams(entry.nutrition.carbsG)} · ")
                        withStyle(SpanStyle(color = mizanColors.macroFat.accent, fontWeight = FontWeight.SemiBold)) {
                            append("Y ")
                        }
                        append(TurkishFormatter.formatMacroGrams(entry.nutrition.fatG))
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SimpleFoodDetailSheet(
    entry: MealEntry,
    userSex: Sex,
    onDismiss: () -> Unit,
    onUpdateQuantity: (mealId: Int, newQuantity: Double, unit: String) -> Unit,
    onDelete: (mealId: Int) -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = false)
    val mizanColors = LocalMizanColors.current

    val stepSize = when (entry.unit.lowercase()) {
        "g", "gr", "ml" -> 10.0
        else -> 0.5
    }
    var currentQuantity by remember(entry.id) { mutableDoubleStateOf(entry.quantity) }
    val scaleFactor = if (entry.quantity > 0.0) currentQuantity / entry.quantity else 1.0
    val scaledNutrition = remember(entry.nutrition, scaleFactor) {
        entry.nutrition.scaledBy(scaleFactor)
    }
    val dailyRefs = remember(userSex) {
        MetabolismCalculator.microSpecsForSex(userSex).associate { it.key to it.dailyReference }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        shape = MizanShapeTokens.BottomSheet,
        containerColor = if (mizanColors.isDark) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.background
        },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Header: 48dp Icon + Title + Portion Stepper + Kcal
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                FoodIconBadge(
                    iconKey = entry.iconKey,
                    size = 48.dp,
                    cornerRadius = 14.dp,
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = entry.name,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "${TurkishFormatter.formatKcal(scaledNutrition.calories)} kcal • " +
                            "${TurkishFormatter.formatDecimal(entry.grams * scaleFactor, 0)} g",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // Portion Stepper Row
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MizanShapeTokens.Input,
                color = mizanColors.cardSurface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Porsiyon Miktarı",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                val next = (currentQuantity - stepSize).coerceAtLeast(stepSize)
                                currentQuantity = next
                            },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Remove,
                                contentDescription = "Miktarı azalt",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                        Text(
                            text = TurkishFormatter.formatQuantityUnit(currentQuantity, entry.unit),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        FilledTonalIconButton(
                            onClick = { currentQuantity += stepSize },
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = "Miktarı artır",
                                modifier = Modifier.size(18.dp),
                            )
                        }
                    }
                }
            }

            // 3 Macro Boxes
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                MacroDetailBox(
                    label = "Protein",
                    grams = scaledNutrition.proteinG,
                    palette = mizanColors.macroProtein,
                    modifier = Modifier.weight(1f),
                )
                MacroDetailBox(
                    label = "Karb",
                    grams = scaledNutrition.carbsG,
                    palette = mizanColors.macroCarb,
                    modifier = Modifier.weight(1f),
                )
                MacroDetailBox(
                    label = "Yağ",
                    grams = scaledNutrition.fatG,
                    palette = mizanColors.macroFat,
                    modifier = Modifier.weight(1f),
                )
            }

            // 8 Micronutrient Breakdown
            MicroNutrientMiniGrid(
                nutrition = scaledNutrition,
                title = "8 Temel Mikro Besin (Günlük Referans %)",
                containerColor = mizanColors.cardSurface,
                dailyReferences = dailyRefs,
            )

            // Bottom Actions: Sil & Güncelle
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                OutlinedButton(
                    onClick = {
                        onDelete(entry.id)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp),
                    shape = MizanShapeTokens.Button,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.error,
                    ),
                ) {
                    Text("Sil", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        onUpdateQuantity(entry.id, currentQuantity, entry.unit)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1.4f)
                        .height(50.dp),
                    shape = MizanShapeTokens.Button,
                ) {
                    Text("Güncelle", style = MaterialTheme.typography.labelLarge)
                }
            }
        }
    }
}

@Composable
private fun MacroDetailBox(
    label: String,
    grams: Double,
    palette: MacroPalette,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = palette.container,
    ) {
        Column(
            modifier = Modifier.padding(vertical = 10.dp, horizontal = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = palette.onContainer.copy(alpha = 0.8f),
            )
            Text(
                text = "${TurkishFormatter.formatDecimal(grams, 1)} g",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                color = palette.onContainer,
            )
        }
    }
}
