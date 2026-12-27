package com.divyateja.jimvro.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.divyateja.jimvro.ui.theme.ThemeMode

// The indicator moves in logical slots, so the row and its animation mirror together in RTL.
@Composable
private fun SlidingSelection(
    index: Int,
    count: Int,
    indicator: @Composable BoxScope.() -> Unit,
    content: @Composable RowScope.() -> Unit,
) {
    val position = animateFloatAsState(index.toFloat(), tween(260), label = "Selected slot")
    BoxWithConstraints(Modifier.fillMaxWidth()) {
        val slot = maxWidth / count
        val pixels = constraints.maxWidth.toFloat() / count
        Box(Modifier.matchParentSize()) {
            Box(Modifier.width(slot).fillMaxHeight().offset {
                androidx.compose.ui.unit.IntOffset((pixels * position.value).toInt(), 0)
            }, contentAlignment = Alignment.Center, content = indicator)
        }
        Row(Modifier.fillMaxWidth().selectableGroup(), content = content)
    }
}

@Composable
internal fun JournalNavigation(current: Destination, select: (Destination) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Surface(color = colors.surface, shadowElevation = 3.dp) {
        Box(Modifier.fillMaxWidth().navigationBarsPadding(), contentAlignment = Alignment.Center) {
            Box(Modifier.widthIn(max = 680.dp)) {
                SlidingSelection(current.ordinal, Destination.entries.size, indicator = {
                    Spacer(Modifier.align(Alignment.TopCenter).width(34.dp).height(3.dp).background(colors.secondary, CircleShape))
                }) {
                    Destination.entries.forEach { destination ->
                        val selected = current == destination
                        val lift = animateFloatAsState(if (selected) 1f else 0f, tween(220), label = "Tab emphasis")
                        val tint by animateColorAsState(if (selected) colors.secondary else colors.onSurfaceVariant,
                            tween(FeedbackMotionMillis), label = "Tab ink")
                        Column(
                            Modifier.weight(1f).selectable(selected, role = Role.Tab, onClick = { select(destination) })
                                .heightIn(min = 68.dp).padding(vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterVertically),
                        ) {
                            Icon(destination.icon, null, Modifier.size(23.dp).graphicsLayer {
                                scaleX = 1f + .1f * lift.value
                                scaleY = scaleX
                                translationY = -2.dp.toPx() * lift.value
                            }, tint = tint)
                            Text(destination.label, style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium, color = tint)
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AppearanceSelector(current: ThemeMode, select: (ThemeMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    val haptics = LocalHapticFeedback.current
    Box(Modifier.clip(JournalControl).background(colors.surfaceVariant).padding(4.dp)) {
        SlidingSelection(current.ordinal, ThemeMode.entries.size, indicator = {
            Spacer(Modifier.fillMaxSize().background(colors.surface, JournalControl))
        }) {
            ThemeMode.entries.forEach { mode ->
                val selected = current == mode
                Box(Modifier.weight(1f).clip(JournalControl).selectable(selected, role = Role.RadioButton, onClick = {
                    if (!selected) {
                        haptics.selectionTick()
                        select(mode)
                    }
                }).heightIn(min = 48.dp), contentAlignment = Alignment.Center) {
                    Text(mode.name.lowercase().replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (selected) colors.secondary else colors.onSurfaceVariant)
                }
            }
        }
    }
}
