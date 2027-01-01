package com.divyateja.jimvro.data

import androidx.room.Room
import com.divyateja.jimvro.domain.Focus
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class RepositoryBehaviorTest {
    @Test fun flexibleStartKeepsOrderAndCountsOnlyLoggedWork() = withRepository { repo ->
        val date = "2026-07-20"
        val row = repo.findOrCreateExercise("Seated cable row", "back")
        val curl = repo.findOrCreateExercise("Preacher Curl", "biceps")
        repo.createTemplate("Pull", listOf(TemplateTarget(row.id, 3, 8, 10), TemplateTarget(curl.id, 2, 10, 12)))
        assertEquals(5, repo.templateMuscleSets.first().sumOf { it.sets })
        repo.createWorkout(WorkoutEntity(performedOn = date, finishedAt = 1L), listOf(
            WorkoutSetEntity(workoutId = 0, exerciseId = row.id, setType = "warmup", reps = 5, weightKg = 10.0, isCompleted = true),
            WorkoutSetEntity(workoutId = 0, exerciseId = row.id, setNumber = 2, reps = 8, weightKg = 30.0, isCompleted = true),
        ))
        val id = repo.startFlexible(date, row.id, Focus.CURLS)
        assertEquals(id, repo.startFlexible(date, curl.id, Focus.AUTO))
        val sets = repo.workoutSets(id).first()
        assertEquals(row.id, sets.single().exerciseId)
        assertEquals("CURLS", repo.workout(id).first()?.flexibleFocus)
        assertFalse(repo.acceptSuggestion(id, curl.id))
        assertEquals(30.0, sets.first().weightKg!!, 0.001)
        assertTrue(sets.none { it.isCompleted })
        assertEquals(1, repo.weeklyMuscleSets(date).first().single().setCount)
        repo.completeSet(sets.first().id, 8, 30.0)
        assertFalse(repo.acceptSuggestion(id, row.id))
        val added = coroutineScope { List(2) { async { repo.acceptSuggestion(id, curl.id) } }.awaitAll() }
        assertEquals(1, added.count { it })
        val updated = repo.workoutSets(id).first()
        assertEquals(listOf(row.id, curl.id), updated.map { it.exerciseId })
        assertNull(updated.last().weightKg)
        assertFalse(updated.last().isCompleted)
        assertEquals(2, repo.weeklyMuscleSets(date).first().single().setCount)
        repo.finishWorkout(id)
        assertFalse(repo.acceptSuggestion(id, curl.id))
    }

    @Test
    fun concurrentOneSetStartsReuseOneUnloggedSet() = withRepository { repository ->
        val exercise = repository.findOrCreateExercise("Row")
        val ids = coroutineScope {
            List(2) { async { repository.startOneSet(exercise.id, "2026-07-20") } }.awaitAll()
        }
        assertEquals(ids.first(), ids.last())
        val session = repository.workouts.first().single()
        assertEquals(0, session.setCount)
        assertFalse(repository.workoutSets(session.id).first().single().isCompleted)
    }

    @Test
    fun backdatedWorkoutIsStoredOnSelectedDay() = withRepository { repository ->
        val workoutId = repository.addWorkout(WorkoutEntity(performedOn = "2026-07-20", name = "Backdated"))

        assertEquals(1, repository.workoutsOn("2026-07-20").first())
        assertEquals(0, repository.workoutsOn("2026-07-27").first())
        assertEquals("2026-07-20", repository.workout(workoutId).first()?.performedOn)
    }

    @Test
    fun workoutVolumeAndCascadeDeleteStayConsistent() = withRepository { repository ->
        val exercise = repository.findOrCreateExercise("Test press")
        val workoutId = repository.createWorkout(
            WorkoutEntity(performedOn = "2026-07-27", name = "Volume test"),
            listOf(
                WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 1, reps = 8, weightKg = 60.0, isCompleted = true),
                WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 2, reps = 10, weightKg = 60.0, isCompleted = true),
            ),
        )

        val summary = repository.workouts.first().single()
        assertEquals(2, summary.setCount)
        assertEquals(1_080.0, summary.volumeKg, 0.001)

        repository.deleteWorkout(workoutId)
        assertEquals(emptyList<WorkoutSetDetail>(), repository.workoutSets(workoutId).first())
        assertNull(repository.workout(workoutId).first())
    }

    @Test
    fun startingTemplatePreservesDateTargetsAndSetMetadata() = withRepository { repository ->
        val press = repository.findOrCreateExercise("Template press")
        val row = repository.findOrCreateExercise("Template row")
        val templateId = repository.createTemplate(
            "Test template",
            listOf(
                TemplateTarget(press.id, targetSets = 3, repLow = 5, repHigh = 8, setType = "working", supersetGroup = 4),
                TemplateTarget(row.id, targetSets = 2, repLow = 10, repHigh = 12, setType = "warmup", supersetGroup = 4),
            ),
        )

        val workoutId = repository.startFromTemplate(templateId, "2026-07-19")
        val workout = repository.workout(workoutId).first()
        val sets = repository.workoutSets(workoutId).first()

        assertEquals("2026-07-19", workout?.performedOn)
        assertEquals("Test template", workout?.name)
        assertEquals(listOf(1, 2, 3), sets.filter { it.exerciseId == press.id }.map { it.setNumber })
        assertEquals(listOf("warmup", "warmup"), sets.filter { it.exerciseId == row.id }.map { it.setType })
        assertEquals(setOf(4), sets.mapNotNull { it.supersetGroup }.toSet())
        assertEquals(setOf(5), sets.filter { it.exerciseId == press.id }.mapNotNull { it.targetRepLow }.toSet())
        assertEquals(setOf(12), sets.filter { it.exerciseId == row.id }.mapNotNull { it.targetRepHigh }.toSet())
    }

    @Test
    fun templatePrefillsPreviousSetsWithoutLoggingThemUntilMarkedDone() = withRepository { repository ->
        val exercise = repository.findOrCreateExercise("Prefilled press")
        repository.createWorkout(WorkoutEntity(performedOn = "2026-07-18"), listOf(
            WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 1, reps = 8, weightKg = 50.0, isCompleted = true),
            WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 2, reps = 9, weightKg = 55.0, isCompleted = true),
        ))
        val templateId = repository.createTemplate("Prefill test", listOf(TemplateTarget(exercise.id, 3, 6, 10)))

        val workoutId = repository.startFromTemplate(templateId, "2026-07-20")
        val sets = repository.workoutSets(workoutId).first()
        assertEquals(listOf(8, 9, 9), sets.map { it.reps })
        assertEquals(listOf(50.0, 55.0, 55.0), sets.map { it.weightKg })
        assertTrue(sets.none { it.isCompleted })
        assertEquals(0, repository.workouts.first().first { it.id == workoutId }.setCount)
        assertEquals(0.0, repository.workouts.first().first { it.id == workoutId }.volumeKg, 0.001)
        assertEquals(1, repository.exerciseProgress(exercise.id).first().size)

        repository.completeSet(sets.first().id, 8, 50.0)
        assertEquals(1, repository.workouts.first().first { it.id == workoutId }.setCount)
        assertEquals(400.0, repository.workouts.first().first { it.id == workoutId }.volumeKg, 0.001)
        repository.uncompleteSet(sets.first().id)
        assertEquals(0, repository.workouts.first().first { it.id == workoutId }.setCount)
        repository.completeSet(sets.first().id, 8, 50.0)
        repository.updateSet(sets.first().id, 10, 52.5)
        assertFalse(repository.workoutSets(workoutId).first().first().isCompleted)
    }

    @Test
    fun addingExercisePrefillsLastCompletedSetWithoutLoggingIt() = withRepository { repository ->
        val exercise = repository.findOrCreateExercise("Added press")
        repository.createWorkout(WorkoutEntity(performedOn = "2026-07-18"), listOf(
            WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 8, weightKg = 50.0, isCompleted = true),
        ))
        val workoutId = repository.addWorkout(WorkoutEntity(performedOn = "2026-07-20"))

        repository.appendSet(workoutId, exercise.id, prefillFromHistory = true)
        val set = repository.workoutSets(workoutId).first().single()
        assertEquals(8, set.reps)
        assertEquals(50.0, set.weightKg!!, 0.001)
        assertFalse(set.isCompleted)
        assertEquals(0, repository.workouts.first().first { it.id == workoutId }.setCount)
    }

    @Test
    fun savedFoodAndDailyNutritionUseLoggedMacros() = withRepository { repository ->
        repository.addFood(
            FoodEntryEntity(
                consumedOn = "2026-07-27",
                meal = "lunch",
                name = "Chicken",
                calories = 200.0,
                proteinG = 40.0,
                carbsG = 2.0,
                fatG = 5.0,
            ),
            saveForReuse = true,
        )
        repository.addFood(
            FoodEntryEntity(
                consumedOn = "2026-07-27",
                meal = "lunch",
                name = "Rice",
                calories = 300.0,
                proteinG = 6.0,
                carbsG = 65.0,
                fatG = 1.0,
            ),
        )

        val nutrition = repository.nutritionOn("2026-07-27").first()
        assertEquals(500.0, nutrition.calories, 0.001)
        assertEquals(46.0, nutrition.proteinG, 0.001)
        assertEquals(67.0, nutrition.carbsG, 0.001)
        assertEquals(6.0, nutrition.fatG, 0.001)
        assertEquals(listOf("Chicken"), repository.savedFoods.first().map { it.name })
    }

    @Test
    fun previousSetsIgnoreWorkoutsAfterCurrentDate() = withRepository { repository ->
        val exercise = repository.findOrCreateExercise("Previous-set lift")
        val olderId = repository.createWorkout(
            WorkoutEntity(performedOn = "2026-07-18"),
            listOf(WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 8, weightKg = 50.0, isCompleted = true)),
        )
        repository.createWorkout(
            WorkoutEntity(performedOn = "2026-07-22"),
            listOf(WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 5, weightKg = 70.0, isCompleted = true)),
        )
        val currentId = repository.addWorkout(WorkoutEntity(performedOn = "2026-07-20"))

        val previous = repository.previousSets(currentId, exercise.id).first()
        assertEquals(olderId, repository.workouts.first().first { it.performedOn == "2026-07-18" }.id)
        assertEquals(listOf("2026-07-18"), previous.map { it.performedOn }.distinct())
        assertEquals(50.0, previous.single().weightKg!!, 0.001)
    }

    @Test
    fun previousSetsIgnoreSkippedTemplateWorkout() = withRepository { repository ->
        val exercise = repository.findOrCreateExercise("Skipped previous lift")
        repository.createWorkout(
            WorkoutEntity(performedOn = "2026-07-18"),
            listOf(WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 8, weightKg = 50.0, isCompleted = true)),
        )
        repository.createWorkout(
            WorkoutEntity(performedOn = "2026-07-20"),
            listOf(WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id)),
        )
        val currentId = repository.addWorkout(WorkoutEntity(performedOn = "2026-07-22"))

        val previous = repository.previousSets(currentId, exercise.id).first()
        assertEquals(listOf("2026-07-18"), previous.map { it.performedOn }.distinct())
        assertEquals(50.0, previous.single().weightKg!!, 0.001)
    }

    @Test
    fun previousSetsIgnorePrefilledButUncompletedWorkout() = withRepository { repository ->
        val exercise = repository.findOrCreateExercise("Unfinished press")
        repository.createWorkout(WorkoutEntity(performedOn = "2026-07-18"), listOf(
            WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 8, weightKg = 50.0, isCompleted = true),
        ))
        repository.createWorkout(WorkoutEntity(performedOn = "2026-07-20"), listOf(
            WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 8, weightKg = 55.0),
        ))
        val currentId = repository.addWorkout(WorkoutEntity(performedOn = "2026-07-22"))

        assertEquals(listOf("2026-07-18"), repository.previousSets(currentId, exercise.id).first().map { it.performedOn })
        assertEquals(50.0, repository.personalRecords.first().single().weightKg, 0.001)
    }

    @Test
    fun deletesOnlyExercisesWithoutHistoryOrTemplateUse() = withRepository { repository ->
        val unused = repository.findOrCreateExercise("Unused exercise")
        assertTrue(repository.deleteExercise(unused.id))

        val logged = repository.findOrCreateExercise("Logged exercise")
        repository.createWorkout(
            WorkoutEntity(performedOn = "2026-07-20"),
            listOf(WorkoutSetEntity(workoutId = 0, exerciseId = logged.id, reps = 8, weightKg = 50.0)),
        )
        assertFalse(repository.deleteExercise(logged.id))

        val templated = repository.findOrCreateExercise("Templated exercise")
        repository.createTemplate("Delete guard", listOf(TemplateTarget(exerciseId = templated.id, targetSets = 3, repLow = 8, repHigh = 12)))
        assertFalse(repository.deleteExercise(templated.id))
    }

    @Test
    fun restoreExerciseCatalogKeepsExistingExercises() = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, JimvroDatabase::class.java).build()
        try {
            val repository = JimvroRepository(database)
            repository.findOrCreateExercise("My custom press")
            repository.restoreExerciseCatalog(context)

            val names = repository.exercises.first().map { it.name }
            assertTrue("3/4 sit-up" in names)
            assertEquals(1, names.count { it == "My custom press" })
        } finally {
            database.close()
        }
    }

    @Test
    fun personalRecordRequiresBeatingPriorWorkingWeight() = withRepository { repository ->
        val exercise = repository.findOrCreateExercise("PR lift")
        val workoutId = repository.createWorkout(
            WorkoutEntity(performedOn = "2026-07-27"),
            listOf(
                WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 1, reps = 8, weightKg = 60.0, isCompleted = true),
                WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 2, reps = 6, weightKg = 62.5, isCompleted = true),
            ),
        )
        val sets = repository.workoutSets(workoutId).first()

        assertFalse(repository.isWeightPersonalRecord(exercise.id, sets[1].id, 60.0))
        assertTrue(repository.isWeightPersonalRecord(exercise.id, sets[1].id, 62.5))
    }

    @Test
    fun mergeExercisesPreservesWorkoutHistoryAndTemplateSets() = withRepository { repository ->
        val old = repository.findOrCreateExercise("Old press")
        val older = repository.findOrCreateExercise("Older press")
        val canonical = repository.findOrCreateExercise("Press")
        val workoutId = repository.createWorkout(WorkoutEntity(performedOn = "2026-07-27"), listOf(
            WorkoutSetEntity(workoutId = 0, exerciseId = old.id, reps = 8, weightKg = 60.0),
            WorkoutSetEntity(workoutId = 0, exerciseId = older.id, reps = 7, weightKg = 62.5),
            WorkoutSetEntity(workoutId = 0, exerciseId = canonical.id, reps = 6, weightKg = 65.0),
        ))
        val templateId = repository.createTemplate("Press day", listOf(
            TemplateTarget(old.id, 2, 8, 10), TemplateTarget(older.id, 1, 8, 10), TemplateTarget(canonical.id, 3, 6, 8),
        ))

        repository.mergeExercises(listOf(old.id, older.id), canonical.id)

        assertEquals(listOf(canonical.id, canonical.id, canonical.id), repository.workoutSets(workoutId).first().map { it.exerciseId })
        assertEquals(listOf(6), repository.templateLines(templateId).first().map { it.targetSets })
        assertFalse(repository.exercises.first().any { it.id == old.id })
        assertFalse(repository.exercises.first().any { it.id == older.id })
    }

    @Test
    fun workoutCanBecomeTemplate() = withRepository { repository ->
        val exercise = repository.findOrCreateExercise("Template lift")
        val workoutId = repository.createWorkout(WorkoutEntity(performedOn = "2026-07-27"), listOf(
            WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 8, targetRepLow = 6, targetRepHigh = 10),
            WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 9, targetRepLow = 6, targetRepHigh = 10),
        ))

        val templateId = repository.createTemplateFromWorkout(workoutId, "Past workout")

        val line = repository.templateLines(templateId).first().single()
        assertEquals("Past workout", repository.templates.first().single { it.id == templateId }.name)
        assertEquals(2, line.targetSets)
        assertEquals(6, line.repLow)
        assertEquals(10, line.repHigh)
    }

    @Test fun swapMovesOnlyPendingSetsAndNeverEditsTemplateOrCopiesTheOriginalLoad() = withRepository { repo ->
        val source = repo.findOrCreateExercise("Machine chest press", "chest")
        val target = repo.findOrCreateExercise("Dumbbell bench press", "chest")
        val other = repo.findOrCreateExercise("Cable row", "back")
        repo.saveMachineSetup(source.id, "Seat 4")
        repo.saveMachineSetup(target.id, "  Bench 2  ")
        val date = "2026-12-10"
        repo.createWorkout(WorkoutEntity(performedOn = date, finishedAt = 1), listOf(
            WorkoutSetEntity(workoutId = 0, exerciseId = target.id, reps = 9, weightKg = 24.0, isCompleted = true),
        ))
        val template = repo.createTemplate("Push", listOf(
            TemplateTarget(source.id, 3, 8, 12, supersetGroup = 1), TemplateTarget(other.id, 2, 6, 10),
        ))
        val id = repo.startFromTemplate(template, date)
        val before = repo.workoutSets(id).first()
        repo.completeSet(before.first().id, 10, 65.0)
        repo.updateSet(before[1].id, 12, 100.0, 8.0)
        assertFalse(repo.swapExercise(id, source.id, other.id))
        assertTrue(repo.swapExercise(id, source.id, target.id))
        val after = repo.workoutSets(id).first()
        assertEquals(before.map { it.id }, after.map { it.id })
        assertEquals(source.id, after.first().exerciseId)
        assertEquals("Seat 4", after.first().machineSetup)
        assertTrue(after.first().isCompleted)
        assertEquals(65.0, after.first().weightKg!!, 0.001)
        val moved = after.filter { it.exerciseId == target.id }
        assertEquals(listOf(1, 2), moved.map { it.setNumber })
        assertEquals(listOf(9, 8), moved.map { it.reps })
        assertEquals(listOf(24.0, null), moved.map { it.weightKg })
        assertTrue(moved.all { !it.isCompleted && it.rpe == null && it.supersetGroup == 1 &&
            it.targetRepLow == 8 && it.targetRepHigh == 12 && it.machineSetup == "Bench 2" })
        assertEquals(before.takeLast(2), after.takeLast(2))
        assertEquals(source.id, repo.templateLines(template).first().first().exerciseId)
        repo.finishWorkout(id)
        assertFalse(repo.swapExercise(id, target.id, repo.findOrCreateExercise("Fly").id))
        val next = repo.startFromTemplate(template, "2026-12-12")
        assertEquals(3, repo.workoutSets(next).first().count { it.exerciseId == source.id })
        repo.saveMachineSetup(source.id, " ")
        assertNull(repo.workoutSets(next).first().first().machineSetup)
    }

    @Test fun previousSetsIgnoreLaterSameDaySessions() = withRepository { repo ->
        val id = repo.findOrCreateExercise("Chest fly").id
        val day = WorkoutEntity(performedOn = "2026-12-11")
        val set = WorkoutSetEntity(workoutId = 0, exerciseId = id, reps = 10, isCompleted = true)
        repo.createWorkout(day, listOf(set))
        val current = repo.addWorkout(day)
        repo.createWorkout(day, listOf(set.copy(reps = 12)))
        assertEquals(10, repo.previousSets(current, id).first().single().reps)
    }

    private fun withRepository(block: suspend (JimvroRepository) -> Unit) = runBlocking {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = Room.inMemoryDatabaseBuilder(context, JimvroDatabase::class.java).build()
        try {
            block(JimvroRepository(database))
        } finally {
            database.close()
        }
    }
}
