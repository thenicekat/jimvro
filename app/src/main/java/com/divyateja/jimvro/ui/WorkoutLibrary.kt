package com.divyateja.jimvro.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.Star
import androidx.compose.material.icons.outlined.StarBorder
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.divyateja.jimvro.AppViewModel
import com.divyateja.jimvro.data.ExerciseEntity
import com.divyateja.jimvro.data.TemplateSummary
import com.divyateja.jimvro.data.TemplateTarget
import com.divyateja.jimvro.data.TemplateLine
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.launch

@Composable
fun TemplatesScreen(viewModel: AppViewModel, onBack: () -> Unit, onWorkoutStarted: (Long) -> Unit) {
    val templates by viewModel.templates.collectAsStateWithLifecycle()
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val recentExercises by viewModel.recentExercises.collectAsStateWithLifecycle()
    var createOpen by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    Page(
        "",
        "Templates",
        "",
        action = { JournalAction("New") { createOpen = true } },
    ) {
        BackLink(onBack)
        if (templates.isEmpty()) {
            EmptyJournal(Icons.Outlined.PlayArrow, "Build your first routine",
                "Choose exercises and rep targets once, then start from here.")
        }
        templates.forEach { template -> TemplateCard(template, exercises, recentExercises, viewModel, onWorkoutStarted) }
    }
    if (createOpen) CreateTemplateSheet(
        exercises = exercises,
        recentExercises = recentExercises,
        onToggleFavorite = viewModel::toggleFavorite,
        onCreateExercise = viewModel::findOrCreateExercise,
        onDeleteExercise = viewModel::deleteExercise,
        onDismiss = { createOpen = false },
        onCreate = { name, targets ->
            scope.launch {
                viewModel.createTemplate(name, targets)
                createOpen = false
            }
        },
    )
}

@Composable
private fun TemplateCard(
    template: TemplateSummary,
    exercises: List<ExerciseEntity>,
    recentExercises: List<ExerciseEntity>,
    viewModel: AppViewModel,
    onWorkoutStarted: (Long) -> Unit,
) {
    val lines by remember(viewModel, template.id) { viewModel.templateLines(template.id) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val scope = rememberCoroutineScope()
    var addLine by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<TemplateLine?>(null) }
    var confirmTemplateDelete by remember { mutableStateOf(false) }
    var editOpen by remember { mutableStateOf(false) }
    JournalCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(template.name, fontSize = 17.sp)
                Text("${lines.size} exercises", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            IconButton(onClick = { editOpen = !editOpen }, modifier = Modifier.size(48.dp)) {
                Icon(Icons.Outlined.Edit, if (editOpen) "Done editing ${template.name}" else "Edit ${template.name}")
            }
            IconButton(
                onClick = {
                    scope.launch {
                        val id = viewModel.startFromTemplate(template.id, SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date()))
                        onWorkoutStarted(id)
                    }
                },
                enabled = lines.isNotEmpty(),
                modifier = Modifier.size(48.dp),
                colors = androidx.compose.material3.IconButtonDefaults.filledTonalIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer, contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ),
            ) { Icon(Icons.Outlined.PlayArrow, "Start ${template.name}") }
        }
        if (editOpen) {
            HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.3f))
            lines.forEachIndexed { index, line ->
                Row(Modifier.fillMaxWidth().clickable { editing = line }, verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(line.exerciseName, fontSize = 14.sp)
                        Text(
                            "${line.targetSets} sets${if (line.repLow != null) " · ${line.repLow}${line.repHigh?.let { "–$it" } ?: ""} reps" else ""}",
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(
                        onClick = { if (index > 0) viewModel.reorderTemplateLines(lines.toMutableList().apply { add(index - 1, removeAt(index)) }) },
                        enabled = index > 0,
                        modifier = Modifier.size(32.dp),
                    ) { Icon(Icons.Outlined.KeyboardArrowUp, "Move up", Modifier.size(17.dp)) }
                    IconButton(
                        onClick = { if (index < lines.lastIndex) viewModel.reorderTemplateLines(lines.toMutableList().apply { add(index + 1, removeAt(index)) }) },
                        enabled = index < lines.lastIndex,
                        modifier = Modifier.size(32.dp),
                    ) { Icon(Icons.Outlined.KeyboardArrowDown, "Move down", Modifier.size(17.dp)) }
                    IconButton(onClick = { viewModel.deleteTemplateLine(line.id) }, modifier = Modifier.size(36.dp)) {
                        Icon(Icons.Outlined.Delete, "Remove exercise", Modifier.size(16.dp))
                    }
                }
            }
            TextButton(onClick = { addLine = true }) {
                Icon(Icons.Outlined.Add, null, Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("Add exercise")
            }
            TextButton(onClick = { confirmTemplateDelete = true }) { Text("Delete template") }
        }
    }
    if (addLine) AddTemplateLineSheet(exercises, recentExercises, viewModel::toggleFavorite, viewModel::findOrCreateExercise, viewModel::deleteExercise, onDismiss = { addLine = false }) { exerciseId, sets, low, high ->
        viewModel.addTemplateLine(template.id, exerciseId, sets, low, high)
        addLine = false
    }
    editing?.let { line ->
        EditTemplateLineSheet(line, onDismiss = { editing = null }) { sets, low, high ->
            viewModel.updateTemplateLine(line.id, sets, low, high)
            editing = null
        }
    }
    if (confirmTemplateDelete) ConfirmDeleteDialog("Delete template?", "Logged workouts will stay, but this reusable plan will be removed.", { confirmTemplateDelete = false }) { viewModel.deleteTemplate(template.id); confirmTemplateDelete = false }
}

