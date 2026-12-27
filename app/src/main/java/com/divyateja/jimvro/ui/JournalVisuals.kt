package com.divyateja.jimvro.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowOutward
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
internal fun WeekSummary(days: Int, summary: String?, target: Int?, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val compact = LocalDensity.current.fontScale > 1.2f
    Surface(onClick = hapticClick(onClick), shape = JournalPanel, color = colors.surface) {
        Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (target != null && !compact) {
                val fraction = animateFloatAsState((days.toFloat() / target).coerceIn(0f, 1f),
                    tween(420), label = "Training days")
                Box(Modifier.size(44.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { fraction.value }, modifier = Modifier.fillMaxSize(),
                        trackColor = colors.surfaceVariant, color = colors.secondary, strokeWidth = 4.dp)
                    Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(20.dp), tint = colors.secondary)
                }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val label = when (target) {
                    null -> "This week"
                    1 -> "Goal · 1 day this week"
                    else -> "Goal · $target days this week"
                }
                Text(label, style = MaterialTheme.typography.titleSmall, color = colors.onSurfaceVariant)
                Text(summary ?: "First session ahead", style = MaterialTheme.typography.titleMedium)
            }
            Icon(Icons.Outlined.ChevronRight, "View this month", tint = colors.onSurfaceVariant)
        }
    }
}

private const val GridWeeks = 18

@Composable
internal fun TrainingCalendarLink(
    today: LocalDate,
    days: Map<LocalDate, Int>,
    compact: Boolean = false,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val first = today.with(DayOfWeek.MONDAY).minusWeeks(GridWeeks - 1L)
    val bands = listOf(
        1..5 to colors.secondary.copy(alpha = .4f),
        6..12 to colors.secondary.copy(alpha = .7f),
        13..Int.MAX_VALUE to colors.secondary,
    )
    val cells = remember(today, days) {
        List(GridWeeks * 7) { index ->
            val day = first.plusDays(index.toLong())
            if (day > today) null else days[day] ?: 0
        }
    }
    val trained = cells.count { it != null && it > 0 }
    val count = if (trained == 1) "1 training day" else "$trained training days"
    val grid: @Composable (Modifier) -> Unit = { modifier ->
        Canvas(modifier.aspectRatio(GridWeeks / 7f)
            .semantics { contentDescription = "Last $GridWeeks weeks, $count. Each column starts on Monday. Stronger color means more sets. Outline marks today." }) {
            val pitch = size.width / GridWeeks
            val side = pitch * .8f
            val radius = CornerRadius(side * .24f)
            val square = Size(side, side)
            cells.forEachIndexed { index, sets ->
                if (sets == null) return@forEachIndexed
                val origin = Offset((index / 7 + .1f) * pitch, (index % 7 + .1f) * pitch)
                val fill = bands.firstOrNull { sets in it.first }?.second ?: colors.surfaceVariant
                drawRoundRect(fill, origin, square, radius)
                if (index == (GridWeeks - 1) * 7 + today.dayOfWeek.value - 1) {
                    drawRoundRect(if (sets == 0) colors.secondary else colors.onSurface, origin, square, radius, style = Stroke(1.5.dp.toPx()))
                }
            }
        }
    }
    if (compact) {
        val streak = remember(today, days) { trainingWeeks(today, days.keys) }
        HomeCalendarLink(streak, count.takeIf { trained > 0 }, onClick, grid)
        return
    }
    if (trained == 0) {
        JournalGroup {
            JournalLink("Calendar", Icons.Outlined.CalendarMonth, "Browse past sessions", onClick = onClick)
        }
        return
    }
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(locale) { DateTimeFormatter.ofPattern("d MMM", locale) }
    Surface(onClick = hapticClick(onClick), shape = JournalPanel, color = colors.surface) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Icon(Icons.Outlined.CalendarMonth, null, Modifier.size(24.dp), tint = colors.secondary)
                Column(Modifier.weight(1f)) {
                    Text("Calendar", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("$count · $GridWeeks weeks", style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
                Icon(Icons.Outlined.ChevronRight, null, tint = colors.onSurfaceVariant)
            }
            grid(Modifier.fillMaxWidth())
            FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                val style = MaterialTheme.typography.bodySmall.copy(color = colors.onSurfaceVariant)
                Text("${first.format(date)} – ${today.format(date)}", Modifier.padding(end = 8.dp), style = style)
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Sets", style = style)
                    bands.forEach { (range, color) ->
                        Box(Modifier.size(10.dp).background(color, RoundedCornerShape(2.dp)))
                        Text(if (range.last == Int.MAX_VALUE) "${range.first}+" else "${range.first}–${range.last}", style = style)
                    }
                }
            }
        }
    }
}

@Composable
private fun HomeCalendarLink(
    streak: Int,
    count: String?,
    onClick: () -> Unit,
    grid: @Composable (Modifier) -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = hapticClick(onClick), shape = JournalPanel, color = colors.surface) {
        BoxWithConstraints(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp)) {
            val stack = maxWidth < 270.dp || LocalDensity.current.fontScale > 1.3f
            if (stack) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    ActivityLabel(streak, count)
                    grid(Modifier.fillMaxWidth())
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                    ActivityLabel(streak, count)
                    grid(Modifier.weight(1f, fill = false).widthIn(max = 280.dp))
                }
            }
        }
    }
}

@Composable
private fun ActivityLabel(streak: Int, count: String?) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(if (streak > 0) "Streak" else "Activity", style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold)
            Icon(Icons.Outlined.ArrowOutward, "Open training calendar", Modifier.size(16.dp),
                tint = colors.onSurfaceVariant)
        }
        if (streak > 0) {
            Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(streak.toString(), Modifier.alignByBaseline(), style = MaterialTheme.typography.headlineMedium,
                    color = colors.secondary)
                Text(if (streak == 1) "week" else "weeks", Modifier.alignByBaseline(),
                    style = MaterialTheme.typography.titleSmall)
            }
        } else {
            Text(count ?: "Last $GridWeeks weeks",
                style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
    }
}

@Composable
internal fun NutritionReading(label: String, value: String, fraction: Float?, icon: ImageVector) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(56.dp), contentAlignment = Alignment.Center) {
            if (fraction != null) {
                val progress = animateFloatAsState(fraction.coerceIn(0f, 1f), tween(360), label = "Nutrition progress")
                CircularProgressIndicator(
                    progress = { progress.value },
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.secondary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeWidth = 4.dp,
                )
            }
            Icon(icon, null, Modifier.size(22.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value, style = MaterialTheme.typography.headlineMedium)
        }
    }
}
