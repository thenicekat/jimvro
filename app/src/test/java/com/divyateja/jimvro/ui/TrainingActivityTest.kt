package com.divyateja.jimvro.ui

import com.divyateja.jimvro.data.WorkoutSummary
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class TrainingActivityTest {
    private val monday = LocalDate.of(2027, 1, 4)

    @Test fun combinesSameDaySetsAndIgnoresEmptyOrFutureSessions() {
        fun session(date: LocalDate, sets: Int) = WorkoutSummary(1, date.toString(), null, sets, 0.0, 0, null)
        val days = trainingDays(monday, listOf(
            session(monday, 7), session(monday, 3), session(monday.minusDays(1), 0), session(monday.plusDays(1), 9),
        ))
        assertEquals(mapOf(monday to 10), days)
    }

    @Test fun countsConsecutiveMondayWeeksAcrossYearsAndAllowsTheCurrentWeekToBeInProgress() {
        val days = setOf(monday.minusDays(1), monday.minusDays(7), monday.minusDays(8), monday.minusWeeks(4))
        assertEquals(2, trainingWeeks(monday, days))
        assertEquals(3, trainingWeeks(monday, days + monday))
        assertEquals(0, trainingWeeks(monday.plusWeeks(1), days))
        assertEquals(0, trainingWeeks(monday, emptySet()))
    }
}
