package com.divyateja.jimvro.ui

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.ClipData
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.graphics.toArgb
import com.divyateja.jimvro.R
import com.divyateja.jimvro.domain.Movement
import android.graphics.Paint
import android.content.pm.PackageManager
import android.os.Build
import android.os.SystemClock
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.ChevronLeft
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material3.Button
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.divyateja.jimvro.AppViewModel
import com.divyateja.jimvro.data.ExerciseEntity
import com.divyateja.jimvro.data.PreviousSet
import com.divyateja.jimvro.data.WorkoutEntity
import com.divyateja.jimvro.data.WorkoutSetDetail
import com.divyateja.jimvro.domain.GhostWorkout
import com.divyateja.jimvro.domain.progressionSuggestion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun WorkoutTrackerScreen(viewModel: AppViewModel, workoutId: Long, settings: AppSettings, onGeminiKey: () -> Unit, onBack: () -> Unit) {
    val workout by remember(viewModel, workoutId) { viewModel.workout(workoutId) }
        .collectAsStateWithLifecycle(initialValue = null)
    val sets by remember(viewModel, workoutId) { viewModel.workoutSets(workoutId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val groups = remember(sets) { sets.groupBy { it.exerciseId }.values.toList() }
    val pagerState = rememberPagerState(pageCount = { groups.size.coerceAtLeast(1) })
    var swappingId by remember(workoutId) { mutableStateOf<Long?>(null) }
    var showAddExercise by remember { mutableStateOf(false) }
    var formCheck by remember(workoutId) { mutableStateOf<Movement?>(null) }
    var showSummary by remember { mutableStateOf(false) }
    var confirmFinish by remember { mutableStateOf(false) }
    var showSaveTemplate by remember { mutableStateOf(false) }
    var templateName by remember { mutableStateOf("") }
    var editingFinished by remember { mutableStateOf(false) }
    var showDurationEdit by remember { mutableStateOf(false) }
    var pendingSetDelete by remember { mutableStateOf<Long?>(null) }
    var editingMuscleGroup by remember { mutableStateOf<Pair<Long, String>?>(null) }
    var restUntil by rememberSaveable(workoutId) { mutableLongStateOf(0L) }
    var restDurationMs by rememberSaveable(workoutId) { mutableLongStateOf(0L) }
    var prMessage by remember { mutableStateOf<String?>(null) }
    var announcedPrSets by remember { mutableStateOf(emptySet<Long>()) }
    var pendingExerciseId by remember { mutableStateOf<Long?>(null) }
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val currentHaptics by rememberUpdatedState(haptics)
    var askedForNotifications by rememberSaveable(workoutId) { mutableStateOf(false) }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    val scope = rememberCoroutineScope()
    val goToExercise: (Int) -> Unit = { target ->
        scope.launch { pagerState.animateScrollToPage(target.coerceIn(0, (groups.size - 1).coerceAtLeast(0))) }
    }
    LaunchedEffect(groups, pendingExerciseId) {
        val target = groups.indexOfFirst { it.first().exerciseId == pendingExerciseId }
        if (target >= 0) {
            pagerState.scrollToPage(target)
            pendingExerciseId = null
        }
    }
    LaunchedEffect(groups.size) {
        if (groups.isNotEmpty() && pagerState.currentPage > groups.lastIndex) {
            pagerState.scrollToPage(groups.lastIndex)
        }
    }
    LaunchedEffect(prMessage) {
        if (prMessage != null) {
            delay(4_000)
            prMessage = null
        }
    }

    val totalVolume = remember(sets) {
        sets.sumOf { if (it.isCompleted) (it.reps ?: 0) * (it.weightKg ?: 0.0) else 0.0 }
    }
    val completed = remember(sets) { sets.count { it.isCompleted } }
    val finished = workout?.finishedAt != null
    if (!finished) formCheck?.let { movement ->
        FormCheckDialog(movement, settings.geminiApiKey, onGeminiKey, onDismiss = { formCheck = null })
    }
    LaunchedEffect(showSummary, finished) {
        if (finished) {
            restUntil = 0L
            if (showSummary) currentHaptics.performHapticFeedback(HapticFeedbackType.Confirm)
        }
    }
    // On resume, reopen the last lift instead of sending the lifter back to the first exercise.
    var restoredPage by rememberSaveable(workoutId) { mutableStateOf(false) }
    LaunchedEffect(workout, groups.size) {
        if (!restoredPage && !finished && workout?.flexibleFocus != null && groups.isNotEmpty()) {
            pagerState.scrollToPage(groups.lastIndex)
            restoredPage = true
        }
    }
    val canEdit = !finished || editingFinished
    val sharePalette = MaterialTheme.colorScheme
    val shareWorkout = { shareWorkoutImage(context, sharePalette, settings, workout?.name ?: "Workout", formatDateForDisplay(workout?.performedOn.orEmpty()), workout.elapsedSeconds(), completed, totalVolume, groups) }

    Column(Modifier.fillMaxSize()) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxWidth().weight(1f),
            key = { page -> groups.getOrNull(page)?.firstOrNull()?.exerciseId ?: -1L },
        ) { page ->
        val current = groups.getOrNull(page)
        val exerciseName = current?.first()?.exerciseName
        val movement = remember(exerciseName) { exerciseName?.let(Movement::forExercise) }
        LazyColumn(
            state = rememberLazyListState(),
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 20.dp, top = 8.dp, end = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onBack, contentPadding = PaddingValues(horizontal = 0.dp)) {
                        Icon(Icons.Outlined.ArrowBack, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Back")
                    }
                    Spacer(Modifier.weight(1f))
                    if (!finished && movement != null) {
                        TextButton(onClick = { formCheck = movement }) {
                            Icon(Icons.Outlined.Videocam, null, Modifier.size(20.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Form check")
                        }
                    }
                    if (finished) {
                        TextButton(onClick = {
                            templateName = workout?.name ?: "Workout"
                            showSaveTemplate = true
                        }) { Text("Save template") }
                        IconButton(onClick = shareWorkout) { Icon(Icons.Outlined.Share, "Share workout") }
                        IconButton(onClick = { editingFinished = !editingFinished }) {
                            Icon(if (editingFinished) Icons.Outlined.Check else Icons.Outlined.Edit,
                                if (editingFinished) "Finish editing" else "Edit workout")
                        }
                    }
                }
                Text(workout?.name ?: "Workout", style = MaterialTheme.typography.headlineLarge)
                Text(formatDateForDisplay(workout?.performedOn.orEmpty()), style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                SessionClock(workout, completed, totalVolume.weightLabel(settings),
                    onEditTime = if (editingFinished) ({ showDurationEdit = true }) else null)
            }
        }

        if (current == null) {
            item {
                EmptyWorkoutCard { showAddExercise = true }
            }
        } else {
            item {
                ExerciseHeader(
                    name = current.first().exerciseName,
                    muscleGroup = current.first().muscleGroup,
                    position = page + 1,
                    count = groups.size,
                    canGoBack = page > 0,
                    canGoForward = page < groups.lastIndex,
                    onBack = { goToExercise(page - 1) },
                    onForward = { goToExercise(page + 1) },
                    onEditMuscleGroup = { editingMuscleGroup = current.first().exerciseId to current.first().muscleGroup },
                )
                if (!finished) ExerciseTools(
                    exercise = current.first(),
                    canSwap = current.any { !it.isCompleted },
                    onSwap = { swappingId = current.first().exerciseId },
                    onSaveSetup = { viewModel.saveMachineSetup(current.first().exerciseId, it) },
                )
            }
            item {
                PreviousPerformance(
                    current = current,
                    viewModel = viewModel,
                    workoutId = workoutId,
                    exerciseId = current.first().exerciseId,
                    targetRepLow = current.first().targetRepLow,
                    targetRepHigh = current.first().targetRepHigh,
                    settings = settings,
                )
            }
            val nextSetId = current.firstOrNull { !it.isCompleted }?.id
            current.forEachIndexed { rowIndex, set ->
                item(key = set.id) {
                    TrackerSetRow(
                        set = set,
                        settings = settings,
                        showLabels = rowIndex == 0,
                        readOnly = !canEdit,
                        isNext = canEdit && set.id == nextSetId,
                        onUpdate = { reps, weight -> viewModel.updateSet(set.id, reps, weight, set.rpe) },
                        onSetType = { viewModel.updateSetType(set.id, it) },
                        onComplete = { reps, weightKg ->
                            val save = viewModel.completeSet(set.id, reps, weightKg)
                            if (!finished && settings.restSeconds > 0) {
                                restDurationMs = settings.restSeconds * 1_000L
                                restUntil = SystemClock.elapsedRealtime() + restDurationMs
                            }
                            scope.launch {
                                save.join()
                                if (save.isCancelled) return@launch
                                val record = !finished && set.setType == "working" && weightKg != null && weightKg > 0 &&
                                    set.id !in announcedPrSets && viewModel.isWeightPersonalRecord(set.exerciseId, set.id, weightKg)
                                if (record && set.id !in announcedPrSets) {
                                    announcedPrSets = announcedPrSets + set.id
                                    prMessage = "${set.exerciseName} · ${weightKg.weightLabel(settings)} × $reps"
                                    currentHaptics.performHapticFeedback(HapticFeedbackType.Confirm)
                                } else {
                                    currentHaptics.performHapticFeedback(HapticFeedbackType.ToggleOn)
                                }
                            }
                            if (!finished && settings.restSeconds > 0 && !askedForNotifications &&
                                Build.VERSION.SDK_INT >= 33 && ContextCompat.checkSelfPermission(context,
                                    Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
                            ) {
                                askedForNotifications = true
                                notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                        },
                        onUncomplete = { viewModel.uncompleteSet(set.id) },
                        onDelete = { pendingSetDelete = set.id },
                    )
                }
            }
            if (canEdit) item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    TextButton(
                        onClick = { viewModel.appendSet(workoutId, current.first().exerciseId) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Outlined.Add, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(5.dp))
                        Text("Blank set")
                    }
                    val last = current.last()
                    if (last.reps != null || last.weightKg != null) {
                        Button(
                            onClick = { viewModel.appendSet(workoutId, last.exerciseId, last.reps, last.weightKg) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.surfaceVariant, contentColor = MaterialTheme.colorScheme.onSurface),
                        ) { Text("Repeat last", fontWeight = FontWeight.Normal) }
                    }
                }
            }
            if (canEdit) item {
                if (page < groups.lastIndex) {
                    TextButton(
                        onClick = {
                            viewModel.setSuperset(
                                workoutId,
                                listOf(current.first().exerciseId, groups[page + 1].first().exerciseId),
                                page + 1,
                            )
                        },
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Pair with next as superset") }
                }
                TextButton(onClick = { showAddExercise = true }, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Outlined.Add, null)
                    Spacer(Modifier.width(6.dp))
                    Text("Add exercise")
                }
            }
        }
        }
        }
        workout?.takeIf { !finished && it.flexibleFocus != null }?.let { session ->
            NextLift(viewModel, session, sets) { pendingExerciseId = it }
        }
        if (!finished) prMessage?.let { PersonalRecordNotice(it) }
        if (!finished && restUntil > 0L) {
            RestCountdown(
                deadline = restUntil,
                restDurationMs = restDurationMs,
                onExtend = { restDurationMs += 30_000L; restUntil += 30_000L },
                onSkip = { restUntil = 0L },
                onElapsed = { deadline ->
                    if (restUntil == deadline && workout?.finishedAt == null) {
                        restUntil = 0L
                        currentHaptics.performHapticFeedback(HapticFeedbackType.Confirm)
                        notifyRestComplete(context)
                    }
                },
            )
        }
        if (!finished) Row(
            Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (workout?.flexibleFocus != null) {
                val lifts = sets.filter { it.isCompleted }.distinctBy { it.exerciseId }.size
                Text("$lifts ${if (lifts == 1) "lift" else "lifts"} · $completed ${if (completed == 1) "set" else "sets"}",
                    Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
            } else Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Text("$completed/${sets.size} sets", style = MaterialTheme.typography.titleSmall)
                val progress = animateFloatAsState(completed.toFloat() / sets.size.coerceAtLeast(1),
                    tween(340), label = "Session progress")
                LinearProgressIndicator(progress = { progress.value }, modifier = Modifier.fillMaxWidth(),
                    color = MaterialTheme.colorScheme.secondary, trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    drawStopIndicator = {})
            }
            Button(
                onClick = {
                    if (sets.any { !it.isCompleted }) confirmFinish = true
                    else { viewModel.finishWorkout(workoutId); showSummary = true }
                },
                enabled = sets.isNotEmpty(),
                modifier = Modifier.heightIn(min = 50.dp),
                shape = JournalControl,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary,
                    contentColor = MaterialTheme.colorScheme.onSecondary),
                contentPadding = PaddingValues(horizontal = 20.dp),
            ) { Text("Finish workout") }
        }
    }

    if (!finished) swappingId?.let { sourceId ->
        SwapExerciseDialog(viewModel, workoutId, sourceId, sets,
            onDismiss = { swappingId = null },
            onSwapped = { pendingExerciseId = it; swappingId = null })
    }
    if (canEdit && showAddExercise) {
        val exercises by viewModel.exercises.collectAsStateWithLifecycle()
        val recentExercises by viewModel.recentExercises.collectAsStateWithLifecycle()
        AddExerciseSheet(
            exercises = exercises,
            recentExercises = recentExercises,
            onToggleFavorite = viewModel::toggleFavorite,
            onCreateExercise = viewModel::findOrCreateExercise,
            onDeleteExercise = viewModel::deleteExercise,
            onDismiss = { showAddExercise = false },
            onAdd = { exerciseId, reps, weight ->
                pendingExerciseId = exerciseId
                viewModel.appendSet(workoutId, exerciseId, reps, weight?.storageWeight(settings), prefillFromHistory = true)
                showAddExercise = false
            },
        )
    }
    if (confirmFinish) {
        val remaining = sets.count { !it.isCompleted }
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text("Finish with $remaining set${if (remaining == 1) "" else "s"} unlogged?") },
            text = { Text("Only completed sets count toward your totals.") },
            confirmButton = { TextButton(onClick = {
                confirmFinish = false
                viewModel.finishWorkout(workoutId)
                showSummary = true
            }) { Text("Finish workout") } },
            dismissButton = { TextButton(onClick = { confirmFinish = false }) { Text("Keep training") } },
        )
    }
    if (showSummary && finished) {
        AlertDialog(
            onDismissRequest = { showSummary = false },
            containerColor = MaterialTheme.colorScheme.surface,
            icon = {
                val reveal = remember { Animatable(0f) }
                LaunchedEffect(Unit) { reveal.animateTo(1f, tween(480)) }
                Box(Modifier.size(60.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(progress = { reveal.value }, modifier = Modifier.fillMaxSize(),
                        trackColor = MaterialTheme.colorScheme.surfaceVariant, color = MaterialTheme.colorScheme.secondary, strokeWidth = 4.dp)
                    Icon(Icons.Outlined.Check, null, Modifier.size(32.dp).graphicsLayer {
                        alpha = reveal.value
                        scaleX = .74f + .26f * reveal.value
                        scaleY = scaleX
                    }, tint = MaterialTheme.colorScheme.secondary)
                }
            },
            title = { Text("Workout complete") },
            text = {
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("${completed.setCountLabel()} logged", style = MaterialTheme.typography.titleMedium)
                    Text("${workout.elapsedSeconds().sessionDuration()} · ${totalVolume.weightLabel(settings)} volume",
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            },
            confirmButton = { TextButton(onClick = { showSummary = false; onBack() }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { showSummary = false }) { Text("View workout") } },
        )
    }
    if (showSaveTemplate) {
        AlertDialog(
            onDismissRequest = { showSaveTemplate = false },
            title = { Text("Save as template") },
            text = { OutlinedTextField(templateName, { templateName = it }, label = { Text("Template name") }) },
            confirmButton = { TextButton(onClick = {
                viewModel.createTemplateFromWorkout(workoutId, templateName.trim())
                showSaveTemplate = false
            }, enabled = templateName.isNotBlank()) { Text("Save") } },
            dismissButton = { TextButton(onClick = { showSaveTemplate = false }) { Text("Cancel") } },
        )
    }
    if (showDurationEdit) {
        workout?.let { w ->
            DurationEditDialog(
                currentSeconds = w.elapsedSeconds(),
                onDismiss = { showDurationEdit = false },
                onConfirm = { newSeconds ->
                    viewModel.updateWorkoutDuration(workoutId, w.createdAt, newSeconds)
                    showDurationEdit = false
                },
            )
        }
    }
    pendingSetDelete?.let { id -> ConfirmDeleteDialog("Delete set?", "This set will be removed from the workout.", { pendingSetDelete = null }) { viewModel.deleteSet(id); pendingSetDelete = null } }
    editingMuscleGroup?.let { (exerciseId, current) ->
        MuscleGroupPickerSheet(
            current = current,
            onDismiss = { editingMuscleGroup = null },
            onSelect = { group ->
                viewModel.updateMuscleGroup(exerciseId, group)
                editingMuscleGroup = null
            },
        )
    }
}

@Composable
private fun PersonalRecordNotice(message: String) {
    val colors = MaterialTheme.colorScheme
    val gold = if (colors.surface.luminance() < .5f) Color(0xFFE8C475) else Color(0xFF795109)
    val reveal = remember(message) { Animatable(0f) }
    LaunchedEffect(message) { reveal.animateTo(1f, tween(FeedbackMotionMillis)) }
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer { alpha = reveal.value }
            .background(colors.surface)
            .semantics { liveRegion = LiveRegionMode.Polite }
            .padding(horizontal = 20.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("New PR", style = MaterialTheme.typography.labelLarge, color = gold)
        Text(message, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
    }
}

private fun shareWorkoutImage(context: Context, palette: androidx.compose.material3.ColorScheme, settings: AppSettings, name: String, date: String, seconds: Long, completed: Int, volumeKg: Double, groups: List<List<WorkoutSetDetail>>) {
    val logged = groups.mapNotNull { exerciseSets ->
        exerciseSets.filter { it.isCompleted }.takeIf { it.isNotEmpty() }?.let { sets ->
            exerciseSets.first().exerciseName to sets.joinToString("  ·  ") { set ->
                listOfNotNull(set.reps?.let { "$it reps" }, set.weightKg?.weightLabel(settings)).joinToString(" × ")
            }
        }
    }
    val bitmap = Bitmap.createBitmap(1080, 430 + logged.size * 140, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bitmap)
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = context.resources.getFont(R.font.barlow_extrabold) }
    canvas.drawColor(palette.background.toArgb())
    paint.color = palette.secondary.toArgb(); paint.textSize = 30f; paint.letterSpacing = 0f
    canvas.drawText("jimvro", 72f, 88f, paint)
    paint.typeface = context.resources.getFont(R.font.barlow_semibold)
    paint.color = palette.onSurface.toArgb(); paint.textSize = 58f; paint.letterSpacing = 0f
    canvas.drawText(name.take(30), 72f, 168f, paint)
    paint.typeface = context.resources.getFont(R.font.barlow_regular)
    paint.color = palette.onSurfaceVariant.toArgb(); paint.textSize = 28f
    canvas.drawText("$date · ${seconds.sessionDuration()}", 72f, 218f, paint)
    paint.color = palette.onSurface.toArgb(); paint.textSize = 36f
    canvas.drawText("${completed.setCountLabel()}  ·  ${volumeKg.weightLabel(settings)} volume", 72f, 298f, paint)
    var y = 390f
    logged.forEach { (exercise, sets) ->
        paint.color = palette.onSurface.toArgb(); paint.textSize = 32f
        canvas.drawText(exercise.take(42), 72f, y, paint)
        paint.color = palette.onSurfaceVariant.toArgb(); paint.textSize = 25f
        canvas.drawText(sets.take(70), 72f, y + 40f, paint)
        y += 140f
    }
    val output = java.io.File(context.cacheDir, "jimvro-workout.png")
    output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.provider", output)
    context.startActivity(Intent.createChooser(Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        clipData = ClipData.newRawUri("workout", uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }, "Share workout"))
}

@Composable
private fun RestCountdown(
    deadline: Long,
    restDurationMs: Long,
    onExtend: () -> Unit,
    onSkip: () -> Unit,
    onElapsed: (Long) -> Unit,
) {
    var restLeftMs by remember(deadline) { mutableLongStateOf(deadline - SystemClock.elapsedRealtime()) }
    LaunchedEffect(deadline) {
        while (restLeftMs > 0L) {
            delay((restLeftMs - 1L) % 1_000L + 1L)
            restLeftMs = deadline - SystemClock.elapsedRealtime()
        }
        onElapsed(deadline)
    }
    if (restLeftMs <= 0L) return
    val restRemaining = (restLeftMs + 999L) / 1_000L
    Row(
        Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(start = 16.dp, end = 6.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        val restProgress = animateFloatAsState(
            targetValue = (restLeftMs.toFloat() / restDurationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
            animationSpec = tween(880, easing = LinearEasing),
            label = "Rest progress",
        )
        val colors = MaterialTheme.colorScheme
        CircularProgressIndicator(
            progress = { restProgress.value },
            modifier = Modifier.size(26.dp).clearAndSetSemantics {},
            color = colors.secondary,
            trackColor = colors.outlineVariant,
            strokeWidth = 2.dp,
            gapSize = 0.dp,
        )
        Column(Modifier.weight(1f).padding(start = 6.dp)) {
            Text("Rest", style = MaterialTheme.typography.labelMedium, color = colors.onSurfaceVariant)
            Text("%d:%02d".format(restRemaining / 60, restRemaining % 60), Modifier.testTag("rest-clock"),
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = colors.onSurface)
        }
        TextButton(onClick = onExtend) { Text("+30s") }
        TextButton(onClick = onSkip) { Text("Skip") }
    }
}

private fun WorkoutEntity?.elapsedSeconds(): Long {
    if (this == null) return 0L
    return ((finishedAt ?: System.currentTimeMillis()) - createdAt).coerceAtLeast(0L) / 1_000L
}

@Composable
private fun SessionClock(workout: WorkoutEntity?, completed: Int, volume: String, onEditTime: (() -> Unit)?) {
    var seconds by remember(workout) { mutableLongStateOf(workout.elapsedSeconds()) }
    LaunchedEffect(workout) {
        if (workout == null || workout.finishedAt != null) return@LaunchedEffect
        while (true) {
            delay(1_000)
            seconds = workout.elapsedSeconds()
        }
    }
    Column(Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface, JournalPanel).padding(16.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SessionMetric(if (onEditTime == null) "Time" else "Edit time", seconds.sessionDuration(),
                Modifier.weight(1.2f).then(if (onEditTime != null) Modifier.clickable(role = Role.Button, onClick = onEditTime) else Modifier))
            SessionMetric("Sets logged", completed.toString(), Modifier.weight(1f), roll = true)
            SessionMetric("Volume", volume, Modifier.weight(1.15f))
        }
    }
}

@Composable
private fun SessionMetric(label: String, value: String, modifier: Modifier, roll: Boolean = false) {
    Column(modifier.heightIn(min = 48.dp), verticalArrangement = Arrangement.Center) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        val style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum", fontWeight = FontWeight.SemiBold)
        if (roll) AnimatedContent(value, transitionSpec = {
            val direction = if (targetState.toInt() > initialState.toInt()) 1 else -1
            (slideInVertically(tween(240)) { it * direction } + fadeIn(tween(200))) togetherWith
                (slideOutVertically(tween(180)) { -it * direction } + fadeOut(tween(160)))
        }, label = "Logged set count") { Text(it, style = style) }
        else Text(value, style = style)
    }
}

@Composable
private fun EmptyWorkoutCard(onAdd: () -> Unit) {
    Card(
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
        Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Button(
                onClick = onAdd,
                modifier = Modifier.fillMaxWidth().height(48.dp),
                shape = RoundedCornerShape(12.dp),
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onSurface, contentColor = MaterialTheme.colorScheme.surface),
            ) {
                Icon(Icons.Outlined.Add, null)
                Spacer(Modifier.width(6.dp))
                Text("Add exercise")
            }
        }
    }
}

