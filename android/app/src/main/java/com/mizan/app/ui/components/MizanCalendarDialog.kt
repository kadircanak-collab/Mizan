package com.mizan.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronLeft
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.mizan.app.domain.model.CalorieLightStatus
import com.mizan.app.domain.model.DayHistoryItem
import com.mizan.app.domain.util.TurkishFormatter
import com.mizan.app.ui.theme.LocalMizanColors
import com.mizan.app.ui.theme.MizanShapeTokens
import java.time.LocalDate
import java.time.YearMonth

/**
 * Custom Warm Minimalist monthly calendar dialog.
 * Displays a small dot on every day with logged meals, plus a green check (within/under target)
 * or red cross (over calorie limit) so users can see daily goal progress at a glance.
 */
@Composable
fun MizanCalendarDialog(
    selectedDate: LocalDate,
    loadMonthHistory: suspend (YearMonth) -> Map<LocalDate, DayHistoryItem>,
    onSelectDate: (LocalDate) -> Unit,
    onDismiss: () -> Unit,
) {
    val mizanColors = LocalMizanColors.current
    val today = remember { LocalDate.now() }
    var displayedMonth by remember { mutableStateOf(YearMonth.from(selectedDate)) }
    var monthHistory by remember { mutableStateOf<Map<LocalDate, DayHistoryItem>>(emptyMap()) }

    LaunchedEffect(displayedMonth) {
        monthHistory = loadMonthHistory(displayedMonth)
    }

    val firstOfMonth = displayedMonth.atDay(1)
    val leadingBlankCells = firstOfMonth.dayOfWeek.value - 1 // Monday = 1 -> 0 blanks
    val daysInMonth = displayedMonth.lengthOfMonth()
    val totalCells = ((leadingBlankCells + daysInMonth + 6) / 7) * 7
    val weekdayLabels = listOf("Pzt", "Sal", "Çar", "Per", "Cum", "Cmt", "Paz")

    val greenColor = mizanColors.idealDeficit.orbCore
    val redColor = mizanColors.overTarget.orbCore

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = MizanShapeTokens.HeroCard,
            color = mizanColors.cardSurface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            tonalElevation = 2.dp,
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Month navigation header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    IconButton(
                        onClick = { displayedMonth = displayedMonth.minusMonths(1) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronLeft,
                            contentDescription = "Önceki ay",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }

                    Text(
                        text = TurkishFormatter.formatMonthYearTr(firstOfMonth),
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )

                    IconButton(
                        onClick = { displayedMonth = displayedMonth.plusMonths(1) },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "Sonraki ay",
                            tint = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                }

                // Weekday headers
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdayLabels.forEach { label ->
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }

                // Calendar day grid (rows of 7)
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    for (rowStart in 0 until totalCells step 7) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            for (col in 0 until 7) {
                                val cellIndex = rowStart + col
                                val dayNum = cellIndex - leadingBlankCells + 1
                                if (dayNum !in 1..daysInMonth) {
                                    Spacer(
                                        modifier = Modifier
                                            .weight(1f)
                                            .aspectRatio(0.92f),
                                    )
                                } else {
                                    val date = displayedMonth.atDay(dayNum)
                                    val historyItem = monthHistory[date]
                                    val hasData = (historyItem?.mealCount ?: 0) > 0
                                    val isOverTarget = historyItem?.lightStatus == CalorieLightStatus.OVER_TARGET
                                    val isSelected = date == selectedDate
                                    val isToday = date == today

                                    CalendarDayCell(
                                        dayNumber = dayNum,
                                        isSelected = isSelected,
                                        isToday = isToday,
                                        hasData = hasData,
                                        isOverTarget = isOverTarget,
                                        greenColor = greenColor,
                                        redColor = redColor,
                                        onClick = {
                                            onSelectDate(date)
                                            onDismiss()
                                        },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                // Legend row explaining dot + green check + red cross
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                        )
                        Text(
                            text = "Veri girildi",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = greenColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Hedefte",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            tint = redColor,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = "Sınır aşıldı",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Bottom actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    TextButton(
                        onClick = {
                            onSelectDate(today)
                            onDismiss()
                        },
                    ) {
                        Text("Bugüne Git")
                    }
                    TextButton(onClick = onDismiss) {
                        Text("Kapat")
                    }
                }
            }
        }
    }
}

@Composable
private fun CalendarDayCell(
    dayNumber: Int,
    isSelected: Boolean,
    isToday: Boolean,
    hasData: Boolean,
    isOverTarget: Boolean,
    greenColor: Color,
    redColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bgColor = when {
        isSelected -> MaterialTheme.colorScheme.primaryContainer
        else -> Color.Transparent
    }
    val textColor = when {
        isSelected -> MaterialTheme.colorScheme.onPrimaryContainer
        isToday -> MaterialTheme.colorScheme.primary
        else -> MaterialTheme.colorScheme.onSurface
    }
    val borderMod = if (isToday && !isSelected) {
        Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(10.dp))
    } else {
        Modifier
    }

    Column(
        modifier = modifier
            .aspectRatio(0.86f)
            .clip(RoundedCornerShape(10.dp))
            .background(bgColor)
            .then(borderMod)
            .clickable(onClick = onClick)
            .padding(vertical = 3.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(
            text = dayNumber.toString(),
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isSelected || isToday) FontWeight.Bold else FontWeight.Medium,
            ),
            color = textColor,
        )

        if (hasData) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                // Small dot indicating data was logged on this day
                Box(
                    modifier = Modifier
                        .size(4.5.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                )
                // Green check (within/under target) or Red X (over target)
                Icon(
                    imageVector = if (isOverTarget) Icons.Rounded.Close else Icons.Rounded.Check,
                    contentDescription = if (isOverTarget) "Hedef aşıldı" else "Hedefte",
                    tint = if (isOverTarget) redColor else greenColor,
                    modifier = Modifier.size(12.dp),
                )
            }
        } else {
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
