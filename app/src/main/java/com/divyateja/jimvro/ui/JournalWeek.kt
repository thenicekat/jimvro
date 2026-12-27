package com.divyateja.jimvro.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import kotlin.math.abs
import kotlin.math.roundToLong

@Composable
internal fun JournalWeek(today: LocalDate, selected: LocalDate, trainingDays: Set<LocalDate>, onSelect: (LocalDate) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    val locale = LocalConfiguration.current.locales[0]
    val weekdayStyle = if (LocalDensity.current.fontScale > 1.25f) TextStyle.NARROW else TextStyle.SHORT
    val spoken = remember(locale) { DateTimeFormatter.ofLocalizedDate(FormatStyle.FULL).withLocale(locale) }
    val heading = remember(locale, selected.year, today.year) {
        DateTimeFormatter.ofPattern(if (selected.year == today.year) "EEEE, d MMM" else "d MMM yyyy", locale)
    }
    val monday = selected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    val selectedIndex = selected.dayOfWeek.ordinal
    val currentDay by rememberUpdatedState(selected)
    val selectDay by rememberUpdatedState(onSelect)
    var scrubbing by remember { mutableStateOf(false) }
    var previousWeek by remember { mutableStateOf(monday) }
    val weekOffset = remember { Animatable(0f) }
    LaunchedEffect(monday) {
        val direction = monday.compareTo(previousWeek).coerceIn(-1, 1)
        previousWeek = monday
        weekOffset.snapTo(if (scrubbing) 0f else direction * if (rtl) -44f else 44f)
        weekOffset.animateTo(0f, tween(310, easing = FastOutSlowInEasing))
    }
    val selection = key(monday) {
        animateFloatAsState(
            targetValue = selectedIndex.toFloat(),
            animationSpec = if (scrubbing) snap() else tween(290, easing = FastOutSlowInEasing),
            label = "Calendar selection position",
        )
    }
    val selectionSettled by remember(selection, selectedIndex) {
        derivedStateOf { abs(selection.value - selectedIndex) < .18f }
    }
    fun changeDay(day: LocalDate) {
        if (day == currentDay) return
        haptics.selectionTick()
        selectDay(day)
    }
    Column(Modifier.fillMaxWidth()) {
        FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            itemVerticalAlignment = Alignment.CenterVertically) {
            Text(selected.format(heading), Modifier.clearAndSetSemantics { contentDescription = selected.format(spoken) },
                style = MaterialTheme.typography.headlineMedium)
            Row {
                IconButton(onClick = { changeDay(selected.minusWeeks(1)) }) { Icon(Icons.Outlined.ChevronLeft, "Previous week") }
                IconButton(onClick = { changeDay(minOf(today, selected.plusWeeks(1))) }, enabled = monday.plusDays(6) < today) {
                    Icon(Icons.Outlined.ChevronRight, "Next week")
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Box(Modifier.fillMaxWidth().clipToBounds().testTag("journal-week").pointerInput(today, haptics, rtl) {
            var origin = today
            var position = 0.0
            detectHorizontalDragGestures(
                onDragStart = { scrubbing = true; origin = currentDay; position = origin.toEpochDay().toDouble() },
                onDragEnd = { scrubbing = false },
                onDragCancel = { scrubbing = false; selectDay(origin) },
            ) { change, delta ->
                change.consume()
                val last = position.roundToLong()
                val movement = (if (rtl) -delta else delta) / (size.width / 7.0)
                position = (position - movement).coerceAtMost(today.toEpochDay().toDouble())
                if (position.roundToLong() != last) {
                    haptics.selectionTick()
                    selectDay(LocalDate.ofEpochDay(position.roundToLong()))
                }
            }
        }) {
            Row(
                Modifier.fillMaxWidth().selectableGroup()
                    .graphicsLayer { translationX = weekOffset.value.dp.toPx() }
                    .drawBehind {
                        val cellWidth = size.width / 7f
                        val position = selection.value
                        val visualPosition = if (rtl) 6f - position else position
                        val distance = abs(position - selectedIndex)
                        val topLeft = Offset(cellWidth * visualPosition, 0f)
                        val bounds = Size(cellWidth, size.height)
                        val corners = CornerRadius(12.dp.toPx())
                        drawRoundRect(
                            colors.secondary.copy(alpha = (1f - distance * 1.8f).coerceAtLeast(.16f)),
                            topLeft = topLeft,
                            size = bounds,
                            cornerRadius = corners,
                        )
                        if (distance > .18f) drawRoundRect(
                            colors.secondary.copy(alpha = .82f),
                            topLeft = topLeft + Offset(1.dp.toPx(), 1.dp.toPx()),
                            size = Size(bounds.width - 2.dp.toPx(), bounds.height - 2.dp.toPx()),
                            cornerRadius = CornerRadius(11.dp.toPx()),
                            style = Stroke(1.5.dp.toPx()),
                        )
                    },
            ) {
                repeat(7) { index ->
                    val day = monday.plusDays(index.toLong())
                    val active = day == selected
                    val logged = day in trainingDays
                    val enabled = day <= today
                    val filled = active && selectionSettled
                    val ink = when {
                        filled -> colors.onSecondary
                        day == today -> colors.secondary
                        enabled -> colors.onSurface
                        else -> colors.onSurfaceVariant.copy(alpha = .65f)
                    }
                    Column(
                        Modifier.weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .selectable(active, enabled = enabled, role = Role.RadioButton) { changeDay(day) }
                            .semantics {
                                contentDescription = day.format(spoken)
                                if (logged) stateDescription = "Workout on this day"
                            }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(day.dayOfWeek.getDisplayName(weekdayStyle, locale), Modifier.clearAndSetSemantics {},
                            style = MaterialTheme.typography.labelMedium, color = ink)
                        Text(day.dayOfMonth.toString(), Modifier.clearAndSetSemantics {}, color = ink,
                            style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        val dot = if (filled) colors.onSecondary else colors.secondary
                        Spacer(Modifier.size(4.dp).background(if (logged) dot else Color.Transparent, CircleShape))
                    }
                }
            }
        }
    }
}
