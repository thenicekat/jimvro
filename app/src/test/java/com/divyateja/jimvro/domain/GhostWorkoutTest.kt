package com.divyateja.jimvro.domain

import com.divyateja.jimvro.data.PreviousSet
import com.divyateja.jimvro.data.WorkoutSetDetail
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GhostWorkoutTest {
    private fun set(reps: Int, weight: Double? = 70.0, done: Boolean = true, type: String = "working") =
        WorkoutSetDetail(1, 2, 3, "Bench", "chest", 1, reps, weight, null, type, null, null, null, done)
    private val previous = listOf(10, 8, 7).mapIndexed { i, reps -> PreviousSet(i + 1, reps, 70.0, "2026-12-01") }

    @Test fun comparesMatchingWorkingSetsOnly() {
        val ghost = GhostWorkout(previous, listOf(set(12, type = "warmup"), set(10), set(9), set(8), set(5)))
        assertEquals(3, ghost.matchedCount)
        assertEquals(2, ghost.repDelta)
        assertEquals(140.0, ghost.volumeDeltaKg!!, 0.001)
        assertEquals(listOf(0, 1, 1, null), ghost.rows.map { it.repDelta })
    }

    @Test fun outOfOrderCompletionDoesNotCompareAgainstTheWrongRow() {
        val ghost = GhostWorkout(listOf(previous.first().copy(setType = "warmup")) + previous,
            listOf(set(12, done = false), set(7, 60.0)))
        assertEquals(1, ghost.matchedCount)
        assertEquals(-1, ghost.repDelta)
        assertEquals(-140.0, ghost.volumeDeltaKg!!, 0.001)
        assertEquals(listOf(null, -1, null), ghost.rows.map { it.repDelta })
    }

    @Test fun missingLoadsStillAllowRepComparison() {
        val ghost = GhostWorkout(previous, listOf(set(11, null), set(8)))
        assertEquals(1, ghost.repDelta)
        assertNull(ghost.volumeDeltaKg)
        assertEquals(0, GhostWorkout(previous, listOf(set(10, done = false))).matchedCount)
    }
}