@Composable
private fun EditTemplateLineSheet(line: TemplateLine, onDismiss: () -> Unit, onSave: (Int, Int?, Int?) -> Unit) {
    var sets by remember(line.id) { mutableStateOf(line.targetSets.toString()) }
    var low by remember(line.id) { mutableStateOf(line.repLow?.toString().orEmpty()) }
    var high by remember(line.id) { mutableStateOf(line.repHigh?.toString().orEmpty()) }
    FormSheet("Edit ${line.exerciseName}", "", "Save changes", (sets.toIntOrNull() ?: 0) > 0, {
        onSave(sets.toIntOrNull() ?: 1, low.toIntOrNull(), high.toIntOrNull())
    }, onDismiss) {
        AppField(sets, { sets = it.filter(Char::isDigit) }, "Target sets")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppField(low, { low = it.filter(Char::isDigit) }, "Min reps", Modifier.weight(1f))
            AppField(high, { high = it.filter(Char::isDigit) }, "Max reps", Modifier.weight(1f))
        }
    }
}

@Composable
fun RecordsScreen(viewModel: AppViewModel, onBack: () -> Unit, onExercise: (Long) -> Unit) {
    val records by viewModel.personalRecords.collectAsStateWithLifecycle()
    var mergeInto by remember { mutableStateOf<Long?>(null) }
    val mergeFrom = remember { mutableStateListOf<Long>() }
    var showMerge by remember { mutableStateOf(false) }
    Page("", "Personal records", "", action = {
        if (records.size > 1) TextButton(onClick = { showMerge = true }) { Text("Combine") }
    }) {
        BackLink(onBack)
        if (records.isEmpty()) EmptyJournal(Icons.Outlined.StarBorder, "Your best lifts",
            "Log a set with weight and reps to see your first record.")
        records.groupBy { it.muscleGroup }.forEach { (group, items) ->
            Text(group.replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.secondary)
            JournalCard {
                items.forEach { record ->
                    Row(Modifier.fillMaxWidth().clickable { onExercise(record.exerciseId) }.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(record.exerciseName, fontSize = 14.sp)
                            Text(formatDateForDisplay(record.performedOn), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Text("${record.weightKg.clean()} kg", fontSize = 18.sp)
                        record.reps?.let { Text(" × $it", fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }
        }
    }
    if (showMerge) FormSheet(
        "Merge exercises",
        "Choose the exercise to keep, then select duplicates to merge into it.",
        "Merge ${mergeFrom.size} exercises",
        mergeInto != null && mergeFrom.isNotEmpty(),
        {
            viewModel.mergeExercises(mergeFrom.toList(), requireNotNull(mergeInto))
            showMerge = false; mergeInto = null; mergeFrom.clear()
        },
        { showMerge = false },
        primaryHeight = 60.dp,
    ) {
        Text("Keep", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        records.forEach { record ->
            FilterChip(
                selected = mergeInto == record.exerciseId,
                onClick = { mergeInto = record.exerciseId; mergeFrom.remove(record.exerciseId) },
                label = { Text(record.exerciseName) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
        Text("Duplicates", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        records.filter { it.exerciseId != mergeInto }.forEach { record ->
            FilterChip(
                selected = record.exerciseId in mergeFrom,
                onClick = { if (!mergeFrom.remove(record.exerciseId)) mergeFrom += record.exerciseId },
                label = { Text(record.exerciseName) },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

@Composable
fun ExerciseProgressScreen(viewModel: AppViewModel, exerciseId: Long, onBack: () -> Unit) {
    val exercises by viewModel.exercises.collectAsStateWithLifecycle()
    val progress by remember(viewModel, exerciseId) { viewModel.exerciseProgress(exerciseId) }
        .collectAsStateWithLifecycle(initialValue = emptyList())
    val exercise = exercises.firstOrNull { it.id == exerciseId }
    Page(
        eyebrow = exercise?.muscleGroup ?: "Exercise",
        title = exercise?.name ?: "Progress",
        subtitle = "",
    ) {
        BackLink(onBack)
        if (progress.size >= 2) {
            JournalCard {
                Text("Volume trend", fontSize = 14.sp)
                LineTrendChart(progress.map { ChartPoint(formatDateShort(it.performedOn), it.volumeKg) })
            }
            val weighted = progress.filter { it.maxWeightKg != null }
            if (weighted.size >= 2) {
                JournalCard {
                    Text("Top weight", fontSize = 14.sp)
                    LineTrendChart(weighted.map { ChartPoint(formatDateShort(it.performedOn), it.maxWeightKg!!) }, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            Text("Trends appear after two sessions.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (progress.isNotEmpty()) Text("Sessions", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        progress.asReversed().forEachIndexed { index, point ->
            Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(formatDateForDisplay(point.performedOn), Modifier.weight(1f), fontSize = 13.sp)
                Text("${point.volumeKg.clean()} kg vol", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                point.maxWeightKg?.let { Text("  ·  ${it.clean()} kg", fontSize = 12.sp) }
            }
            if (index < progress.lastIndex) androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f))
        }
    }
}

@Composable private fun BackLink(onBack: () -> Unit) {
    TextButton(onClick = onBack, contentPadding = PaddingValues(0.dp)) {
        Icon(Icons.Outlined.ArrowBack, null, Modifier.size(17.dp)); Spacer(Modifier.width(4.dp)); Text("Workouts")
    }
}

@Composable private fun CreateTemplateSheet(
    exercises: List<ExerciseEntity>,
    recentExercises: List<ExerciseEntity>,
    onToggleFavorite: (Long) -> Unit,
    onCreateExercise: suspend (String) -> ExerciseEntity,
    onDeleteExercise: suspend (Long) -> Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, List<TemplateTarget>) -> Unit,
) {
    var name by remember { mutableStateOf("") }
    var selected by remember { mutableStateOf<ExerciseEntity?>(null) }
    var sets by remember { mutableStateOf(3) }
    var repLow by remember { mutableStateOf(8) }
    var repHigh by remember { mutableStateOf(12) }
    val targets = remember { mutableStateListOf<TemplateTarget>() }

    FormSheet(
        "Build template",
        "",
        "Save template",
        name.isNotBlank() && targets.isNotEmpty(),
        { onCreate(name.trim(), targets.toList()) },
        onDismiss,
    ) {
        AppField(name, { name = it }, "Template name")
        Text("Exercises", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.secondary)
        targets.forEachIndexed { index, target ->
            val exercise = exercises.firstOrNull { it.id == target.exerciseId }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${index + 1}", Modifier.width(24.dp), fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Column(Modifier.weight(1f)) {
                    Text(exercise?.name.orEmpty(), fontSize = 14.sp)
                    Text("${target.targetSets} × ${target.repLow}–${target.repHigh}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                IconButton(onClick = { targets.removeAt(index) }, modifier = Modifier.size(36.dp)) {
                    Icon(Icons.Outlined.Delete, "Remove exercise", Modifier.size(16.dp))
                }
            }
        }
        ExerciseSearchField(
            exercises = exercises.filterNot { exercise -> targets.any { it.exerciseId == exercise.id } },
            recentExercises = recentExercises,
            selected = selected,
            onSelected = { selected = it },
            onToggleFavorite = onToggleFavorite,
            onCreateExercise = onCreateExercise,
            onDeleteExercise = onDeleteExercise,
            onDeleted = { selected = null },
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            TargetStepper("Sets", sets, 1..8, Modifier.weight(1f)) { sets = it }
            TargetStepper("Reps", repLow, 1..30, Modifier.weight(1f)) { repLow = it; if (repHigh < it) repHigh = it }
            TargetStepper("to", repHigh, repLow..30, Modifier.weight(1f)) { repHigh = it }
        }
        TextButton(
            onClick = {
                selected?.let { exercise ->
                    targets += TemplateTarget(exercise.id, sets, repLow, repHigh)
                    selected = null
                }
            },
            enabled = selected != null && targets.none { it.exerciseId == selected?.id },
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(Icons.Outlined.Add, null, Modifier.size(17.dp)); Spacer(Modifier.width(5.dp)); Text("Add to template")
        }
    }
}

@Composable
private fun TargetStepper(label: String, value: Int, range: IntRange, modifier: Modifier, onChange: (Int) -> Unit) {
    Column(
        modifier.background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.34f), RoundedCornerShape(10.dp)).padding(8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(label.uppercase(), fontSize = 9.sp, letterSpacing = 1.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.CenterVertically) {
            TextButton(onClick = { onChange((value - 1).coerceAtLeast(range.first)) }, enabled = value > range.first, modifier = Modifier.size(34.dp), contentPadding = PaddingValues(0.dp)) { Text("−") }
            Text(value.toString(), Modifier.weight(1f), fontSize = 15.sp, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
            TextButton(onClick = { onChange((value + 1).coerceAtMost(range.last)) }, enabled = value < range.last, modifier = Modifier.size(34.dp), contentPadding = PaddingValues(0.dp)) { Text("+") }
        }
    }
}

@Composable
internal fun ExerciseSearchField(
    exercises: List<ExerciseEntity>,
    selected: ExerciseEntity?,
    onSelected: (ExerciseEntity) -> Unit,
    onToggleFavorite: (Long) -> Unit = {},
    onCreateExercise: suspend (String) -> ExerciseEntity,
    onDeleteExercise: suspend (Long) -> Boolean = { false },
    onDeleted: () -> Unit = {},
    recentExercises: List<ExerciseEntity> = emptyList(),
) {
    var pickerOpen by remember { mutableStateOf(false) }
    Surface(
        onClick = { pickerOpen = true },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(10.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)),
    ) {
        Row(Modifier.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(Icons.Outlined.Search, null, Modifier.size(19.dp), tint = MaterialTheme.colorScheme.secondary)
            Spacer(Modifier.width(10.dp))
            Text(
                selected?.name ?: "Choose exercise",
                Modifier.weight(1f),
                fontSize = 14.sp,
                color = if (selected == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
            )
        }
    }
    if (pickerOpen) {
        ExercisePickerDialog(
            exercises = exercises,
            recentExercises = recentExercises,
            onDismiss = { pickerOpen = false },
            onSelected = { onSelected(it); pickerOpen = false },
            onToggleFavorite = onToggleFavorite,
            onCreateExercise = onCreateExercise,
            onDeleteExercise = onDeleteExercise,
            onDeleted = onDeleted,
        )
    }
}

@Composable
internal fun ExercisePickerDialog(
    exercises: List<ExerciseEntity>,
    onDismiss: () -> Unit,
    onSelected: (ExerciseEntity) -> Unit,
    onToggleFavorite: (Long) -> Unit,
    onCreateExercise: suspend (String) -> ExerciseEntity,
    onDeleteExercise: suspend (Long) -> Boolean,
    onDeleted: () -> Unit,
    title: String = "Choose exercise",
    secondaryLabel: String? = null,
    onSecondary: () -> Unit = {},
    forFirstSet: Boolean = false,
    onFlexible: (() -> Unit)? = null,
    error: String? = null,
    recentExercises: List<ExerciseEntity> = emptyList(),
    swapSource: ExerciseEntity? = null,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var muscle by rememberSaveable { mutableStateOf<String?>(null) }
    var equipment by rememberSaveable { mutableStateOf<String?>(null) }
    var pendingDelete by remember { mutableStateOf<ExerciseEntity?>(null) }
    var deleteError by remember { mutableStateOf<String?>(null) }
    var creating by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val catalog = remember(exercises) { ExerciseCatalog(exercises) }
    val results = remember(catalog, query, muscle, equipment, recentExercises, swapSource) {
        if (swapSource == null) catalog.browse(query, muscle, equipment, recentExercises)
        else catalog.alternatives(swapSource, query, muscle, equipment, recentExercises)
    }
    val listState = rememberLazyListState()
    val entrance = remember { Animatable(if (forFirstSet) 0f else 1f) }
    LaunchedEffect(forFirstSet) {
        if (forFirstSet) entrance.animateTo(1f, tween(320, easing = FastOutSlowInEasing))
    }
    LaunchedEffect(query, muscle, equipment) { listState.scrollToItem(0) }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false),
    ) {
        Surface(
            modifier = Modifier.fillMaxSize().systemBarsPadding().imePadding(),
            shape = RectangleShape,
            color = MaterialTheme.colorScheme.background,
        ) {
            Column(Modifier.graphicsLayer {
                translationY = (1f - entrance.value) * 32.dp.toPx()
                alpha = .68f + .32f * entrance.value
            }.padding(top = 12.dp)) {
                Row(Modifier.fillMaxWidth().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(title, style = MaterialTheme.typography.headlineMedium)
                    }
                    TextButton(onClick = onDismiss) { Text("Cancel") }
                }
                if (swapSource != null) Text("Replacing ${swapSource.name} for this workout only",
                    Modifier.padding(horizontal = JournalGutter), color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodyMedium)
                if (error != null) Text(error, Modifier.padding(horizontal = JournalGutter),
                    color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium)
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 12.dp),
                    placeholder = { Text("Search exercises") },
                    leadingIcon = { Icon(Icons.Outlined.Search, null, Modifier.size(19.dp)) },
                    trailingIcon = if (query.isNotEmpty()) {
                        { IconButton(onClick = { query = "" }) { Icon(Icons.Outlined.Close, "Clear search") } }
                    } else null,
                    singleLine = true,
                    shape = JournalControl,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = MaterialTheme.colorScheme.secondary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surfaceVariant,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surface,
                        focusedContainerColor = MaterialTheme.colorScheme.surface,
                        cursorColor = MaterialTheme.colorScheme.secondary,
                    ),
                )
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ExerciseCatalogFilter("Muscle", muscle, catalog.muscleGroups, { muscle = it }, Modifier.weight(1f)) {
                        it.replaceFirstChar(Char::uppercase)
                    }
                    ExerciseCatalogFilter("Equipment", equipment, catalog.equipmentOptions, { equipment = it }, Modifier.weight(1f))
                }
                Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    if (onFlexible != null) TextButton(onClick = onFlexible) { Text("Flexible workout") }
                    if (secondaryLabel != null) TextButton(onClick = onSecondary) { Text(secondaryLabel) }
                }
                val customActionIndex = if (results.canCreate) minOf(5, results.exercises.size) else results.exercises.size
                val recentIds = remember(recentExercises) { recentExercises.map { it.id }.toSet() }
                val exerciseRow: @Composable (ExerciseEntity) -> Unit = { exercise ->
                    ExerciseCatalogRow(
                        exercise, { onSelected(exercise) }, { onToggleFavorite(exercise.id) },
                        onDelete = if (forFirstSet || swapSource != null) null else ({ pendingDelete = exercise }),
                    )
                }
                LazyColumn(Modifier.weight(1f), state = listState, contentPadding = PaddingValues(bottom = 12.dp)) {
                    if (results.shortcuts.isNotEmpty()) {
                        item {
                            val label = when {
                                swapSource != null -> "Same muscle · ${swapSource.muscleGroup.replaceFirstChar(Char::uppercase)}"
                                results.shortcuts.any { it.favorite || it.id in recentIds } -> "Favorites and recent"
                                else -> "Common lifts"
                            }
                            ExerciseCatalogHeading(label)
                        }
                        items(results.shortcuts, key = { it.id }) { exerciseRow(it) }
                        if (results.exercises.isNotEmpty()) item { ExerciseCatalogHeading("More exercises") }
                    }
                    if (results.shortcuts.isEmpty() && results.exercises.isEmpty()) {
                        item {
                            ExerciseCatalogHeading(
                                if (muscle != null || equipment != null || query.isNotBlank()) "No matching exercises" else "No exercises yet",
                            )
                        }
                    }
                    items(results.exercises.subList(0, customActionIndex), key = { it.id }) { exerciseRow(it) }
                    if (results.canCreate) {
                        item {
                            TextButton(
                                onClick = {
                                    val name = query.trim()
                                    creating = true
                                    scope.launch {
                                        try {
                                            onSelected(onCreateExercise(name))
                                        } finally {
                                            creating = false
                                        }
                                    }
                                },
                                enabled = !creating,
                                modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp),
                            ) {
                                Icon(Icons.Outlined.Add, null)
                                Spacer(Modifier.width(6.dp))
                                Text("Create “${query.trim()}”")
                            }
                        }
                    }
                    items(results.exercises.subList(customActionIndex, results.exercises.size), key = { it.id }) { exerciseRow(it) }
                }
            }
        }
    }
    pendingDelete?.let { exercise ->
        ConfirmDeleteDialog("Delete ${exercise.name}?", "Only exercises with no logged sets or template use can be deleted.", { pendingDelete = null }) {
            scope.launch {
                if (onDeleteExercise(exercise.id)) onDeleted()
                else deleteError = "Remove this exercise from templates or workout history first."
                pendingDelete = null
            }
        }
    }
    deleteError?.let { message ->
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { deleteError = null },
            confirmButton = { TextButton(onClick = { deleteError = null }) { Text("OK") } },
            title = { Text("Exercise kept") },
            text = { Text(message) },
        )
    }
}

@Composable
private fun ExerciseCatalogFilter(
    label: String,
    selected: String?,
    options: List<String>,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    display: (String) -> String = { it },
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        FilterChip(
            shape = JournalControl,
            colors = androidx.compose.material3.FilterChipDefaults.filterChipColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant,
                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
            ),
            border = null,
            selected = selected != null,
            onClick = { expanded = true },
            label = { Text(selected?.let(display) ?: label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            trailingIcon = { Icon(Icons.Outlined.KeyboardArrowDown, null, Modifier.size(16.dp)) },
            enabled = options.isNotEmpty() || selected != null,
            modifier = Modifier.fillMaxWidth().heightIn(min = 44.dp),
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(text = { Text("Any ${label.lowercase(Locale.ROOT)}") }, onClick = {
                onSelect(null)
                expanded = false
            })
            options.forEach { value ->
                DropdownMenuItem(text = { Text(display(value)) }, onClick = {
                    onSelect(value)
                    expanded = false
                })
            }
        }
    }
}

@Composable
private fun ExerciseCatalogHeading(label: String) {
    Text(
        label,
        Modifier.padding(start = 20.dp, top = 12.dp, end = 20.dp, bottom = 4.dp),
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun ExerciseCatalogRow(
    exercise: ExerciseEntity,
    onSelect: () -> Unit,
    onFavorite: () -> Unit,
    onDelete: (() -> Unit)?,
) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = hapticClick(onSelect)).heightIn(min = 48.dp).padding(horizontal = 20.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(exercise.name, style = MaterialTheme.typography.titleMedium)
            val muscle = exercise.muscleGroup.takeUnless { it == "other" }?.replaceFirstChar(Char::uppercase)
            val details = listOfNotNull(muscle, exercise.catalogEquipment()).joinToString(" · ")
            if (details.isNotEmpty()) Text(details, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = hapticClick(onFavorite)) {
            Icon(
                if (exercise.favorite) Icons.Outlined.Star else Icons.Outlined.StarBorder,
                if (exercise.favorite) "Remove ${exercise.name} from favorites" else "Add ${exercise.name} to favorites",
                tint = if (exercise.favorite) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (onDelete != null) IconButton(onClick = onDelete) {
            Icon(Icons.Outlined.Delete, "Delete ${exercise.name}", tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider(Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.outline.copy(alpha = 0.22f))
}

@Composable private fun AddTemplateLineSheet(
    exercises: List<ExerciseEntity>,
    recentExercises: List<ExerciseEntity>,
    onToggleFavorite: (Long) -> Unit,
    onCreateExercise: suspend (String) -> ExerciseEntity,
    onDeleteExercise: suspend (Long) -> Boolean,
    onDismiss: () -> Unit,
    onAdd: (Long, Int, Int?, Int?) -> Unit,
) {
    var selected by remember { mutableStateOf<ExerciseEntity?>(null) }
    var sets by remember { mutableStateOf("3") }
    var low by remember { mutableStateOf("") }
    var high by remember { mutableStateOf("") }
    FormSheet("Add exercise", "Set a target; weight is logged during training.", "Add exercise", selected != null && (sets.toIntOrNull() ?: 0) > 0, {
        selected?.let { onAdd(it.id, sets.toIntOrNull() ?: 3, low.toIntOrNull(), high.toIntOrNull()) }
    }, onDismiss) {
        ExerciseSearchField(exercises, selected, { selected = it }, onToggleFavorite, onCreateExercise, onDeleteExercise, { selected = null }, recentExercises)
        AppField(sets, { sets = it.filter(Char::isDigit) }, "Target sets")
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AppField(low, { low = it.filter(Char::isDigit) }, "Min reps", Modifier.weight(1f))
            AppField(high, { high = it.filter(Char::isDigit) }, "Max reps", Modifier.weight(1f))
        }
    }
}

private fun Double.clean(): String = if (this % 1.0 == 0.0) toInt().toString() else "%.1f".format(this)
