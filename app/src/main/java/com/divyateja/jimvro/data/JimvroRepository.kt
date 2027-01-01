package com.divyateja.jimvro.data

import android.content.Context
import com.divyateja.jimvro.domain.Focus
import android.database.sqlite.SQLiteDatabase
import java.net.HttpURLConnection
import java.net.URL
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.io.File
import androidx.room.withTransaction

class JimvroRepository(private val database: JimvroDatabase) {
    val measurements = database.measurementDao().observeAll()
    val workouts = database.workoutDao().observeSummaries()
    val exercises = database.exerciseDao().observeAll()
    val foodEntries = database.foodDao().observeAll()
    val savedFoods = database.foodDao().observeSaved()
    val templateMuscleSets = database.templateDao().observeMuscleSets()
    val templates = database.templateDao().observeTemplates()
    val personalRecords = database.workoutDao().observePersonalRecords()
    val recentExercises = database.exerciseDao().observeRecent()
    val progressPhotos = database.progressPhotoDao().observeAll()

    fun weeklyMuscleSets(date: String): Flow<List<WeeklyMuscleSet>> {
        val today = LocalDate.parse(date)
        val weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY)).toString()
        val weekEnd = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY)).toString()
        return database.workoutDao().observeWeeklyMuscleSets(weekStart, weekEnd)
    }

    fun foodOn(date: String): Flow<List<FoodEntryEntity>> = database.foodDao().observeOn(date)
    fun nutritionOn(date: String): Flow<DailyNutrition> = database.foodDao().observeNutritionOn(date)
    fun workoutsOn(date: String): Flow<Int> = database.workoutDao().observeCountOn(date)
    fun workout(id: Long): Flow<WorkoutEntity?> = database.workoutDao().observeWorkout(id)
    fun workoutSets(id: Long): Flow<List<WorkoutSetDetail>> = database.workoutDao().observeSetDetails(id)
    fun previousSets(workoutId: Long, exerciseId: Long): Flow<List<PreviousSet>> =
        database.workoutDao().observePreviousSets(workoutId, exerciseId)
    fun exerciseProgress(exerciseId: Long): Flow<List<ExerciseProgressPoint>> =
        database.workoutDao().observeExerciseProgress(exerciseId)
    fun templateLines(id: Long): Flow<List<TemplateLine>> = database.templateDao().observeLines(id)

    suspend fun addMeasurement(value: MeasurementEntity) = database.measurementDao().insert(value)
    suspend fun importInBodyCsv(input: InputStream): Int =
        database.measurementDao().insertAll(parseInBodyCsv(input)).count { it != -1L }
    suspend fun deleteMeasurement(value: MeasurementEntity) = database.measurementDao().delete(value)
    suspend fun hasWeightOn(date: String) = database.measurementDao().hasWeightOn(date)
    suspend fun hasBodyFatBetween(start: String, end: String) = database.measurementDao().hasBodyFatBetween(start, end)
    suspend fun addProgressPhoto(value: ProgressPhotoEntity) = database.progressPhotoDao().insert(value)
    suspend fun deleteProgressPhoto(value: ProgressPhotoEntity) = database.progressPhotoDao().delete(value)
    suspend fun startOneSet(exerciseId: Long, date: String): Long = database.withTransaction {
        val workouts = database.workoutDao()
        workouts.latestOpenWorkoutId() ?: workouts.createWorkout(
            WorkoutEntity(performedOn = date),
            listOf(WorkoutSetEntity(workoutId = 0, exerciseId = exerciseId)),
        )
    }

    internal suspend fun startFlexible(date: String, exerciseId: Long, focus: Focus): Long = database.withTransaction {
        val dao = database.workoutDao()
        dao.latestOpenWorkoutId() ?: dao.createWorkout(
            WorkoutEntity(performedOn = date, name = "Flexible workout", flexibleFocus = focus.name),
            listOf(flexibleSet(date, exerciseId)),
        )
    }

    private suspend fun flexibleSet(date: String, exerciseId: Long, workoutId: Long = 0): WorkoutSetEntity {
        val previous = database.workoutDao().latestCompletedSets(exerciseId, date, workoutId.takeIf { it > 0 } ?: Long.MAX_VALUE)
            .firstOrNull { it.setType == "working" }
        return WorkoutSetEntity(workoutId = workoutId, exerciseId = exerciseId,
            reps = previous?.reps, weightKg = previous?.weightKg)
    }

    internal suspend fun acceptSuggestion(workoutId: Long, exerciseId: Long): Boolean = database.withTransaction {
        val dao = database.workoutDao()
        val date = dao.activeWorkoutDate(workoutId) ?: return@withTransaction false
        val sets = dao.sets(workoutId)
        // A repeated tap or a new pending set invalidates the recommendation.
        if (sets.none { it.isCompleted && it.setType == "working" } ||
            sets.any { it.exerciseId == exerciseId || !it.isCompleted && it.setType == "working" }
        ) return@withTransaction false
        dao.insertSet(flexibleSet(date, exerciseId, workoutId))
        true
    }

    suspend fun addWorkout(value: WorkoutEntity) = database.workoutDao().insertWorkout(value)
    suspend fun createWorkout(value: WorkoutEntity, sets: List<WorkoutSetEntity>) =
        database.workoutDao().createWorkout(value, sets)
    suspend fun deleteWorkout(id: Long) = database.workoutDao().deleteWorkout(id)
    suspend fun appendSet(
        workoutId: Long,
        exerciseId: Long,
        reps: Int? = null,
        weightKg: Double? = null,
        prefillFromHistory: Boolean = false,
    ): Long {
        val prior = if (prefillFromHistory && reps == null && weightKg == null) {
            database.workoutDao().workoutDate(workoutId)?.let { date ->
                database.workoutDao().latestCompletedSets(exerciseId, date).firstOrNull()
            }
        } else null
        return database.workoutDao().appendSet(workoutId, exerciseId, reps ?: prior?.reps, weightKg ?: prior?.weightKg)
    }
    suspend fun updateSet(setId: Long, reps: Int?, weightKg: Double?, rpe: Double? = null) =
        database.workoutDao().updateSet(setId, reps, weightKg, rpe)
    suspend fun completeSet(setId: Long, reps: Int, weightKg: Double?) =
        database.workoutDao().completeSet(setId, reps, weightKg)
    suspend fun uncompleteSet(setId: Long) = database.workoutDao().uncompleteSet(setId)
    suspend fun updateSetType(setId: Long, setType: String) = database.workoutDao().updateSetType(setId, setType)
    suspend fun finishWorkout(workoutId: Long) = database.workoutDao().finishWorkout(workoutId, System.currentTimeMillis())
    suspend fun updateWorkoutDuration(workoutId: Long, createdAt: Long, durationSeconds: Long) =
        database.workoutDao().updateFinishedAt(workoutId, createdAt + durationSeconds * 1_000)
    suspend fun isWeightPersonalRecord(exerciseId: Long, setId: Long, weightKg: Double): Boolean =
        database.workoutDao().maxPriorWorkingWeight(exerciseId, setId)?.let { weightKg > it } ?: true
    suspend fun setSuperset(workoutId: Long, exerciseIds: List<Long>, groupId: Int?) = database.workoutDao().setSuperset(workoutId, exerciseIds, groupId)
    suspend fun saveMachineSetup(exerciseId: Long, setup: String) =
        database.exerciseDao().saveMachineSetup(exerciseId, setup.trim().ifBlank { null })

    suspend fun swapExercise(workoutId: Long, sourceId: Long, replacementId: Long): Boolean = database.withTransaction {
        val dao = database.workoutDao()
        val date = dao.activeWorkoutDate(workoutId) ?: return@withTransaction false
        val sets = dao.sets(workoutId)
        val pending = sets.filter { it.exerciseId == sourceId && !it.isCompleted }
        if (pending.isEmpty() || sets.any { it.exerciseId == replacementId } ||
            database.exerciseDao().findById(replacementId) == null
        ) return@withTransaction false

        // Keep the original slot, targets and superset. Never transfer a load across exercises.
        val history = dao.latestCompletedSets(replacementId, date, workoutId).groupBy { it.setType }
        val positions = mutableMapOf<String, Int>()
        dao.replacePendingSets(pending.mapIndexed { index, set ->
            val position = positions.getOrDefault(set.setType, 0)
            positions[set.setType] = position + 1
            val prior = history[set.setType]?.getOrNull(position)
            set.copy(exerciseId = replacementId, setNumber = index + 1, reps = prior?.reps ?: set.targetRepLow,
                weightKg = prior?.weightKg, rpe = null)
        })
        true
    }

    suspend fun toggleFavorite(exerciseId: Long) = database.exerciseDao().toggleFavorite(exerciseId)
    suspend fun updateMuscleGroup(exerciseId: Long, group: String) = database.exerciseDao().updateMuscleGroup(exerciseId, group)
    suspend fun deleteExercise(exerciseId: Long) = database.exerciseDao().deleteIfUnused(exerciseId) == 1
    suspend fun mergeExercises(sourceIds: List<Long>, targetId: Long) = database.withTransaction {
        sourceIds.distinct().filter { it != targetId }.forEach { sourceId ->
            database.workoutDao().setsForExercise(sourceId).groupBy { it.workoutId }.forEach { (workoutId, sets) ->
                val first = database.workoutDao().maxSetNumber(workoutId, targetId) + 1
                sets.forEachIndexed { index, set -> database.workoutDao().moveSet(set.id, targetId, first + index) }
            }
            database.templateDao().linesForExercise(sourceId).forEach { line ->
                val target = database.templateDao().lineForExercise(line.templateId, targetId)
                if (target == null) database.templateDao().moveLine(line.id, targetId)
                else {
                    database.templateDao().updateLine(target.id, target.targetSets + line.targetSets, listOfNotNull(target.repLow, line.repLow).minOrNull(), listOfNotNull(target.repHigh, line.repHigh).maxOrNull())
                    database.templateDao().deleteLine(line.id)
                }
            }
            val exercises = database.exerciseDao()
            exercises.findById(sourceId)?.machineSetup?.let { setup ->
                val existing = exercises.findById(targetId)?.machineSetup
                exercises.saveMachineSetup(targetId, listOfNotNull(existing, setup).distinct().joinToString("\n"))
            }
            check(exercises.deleteIfUnused(sourceId) == 1)
        }
    }
    suspend fun mergeExercises(sourceId: Long, targetId: Long) = mergeExercises(listOf(sourceId), targetId)
    suspend fun deleteSet(setId: Long) = database.workoutDao().deleteSet(setId)
    suspend fun createTemplate(name: String, notes: String? = null) =
        database.templateDao().insertTemplate(WorkoutTemplateEntity(name = name, notes = notes))
    suspend fun createTemplate(name: String, targets: List<TemplateTarget>) =
        database.templateDao().createTemplate(name, targets)
    suspend fun createTemplateFromWorkout(workoutId: Long, name: String): Long = database.withTransaction {
        val targets = database.workoutDao().sets(workoutId).groupBy { it.exerciseId }.map { (_, sets) ->
            TemplateTarget(sets.first().exerciseId, sets.size, sets.mapNotNull { it.targetRepLow ?: it.reps }.minOrNull(), sets.mapNotNull { it.targetRepHigh ?: it.reps }.maxOrNull(), sets.first().setType, sets.first().supersetGroup)
        }
        require(targets.isNotEmpty()) { "Workout has no exercises" }
        database.templateDao().createTemplate(name, targets)
    }
    suspend fun deleteTemplate(id: Long) = database.templateDao().deleteTemplate(id)
    suspend fun addTemplateLine(templateId: Long, exerciseId: Long, targetSets: Int, repLow: Int?, repHigh: Int?) =
        database.templateDao().insertLine(TemplateExerciseEntity(templateId = templateId, exerciseId = exerciseId, targetSets = targetSets, repLow = repLow, repHigh = repHigh))
    suspend fun deleteTemplateLine(id: Long) = database.templateDao().deleteLine(id)
    suspend fun updateTemplateLine(id: Long, sets: Int, low: Int?, high: Int?) = database.templateDao().updateLine(id, sets, low, high)
    suspend fun reorderTemplateLines(lines: List<TemplateLine>) = lines.forEachIndexed { index, line -> database.templateDao().updatePosition(line.id, index) }
    suspend fun startFromTemplate(templateId: Long, date: String): Long = database.withTransaction {
        val template = database.templateDao().template(templateId) ?: error("Template not found")
        val lines = database.templateDao().lines(templateId)
        val previous = mutableMapOf<Long, List<WorkoutSetEntity>>()
        for (line in lines) {
            if (line.exerciseId !in previous) {
                previous[line.exerciseId] = database.workoutDao().latestCompletedSets(line.exerciseId, date)
            }
        }
        val stubs = lines.flatMap { line ->
            (1..line.targetSets).map { number ->
                val prior = previous[line.exerciseId].orEmpty().firstOrNull { it.setNumber == number }
                    ?: previous[line.exerciseId].orEmpty().lastOrNull()
                WorkoutSetEntity(
                    workoutId = 0,
                    exerciseId = line.exerciseId,
                    setNumber = number,
                    reps = prior?.reps ?: line.repLow,
                    weightKg = prior?.weightKg,
                    setType = line.setType,
                    supersetGroup = line.supersetGroup,
                    targetRepLow = line.repLow,
                    targetRepHigh = line.repHigh,
                )
            }
        }
        database.workoutDao().createWorkout(WorkoutEntity(performedOn = date, name = template.name), stubs)
    }
    suspend fun addFood(value: FoodEntryEntity, saveForReuse: Boolean = false): Long = database.withTransaction {
        val id = database.foodDao().insert(value)
        if (saveForReuse) database.foodDao().save(SavedFoodEntity(name = value.name, calories = value.calories, proteinG = value.proteinG, carbsG = value.carbsG, fatG = value.fatG))
        id
    }
    suspend fun updateFood(value: FoodEntryEntity) = database.foodDao().update(value.copy(updatedAt = System.currentTimeMillis()))
    suspend fun deleteFood(value: FoodEntryEntity) = database.foodDao().delete(value)
    suspend fun updateSavedFood(value: SavedFoodEntity) = database.foodDao().updateSaved(value)
    suspend fun deleteSavedFood(value: SavedFoodEntity) = database.foodDao().deleteSaved(value.name)

    suspend fun restoreExerciseCatalog(context: Context) {
        val source = JSONArray(context.assets.open("exercises.json").bufferedReader().use { it.readText() })
        val exercises = ArrayList<ExerciseEntity>(source.length())
        for (index in 0 until source.length()) {
            val item = source.getJSONObject(index)
            exercises += ExerciseEntity(
                name = item.getString("name").replaceFirstChar(Char::uppercase),
                muscleGroup = canonicalMuscleGroup(item.optString("target").ifBlank { null }),
                sourceId = item.getString("sourceId"),
                bodyPart = item.optString("bodyPart").ifBlank { null },
                equipment = item.optString("equipment").ifBlank { null },
                target = item.optString("target").ifBlank { null },
                secondaryMuscles = item.optString("secondaryMuscles").ifBlank { null },
                instructions = item.optString("instructions").ifBlank { null },
            )
        }
        database.exerciseDao().insertAll(exercises)
    }

    suspend fun normalizeBundledExerciseGroups() = database.withTransaction {
        database.exerciseDao().bundledExercises().forEach { exercise ->
            database.exerciseDao().updateMuscleGroup(exercise.id, canonicalMuscleGroup(exercise.target))
        }
    }

    suspend fun seedStockTemplates() {
        data class Stock(val name: String, val day: String, val lines: List<Triple<String, Int, IntRange>>)
        val stocks = listOf(
            Stock("Upper A", "Monday · Strength", listOf(
                Triple("Bench Press (Smith/Barbell)", 4, 5..8), Triple("Iso-Lateral Row", 3, 6..8),
                Triple("Overhead Press", 3, 8..10), Triple("Lat Pulldown", 3, 8..10),
                Triple("Preacher Curl", 3, 8..10), Triple("Rope Pushdown", 3, 10..12),
                Triple("Machine Lateral Raise", 3, 10..12),
            )),
            Stock("Lower A", "Tuesday · Strength", listOf(
                Triple("Leg Press", 4, 8..10), Triple("Romanian Deadlift", 3, 8..8),
                Triple("Assisted Pull-ups", 3, 8..10), Triple("Seated Leg Curl", 3, 10..12),
                Triple("Seated Calf Raise", 3, 12..15), Triple("Hanging Leg Raise", 3, 12..15),
                Triple("Cable Crunch", 3, 12..15),
            )),
            Stock("Upper B", "Thursday · Hypertrophy", listOf(
                Triple("Incline Smith Press", 3, 8..10), Triple("Seated Cable Row (V-Grip)", 3, 10..12),
                Triple("Lat Pulldown", 3, 10..12), Triple("Chest Fly (Machine/Cable)", 3, 12..15),
                Triple("Machine Lateral Raise", 3, 12..15), Triple("Rear Delt Fly", 3, 15..20),
                Triple("Cross-Body Hammer Curl", 3, 10..12), Triple("Overhead Rope Triceps Extension", 3, 10..12),
            )),
            Stock("Lower B", "Friday · Hypertrophy", listOf(
                Triple("Front Squat", 3, 8..10), Triple("Bulgarian Split Squat", 3, 10..10),
                Triple("Leg Curl", 3, 12..15), Triple("Leg Extension", 3, 12..15),
                Triple("Seated Calf Raise", 3, 15..20), Triple("Decline Sit-ups", 3, 10..15),
                Triple("Ab Wheel Rollouts", 3, 8..12),
            )),
        )
        stocks.forEachIndexed { index, stock ->
            val notes = "${stock.day} · Run 8–12 weeks · Keep 1–2 RIR; add weight after reaching top reps."
            val existing = database.templateDao().templateByName(stock.name)
            if (existing != null && existing.notes?.contains("Run 8–12 weeks") != true) return@forEachIndexed
            val templateId = existing?.id ?: database.templateDao().insertTemplate(WorkoutTemplateEntity(name = stock.name, notes = notes, position = -100 + index))
            if (existing != null) {
                database.templateDao().deleteLines(templateId)
                database.templateDao().updateStockTemplate(templateId, notes, -100 + index)
            }
            stock.lines.forEachIndexed { position, (name, sets, reps) ->
                val exercise = findOrCreateExercise(name, stockExerciseGroups.getValue(name))
                database.templateDao().insertLine(
                    TemplateExerciseEntity(templateId = templateId, exerciseId = exercise.id, position = position, targetSets = sets, repLow = reps.first, repHigh = reps.last),
                )
            }
        }
    }

    suspend fun backupDatabase(output: OutputStream) = withContext(Dispatchers.IO) {
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        File(requireNotNull(database.openHelper.writableDatabase.path)).inputStream().use { it.copyTo(output) }
    }

    suspend fun restoreDatabase(input: InputStream) = withContext(Dispatchers.IO) {
        val path = requireNotNull(database.openHelper.writableDatabase.path)
        val target = File(path)
        val staged = File(target.parentFile, "${target.name}.restore")
        val previous = File(target.parentFile, "${target.name}.before-restore")
        staged.outputStream().use { input.copyTo(it) }
        validateBackup(staged)
        database.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").use { it.moveToFirst() }
        database.close()
        previous.delete()
        check(target.renameTo(previous)) { "Could not prepare current database for restore" }
        if (!staged.renameTo(target)) {
            previous.renameTo(target)
            error("Could not install restored database")
        }
        File("$path-wal").delete()
        File("$path-shm").delete()
        previous.delete()
    }

    private fun validateBackup(file: File) {
        val header = ByteArray(16)
        file.inputStream().use { stream ->
            require(stream.read(header) == header.size && header.decodeToString() == "SQLite format 3\u0000") {
                "Selected file is not a Jimvro database backup"
            }
        }
        val restored = SQLiteDatabase.openDatabase(file.path, null, SQLiteDatabase.OPEN_READONLY)
        restored.use { db ->
            val version = db.rawQuery("PRAGMA user_version", null).use { cursor ->
                check(cursor.moveToFirst())
                cursor.getInt(0)
            }
            require(version in 1..10) { "Unsupported backup version: $version" }
            val required = setOf("measurements", "workouts", "workout_sets", "food_entries")
            val present = db.rawQuery("SELECT name FROM sqlite_master WHERE type='table'", null).use { cursor ->
                buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) }
            }
            require(present.containsAll(required)) { "Selected database is missing Jimvro data tables" }
        }
    }

    suspend fun findOrCreateExercise(rawName: String, muscleGroup: String = "other"): ExerciseEntity {
        val name = rawName.trim().replaceFirstChar(Char::uppercase)
        require(name.isNotBlank()) { "Exercise name is required" }
        database.exerciseDao().findByName(name)?.let { existing ->
            if (existing.muscleGroup == "other" && muscleGroup != "other") {
                database.exerciseDao().updateMuscleGroup(existing.id, muscleGroup)
                return existing.copy(muscleGroup = muscleGroup)
            }
            return existing
        }
        val id = database.exerciseDao().insert(ExerciseEntity(name = name, muscleGroup = muscleGroup))
        return database.exerciseDao().findByName(name) ?: ExerciseEntity(id = id, name = name, muscleGroup = muscleGroup)
    }

    suspend fun estimateFoodFromPhoto(apiKey: String, imageBytes: ByteArray, mimeType: String = "image/jpeg") =
        requestFoodPhotoEstimate(apiKey, imageBytes, mimeType)

    suspend fun lookupBarcode(rawCode: String): Result<BarcodeProductEntity> = withContext(Dispatchers.IO) {
        runCatching {
            val barcode = rawCode.filter(Char::isDigit)
            require(barcode.length >= 6) { "Invalid barcode" }
            database.foodDao().getBarcodeProduct(barcode)?.takeIf {
                it.caloriesPer100g != null || it.proteinPer100g != null
            }?.let { return@runCatching it }

            val url = URL(
                "https://world.openfoodfacts.org/api/v2/product/$barcode.json" +
                    "?fields=code,product_name,brands,nutriments,serving_quantity",
            )
            val connection = url.openConnection() as HttpURLConnection
            connection.connectTimeout = 10_000
            connection.readTimeout = 10_000
            connection.setRequestProperty("User-Agent", "jimvro-android/0.1 (local-first food diary)")
            try {
                require(connection.responseCode in 200..299) { "Product lookup failed" }
                val root = connection.inputStream.bufferedReader().use { JSONObject(it.readText()) }
                require(root.optInt("status") == 1) { "Product not found" }
                val product = root.getJSONObject("product")
                val nutrients = product.optJSONObject("nutriments") ?: JSONObject()
                val name = product.optString("product_name").ifBlank {
                    product.optString("brands").ifBlank { "Scanned food" }
                }
                fun number(vararg keys: String): Double? = keys.firstNotNullOfOrNull { key ->
                    nutrients.optDouble(key, Double.NaN).takeUnless(Double::isNaN)
                }
                val servingG = product.optDouble("serving_quantity", Double.NaN).takeUnless(Double::isNaN)
                fun per100(per100Keys: Array<String>, servingKeys: Array<String>): Double? =
                    number(*per100Keys) ?: number(*servingKeys)?.let { servingValue ->
                        servingG?.takeIf { it > 0 }?.let { servingValue * 100.0 / it }
                    }
                val calories = per100(arrayOf("energy-kcal_100g", "energy_kcal_100g"), arrayOf("energy-kcal_serving", "energy_kcal_serving"))
                    ?: number("energy_100g")?.div(4.184)

                BarcodeProductEntity(
                    barcode = barcode,
                    name = name,
                    caloriesPer100g = calories,
                    proteinPer100g = per100(arrayOf("proteins_100g", "protein_100g"), arrayOf("proteins_serving", "protein_serving")),
                    carbsPer100g = per100(arrayOf("carbohydrates_100g", "carbs_100g"), arrayOf("carbohydrates_serving", "carbs_serving")),
                    fatPer100g = per100(arrayOf("fat_100g"), arrayOf("fat_serving")),
                    servingG = servingG,
                ).also { database.foodDao().cacheBarcodeProduct(it) }
            } finally {
                connection.disconnect()
            }
        }
    }
}
