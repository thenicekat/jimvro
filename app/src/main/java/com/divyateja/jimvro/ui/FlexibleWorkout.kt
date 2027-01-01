package com.divyateja.jimvro.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.divyateja.jimvro.AppViewModel
import com.divyateja.jimvro.domain.Focus
import com.divyateja.jimvro.domain.suggestLifts
import com.divyateja.jimvro.domain.Suggestion
import com.divyateja.jimvro.data.WorkoutEntity
import com.divyateja.jimvro.data.WorkoutSetDetail
import com.divyateja.jimvro.data.TemplateSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

private data class FlexOptions(
    val templates: List<TemplateSummary>,
    val ids: List<Long>,
    val suggestions: List<Suggestion>,
)

@Composable
private fun flexOptions(
    viewModel: AppViewModel,
    date: String,
    focus: Focus,
    selected: List<Long>?,
    sets: List<WorkoutSetDetail> = emptyList(),
    isolations: Boolean = false,
): FlexOptions {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val recent by viewModel.recentExercises.collectAsStateWithLifecycle()
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val lines by viewModel.templateMuscleSets.collectAsStateWithLifecycle(null)
    val week by remember(date) { viewModel.weeklyMuscleSets(date) }.collectAsStateWithLifecycle(null)
    val ids = templates.filter { template ->
        selected?.contains(template.id) ?: (template.notes?.contains("Run 8–12 weeks") == true)
    }.map { it.id }
    val targets = lines.orEmpty().filter { it.templateId in ids }.groupBy { it.muscleGroup }
        .mapValues { (_, entries) -> entries.sumOf { it.sets } }
    val counts = week.orEmpty().associate { it.muscleGroup to it.setCount }
    val suggestions = remember(focus, exercises, recent, week, lines, targets, sets, isolations) {
        if (lines == null || week == null) emptyList()
        else suggestLifts(focus, exercises, recent, counts, targets, sets, isolations)
    }
    return FlexOptions(templates, ids, suggestions)
}

@Composable
private fun flexPreferences() = LocalContext.current.getSharedPreferences("flexible_workout", 0)

@Composable
internal fun FlexibleWorkoutSheet(
    viewModel: AppViewModel,
    date: String,
    onDismiss: () -> Unit,
    onStarted: (Long) -> Unit,
) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val recent by viewModel.recentExercises.collectAsStateWithLifecycle()
    var focus by rememberSaveable { mutableStateOf(Focus.AUTO) }
    var expanded by rememberSaveable { mutableStateOf(false) }
    val preferences = flexPreferences()
    var selected by rememberSaveable {
        mutableStateOf(preferences.getStringSet("weekly_templates", null)?.mapNotNull { it.toLongOrNull() })
    }
    val (templates, ids, suggestions) = flexOptions(viewModel, date, focus, selected)
    var pickedId by rememberSaveable(focus) { mutableStateOf<Long?>(null) }
    var index by remember(focus, suggestions) { mutableIntStateOf(0) }
    val suggestion = suggestions.getOrNull(index)
    val picked = exercises.find { it.id == pickedId }
    val first = picked ?: suggestion?.exercise
    val scope = rememberCoroutineScope()
    var saving by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf(false) }
    FormSheet(
        title = "Flexible workout",
        description = if (focus == Focus.CURLS && picked == null) "Start with a pull. Curls come after compounds."
            else "Choose one lift. Get your next suggestion as you rest.",
        compact = true,
        primaryLabel = if (saving) "Starting…" else "Start with one set",
        primaryEnabled = first != null && !saving,
        onDismiss = { if (!saving) onDismiss() },
        onPrimary = {
            if (first != null && !saving) {
                saving = true
                error = false
                scope.launch(Dispatchers.Main.immediate) {
                    val workoutId = try {
                        viewModel.startFlexible(date, first.id, focus)
                    } catch (cancel: CancellationException) {
                        throw cancel
                    } catch (_: Exception) {
                        saving = false
                        error = true
                        return@launch
                    }
                    selected?.let {
                        preferences.edit { putStringSet("weekly_templates", ids.map { id -> id.toString() }.toSet()) }
                    }
                    onStarted(workoutId)
                }
            }
        },
    ) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Focus.entries.forEach {
                FilterChip(selected = focus == it, onClick = { focus = it }, label = { Text(it.label) })
            }
        }
        if (picked == null && suggestion != null) {
            SuggestionRow(suggestion, suggestions.size > 1) { index = (index + 1) % suggestions.size }
        }
        ExerciseSearchField(exercises, picked, { pickedId = it.id }, viewModel::toggleFavorite,
            viewModel::findOrCreateExercise, recentExercises = recent)
        HorizontalDivider()
        TextButton(onClick = { expanded = !expanded }, contentPadding = PaddingValues(0.dp)) {
            Text("Weekly targets · ${ids.size} ${if (ids.size == 1) "template" else "templates"}  ${if (expanded) "−" else "+"}")
        }
        if (expanded) {
            Text("Each selected template counts once per week. Only completed working sets count toward each muscle.",
                style = MaterialTheme.typography.bodyMedium)
            templates.forEach { template ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(template.id in ids, onCheckedChange = {
                        selected = if (it) ids + template.id else ids - template.id
                    })
                    Text(template.name)
                }
            }
        }
        if (error) Text("Couldn’t start. Try another lift.", color = MaterialTheme.colorScheme.error)
    }
}

