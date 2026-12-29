package com.divyateja.jimvro.domain

import org.junit.Assert.*
import org.junit.Test

class FormTrackingTest {
    @Test fun recognizesStandardExercisesWithoutMatchingUnrelatedLifts() {
        assertEquals(Movement.SQUAT, Movement.forExercise("Barbell Back Squat"))
        assertEquals(Movement.SQUAT, Movement.forExercise("dumbbell goblet squat"))
        assertEquals(Movement.PUSH_UP, Movement.forExercise("Push-ups"))
        assertEquals(Movement.PUSH_UP, Movement.forExercise("Pushups"))
        assertEquals(Movement.CURL, Movement.forExercise("Dumbbell Biceps Curl"))
        assertEquals(Movement.CURL, Movement.forExercise("Hammer curl"))
        for (exercise in listOf("Leg curl", "Wrist curl", "Split squat", "Jump squat", "Bench press", "Curl-up")) {
            assertNull(Movement.forExercise(exercise))
        }
    }

    @Test fun measuresAnglesInImageSpaceAndRejectsDegenerateLimbs() {
        val center = Joint(0.5f, 0.5f, 1f)
        val right = center.copy(x = 1f)
        assertEquals(45, angleAt(right, center, Joint(0.75f, 1f, 1f), 2f))
        assertEquals(180, angleAt(right, center, center.copy(x = 0f), 2f))
        assertNull(angleAt(right, center, center, 2f))
    }

    @Test fun countsOnlyFullCyclesWithStableEndpoints() {
        for (movement in Movement.entries) {
            val tracker = RepTracker(movement)
            var time = 0L
            fun frame(angle: Int) = tracker.update(Reading(angle, 170, 0), time.also { time += 100 })
            repeat(3) { frame(60) } // Starting at the bottom does not count.
            repeat(3) { frame(165) }
            frame(55)
            repeat(3) { frame(165) }
            assertEquals(0, frame(160).metrics.reps)
            repeat(3) { frame(120) }
            repeat(3) { frame(165) }
            assertEquals(0, frame(165).metrics.reps)
            repeat(2) { rep ->
                repeat(3) { frame(65) }
                repeat(3) { frame(170) }
                assertEquals(rep + 1, frame(170).metrics.reps)
            }
            assertEquals(SetMetrics(2, 65, 170, 0), frame(170).metrics)
        }
    }

    @Test fun lossOfTrackingAndSideChangesCannotCompleteARep() {
        val tracker = RepTracker(Movement.CURL)
        tracker.update(Reading(160, 5, 0), 0)
        tracker.update(Reading(160, 5, 0), 120)
        tracker.update(Reading(55, 5, 0), 250)
        tracker.update(Reading(55, 5, 0), 360)
        tracker.update(Reading(155, 5, 1), 490)
        assertEquals(0, tracker.update(Reading(155, 5, 1), 600).metrics.reps)
        tracker.update(null, 980)
        tracker.update(Reading(155, 5, 0), 1110)
        assertEquals(0, tracker.update(Reading(155, 5, 0), 1240).metrics.reps)
    }

    @Test fun onlySustainedChangesTriggerACueAndSpeechIsThrottled() {
        for ((move, initial, changed) in listOf(Triple(Movement.CURL, 10, 45),
            Triple(Movement.PUSH_UP, 170, 140), Triple(Movement.SQUAT, 10, 60))) {
            val tracker = RepTracker(move)
            tracker.update(Reading(170, initial, 0), 0)
            tracker.update(Reading(170, initial, 0), 120)
            val deviation = Reading(100, changed, 0)
            assertNull(tracker.update(deviation, 220).spoken)
            assertNull(tracker.update(deviation, 420).spoken)
            assertEquals(move.cue, tracker.update(deviation, 620).spoken)
            assertNull(tracker.update(deviation, 820).spoken)
            assertEquals(1, tracker.update(deviation, 1000).metrics.cues)
        }
    }

    @Test fun tracksOneVisibleSideAndRejectsOcclusionAndFrontView() {
        val points = MutableList(33) { Joint(0f, 0f, 0f) }
        points[11] = Joint(.4f, .1f, 1f)
        points[23] = Joint(.4f, .4f, 1f)
        points[25] = Joint(.7f, .4f, 1f)
        points[27] = Joint(.7f, .7f, 1f)
        assertEquals(90, Movement.SQUAT.readPose(points, 1f, null)?.angle)
        assertNull(Movement.SQUAT.readPose(points, 1f, 1))
        points[12] = Joint(.8f, .1f, 1f)
        assertNull(Movement.SQUAT.readPose(points, 1f, null))
        points[12] = points[11]
        points[27] = points[27].copy(confidence = .2f)
        assertNull(Movement.SQUAT.readPose(points, 1f, null))
        assertNull(Movement.CURL.readPose(emptyList(), 1f, null))
    }
}
