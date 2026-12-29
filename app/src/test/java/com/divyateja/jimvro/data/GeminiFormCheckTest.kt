package com.divyateja.jimvro.data

import com.divyateja.jimvro.domain.Movement
import com.divyateja.jimvro.domain.SetMetrics
import org.junit.Assert.*
import org.junit.Test

class GeminiFormCheckTest {
    @Test fun optionalReviewSendsOneTextPartWithAggregateMeasurementsOnly() {
        val payload = reviewPayload(Movement.SQUAT, SetMetrics(6, 93, 172, 1))
        assertEquals(setOf("contents"), payload.keys().asSequence().toSet())
        val contents = payload.getJSONArray("contents")
        assertEquals(1, contents.length())
        val entry = contents.getJSONObject(0)
        assertEquals(setOf("parts"), entry.keys().asSequence().toSet())
        val parts = entry.getJSONArray("parts")
        assertEquals(1, parts.length())
        val part = parts.getJSONObject(0)
        assertEquals(setOf("text"), part.keys().asSequence().toSet())
        val text = part.getString("text")
        assertTrue(text.contains("Squat"))
        assertTrue(text.contains("cycles: 6"))
        assertTrue(text.contains("93 to 172"))
        assertTrue(text.contains("set: 1"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun noReviewForEmptySet() {
        reviewPayload(Movement.CURL, SetMetrics())
    }
}