@Composable
private fun RowScope.SuggestionText(suggestion: Suggestion) {
    Column(Modifier.weight(1f)) {
        Text(suggestion.exercise.name, style = MaterialTheme.typography.titleMedium)
        Text(suggestion.detail, style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
private fun SuggestionRow(suggestion: Suggestion, canSwap: Boolean, onSwap: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        SuggestionText(suggestion)
        if (canSwap) IconButton(onClick = onSwap) {
            Icon(Icons.Outlined.SwapHoriz, "Another suggestion")
        }
    }
}

@Composable
internal fun NextLift(
    viewModel: AppViewModel,
    workout: WorkoutEntity,
    sets: List<WorkoutSetDetail>,
    onAdded: (Long) -> Unit,
) {
    val scope = rememberCoroutineScope()
    if (sets.none { it.isCompleted && it.setType == "working" } ||
        sets.any { !it.isCompleted && it.setType == "working" }
    ) return
    val focus = Focus.entries.find { it.name == workout.flexibleFocus } ?: return
    val preferences = flexPreferences()
    val selected = remember(workout.id) { preferences.getStringSet("weekly_templates", null)?.mapNotNull { it.toLongOrNull() } }
    var isolations by rememberSaveable(workout.id) { mutableStateOf(false) }
    val options = flexOptions(viewModel, workout.performedOn, focus, selected, sets, isolations)
    var index by remember(options.suggestions) { mutableIntStateOf(0) }
    val suggestion = options.suggestions.getOrNull(index)
    var saving by remember { mutableStateOf(false) }
    var error by remember(sets) { mutableStateOf(false) }
    if (suggestion == null && !isolations) return
    Surface(color = MaterialTheme.colorScheme.surfaceVariant, shape = JournalControl,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(if (suggestion?.lift?.compound == true) "Next compound" else "Next isolation",
                    Modifier.weight(1f), color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
                if (suggestion?.lift?.compound == true || isolations) {
                    TextButton(onClick = { isolations = !isolations }, contentPadding = PaddingValues(horizontal = 4.dp)) {
                        Text(if (isolations) "See compounds" else "See isolations")
                    }
                }
            }
            if (suggestion == null) {
                Text("No more matching isolations this week.")
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SuggestionText(suggestion)
                    if (options.suggestions.size > 1) IconButton(onClick = { index = (index + 1) % options.suggestions.size }) {
                        Icon(Icons.Outlined.SwapHoriz, "Another suggestion")
                    }
                    Button(enabled = !saving, onClick = {
                        if (!saving) {
                            saving = true
                            scope.launch(Dispatchers.Main.immediate) {
                                val id = suggestion.exercise.id
                                try {
                                    if (viewModel.acceptSuggestion(workout.id, id)) {
                                        onAdded(id)
                                    } else error = true
                                } catch (cancel: CancellationException) {
                                    throw cancel
                                } catch (_: Exception) {
                                    error = true
                                } finally {
                                    saving = false
                                }
                            }
                        }
                    }) { Text("Add") }
                }
            }
            if (error) Text("Couldn't add this lift. Try another.", color = MaterialTheme.colorScheme.error)
        }
    }
}
