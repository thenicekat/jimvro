package com.divyateja.jimvro.ui

import androidx.annotation.DrawableRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.divyateja.jimvro.R
import com.divyateja.jimvro.ui.theme.ClubDisplay
import com.divyateja.jimvro.ui.theme.LocalCoverAccent

@Composable
internal fun ClubTitle(title: String, @DrawableRes artwork: Int) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title.uppercase(), Modifier.weight(1f).semantics { heading() },
            fontFamily = ClubDisplay, fontSize = 42.sp, lineHeight = 42.sp, letterSpacing = (-.6).sp)
        Image(painterResource(artwork), null, Modifier.size(68.dp))
    }
}

// A narrow curved highlight runs through the weight. Keep the type side in shadow.
private fun Modifier.arcLight(accent: Color) = drawWithCache {
    val graphite = Color(0xFF191919)
    val arc = Brush.radialGradient(
        0f to graphite, .68f to Color(0xFF282828),
        .85f to lerp(graphite, accent, .20f), .935f to lerp(graphite, accent, .48f),
        .967f to accent, .978f to lerp(accent, Color.White, .86f),
        .992f to lerp(accent, Color.White, .38f), 1f to lerp(graphite, accent, .12f),
        center = Offset(size.width * .18f, -size.height * 1.58f), radius = size.height * 2.34f,
    )
    val shade = Brush.horizontalGradient(0f to graphite, .26f to graphite.copy(alpha = .94f),
        .72f to Color.Transparent)
    val base = Brush.verticalGradient(.52f to Color.Transparent, 1f to Color(0xFF101010))
    onDrawBehind {
        drawRect(arc)
        drawRect(base)
        drawRect(shade)
    }
}

@Composable
internal fun TrainingHighlights(title: String, detail: String?, resume: Boolean, onStart: () -> Unit) {
    val cover = LocalCoverAccent.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press = animateFloatAsState(if (pressed) 1f else 0f, tween(if (pressed) 85 else 210), label = "Lift press")
    val entrance = remember { Animatable(0f) }
    LaunchedEffect(Unit) { entrance.animateTo(1f, tween(440)) }
    BoxWithConstraints(Modifier.fillMaxWidth().graphicsLayer {
        scaleX = 1f - .024f * press.value
        scaleY = scaleX
    }.clip(JournalPanel).arcLight(cover.color)
        .clickable(interactionSource = interaction, indication = androidx.compose.foundation.LocalIndication.current,
            role = Role.Button, onClick = hapticClick(onStart))) {
        val scaled = LocalDensity.current.fontScale
        val compact = maxWidth < 336.dp || scaled > 1.08f
        val artWidth = (maxWidth * if (compact) .44f else .50f).coerceAtMost(if (compact) 139.dp else 219.dp)
        val typeWidth = maxWidth - artWidth - 38.dp
        val displaySize = when {
            resume -> 36f
            !title.contains('\n') -> 43f
            else -> 64f
        } * (typeWidth.value / 144f).coerceIn(.74f, 1.16f) / scaled.coerceAtLeast(1f)
        Image(painterResource(R.drawable.jimvro_spark), null,
            Modifier.align(if (compact) Alignment.TopEnd else Alignment.CenterEnd)
                .padding(end = 9.dp, top = if (compact) 10.dp else 0.dp)
                .size(artWidth).graphicsLayer {
                    val remaining = 1f - entrance.value
                    translationY = 20.dp.toPx() * remaining - 6.dp.toPx() * press.value
                    rotationZ = 6f * remaining - 4f * press.value
                    scaleX = 1f - .1f * remaining + .03f * press.value
                    scaleY = scaleX
                })
        Column(Modifier.padding(20.dp).heightIn(min = 186.dp), verticalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.width(typeWidth)) {
                Text(title.uppercase(), color = Color.White, fontFamily = ClubDisplay, fontSize = displaySize.sp,
                    letterSpacing = (-1).sp, lineHeight = (displaySize * .89f).sp, maxLines = 3,
                    overflow = TextOverflow.Ellipsis)
                if (detail != null) Text(detail, Modifier.padding(top = 6.dp), color = Color(0xFFE0E0E0),
                    style = MaterialTheme.typography.bodyMedium)
            }
            Spacer(Modifier.height(16.dp))
            Row(Modifier.background(cover.color, JournalControl).heightIn(min = 48.dp)
                .padding(horizontal = 13.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(if (resume) "Resume workout" else "Start workout", Modifier.weight(1f, fill = false),
                    color = cover.onColor, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                if (!resume && !compact) Icon(Icons.AutoMirrored.Filled.ArrowForward, null, Modifier.size(19.dp), tint = cover.onColor)
            }
        }
    }
}

@Composable
internal fun DailyActions(food: String, reading: String, onFood: () -> Unit, onMeasure: () -> Unit) {
    BoxWithConstraints(Modifier.fillMaxWidth().animateContentSize(tween(220))) {
        if (maxWidth < 330.dp || LocalDensity.current.fontScale > 1.15f || food.length > 28 || reading.length > 28) {
            JournalGroup {
                JournalLink("Log food", detail = food, trailingIcon = Icons.Outlined.Add, artwork = R.drawable.jimvro_food, onClick = onFood)
                JournalDivider()
                JournalLink("Measurement", detail = reading, trailingIcon = Icons.Outlined.Add, artwork = R.drawable.jimvro_body, onClick = onMeasure)
            }
        } else {
            Row(Modifier.height(IntrinsicSize.Max), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LogTile("Log food", food, R.drawable.jimvro_food, onFood)
                LogTile("Measurement", reading, R.drawable.jimvro_body, onMeasure)
            }
        }
    }
}

@Composable
private fun RowScope.LogTile(label: String, detail: String, @DrawableRes image: Int, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.weight(1f).fillMaxHeight().clip(JournalPanel).background(colors.surface)
        .clickable(role = Role.Button, onClick = hapticClick(onClick)).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Image(painterResource(image), null, Modifier.size(54.dp))
            Icon(Icons.Outlined.Add, null, Modifier.background(colors.surfaceVariant, CircleShape)
                .padding(7.dp).size(18.dp), tint = colors.secondary)
        }
        Spacer(Modifier.height(14.dp))
        Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
        Crossfade(detail, animationSpec = tween(FeedbackMotionMillis), label = "Log value") {
            Text(it, Modifier.padding(top = 3.dp), color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
        }
    }
}
