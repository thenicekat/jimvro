package com.divyateja.jimvro.ui

import android.graphics.Bitmap
import android.os.SystemClock
import android.Manifest
import android.os.Build
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHasClickAction
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.room.Room
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.Color
import androidx.test.espresso.Espresso
import androidx.test.platform.app.InstrumentationRegistry
import com.divyateja.jimvro.AppViewModel
import com.divyateja.jimvro.data.ExerciseEntity
import com.divyateja.jimvro.data.MeasurementEntity
import com.divyateja.jimvro.data.FoodEntryEntity
import com.divyateja.jimvro.data.JimvroDatabase
import com.divyateja.jimvro.data.JimvroRepository
import com.divyateja.jimvro.data.WorkoutEntity
import com.divyateja.jimvro.data.WorkoutSetEntity
import com.divyateja.jimvro.ui.theme.JimvroTheme
import com.divyateja.jimvro.ui.theme.AccentColor
import com.divyateja.jimvro.ui.theme.accentPalette
import com.divyateja.jimvro.ui.theme.ThemeMode
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.ExternalResource
import org.junit.rules.RuleChain

/** Isolated databases: these regressions never add or delete the user's diary data. */
class UiRefinementFlowTest {
    private val rule = createComposeRule()
    private lateinit var database: JimvroDatabase
    private lateinit var repository: JimvroRepository
    private val store = ViewModelStore()
    private val date = LocalDate.now().toString()
    private var displayedAccent: Color? = null

    // The Compose rule must dispose its database collectors before their connection closes.
    @get:Rule val fixture: RuleChain = RuleChain.outerRule(object : ExternalResource() {
        override fun before() {
            val context = InstrumentationRegistry.getInstrumentation().targetContext
            database = Room.inMemoryDatabaseBuilder(context, JimvroDatabase::class.java).build()
            repository = JimvroRepository(database)
        }

        override fun after() {
            InstrumentationRegistry.getInstrumentation().runOnMainSync { store.clear() }
            database.close()
        }
    }).around(rule)

    private fun launch(
        theme: ThemeMode = ThemeMode.DARK,
        goalsConfirmed: Boolean = true,
        weightUnit: String = "kg",
        feedback: HapticFeedback? = null,
    ) {
        val viewModel = ViewModelProvider(store, AppViewModel.Factory(repository))[AppViewModel::class.java]
        val workoutCount = runBlocking { repository.workouts.first().size }
        val foodCount = runBlocking { repository.foodEntries.first().size }
        rule.setContent {
            var settings by remember {
                mutableStateOf(AppSettings(
                    nutritionGoalsConfirmed = goalsConfirmed,
                    weightUnit = weightUnit,
                    proteinRemindersEnabled = false,
                    bodyRemindersEnabled = false,
                ))
            }
            var currentTheme by remember { mutableStateOf(theme) }
            JimvroTheme(currentTheme, settings.accentColor) {
                val accent = MaterialTheme.colorScheme.secondary
                SideEffect { displayedAccent = accent }
                CompositionLocalProvider(LocalHapticFeedback provides (feedback ?: LocalHapticFeedback.current)) {
                    JimvroApp(viewModel, currentTheme, { currentTheme = it }, settings) { settings = it }
                }
            }
        }
        rule.waitUntil(5_000) { viewModel.workouts.value.size == workoutCount && viewModel.foodEntries.value.size == foodCount }
    }

    private fun screenshot(name: String) {
        Espresso.closeSoftKeyboard()
        rule.waitForIdle()
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        // Compose idle doesn't await Android window transitions or the compositor's last frame.
        instrumentation.waitForIdleSync()
        SystemClock.sleep(500)
        val config = instrumentation.targetContext.resources.configuration
        val directory = InstrumentationRegistry.getArguments().getString("additionalTestOutputDir")?.let(::File)
            ?: instrumentation.targetContext.getExternalFilesDir("design-qa")
        val output = File(directory, "$name-font${config.fontScale}-orientation${config.orientation}.png")
        output.parentFile?.mkdirs()
        instrumentation.uiAutomation.takeScreenshot()?.let { bitmap ->
            output.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
            bitmap.recycle()
        }
    }

    @Test fun darkAccentsUpdateGloballyAndFoodControlsAreIconOnly() = checkAppearance(ThemeMode.DARK, AccentColor.BLUE)

    @Test fun lightAccentsUpdateGloballyAndFoodControlsAreIconOnly() = checkAppearance(ThemeMode.LIGHT, AccentColor.ROSE)

