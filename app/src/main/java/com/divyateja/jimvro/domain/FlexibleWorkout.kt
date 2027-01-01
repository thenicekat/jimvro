package com.divyateja.jimvro.domain

import com.divyateja.jimvro.data.ExerciseEntity
import com.divyateja.jimvro.data.WorkoutSetDetail

// Only offer reviewed movements. A muscle tag alone cannot distinguish a press from a fly.
internal enum class Lift(val muscle: String, val compound: Boolean, vararg val names: String) {
    PRESS("chest", true, "Bench Press (Smith/Barbell)", "Dumbbell bench press", "Lever chest press", "Push-up", "Incline Smith Press", "Barbell bench press"),
    ROW("back", true, "Seated Cable Row (V-Grip)", "Dumbbell bent over row", "Iso-Lateral Row", "Cable seated row", "Barbell bent over row"),
    PULL("back", true, "Lat Pulldown", "Assisted Pull-ups", "Cable pulldown", "Pull-up"),
    SQUAT("quads", true, "Leg Press", "Dumbbell goblet squat", "Front Squat", "Bulgarian Split Squat"),
    HINGE("hamstrings", true, "Romanian Deadlift"),
    CURL("biceps", false, "Dumbbell biceps curl", "Preacher Curl", "Cable curl", "Cross-Body Hammer Curl", "Barbell curl"),
    EXTEND("triceps", false, "Rope Pushdown", "Dumbbell lying triceps extension", "Cable pushdown", "Overhead Rope Triceps Extension"),
    RAISE("shoulders", false, "Dumbbell lateral raise", "Machine Lateral Raise", "Cable lateral raise"),
    FLY("chest", false, "Chest Fly (Machine/Cable)", "Dumbbell fly", "Cable cross-over variation"),
    LEG_CURL("hamstrings", false, "Seated Leg Curl", "Lever lying leg curl", "Leg Curl"),
    LEG_EXTENSION("quads", false, "Leg Extension", "Lever leg extension"),
    CALF("calves", false, "Seated Calf Raise", "Dumbbell seated calf raise", "Barbell seated calf raise");

    companion object {
        private val byName = entries.flatMap { lift -> lift.names.map { it.lowercase() to lift } }.toMap()
        fun match(exercise: ExerciseEntity) = byName[exercise.name.lowercase()]?.takeIf { it.muscle == exercise.muscleGroup }
    }
}

internal enum class Focus(val label: String) {
    AUTO("Auto"), CHEST("Chest"), BACK("Back"), CURLS("Curls"), LEGS("Legs")
}

internal data class Suggestion(val exercise: ExerciseEntity, val lift: Lift, val completed: Int, val target: Int?) {
    val detail: String get() {
        val progress = if (target == null) "$completed" else "$completed/$target"
        return "${lift.muscle.replaceFirstChar(Char::uppercase)} · $progress sets this week"
    }
}

internal fun suggestLifts(
    focus: Focus,
    exercises: List<ExerciseEntity>,
    recent: List<ExerciseEntity>,
    weekly: Map<String, Int>,
    targets: Map<String, Int>,
    sets: List<WorkoutSetDetail> = emptyList(),
    isolations: Boolean = false,
): List<Suggestion> {
    val working = sets.filter { it.setType == "working" }
    if (sets.isNotEmpty() && (working.isEmpty() || working.any { !it.isCompleted })) return emptyList()
    val used = sets.mapTo(mutableSetOf()) { it.exerciseId }
    val performed = working.distinctBy { it.exerciseId }
    val byId = exercises.associateBy { it.id }
    val movements = performed.map { byId[it.exerciseId]?.let(Lift::match) }
    // With an unclassified manual lift we cannot guarantee that compounds still come first.
    val mainPhase = !isolations && movements.none { it?.compound != true } && movements.distinct().size < 2
    val lower = performed.lastOrNull()?.muscleGroup?.let { it in listOf("quads", "glutes", "hamstrings", "calves") }
        ?: (focus == Focus.LEGS)
    val main = when {
        performed.isEmpty() -> when (focus) {
            Focus.AUTO -> listOf(Lift.ROW, Lift.PRESS, Lift.SQUAT, Lift.HINGE, Lift.PULL)
            Focus.CHEST -> listOf(Lift.PRESS)
            Focus.BACK -> listOf(Lift.PULL, Lift.ROW)
            Focus.CURLS -> listOf(Lift.ROW, Lift.PULL)
            Focus.LEGS -> listOf(Lift.SQUAT, Lift.HINGE)
        }
        lower -> listOf(Lift.SQUAT, Lift.HINGE)
        focus == Focus.BACK -> listOf(Lift.PULL, Lift.ROW)
        else -> listOf(Lift.PRESS, Lift.ROW, Lift.PULL)
    }
    val accessories = when {
        lower -> listOf(Lift.LEG_CURL, Lift.LEG_EXTENSION, Lift.CALF)
        focus == Focus.CHEST || movements.firstOrNull() == Lift.PRESS -> listOf(Lift.EXTEND, Lift.FLY, Lift.RAISE, Lift.CURL)
        else -> listOf(Lift.CURL, Lift.RAISE, Lift.EXTEND, Lift.FLY)
    }
    val available = exercises.filterNot { it.id in used }.groupBy(Lift::match)
    val recentIds = recent.mapTo(mutableSetOf()) { it.id }
    fun candidates(options: List<Lift>): List<Suggestion> {
        val groups = options.filterNot { it in movements }.mapNotNull { lift ->
            val done = weekly[lift.muscle] ?: 0
            val goal = targets[lift.muscle]
            val requested = (performed.isEmpty() && focus != Focus.AUTO) || (focus == Focus.CURLS && lift == Lift.CURL)
            if (!requested && goal != null && done >= goal) return@mapNotNull null
            if (focus == Focus.AUTO && targets.isNotEmpty() && goal == null) return@mapNotNull null
            val picks = available[lift].orEmpty().sortedWith(compareByDescending<ExerciseEntity> { it.favorite }
                .thenByDescending { it.id in recentIds }
                .thenBy { ex -> lift.names.indexOfFirst { it.equals(ex.name, true) } })
            if (picks.isEmpty()) return@mapNotNull null
            val priority = when {
                focus == Focus.CURLS && lift == Lift.CURL -> -1.0
                goal != null && goal > 0 -> done.toDouble() / goal
                targets.isEmpty() -> done.toDouble()
                else -> Double.MAX_VALUE
            }
            priority to picks.map { Suggestion(it, lift, done, goal) }
        }.sortedBy { it.first }.map { it.second }
        // Offer distinct movements before cycling through their equipment variants.
        return groups.map { it.first() } + groups.flatMap { it.drop(1) }
    }
    if (mainPhase) candidates(main).takeIf { it.isNotEmpty() }?.let { return it }
    return candidates(accessories)
}