@Composable
private fun ExerciseHeader(
    name: String,
    muscleGroup: String,
    position: Int,
    count: Int,
    canGoBack: Boolean,
    canGoForward: Boolean,
    onBack: () -> Unit,
    onForward: () -> Unit,
    onEditMuscleGroup: () -> Unit,
) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Column(Modifier.weight(1f)) {
            Text(name, style = MaterialTheme.typography.titleLarge, maxLines = 2, overflow = TextOverflow.Ellipsis)
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.clickable(onClick = onEditMuscleGroup).heightIn(min = 48.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(muscleGroup.replaceFirstChar(Char::uppercase), fontSize = 12.sp, color = MaterialTheme.colorScheme.secondary)
                    Icon(Icons.Outlined.Edit, "Edit muscle group", Modifier.size(12.dp), tint = MaterialTheme.colorScheme.secondary)
                }
                Spacer(Modifier.weight(1f))
                if (count > 1) Text("$position of $count", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (count > 1) IconButton(onClick = onBack, enabled = canGoBack, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Outlined.ChevronLeft, "Previous exercise")
        }
        if (count > 1) IconButton(onClick = onForward, enabled = canGoForward, modifier = Modifier.size(48.dp)) {
            Icon(Icons.Outlined.ChevronRight, "Next exercise")
        }
    }
}