    private fun checkAppearance(theme: ThemeMode, chosen: AccentColor) {
        launch(theme)
        rule.onAllNodesWithText("Home").assertCountEquals(1)
        rule.onNodeWithText("Today").assertDoesNotExist()
        val locale = InstrumentationRegistry.getInstrumentation().targetContext.resources.configuration.locales[0]
        val oldDateHeading = LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM", locale)).uppercase(locale)
        rule.onNodeWithText(oldDateHeading).assertDoesNotExist()
        screenshot("home-${theme.name.lowercase()}")
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithContentDescription("Olive accent").assertIsSelected()
        AccentColor.entries.forEach { accent ->
            rule.onNodeWithContentDescription("${accent.label} accent").performClick().assertIsSelected()
            rule.runOnIdle { assertEquals(accentPalette(accent, theme == ThemeMode.DARK).color, displayedAccent) }
        }
        rule.onNodeWithContentDescription("${chosen.label} accent").performClick().assertIsSelected()
        rule.onNodeWithContentDescription("Olive accent").assertIsNotSelected()
        screenshot("settings-${chosen.name.lowercase()}")
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithText("Food").performClick()
        rule.onAllNodesWithText("Food").assertCountEquals(1)
        listOf("Barcode", "Camera", "Gallery").forEach { name ->
            rule.onNodeWithText(name).assertDoesNotExist()
            rule.onNodeWithContentDescription(name).assertIsDisplayed().assertHasClickAction()
        }
        screenshot("food-${chosen.name.lowercase()}")
        rule.onNodeWithContentDescription("Camera").performClick()
        rule.onNodeWithText("Set up photo estimates").assertIsDisplayed()
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithContentDescription("${chosen.label} accent").assertIsSelected()
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithText("Home").performClick()
        rule.onNodeWithText("Start workout").assertIsDisplayed()
    }

    @Test fun scrubbingAcrossMondayUpdatesBeforeReleaseAndCanReverse() {
        val today = LocalDate.of(2026, 12, 2)
        val selected = mutableStateOf(today)
        rule.setContent {
            JimvroTheme { JournalWeek(today, selected.value, emptySet()) { selected.value = it } }
        }
        val week = rule.onNodeWithTag("journal-week")
        week.performTouchInput {
            down(percentOffset(.20f, .50f))
            moveTo(percentOffset(.30f, .50f))
            moveTo(percentOffset(.84f, .50f))
        }
        rule.runOnIdle { check(selected.value < LocalDate.of(2026, 11, 30)) }
        week.performTouchInput {
            moveTo(percentOffset(.05f, .50f))
            up()
        }
        rule.runOnIdle { assertEquals(today, selected.value) }
    }

