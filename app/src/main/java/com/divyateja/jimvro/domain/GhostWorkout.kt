package com.divyateja.jimvro.domain

import com.divyateja.jimvro.data.PreviousSet
import com.divyateja.jimvro.data.WorkoutSetDetail

internal data class GhostSet(val previous: PreviousSet?, val current: WorkoutSetDetail?) {
    val repDelta: Int? = if (current?.isCompleted == true && current.reps != null && previous?.reps != null) {
        current.reps - previous.reps
    } else null

    val volumeDeltaKg: Double? = if (repDelta != null && current?.weightKg != null && previous?.weightKg != null) {
        current.weightKg * checkNotNull(current.reps) - previous.weightKg * checkNotNull(previous.reps)
    } else null
}

internal class GhostWorkout(previous: List<PreviousSet>, current: List<WorkoutSetDetail>) {
    val baseline = previous.filter { it.setType == "working" }
    private val working = current.filter { it.setType == "working" }
    // Keep blank rows in place so checking set two first still compares against set two.
    val rows = List(maxOf(baseline.size, working.size)) { index ->
        GhostSet(baseline.getOrNull(index), working.getOrNull(index))
    }
    private val matched = rows.filter { it.repDelta != null }
    val matchedCount = matched.size
    val repDelta = matched.sumOf { checkNotNull(it.repDelta) }
    val volumeDeltaKg = matched.takeIf { it.isNotEmpty() && it.all { row -> row.volumeDeltaKg != null } }
        ?.sumOf { checkNotNull(it.volumeDeltaKg) }
}