@Composable
private fun PreviousPerformance(
    current: List<WorkoutSetDetail>,
    viewModel: AppViewModel,
    workoutId: Long,
    exerciseId: Long,
    targetRepLow: Int?,
    targetRepHigh: Int?,
    settings: AppSettings,
) {
    val previous by remember(viewModel, workoutId, exerciseId) {
        viewModel.previousSets(workoutId, exerciseId)
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    if (previous.isEmpty()) return
    val ghost = remember(previous, current) { GhostWorkout(previous, current) }
    val comparable = ghost.baseline.isNotEmpty() && current.any { it.setType == "working" }
    val shown = if (comparable) ghost.baseline else previous
    val suggestion = progressionSuggestion(shown, targetRepLow, targetRepHigh)
    val colors = MaterialTheme.colorScheme
    var expanded by rememberSaveable(exerciseId) { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.surfaceVariant, RoundedCornerShape(12.dp))
            .then(if (comparable) Modifier.clickable(
                onClickLabel = if (expanded) "Hide set comparison" else "Compare working sets",
            ) { expanded = !expanded } else Modifier)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(if (comparable) "Ghost workout" else "Last time", Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge, color = colors.onSurface)
            Text(formatDateForDisplay(previous.first().performedOn), fontSize = 11.sp, color = colors.onSurfaceVariant)
            if (comparable) Icon(if (expanded) Icons.Outlined.KeyboardArrowUp else Icons.Outlined.KeyboardArrowDown,
                null, Modifier.size(18.dp))
        }
        if (comparable && expanded) {
            GhostRow("Set", "Last time", "This time", "Reps Δ")
            ghost.rows.forEachIndexed { index, row ->
                val logged = row.current?.takeIf { it.isCompleted }
                GhostRow(
                    (index + 1).toString(), row.previous?.summary(settings) ?: "—",
                    logged?.let { setSummary(it.reps, it.weightKg, settings) } ?: "—",
                    row.repDelta?.signed() ?: "—",
                )
            }
        } else {
            Text(shown.joinToString("  ·  ") { it.summary(settings) }, fontSize = 13.sp, color = colors.onSurfaceVariant)
        }
        if (comparable) {
            val detail = if (ghost.matchedCount == 0) "Compare working sets as you log them" else buildString {
                append("${ghost.matchedCount} matched · ${ghost.repDelta.signed()} ")
                append(if (kotlin.math.abs(ghost.repDelta) == 1) "rep" else "reps")
                ghost.volumeDeltaKg?.let {
                    append(" · ")
                    if (it > 0) append("+")
                    append("${it.weightLabel(settings)} volume")
                }
            }
            Text(detail, style = MaterialTheme.typography.labelMedium, color = colors.secondary)
        }
        suggestion?.let {
            Text(
                if (it.increase) "Next set · ${it.weightKg.weightLabel(settings)} · top of range reached"
                else "Next set · ${it.weightKg.weightLabel(settings)} · build toward ${targetRepHigh} reps",
                fontSize = 12.sp,
                color = colors.onSurface,
            )
        }
    }
}