    @Test fun trainingHistoryCountsDaysAcrossWeeksAndOpensCalendar() {
        val monday = LocalDate.parse(date).with(DayOfWeek.MONDAY)
        runBlocking {
            val exercise = repository.findOrCreateExercise("Seated row")
            for (week in 1L..6L) {
                for ((offset, sets) in listOf(0L to 4, 2L to 8, 5L to 13)) {
                    val day = monday.minusWeeks(week).plusDays(offset)
                    repository.createWorkout(
                        WorkoutEntity(performedOn = day.toString(), name = "Back and shoulders", finishedAt = System.currentTimeMillis()),
                        (1..sets).map { WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = it,
                            reps = 8, weightKg = 35.0, isCompleted = true) },
                    )
                }
            }
        }
        launch(ThemeMode.DARK)
        rule.onNode(hasText("Streak") and hasText("6") and hasText("weeks")).assertIsDisplayed()
        screenshot("home-streak")
        rule.onNodeWithContentDescription("Last 18 weeks, 18 training days.", substring = true).assertIsDisplayed()
        rule.onNodeWithContentDescription("Open training calendar").performClick()
        rule.onNodeWithContentDescription("Previous month").assertIsDisplayed()
        rule.onNodeWithText("Home").performClick()
        rule.onNodeWithText("Start workout").assertIsDisplayed()
        rule.onNodeWithText("Workouts").performClick()
        rule.onNodeWithText("18 training days · 18 weeks").assertIsDisplayed()
        screenshot("training-history")
        rule.onNodeWithText("Calendar").performClick()
        rule.onNodeWithContentDescription("Previous month").assertIsDisplayed()
    }

    @Test fun homeSummarizesCompletedSetsAcrossSessionsAndComparesWeighIns() {
        val prior = LocalDate.now().minusDays(1).toString()
        runBlocking {
            val exercise = repository.findOrCreateExercise("Seated row")
            for (name in listOf("Morning", "Evening")) {
                repository.createWorkout(
                    WorkoutEntity(performedOn = date, name = name, finishedAt = System.currentTimeMillis()),
                    listOf(
                        WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 1, reps = 8, weightKg = 50.0, isCompleted = true),
                        WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 2, reps = 8, weightKg = 50.0, isCompleted = false),
                    ),
                )
            }
            repository.addMeasurement(MeasurementEntity(measuredOn = prior, weightKg = 72.5))
            repository.addMeasurement(MeasurementEntity(measuredOn = date, weightKg = 72.0))
            repository.addFood(FoodEntryEntity(consumedOn = date, name = "Lunch", calories = 480.0,
                proteinG = 32.0, carbsG = 52.0, fatG = 16.0), false)
        }
        launch(ThemeMode.LIGHT)
        rule.onNodeWithText("2 sessions · 2 sets · 800 kg moved").assertIsDisplayed()
        rule.onNodeWithText("480 / 2000 kcal · 32 / 150 g protein", substring = true).assertIsDisplayed()
        rule.onNodeWithText("52 g carbs · 16 g fat", substring = true).assertIsDisplayed()
        rule.onNodeWithText("72 kg · -0.5 kg since", substring = true).assertIsDisplayed()
        screenshot("home-summary")
        val weeklyTotal = hasText("1 training day · 2 sets · 800 kg moved")
        rule.onNode(hasScrollToIndexAction()).performScrollToNode(weeklyTotal)
        rule.onNode(weeklyTotal).assertIsDisplayed()
    }

    @Test fun journalReadsTheChosenDayAndReturnsToToday() {
        val prior = LocalDate.now().minusWeeks(1)
        runBlocking {
            repository.addFood(FoodEntryEntity(consumedOn = prior.toString(), name = "Oats", proteinG = 13.0), saveForReuse = false)
            repository.addMeasurement(MeasurementEntity(measuredOn = prior.toString(), weightKg = 72.5))
            val exercise = repository.findOrCreateExercise("Seated row")
            repository.createWorkout(
                WorkoutEntity(performedOn = prior.toString(), name = "Pull session", finishedAt = System.currentTimeMillis()),
                listOf(WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 8, weightKg = 50.0, isCompleted = true)),
            )
        }
        launch(ThemeMode.LIGHT)
        rule.onNodeWithText("Last session · ", substring = true).assertIsDisplayed()
        rule.onNodeWithText("Last weigh-in · 72.5 kg on ", substring = true).assertIsDisplayed()
        rule.onNodeWithText("0 training days · 0 sets").assertDoesNotExist()
        screenshot("home-last")
        rule.onNodeWithContentDescription("Previous week").performClick()
        rule.onNodeWithText("Pull session").assertIsDisplayed()
        screenshot("rack-saved-day")
        rule.onNodeWithText("1 set · 400 kg moved").assertIsDisplayed()
        rule.onNodeWithText("13 / 150 g").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Back to today").performScrollTo().performClick()
        rule.onNodeWithText("Start workout").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Pull session").assertDoesNotExist()
        rule.onNodeWithText("Seated row").assertDoesNotExist()
        rule.onNodeWithText("Start workout").performClick()
        rule.onNodeWithText("Seated row").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Body").performClick()
        rule.onNodeWithText("72.5 kg").assertIsDisplayed()
        screenshot("body-scale")
        rule.onNodeWithText("Workouts").performClick()
        screenshot("training-log")
        rule.onNodeWithText("Pull session").performScrollTo().performClick()
        rule.onNodeWithText("Seated row").assertIsDisplayed()
        rule.onNodeWithText("Work").assertDoesNotExist()
        screenshot("saved-session")
        rule.onNodeWithContentDescription("Edit workout").performClick()
        rule.onNodeWithContentDescription("Options for set 1, Working").performClick()
        rule.onNodeWithText("Delete set").assertIsDisplayed()
        rule.onNodeWithText("Warm-up").performClick()
        rule.onNodeWithContentDescription("Finish editing").performClick()
        rule.onNodeWithText("Warm-up").assertIsDisplayed()
    }

    @Test fun homeOffersStartBeforeMetricsAndDoesNotScoreUnconfiguredMission() {
        launch()
        rule.onNodeWithText("Start workout").assertIsDisplayed()
        rule.onNodeWithText("0/100").assertDoesNotExist()
        rule.onNodeWithContentDescription("Open training calendar").assertIsDisplayed().assertHasClickAction()
        rule.onNodeWithText("Start workout").performClick()
        rule.onNodeWithText("Start with one set").assertIsDisplayed()
        rule.onNodeWithText("Start a custom session").performClick()
        rule.onNodeWithText("Session name (optional)").assertIsDisplayed()
        screenshot("new-workout-dark")
    }

    @Test fun foodValidatesEnteredNumbersButAllowsUnknownAndZero() {
        launch()
        rule.onNodeWithText("Food").performClick()
        rule.onNodeWithText("Log food").performClick()
        rule.onNode(hasText("Food") and hasSetTextAction()).performTextInput("QA food")
        rule.onNodeWithText("Calories").performTextInput("oops")
        rule.onNodeWithText("Enter a valid number").assertIsDisplayed()
        rule.onNodeWithText("Add food").assertIsNotEnabled()
        screenshot("food-validation-dark")
        rule.onNodeWithText("Calories").performTextReplacement("0")
        rule.onNodeWithText("Add food").assertIsEnabled().performClick()
        rule.waitUntil(5_000) { runBlocking { repository.foodEntries.first().isNotEmpty() } }
        val saved = runBlocking { repository.foodEntries.first().single() }
        assertEquals(0.0, saved.calories!!, 0.001)
        assertNull(saved.proteinG)
        rule.onNodeWithText("P — g  ·  C — g  ·  F — g").performScrollTo().assertIsDisplayed()
    }

    @Test fun trainingLogStartsAndResumesTheSameSessionAsHome() {
        runBlocking { repository.findOrCreateExercise("Incline press") }
        launch()
        rule.onNodeWithText("Workouts").performClick()
        rule.onNodeWithText("Start workout").performClick()
        rule.onNodeWithText("Incline press").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Finish workout").fetchSemanticsNodes().isNotEmpty() }
        Espresso.pressBack()
        rule.onNodeWithText("Resume workout").assertIsDisplayed()
        rule.onNodeWithText("Home").performClick()
        rule.onNodeWithText("Resume workout").performClick()
        rule.onNodeWithText("Incline press").assertIsDisplayed()
        assertEquals(1, runBlocking { repository.workouts.first().size })
    }

    @Test fun homeOpensLastSessionWithoutCreatingAnotherOne() {
        val yesterday = LocalDate.now().minusDays(1).toString()
        runBlocking {
            val lift = repository.findOrCreateExercise("Bench press")
            repository.createWorkout(
                WorkoutEntity(performedOn = yesterday, name = "Upper body", finishedAt = System.currentTimeMillis()),
                listOf(WorkoutSetEntity(workoutId = 0, exerciseId = lift.id, reps = 8, weightKg = 40.0, isCompleted = true)),
            )
        }
        launch(ThemeMode.LIGHT)
        rule.onNodeWithContentDescription("Open last session").performClick()
        rule.onNodeWithText("Upper body").assertIsDisplayed()
        rule.onNodeWithText("Bench press").assertIsDisplayed()
        rule.onNodeWithText("Finish workout").assertDoesNotExist()
        rule.onNodeWithText("Form check").assertDoesNotExist()
        assertEquals(1, runBlocking { repository.workouts.first().size })
    }

    @Test fun formCheckDoesNotRequireGeminiSetup() {
        runBlocking { repository.findOrCreateExercise("Back Squat") }
        launch()
        rule.onNodeWithText("Start workout").performClick()
        rule.onNodeWithText("Back Squat").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Form check").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Form check").performClick()
        rule.onNodeWithText("Gemini API key").assertDoesNotExist()
        rule.waitUntil(5_000) {
            listOf("Allow camera", "Start form check").any { rule.onAllNodesWithText(it).fetchSemanticsNodes().isNotEmpty() }
        }
    }

    @Test fun firstVisitStartsWithOneBlankSetAndResumesSameWorkout() {
        runBlocking { repository.findOrCreateExercise("Seated row") }
        launch()
        rule.onNodeWithText("Start workout").performClick()
        rule.onNodeWithText("Seated row").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Finish workout").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Finish workout").assertIsEnabled()
        rule.onNodeWithText("Form check").assertDoesNotExist()
        val id = runBlocking { repository.workouts.first().single().id }
        val set = runBlocking { repository.workoutSets(id).first().single() }
        assertEquals("Seated row", set.exerciseName)
        assertEquals(false, set.isCompleted)
        assertNull(set.weightKg)
        assertNull(set.reps)
        Espresso.pressBack()
        rule.onNodeWithText("Resume workout").performClick()
        rule.onNodeWithText("Seated row").assertIsDisplayed()
        assertEquals(id, runBlocking { repository.workouts.first().single().id })
    }

    @Test fun exerciseCatalogFindsShorthandAndFiltersByEquipment() {
        val dumbbellId = runBlocking {
            database.exerciseDao().insert(
                ExerciseEntity(name = "Barbell Romanian deadlift", muscleGroup = "hamstrings", equipment = "barbell"),
            )
            database.exerciseDao().insert(
                ExerciseEntity(name = "Dumbbell Romanian deadlift", muscleGroup = "hamstrings", equipment = "dumbbell"),
            )
        }
        launch()
        rule.onNodeWithText("Start workout").performClick()
        rule.onNodeWithText("Search exercises").performTextReplacement("RDL")
        rule.onNodeWithText("Barbell Romanian deadlift").assertIsDisplayed()
        rule.onNodeWithText("Dumbbell Romanian deadlift").assertIsDisplayed()
        rule.onNodeWithText("Equipment").performClick()
        rule.onNodeWithText("Dumbbell").performClick()
        rule.onNodeWithText("Barbell Romanian deadlift").assertDoesNotExist()
        rule.onNodeWithText("Dumbbell Romanian deadlift").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Finish workout").fetchSemanticsNodes().isNotEmpty() }
        val workoutId = runBlocking { repository.workouts.first().single().id }
        assertEquals(dumbbellId, runBlocking { repository.workoutSets(workoutId).first().single().exerciseId })
    }

    @Test fun homeGivesOneHapticPerActionAndSkipsTabReselection() {
        val events = mutableListOf<HapticFeedbackType>()
        launch(feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) {
                events.add(hapticFeedbackType)
            }
        })
        rule.onNodeWithText("Plan a visit").assertDoesNotExist()
        rule.onNodeWithText("Home").performClick()
        rule.runOnIdle { assertEquals(emptyList<HapticFeedbackType>(), events) }
        rule.onNodeWithText("Food").performClick()
        rule.onNodeWithText("Home").performClick()
        rule.onNodeWithContentDescription("Previous week").performClick()
        rule.onNodeWithContentDescription("Next week").performClick()
        val tick = if (Build.VERSION.SDK_INT >= 34) HapticFeedbackType.SegmentTick else HapticFeedbackType.KeyboardTap
        rule.runOnIdle {
            assertEquals(List(4) { tick }, events)
            events.clear()
        }
        rule.onNodeWithText("Log food").performClick()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Measurement").performClick()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Start workout").performClick()
        rule.onNodeWithText("Start with one set").assertIsDisplayed()
        rule.runOnIdle { assertEquals(List(3) { HapticFeedbackType.VirtualKey }, events) }
    }

    @Test fun touchFeedbackCanBeDisabledInSettings() {
        val events = mutableListOf<HapticFeedbackType>()
        launch(feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { events.add(hapticFeedbackType) }
        })
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("Touch feedback").performScrollTo().performClick()
        rule.onNodeWithText("Back").performClick()
        rule.onNodeWithContentDescription("Previous week").performClick()
        rule.onNodeWithContentDescription("Next week").performClick()
        rule.onNodeWithText("Start workout").performClick()
        rule.onNodeWithText("Start with one set").assertIsDisplayed()
        rule.runOnIdle { assertEquals(emptyList<HapticFeedbackType>(), events) }
    }

    @Test fun canStartAnotherWorkoutDirectlyAfterFinishingOneToday() {
        runBlocking {
            repository.addWorkout(WorkoutEntity(performedOn = date, name = "Morning", finishedAt = System.currentTimeMillis()))
            repository.findOrCreateExercise("Lat Pulldown")
        }
        launch()
        rule.onNodeWithText("Plan your next visit").assertDoesNotExist()
        rule.onNodeWithText("Start workout").performScrollTo().performClick()
        rule.onNodeWithText("Lat Pulldown").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Finish workout").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Lat Pulldown").assertIsDisplayed()
        assertEquals(2, runBlocking { repository.workouts.first().size })
    }

    @Test fun busyEquipmentMovesOnlyRemainingSetsAndRecallsSetup() {
        workout(complete = false)
        runBlocking { repository.findOrCreateExercise("Dumbbell press") }
        launch()
        rule.onNodeWithText("Resume workout").performClick()
        rule.onNodeWithText("Machine setup").performScrollTo().performClick()
        rule.onNodeWithText("Seat, pin, grip or notes").performTextInput("Seat 4")
        rule.onNodeWithText("Save setup").performClick()
        rule.onNodeWithText("Seat 4").assertIsDisplayed()
        rule.onNodeWithText("Equipment busy?").performClick()
        rule.onNodeWithText("Dumbbell press").performClick()
        rule.onNodeWithText("Swap for today").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Machine setup").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Dumbbell press").assertIsDisplayed()
        rule.onNodeWithContentDescription("Mark set 1 done").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Previous exercise").performClick()
        rule.onNodeWithText("Seat 4").assertIsDisplayed()
        rule.onNodeWithContentDescription("Undo set 1").performScrollTo().assertIsDisplayed()
        rule.onNodeWithText("Equipment busy?").assertDoesNotExist()
    }

    @Test fun flexibleWorkoutAddsOnlyAcceptedLiftsAndKeepsCurlsForLater() {
        runBlocking {
            repository.findOrCreateExercise("Dumbbell bent over row", "back")
            repository.findOrCreateExercise("Barbell bench press", "chest")
            repository.findOrCreateExercise("Preacher Curl", "biceps")
        }
        launch()
        rule.onNodeWithText("Start workout").performClick()
        rule.onNodeWithText("Flexible workout").performClick()
        rule.onNodeWithText("Curls").performClick()
        rule.onNodeWithText("Dumbbell bent over row").assertIsDisplayed()
        rule.onNodeWithText("Start with one set").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Finish workout").fetchSemanticsNodes().isNotEmpty() }
        val id = runBlocking { repository.workouts.first().single().id }
        fun sets() = runBlocking { repository.workoutSets(id).first() }
        assertEquals("Dumbbell bent over row", sets().single().exerciseName)
        rule.onNodeWithText("Next compound").assertDoesNotExist()
        runBlocking { repository.completeSet(sets().single().id, 8, null) }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Next compound").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("See isolations").performClick()
        rule.onNodeWithText("Preacher Curl").assertIsDisplayed()
        assertEquals(1, sets().size)
        rule.onNodeWithText("See compounds").performClick()
        rule.onNodeWithText("Add").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("2 of 2").fetchSemanticsNodes().isNotEmpty() }
        assertEquals("Barbell bench press", sets().last().exerciseName)
        rule.onNodeWithText("Next isolation").assertDoesNotExist()
        runBlocking { repository.completeSet(sets().last().id, 10, null) }
        rule.waitUntil(5_000) { rule.onAllNodesWithText("Next isolation").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithText("Preacher Curl").assertIsDisplayed()
        assertEquals(2, sets().size)
    }

    @Test fun ghostUpdatesWhenLoggingAndUndoingWorkingSet() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName, Manifest.permission.POST_NOTIFICATIONS,
        )
        runBlocking {
            val exercise = repository.findOrCreateExercise("Seated row")
            val set = WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 8, weightKg = 50.0, isCompleted = true)
            repository.createWorkout(
                WorkoutEntity(performedOn = LocalDate.now().minusDays(1).toString(), finishedAt = System.currentTimeMillis()),
                listOf(set),
            )
            repository.createWorkout(WorkoutEntity(performedOn = date), listOf(set.copy(reps = 9, isCompleted = false)))
        }
        launch()
        rule.onNodeWithText("Resume workout").performClick()
        rule.onNodeWithText("Ghost workout").performClick()
        rule.onNodeWithText("This time").assertIsDisplayed()
        rule.onNodeWithContentDescription("Mark set 1 done").performScrollTo().performClick()
        rule.onNodeWithText("1 matched · +1 rep · +50 kg volume").performScrollTo().assertIsDisplayed()
        rule.onNodeWithContentDescription("Undo set 1").performScrollTo().performClick()
        rule.onNodeWithText("Compare working sets as you log them").performScrollTo().assertIsDisplayed()
    }

    @Test fun previousPerformanceUsesSessionWeightUnit() {
        runBlocking {
            val exercise = repository.findOrCreateExercise("Seated row")
            repository.createWorkout(
                WorkoutEntity(performedOn = LocalDate.now().minusDays(1).toString(), finishedAt = System.currentTimeMillis()),
                listOf(WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, reps = 8, weightKg = 50.0, isCompleted = true)),
            )
            repository.startOneSet(exercise.id, date)
        }
        launch(weightUnit = "lb")
        rule.onNodeWithText("Resume workout").performClick()
        rule.onNodeWithText("8 × 110.2 lb").assertIsDisplayed()
        rule.onNodeWithText("8 × 50 kg").assertDoesNotExist()
    }

    @Test fun foodSetupAndLegacyCategoriesOpenOnlyWhenRequested() {
        val exercise = runBlocking { repository.findOrCreateExercise("Hammer curl", "arms") }
        launch(goalsConfirmed = false)
        rule.onNodeWithText("Start workout").assertIsDisplayed()
        rule.onNodeWithText("Hammer curl").assertDoesNotExist()
        rule.onNodeWithText("Food").performClick()
        rule.onNodeWithText("Log food").assertIsDisplayed().performClick()
        rule.onNode(hasText("Food") and hasSetTextAction()).assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithText("Set up food plan").performScrollTo().performClick()
        rule.onNodeWithText("Food plan").assertIsDisplayed()
        rule.onNodeWithText("Cancel").performClick()
        rule.onNodeWithContentDescription("Settings").performClick()
        rule.onNodeWithText("Exercise categories").performScrollTo().performClick()
        rule.onNodeWithText("Hammer curl").assertIsDisplayed()
        rule.onNodeWithText("Biceps").performClick()
        rule.waitUntil(5_000) {
            runBlocking { repository.exercises.first().single { it.id == exercise.id }.muscleGroup == "biceps" }
        }
        rule.onNodeWithText("Exercise categories").assertDoesNotExist()
    }

    @Test fun populatedFoodDiaryShowsGoalProgressAndMissingValues() {
        runBlocking {
            repository.addFood(FoodEntryEntity(consumedOn = date, name = "Lunch", calories = 630.0, proteinG = 28.0), false)
            repository.addFood(FoodEntryEntity(consumedOn = date, name = "Coffee", calories = 60.0), false)
        }
        launch(ThemeMode.LIGHT)
        rule.onNodeWithText("Food").performClick()
        rule.onNodeWithText("690 / 2000 kcal").assertIsDisplayed()
        rule.onNodeWithText("≥ 28 / 150 g").assertIsDisplayed()
        screenshot("food-totals")
    }

    @Test fun homeLogsFoodForTodayWithoutChangingTabs() {
        launch(goalsConfirmed = false)
        rule.onNodeWithText("No meals logged").assertIsDisplayed()
        rule.onNodeWithText("Log food").performClick()
        rule.onNode(hasText("Food") and hasSetTextAction()).performTextInput("Toast")
        rule.onNodeWithText("Calories").performTextInput("120")
        rule.onNodeWithText("Add food").performClick()
        rule.waitUntil(5_000) { runBlocking { repository.foodEntries.first().isNotEmpty() } }
        assertEquals(date, runBlocking { repository.foodEntries.first().single().consumedOn })
        rule.onNodeWithText("Daily log").assertIsDisplayed()
        rule.onNodeWithText("120 kcal · — g protein").assertIsDisplayed()
    }

    @Test fun measurementRejectsInvalidNumbersAndAcceptsDecimalComma() {
        launch()
        rule.onNodeWithText("Measurement").performClick()
        rule.onNodeWithText("Weight (kg)").performTextInput("abc")
        rule.onNodeWithText("Enter a valid number").assertIsDisplayed()
        rule.onNodeWithText("Add measurement").assertIsNotEnabled()
        rule.onNodeWithText("Weight (kg)").performTextReplacement("72,5")
        rule.onNodeWithText("Add measurement").assertIsEnabled().performClick()
        rule.waitUntil(5_000) { runBlocking { repository.measurements.first().size == 1 } }
        assertEquals(72.5, runBlocking { repository.measurements.first().single().weightKg }!!, 0.001)
    }

    @Test fun quickAddUndoRemovesOnlyInsertedEntryAndKeepsSavedFood() {
        runBlocking { repository.addFood(FoodEntryEntity(consumedOn = LocalDate.now().minusDays(1).toString(), name = "QA oats", calories = 100.0, proteinG = 10.0), saveForReuse = true) }
        launch()
        rule.onNodeWithText("Food").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithContentDescription("Add QA oats on ${formatDateForDisplay(date)}").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Add QA oats on ${formatDateForDisplay(date)}").performClick()
        rule.onNodeWithText("Added QA oats to Today").assertIsDisplayed()
        screenshot("quick-add-undo-dark")
        rule.onNodeWithText("Undo").performClick()
        rule.waitUntil(5_000) { runBlocking { repository.foodEntries.first().size == 1 } }
        assertEquals(1, runBlocking { repository.savedFoods.first().size })
        assertEquals(LocalDate.now().minusDays(1).toString(), runBlocking { repository.foodEntries.first().single().consumedOn })
    }

    @Test fun incompleteSavedFoodOpensReviewInsteadOfSilentlyAdding() {
        runBlocking { repository.addFood(FoodEntryEntity(consumedOn = date, name = "QA unknown"), saveForReuse = true) }
        launch()
        rule.onNodeWithText("Food").performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithContentDescription("Add QA unknown on ${formatDateForDisplay(date)}").fetchSemanticsNodes().isNotEmpty() }
        rule.onNodeWithContentDescription("Add QA unknown on ${formatDateForDisplay(date)}").performClick()
        rule.onNodeWithText("Review saved food").assertIsDisplayed()
        assertEquals(1, runBlocking { repository.foodEntries.first().size })
    }

    private fun workout(complete: Boolean, pendingWeight: Double = 50.0): Long = runBlocking {
        val exercise = repository.findOrCreateExercise("QA press")
        repository.createWorkout(WorkoutEntity(performedOn = date, name = "QA workout"), listOf(
            WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 1, reps = 8, weightKg = 50.0, isCompleted = true),
            WorkoutSetEntity(workoutId = 0, exerciseId = exercise.id, setNumber = 2, reps = 8, weightKg = pendingWeight, isCompleted = complete),
        ))
    }

    @Test fun personalRecordUsesOneConfirmationWithoutMovingTheSetRow() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName, Manifest.permission.POST_NOTIFICATIONS,
        )
        val events = mutableListOf<HapticFeedbackType>()
        workout(complete = false, pendingWeight = 60.0)
        launch(feedback = object : HapticFeedback {
            override fun performHapticFeedback(hapticFeedbackType: HapticFeedbackType) { events.add(hapticFeedbackType) }
        })
        rule.onNodeWithText("Resume workout").performClick()
        rule.runOnIdle { events.clear() }
        val checkbox = rule.onNodeWithContentDescription("Mark set 2 done").performScrollTo()
        val top = checkbox.fetchSemanticsNode().boundsInRoot.top
        checkbox.performClick()
        rule.waitUntil(5_000) { rule.onAllNodesWithText("New PR").fetchSemanticsNodes().isNotEmpty() }
        assertEquals(top, rule.onNodeWithContentDescription("Undo set 2").fetchSemanticsNode().boundsInRoot.top, 1f)
        rule.runOnIdle { assertEquals(listOf(HapticFeedbackType.Confirm), events) }
    }

    @Test fun finishWithUnloggedSetsCanBeCancelledAndSummaryDoesNotPromiseResume() {
        val id = workout(complete = false)
        launch()
        rule.onNodeWithText("Resume workout").performClick()
        screenshot("set-rack-dark")
        rule.onNodeWithText("Finish workout").performClick()
        rule.onNodeWithText("Finish with 1 set unlogged?").assertIsDisplayed()
        screenshot("finish-confirm-dark")
        rule.onNodeWithText("Keep training").performClick()
        assertNull(runBlocking { repository.workout(id).first() }?.finishedAt)
        rule.onNodeWithText("Finish workout").performClick()
        rule.onNode(hasText("Finish workout") and hasAnyAncestor(isDialog())).performClick()
        rule.onNodeWithText("Workout complete").assertIsDisplayed()
        rule.onNodeWithText("View workout").performClick()
        rule.waitUntil(5_000) { runBlocking { repository.workout(id).first()?.finishedAt != null } }
        rule.onNodeWithText("Finish workout").assertDoesNotExist()
    }

    @Test fun fullyLoggedWorkoutFinishesWithoutExtraConfirmation() {
        val id = workout(complete = true)
        launch()
        rule.onNodeWithText("Resume workout").performClick()
        rule.onNodeWithText("Finish workout").performClick()
        rule.onNodeWithText("Workout complete").assertIsDisplayed()
        rule.onNodeWithText("Keep training").assertDoesNotExist()
        rule.waitUntil(5_000) { runBlocking { repository.workout(id).first()?.finishedAt != null } }
        assertNotNull(runBlocking { repository.workout(id).first() }?.finishedAt)
    }

    @Test fun loggingASetPinsRestControlsUntilSkipped() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        if (Build.VERSION.SDK_INT >= 33) instrumentation.uiAutomation.grantRuntimePermission(
            instrumentation.targetContext.packageName, Manifest.permission.POST_NOTIFICATIONS,
        )
        workout(complete = false)
        launch()
        rule.onNodeWithText("Resume workout").performClick()
        rule.onNodeWithContentDescription("Mark set 2 done").performScrollTo().performClick()
        rule.onNodeWithText("Rest").assertIsDisplayed()
        fun remaining(): Int {
            val value = rule.onNodeWithTag("rest-clock").fetchSemanticsNode().config[SemanticsProperties.Text].single().text
            val (minutes, seconds) = value.split(':').map(String::toInt)
            return minutes * 60 + seconds
        }
        val before = remaining()
        rule.onNodeWithText("+30s").performClick()
        check(remaining() - before in 27..30)
        screenshot("rest-console")
        rule.onNodeWithText("Skip").performClick()
        rule.onNodeWithText("Rest").assertDoesNotExist()
        rule.onNodeWithText("2/2 sets").assertIsDisplayed()
    }

    @Test fun calendarExposesSelectedDateAndUsesReadableDarkThemePair() {
        launch()
        rule.onNodeWithText("Workouts").performClick()
        rule.onNodeWithText("Calendar").performScrollTo().performClick()
        rule.onNodeWithContentDescription("${formatDateForDisplay(date)}, 0 sessions logged").assertIsSelected()
        screenshot("calendar-dark")
    }

    @Test fun lightThemeKeepsPrimaryActionAndCalendarLegible() {
        launch(ThemeMode.LIGHT)
        rule.onNodeWithText("Start workout").assertIsDisplayed()
        screenshot("today-light")
        rule.onNodeWithText("Workouts").performClick()
        rule.onNodeWithText("Calendar").performScrollTo().performClick()
        rule.onNodeWithContentDescription("${formatDateForDisplay(date)}, 0 sessions logged").assertIsSelected()
        screenshot("calendar-light")
    }
}
