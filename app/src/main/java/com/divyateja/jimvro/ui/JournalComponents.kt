package com.divyateja.jimvro.ui

import android.os.Build
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

internal val JournalPanel = RoundedCornerShape(20.dp)
internal val JournalControl = RoundedCornerShape(14.dp)
internal val JournalGutter = 20.dp
internal const val FeedbackMotionMillis = 180

internal fun HapticFeedback.selectionTick() {
    // Android 14 introduced the dedicated segment-selection effect.
    performHapticFeedback(if (Build.VERSION.SDK_INT >= 34) HapticFeedbackType.SegmentTick else HapticFeedbackType.KeyboardTap)
}

@Composable
internal fun hapticClick(onClick: () -> Unit): () -> Unit {
    val haptics = LocalHapticFeedback.current
    return {
        haptics.performHapticFeedback(HapticFeedbackType.VirtualKey)
        onClick()
    }
}

@Composable
internal fun JournalAction(
    label: String,
    modifier: Modifier = Modifier,
    icon: ImageVector? = Icons.Outlined.Add,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale = animateFloatAsState(
        targetValue = if (pressed) .96f else 1f,
        animationSpec = tween(if (pressed) 70 else FeedbackMotionMillis),
        label = "Primary action press",
    )
    Button(
        onClick = hapticClick(onClick),
        enabled = enabled,
        modifier = modifier.heightIn(min = 52.dp).graphicsLayer {
            scaleX = scale.value
            scaleY = scale.value
        },
        interactionSource = interaction,
        shape = JournalControl,
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.secondary,
            contentColor = MaterialTheme.colorScheme.onSecondary,
        ),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
    ) {
        if (icon != null) {
            Icon(icon, null, Modifier.size(20.dp))
            Spacer(Modifier.width(8.dp))
        }
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}

@Composable
internal fun JournalHeading(title: String, modifier: Modifier = Modifier) {
    Text(title, modifier.semantics { heading() }, style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.SemiBold)
}

@Composable
internal fun JournalGroup(content: @Composable ColumnScope.() -> Unit) {
    Column(
        Modifier.fillMaxWidth().clip(JournalPanel).background(MaterialTheme.colorScheme.surface),
        content = content,
    )
}

@Composable
internal fun JournalDivider() {
    HorizontalDivider(Modifier.padding(start = 56.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = .65f))
}

@Composable
internal fun JournalLink(
    title: String,
    icon: ImageVector? = null,
    detail: String? = null,
    trailingIcon: ImageVector = Icons.Outlined.ChevronRight,
    actionLabel: String? = null,
    @DrawableRes artwork: Int? = null,
    onClick: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Surface(onClick = hapticClick(onClick), color = colors.surface, contentColor = colors.onSurface) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = if (artwork != null) 56.dp else 66.dp)
                .padding(horizontal = 16.dp, vertical = if (artwork != null) 8.dp else 12.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (artwork != null) Image(painterResource(artwork), null, Modifier.size(40.dp))
            else if (icon != null) Icon(icon, null, Modifier.size(23.dp), tint = colors.onSurfaceVariant)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(if (artwork != null) 2.dp else 4.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (detail != null) Crossfade(detail, animationSpec = tween(FeedbackMotionMillis), label = "Journal detail") {
                    Text(it, style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant)
                }
            }
            if (actionLabel == null) {
                Icon(trailingIcon, null, Modifier.size(22.dp), tint = if (trailingIcon == Icons.Outlined.Add) colors.secondary else colors.onSurfaceVariant)
            } else {
                Text(actionLabel, style = MaterialTheme.typography.labelLarge, color = colors.secondary)
            }
        }
    }
}

@Composable
internal fun EmptyJournal(icon: ImageVector, title: String, hint: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
            Icon(icon, null, Modifier.padding(12.dp).size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Text(hint, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