@Composable
private fun GhostRow(number: String, previous: String, current: String, difference: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(number, Modifier.width(30.dp), style = MaterialTheme.typography.bodySmall)
        Text(previous, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(current, Modifier.weight(1f), style = MaterialTheme.typography.bodySmall)
        Text(difference, Modifier.width(48.dp), textAlign = TextAlign.End, style = MaterialTheme.typography.bodySmall)
    }
}

private fun Int.signed() = if (this > 0) "+$this" else toString()

private fun PreviousSet.summary(settings: AppSettings) = setSummary(reps, weightKg, settings)

private fun setSummary(reps: Int?, weightKg: Double?, settings: AppSettings): String = when {
    reps != null && weightKg != null -> "$reps × ${weightKg.weightLabel(settings)}"
    reps != null -> "$reps reps"
    weightKg != null -> weightKg.weightLabel(settings)
    else -> "—"
}

@Composable
private fun TrackerSetRow(
    set: WorkoutSetDetail,
    settings: AppSettings,
    showLabels: Boolean,
    readOnly: Boolean,
    isNext: Boolean,
    onUpdate: (Int?, Double?) -> Unit,
    onSetType: (String) -> Unit,
    onComplete: (Int, Double?) -> Unit,
    onUncomplete: () -> Unit,
    onDelete: () -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val pulse = remember(set.id) { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val accent = MaterialTheme.colorScheme.secondary
    var reps by remember(set.id, set.reps) { mutableStateOf(set.reps?.toString().orEmpty()) }
    var weight by remember(set.id, set.weightKg, settings.weightUnit) { mutableStateOf(set.weightKg?.displayWeight(settings)?.prettyTracker().orEmpty()) }
    val setColumnWidth = 58.dp
    val rowColor = animateColorAsState(when {
        set.isCompleted -> accent.copy(alpha = .08f)
        isNext -> MaterialTheme.colorScheme.surfaceVariant
        else -> Color.Transparent
    }, tween(FeedbackMotionMillis), label = "Set highlight")
    Column(
        Modifier
            .fillMaxWidth()
            .padding(top = 2.dp, bottom = 4.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
            if (showLabels) Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Set", Modifier.width(setColumnWidth), textAlign = TextAlign.Center, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Reps", Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(settings.weightUnit, Modifier.weight(1f).padding(start = 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Done", Modifier.width(48.dp), style = MaterialTheme.typography.labelMedium, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .drawBehind {
                        val radius = CornerRadius(14.dp.toPx())
                        drawRoundRect(rowColor.value, cornerRadius = radius)
                        drawRoundRect(accent.copy(alpha = pulse.value), cornerRadius = radius)
                    }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SetBadge(
                    set = set, active = isNext || set.isCompleted, readOnly = readOnly,
                    modifier = Modifier.width(setColumnWidth), onSetType = onSetType, onDelete = onDelete,
                )
                if (readOnly) {
                    Text(reps.ifBlank { "—" }, Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 12.dp), fontSize = 16.sp)
                    Text(weight.ifBlank { "—" }, Modifier.weight(1f).padding(horizontal = 8.dp, vertical = 12.dp), fontSize = 16.sp)
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                        if (set.isCompleted) Icon(Icons.Outlined.Check, "Set done", tint = MaterialTheme.colorScheme.secondary)
                    }
                } else {
                    TrackerNumberField(reps, "Reps", Modifier.weight(1f)) { value ->
                        reps = value
                        onUpdate(value.toIntOrNull(), weight.toDoubleOrNull()?.storageWeight(settings))
                    }
                    TrackerNumberField(weight, "Weight", Modifier.weight(1f)) { value ->
                        weight = value
                        onUpdate(reps.toIntOrNull(), value.toDoubleOrNull()?.storageWeight(settings))
                    }
                    Checkbox(
                        checked = set.isCompleted,
                        onCheckedChange = { done ->
                            if (done) {
                                reps.toIntOrNull()?.takeIf { it > 0 }?.let {
                                    scope.launch {
                                        pulse.snapTo(.22f)
                                        pulse.animateTo(0f, tween(420))
                                    }
                                    onComplete(it, weight.toDoubleOrNull()?.storageWeight(settings))
                                }
                            } else {
                                scope.launch { pulse.snapTo(0f) }
                                haptics.performHapticFeedback(HapticFeedbackType.ToggleOff)
                                onUncomplete()
                            }
                        },
                        enabled = set.isCompleted || (reps.toIntOrNull() ?: 0) > 0,
                        modifier = Modifier.size(48.dp).semantics {
                            contentDescription = if (set.isCompleted) "Undo set ${set.setNumber}" else "Mark set ${set.setNumber} done"
                        },
                        colors = CheckboxDefaults.colors(
                            checkedColor = MaterialTheme.colorScheme.secondary,
                            checkmarkColor = MaterialTheme.colorScheme.onSecondary,
                            uncheckedColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        ),
                    )
                }
            }
    }
}

