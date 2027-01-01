package com.divyateja.jimvro.domain

import com.divyateja.jimvro.data.ExerciseEntity
import com.divyateja.jimvro.data.WorkoutSetDetail
import org.junit.Assert.*
import org.junit.Test

class FlexibleWorkoutTest {
    private val catalog = Lift.entries.flatMap { lift ->
        lift.names.map { ExerciseEntity(name = it, muscleGroup = lift.muscle) }
    }.mapIndexed { index, lift -> lift.copy(id = index.toLong() + 1) }

    private fun set(lift: Lift, done: Boolean = true, type: String = "working"): WorkoutSetDetail {
        val ex = catalog.first { Lift.match(it) == lift }
        return WorkoutSetDetail(1, 2, ex.id, ex.name, ex.muscleGroup, 1, 8, null, null, type, null, null, null, done)
    }

    private fun next(vararg sets: WorkoutSetDetail, focus: Focus = Focus.AUTO, isolations: Boolean = false) =
        suggestLifts(focus, catalog, emptyList(), emptyMap(), emptyMap(), sets.toList(), isolations)

    @Test fun suggestionsFollowLoggedWorkAndNeverReturnToCompounds() {
        for (focus in Focus.entries) assertTrue(next(focus = focus).all { it.lift.compound })
        val rows = set(Lift.ROW)
        assertEquals(Lift.PRESS, next(rows, rows).first().lift)
        assertEquals(Lift.HINGE, next(set(Lift.SQUAT)).first().lift)
        assertEquals(Lift.CURL, next(rows, set(Lift.PRESS), focus = Focus.CURLS).first().lift)
        assertTrue(next(rows, isolations = true).none { it.lift.compound })
        val afterCurl = next(rows, set(Lift.CURL))
        assertTrue(afterCurl.isNotEmpty())
        assertFalse(afterCurl.any { it.lift.compound || it.lift == Lift.CURL })
    }

    @Test fun aWarmupOrPendingSetDoesNotTriggerNextLift() {
        assertTrue(next(set(Lift.ROW, type = "warmup")).isEmpty())
        assertTrue(next(set(Lift.ROW), set(Lift.ROW, done = false)).isEmpty())
        assertEquals(Lift.PRESS, next(set(Lift.CURL, type = "warmup"), set(Lift.ROW)).first().lift)
    }

    @Test fun weeklyGapsAndCurrentWorkChangeRecommendations() {
        val picks = suggestLifts(Focus.AUTO, catalog, emptyList(), mapOf("chest" to 5, "back" to 8),
            mapOf("chest" to 5, "back" to 10), listOf(set(Lift.ROW)))
        assertEquals(Lift.PULL, picks.first().lift)
        assertEquals(8, picks.first().completed)
        assertTrue(picks.none { it.lift == Lift.ROW || it.lift == Lift.PRESS })
    }

    @Test fun favoritesWinWithinMovementAndUnknownLiftsStayOut() {
        val press = ExerciseEntity(99, "Push-up", "chest", favorite = true)
        val picks = suggestLifts(Focus.CHEST, catalog + press, emptyList(), emptyMap(), emptyMap())
        assertEquals(press, picks.first().exercise)
        assertTrue(suggestLifts(Focus.AUTO, listOf(press.copy(name = "Custom")), emptyList(), emptyMap(), emptyMap()).isEmpty())
    }
}
