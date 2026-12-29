package com.divyateja.jimvro.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.divyateja.jimvro.AppViewModel
import com.divyateja.jimvro.data.ExerciseEntity
import com.divyateja.jimvro.data.WorkoutSetDetail
import kotlinx.coroutines.launch

@Composable
internal fun ExerciseTools(
    exercise: WorkoutSetDetail,
    canSwap: Boolean,
    onSwap: () -> Unit,
    onSaveSetup: (String) -> Unit,
) {
    var editing by rememberSaveable(exercise.exerciseId) { mutableStateOf(false) }
    val setup = exercise.machineSetup
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        if (canSwap) {
            TextButton(onClick = onSwap, contentPadding = PaddingValues(horizontal = 2.dp)) {
                Icon(Icons.Outlined.SwapHoriz, null, Modifier.size(19.dp))
                Spacer(Modifier.width(5.dp))
                Text("Equipment busy?")
            }
        }
        Row(Modifier.weight(1f).clickable { editing = true }.heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp, if (canSwap) Alignment.End else Alignment.Start),
            verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Tune, if (setup == null) null else "Machine setup",
                Modifier.size(18.dp), tint = MaterialTheme.colorScheme.secondary)
            Text(setup ?: "Machine setup", maxLines = 2, overflow = TextOverflow.Ellipsis,
                style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.secondary)
        }
    }
    if (editing) {
        var note by rememberSaveable(exercise.exerciseId) { mutableStateOf(setup.orEmpty()) }
        FormSheet(
            title = "Machine setup",
            description = "Shown whenever you train ${exercise.exerciseName}.",
            primaryLabel = if (note.isBlank() && setup != null) "Remove setup" else "Save setup",
            primaryEnabled = note.trim() != setup.orEmpty(),
            onPrimary = { onSaveSetup(note); editing = false },
            onDismiss = { editing = false },
            compact = true,
        ) {
            OutlinedTextField(
                note, { note = it }, Modifier.fillMaxWidth(), minLines = 2, maxLines = 5,
                label = { Text("Seat, pin, grip or notes") },
                placeholder = { Text("Seat 4 · Pin 7 · Neutral grip") },
                shape = JournalControl,
            )
            if (note.isNotEmpty()) TextButton(onClick = { note = "" }) { Text("Clear") }
        }
    }
}

@Composable
internal fun SwapExerciseDialog(
    viewModel: AppViewModel,
    workoutId: Long,
    sourceId: Long,
    sets: List<WorkoutSetDetail>,
    onDismiss: () -> Unit,
    onSwapped: (Long) -> Unit,
) {
    val all by viewModel.exercises.collectAsStateWithLifecycle()
    val recent by viewModel.recentExercises.collectAsStateWithLifecycle()
    val candidates = remember(all, sets) {
        val used = sets.mapTo(mutableSetOf()) { it.exerciseId }
        all.filterNot { it.id in used }
    }
    val source = all.firstOrNull { it.id == sourceId } ?: return
    val remaining = sets.count { it.exerciseId == sourceId && !it.isCompleted }
    var chosen by remember { mutableStateOf<ExerciseEntity?>(null) }
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    ExercisePickerDialog(
        title = "Swap exercise",
        exercises = candidates,
        swapSource = source,
        recentExercises = recent,
        onDismiss = onDismiss,
        onSelected = { chosen = it },
        onToggleFavorite = viewModel::toggleFavorite,
        onCreateExercise = viewModel::findOrCreateExercise,
        onDeleteExercise = viewModel::deleteExercise,
        onDeleted = {},
        error = error,
    )
    chosen?.let { replacement ->
        AlertDialog(
            onDismissRequest = { if (!saving) chosen = null },
            title = { Text("Swap to ${replacement.name}?") },
            text = {
                Text("Move $remaining unlogged ${if (remaining == 1) "set" else "sets"} from ${source.name}. " +
                    "Keep the targets and use the new exercise’s history for reps and weight. Completed sets and your template stay unchanged.")
            },
            confirmButton = {
                TextButton(enabled = !saving && remaining > 0, onClick = {
                    saving = true
                    scope.launch {
                        if (viewModel.swapExercise(workoutId, sourceId, replacement.id)) {
                            onSwapped(replacement.id)
                        } else {
                            saving = false
                            chosen = null
                            error = "Workout changed. Reopen the picker to try again."
                        }
                    }
                }) { Text("Swap for today") }
            },
            dismissButton = { TextButton(enabled = !saving, onClick = { chosen = null }) { Text("Cancel") } },
        )
    }
}