@Composable
private fun SetBadge(
    set: WorkoutSetDetail,
    active: Boolean,
    readOnly: Boolean,
    modifier: Modifier,
    onSetType: (String) -> Unit,
    onDelete: () -> Unit,
) {
    var menuOpen by remember(set.id, readOnly) { mutableStateOf(false) }
    val typeLabel = when (set.setType) {
        "warmup" -> "Warm-up"
        "drop" -> "Drop"
        else -> null
    }
    Box(modifier, contentAlignment = Alignment.Center) {
        Column(
            Modifier.fillMaxWidth()
                .then(if (readOnly) Modifier else Modifier.clickable(role = Role.Button) { menuOpen = true })
                .semantics(mergeDescendants = true) {
                    contentDescription = if (readOnly) "Set ${set.setNumber}, ${typeLabel ?: "Working"}"
                    else "Options for set ${set.setNumber}, ${typeLabel ?: "Working"}"
                }
                .heightIn(min = 48.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(set.setNumber.toString(), style = MaterialTheme.typography.titleMedium,
                    color = if (active) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
                if (!readOnly) Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(14.dp))
            }
            typeLabel?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
            listOf("working" to "Working", "warmup" to "Warm-up", "drop" to "Drop").forEach { (type, label) ->
                DropdownMenuItem(
                    text = { Text(label) },
                    onClick = { menuOpen = false; onSetType(type) },
                    trailingIcon = { if (set.setType == type) Icon(Icons.Outlined.Check, null) },
                )
            }
            HorizontalDivider()
            DropdownMenuItem(
                text = { Text("Delete set", color = MaterialTheme.colorScheme.error) },
                onClick = { menuOpen = false; onDelete() },
                leadingIcon = { Icon(Icons.Outlined.Delete, null, tint = MaterialTheme.colorScheme.error) },
            )
        }
    }
}

