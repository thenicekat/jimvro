package com.divyateja.jimvro

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.divyateja.jimvro.data.FoodEntryEntity
import com.divyateja.jimvro.data.SavedFoodEntity
import com.divyateja.jimvro.data.JimvroRepository
import com.divyateja.jimvro.data.MeasurementEntity
import com.divyateja.jimvro.data.WorkoutEntity
import com.divyateja.jimvro.data.WorkoutSetEntity
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import com.divyateja.jimvro.data.WorkoutSetDetail
import com.divyateja.jimvro.data.PreviousSet
import com.divyateja.jimvro.data.TemplateLine
import com.divyateja.jimvro.data.TemplateTarget
import com.divyateja.jimvro.data.ExerciseProgressPoint
import com.divyateja.jimvro.data.ProgressPhotoEntity
import com.divyateja.jimvro.domain.Focus
import com.divyateja.jimvro.data.WeeklyMuscleSet
import java.io.InputStream
import java.io.OutputStream

class AppViewModel(private val repository: JimvroRepository) : ViewModel() {
    val measurements = repository.measurements.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val workouts = repository.workouts.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val foodEntries = repository.foodEntries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val savedFoods = repository.savedFoods.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val exercises = repository.exercises.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    internal val templateMuscleSets = repository.templateMuscleSets
    val templates = repository.templates.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val personalRecords = repository.personalRecords.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val recentExercises = repository.recentExercises.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    val progressPhotos = repository.progressPhotos.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())
    fun weeklyMuscleSets(date: String): Flow<List<WeeklyMuscleSet>> = repository.weeklyMuscleSets(date)

    fun addMeasurement(value: MeasurementEntity, onSaved: () -> Unit = {}) = viewModelScope.launch {
        repository.addMeasurement(value)
        onSaved()
    }
    suspend fun importInBodyCsv(input: InputStream) = repository.importInBodyCsv(input)
    fun deleteMeasurement(value: MeasurementEntity) = viewModelScope.launch { repository.deleteMeasurement(value) }
    fun addProgressPhoto(value: ProgressPhotoEntity) = viewModelScope.launch { repository.addProgressPhoto(value) }
    fun deleteProgressPhoto(value: ProgressPhotoEntity) = viewModelScope.launch { repository.deleteProgressPhoto(value) }
    fun addWorkout(value: WorkoutEntity, onCreated: (Long) -> Unit = {}) = viewModelScope.launch {
        onCreated(repository.addWorkout(value))
    }
    fun createWorkout(value: WorkoutEntity, sets: List<WorkoutSetEntity>) = viewModelScope.launch {
        repository.createWorkout(value, sets)
    }
    internal suspend fun startFlexible(date: String, exerciseId: Long, focus: Focus) =
        repository.startFlexible(date, exerciseId, focus)
    internal suspend fun acceptSuggestion(workoutId: Long, exerciseId: Long) =
        repository.acceptSuggestion(workoutId, exerciseId)
    suspend fun startOneSet(exerciseId: Long, date: String): Long = repository.startOneSet(exerciseId, date)
    fun deleteWorkout(id: Long) = viewModelScope.launch { repository.deleteWorkout(id) }
    fun workout(id: Long): Flow<WorkoutEntity?> = repository.workout(id)
    fun workoutSets(id: Long): Flow<List<WorkoutSetDetail>> = repository.workoutSets(id)
    fun appendSet(workoutId: Long, exerciseId: Long, reps: Int? = null, weightKg: Double? = null, prefillFromHistory: Boolean = false) =
        viewModelScope.launch { repository.appendSet(workoutId, exerciseId, reps, weightKg, prefillFromHistory) }
    fun updateSet(setId: Long, reps: Int?, weightKg: Double?, rpe: Double? = null) =
        viewModelScope.launch { repository.updateSet(setId, reps, weightKg, rpe) }
    fun completeSet(setId: Long, reps: Int, weightKg: Double?) =
        viewModelScope.launch { repository.completeSet(setId, reps, weightKg) }
    fun uncompleteSet(setId: Long) = viewModelScope.launch { repository.uncompleteSet(setId) }
    fun updateSetType(setId: Long, setType: String) = viewModelScope.launch { repository.updateSetType(setId, setType) }
    fun finishWorkout(workoutId: Long) = viewModelScope.launch { repository.finishWorkout(workoutId) }
    fun updateWorkoutDuration(workoutId: Long, createdAt: Long, durationSeconds: Long) =
        viewModelScope.launch { repository.updateWorkoutDuration(workoutId, createdAt, durationSeconds) }
    suspend fun isWeightPersonalRecord(exerciseId: Long, setId: Long, weightKg: Double): Boolean =
        repository.isWeightPersonalRecord(exerciseId, setId, weightKg)
    fun setSuperset(workoutId: Long, exerciseIds: List<Long>, groupId: Int?) = viewModelScope.launch { repository.setSuperset(workoutId, exerciseIds, groupId) }
    fun saveMachineSetup(exerciseId: Long, setup: String) =
        viewModelScope.launch { repository.saveMachineSetup(exerciseId, setup) }
    suspend fun swapExercise(workoutId: Long, sourceId: Long, replacementId: Long) =
        repository.swapExercise(workoutId, sourceId, replacementId)
    fun toggleFavorite(exerciseId: Long) = viewModelScope.launch { repository.toggleFavorite(exerciseId) }
    fun updateMuscleGroup(exerciseId: Long, group: String) = viewModelScope.launch { repository.updateMuscleGroup(exerciseId, group) }
    suspend fun deleteExercise(exerciseId: Long) = repository.deleteExercise(exerciseId)
    fun mergeExercises(sourceIds: List<Long>, targetId: Long) = viewModelScope.launch { repository.mergeExercises(sourceIds, targetId) }
    suspend fun findOrCreateExercise(name: String) = repository.findOrCreateExercise(name)
    fun deleteSet(setId: Long) = viewModelScope.launch { repository.deleteSet(setId) }
    fun previousSets(workoutId: Long, exerciseId: Long): Flow<List<PreviousSet>> = repository.previousSets(workoutId, exerciseId)
    fun exerciseProgress(exerciseId: Long): Flow<List<ExerciseProgressPoint>> = repository.exerciseProgress(exerciseId)
    fun templateLines(id: Long): Flow<List<TemplateLine>> = repository.templateLines(id)
    fun createTemplate(name: String, notes: String? = null) = viewModelScope.launch { repository.createTemplate(name, notes) }
    suspend fun createTemplate(name: String, targets: List<TemplateTarget>) = repository.createTemplate(name, targets)
    fun createTemplateFromWorkout(workoutId: Long, name: String) = viewModelScope.launch { repository.createTemplateFromWorkout(workoutId, name) }
    fun deleteTemplate(id: Long) = viewModelScope.launch { repository.deleteTemplate(id) }
    fun addTemplateLine(templateId: Long, exerciseId: Long, targetSets: Int, repLow: Int?, repHigh: Int?) = viewModelScope.launch {
        repository.addTemplateLine(templateId, exerciseId, targetSets, repLow, repHigh)
    }
    fun deleteTemplateLine(id: Long) = viewModelScope.launch { repository.deleteTemplateLine(id) }
    fun updateTemplateLine(id: Long, sets: Int, low: Int?, high: Int?) = viewModelScope.launch { repository.updateTemplateLine(id, sets, low, high) }
    fun reorderTemplateLines(lines: List<TemplateLine>) = viewModelScope.launch { repository.reorderTemplateLines(lines) }
    suspend fun startFromTemplate(templateId: Long, date: String): Long = repository.startFromTemplate(templateId, date)
    fun addFood(value: FoodEntryEntity, saveForReuse: Boolean = false) = viewModelScope.launch { repository.addFood(value, saveForReuse) }
    suspend fun quickAddFood(value: FoodEntryEntity): FoodEntryEntity = value.copy(id = repository.addFood(value))
    fun updateFood(value: FoodEntryEntity) = viewModelScope.launch { repository.updateFood(value) }
    fun deleteFood(value: FoodEntryEntity) = viewModelScope.launch { repository.deleteFood(value) }
    fun updateSavedFood(value: SavedFoodEntity) = viewModelScope.launch { repository.updateSavedFood(value) }
    fun deleteSavedFood(value: SavedFoodEntity) = viewModelScope.launch { repository.deleteSavedFood(value) }
    suspend fun lookupBarcode(code: String) = repository.lookupBarcode(code)
    suspend fun estimateFoodFromPhoto(apiKey: String, imageBytes: ByteArray, mimeType: String = "image/jpeg") =
        repository.estimateFoodFromPhoto(apiKey, imageBytes, mimeType)
    suspend fun backupDatabase(output: OutputStream) = repository.backupDatabase(output)
    suspend fun restoreDatabase(input: InputStream) = repository.restoreDatabase(input)

    class Factory(private val repository: JimvroRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = AppViewModel(repository) as T
    }
}
