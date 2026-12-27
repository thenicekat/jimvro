package com.divyateja.jimvro.ui

import com.divyateja.jimvro.data.WorkoutSummary
import java.time.LocalDate

/** Only days with recorded work count, even if a session is still open. */
internal fun trainingDays(today: LocalDate, workouts: List<WorkoutSummary>): Map<LocalDate, Int> {
    val totals = mutableMapOf<LocalDate, Int>()
    for (session in workouts) {
        if (session.setCount <= 0) continue
        val date = runCatching { LocalDate.parse(session.performedOn) }.getOrNull() ?: continue
        if (date <= today) totals[date] = totals.getOrDefault(date, 0) + session.setCount
    }
    return totals
}

/** An unfinished week doesn't break a streak. Weeks start on Monday, like the diary. */
internal fun trainingWeeks(today: LocalDate, days: Set<LocalDate>): Int {
    val weeks = days.mapTo(mutableSetOf()) { it.minusDays(it.dayOfWeek.value - 1L) }
    var monday = today.minusDays(today.dayOfWeek.value - 1L)
    if (monday !in weeks) monday = monday.minusWeeks(1)
    var count = 0
    while (monday in weeks) {
        count++
        monday = monday.minusWeeks(1)
    }
    return count
}