@Composable
private fun TrackerNumberField(value: String, label: String, modifier: Modifier, onChange: (String) -> Unit) {
    var focused by remember { mutableStateOf(false) }
    val border = animateColorAsState(if (focused) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.outlineVariant,
        tween(120), label = "Set field focus")
    BasicTextField(
        value = value,
        onValueChange = { if (it.matches(Regex("^\\d*\\.?\\d*$"))) onChange(it) },
        modifier = modifier
            .height(48.dp)
            .onFocusChanged { focused = it.isFocused }
            .background(MaterialTheme.colorScheme.surface, RoundedCornerShape(10.dp))
            .border(if (focused) 2.dp else 1.dp, border.value, RoundedCornerShape(10.dp))
            .semantics { contentDescription = label },
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface, fontSize = 16.sp),
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal, imeAction = ImeAction.Done),
        cursorBrush = SolidColor(MaterialTheme.colorScheme.secondary),
        decorationBox = { innerTextField ->
            Box(Modifier.fillMaxSize().padding(horizontal = 8.dp), contentAlignment = Alignment.CenterStart) {
                if (value.isEmpty()) Text("—", fontSize = 16.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                innerTextField()
            }
        },
    )
}

@Composable
private fun AddExerciseSheet(
    exercises: List<ExerciseEntity>,
    recentExercises: List<ExerciseEntity>,
    onToggleFavorite: (Long) -> Unit,
    onCreateExercise: suspend (String) -> ExerciseEntity,
    onDeleteExercise: suspend (Long) -> Boolean,
    onDismiss: () -> Unit,
    onAdd: (Long, Int?, Double?) -> Unit,
) {
    var selected by remember { mutableStateOf<ExerciseEntity?>(null) }
    var reps by remember { mutableStateOf("") }
    var weight by remember { mutableStateOf("") }
    FormSheet(
        title = "Add an exercise",
        description = "Leave values blank to use your previous set.",
        primaryLabel = "Add to workout",
        primaryEnabled = selected != null,
        onPrimary = { selected?.let { onAdd(it.id, reps.toIntOrNull(), weight.toDoubleOrNull()) } },
        onDismiss = onDismiss,
    ) {
        ExerciseSearchField(exercises, selected, { selected = it }, onToggleFavorite, onCreateExercise, onDeleteExercise, { selected = null }, recentExercises)
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppField(reps, { reps = it.filter(Char::isDigit) }, "Reps", Modifier.weight(1f))
            AppField(weight, { weight = it.filter { char -> char.isDigit() || char == '.' } }, "Weight", Modifier.weight(1f))
        }
    }
}

@Composable
private fun DurationEditDialog(currentSeconds: Long, onDismiss: () -> Unit, onConfirm: (Long) -> Unit) {
    var hours by remember { mutableStateOf((currentSeconds / 3600).toString()) }
    var minutes by remember { mutableStateOf(((currentSeconds % 3600) / 60).toString()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit duration") },
        text = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = hours,
                    onValueChange = { hours = it.filter(Char::isDigit).take(2) },
                    label = { Text("Hours") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
                Text(":", fontSize = 20.sp)
                OutlinedTextField(
                    value = minutes,
                    onValueChange = { minutes = it.filter(Char::isDigit).take(2) },
                    label = { Text("Minutes") },
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val totalSeconds = (hours.toLongOrNull() ?: 0L) * 3600 + (minutes.toLongOrNull() ?: 0L) * 60
                if (totalSeconds > 0) onConfirm(totalSeconds)
            }) { Text("Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

val MUSCLE_GROUPS = com.divyateja.jimvro.data.MUSCLE_GROUPS

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MuscleGroupPickerSheet(
    current: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        dragHandle = null,
    ) {
        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text("Muscle group", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(8.dp))
            MUSCLE_GROUPS.forEach { group ->
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clickable { onSelect(group) }
                        .padding(vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(group.replaceFirstChar(Char::uppercase), Modifier.weight(1f), fontSize = 16.sp)
                    if (group == current) Icon(Icons.Outlined.Check, null, tint = MaterialTheme.colorScheme.secondary)
                }
                if (group != MUSCLE_GROUPS.last()) HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.28f))
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

private fun Double.weightLabel(settings: AppSettings): String = "${displayWeight(settings).prettyTracker()} ${settings.weightUnit}"
private fun Double.prettyTracker(): String = if (this % 1.0 == 0.0) toInt().toString() else "%.1f".format(this)
private fun Long.sessionDuration(): String = "%d:%02d:%02d".format(this / 3600, (this % 3600) / 60, this % 60)

private fun notifyRestComplete(context: Context) {
    val manager = context.getSystemService(NotificationManager::class.java)
    manager.createNotificationChannel(NotificationChannel("rest_timer", "Rest timer", NotificationManager.IMPORTANCE_HIGH))
    if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
        manager.notify(90, NotificationCompat.Builder(context, "rest_timer").setSmallIcon(com.divyateja.jimvro.R.drawable.ic_launcher).setContentTitle("Rest complete").setContentText("Ready for your next set.").setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build())
    }
}
