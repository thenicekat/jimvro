package com.divyateja.jimvro.domain

import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.hypot
import kotlin.math.roundToInt

// Thresholds separate movement phases for counting, not targets for a safe lift.
internal enum class Movement(
    val label: String, val joint: String, val bent: Int, val open: Int, val cue: String,
) {
    SQUAT("Squat", "Knee", 115, 155, "Your torso is leaning further forward."),
    PUSH_UP("Push-up", "Elbow", 110, 150, "Your hips are moving out of line."),
    CURL("Biceps curl", "Elbow", 75, 145, "Your upper arm is moving away from your torso.");

    companion object {
        fun forExercise(name: String): Movement? {
            val label = name.lowercase().replace(Regex("[^a-z0-9]+"), " ").trim()
            return when {
                label.matches(Regex("(?:(?:barbell|dumbbell|bodyweight|body weight|smith|band|kettlebell|air|back|front|full|high bar|low bar|goblet|sumo|wide|narrow stance) )*squats?")) -> SQUAT
                label.matches(Regex("(?:(?:standard|wide|narrow|diamond|close grip|incline|decline|bodyweight) )*push ?ups?")) -> PUSH_UP
                label.matches(Regex("(?:(?:standing|barbell|dumbbell|biceps?|hammer|ez bar|ez|band|cable|rope|reverse|seated|db) )*curls?")) -> CURL
                else -> null
            }
        }
    }
}

internal data class Joint(val x: Float, val y: Float, val confidence: Float) {
    val visible get() = confidence >= 0.6f && x in 0f..1f && y in 0f..1f
}

internal data class Reading(val angle: Int, val alignment: Int, val side: Int)
internal data class SetMetrics(
    val reps: Int = 0,
    val minAngle: Int = 180,
    val maxAngle: Int = 0,
    val cues: Int = 0,
)

internal data class TrackingState(
    val metrics: SetMetrics = SetMetrics(),
    val angle: Int? = null,
    val message: String = "Move into side view",
    val spoken: String? = null,
)

internal fun angleAt(a: Joint, b: Joint, c: Joint, aspect: Float): Int? {
    // Convert normalized x and y to the same scale before measuring an angle.
    val x1 = (a.x - b.x) * aspect
    val y1 = a.y - b.y
    val x2 = (c.x - b.x) * aspect
    val y2 = c.y - b.y
    val first = hypot(x1, y1)
    val second = hypot(x2, y2)
    if (minOf(first, second) < 0.035f) return null
    val cosine = ((x1 * x2 + y1 * y2) / (first * second)).coerceIn(-1f, 1f)
    return Math.toDegrees(acos(cosine.toDouble())).roundToInt()
}

internal fun Movement.readPose(points: List<Joint>, aspect: Float, lockedSide: Int?): Reading? {
    if (points.size != 33) return null
    // MediaPipe numbers left/right landmarks in adjacent pairs.
    val required = when (this) {
        Movement.SQUAT -> listOf(11, 23, 25, 27)
        Movement.PUSH_UP -> listOf(11, 13, 15, 23, 27)
        Movement.CURL -> listOf(11, 13, 15, 23)
    }
    val side = lockedSide ?: (0..1).maxBy { s ->
        required.minOf { if (points[it + s].visible) points[it + s].confidence else 0f }
    }
    if (!required.all { points[it + side].visible }) return null
    val shoulder = points[11 + side]
    val hip = points[23 + side]
    val ankle = points[27 + side]
    val elbow = points[13 + side]
    fun distance(a: Joint, b: Joint) = hypot((a.x - b.x) * aspect, a.y - b.y)
    val torso = distance(shoulder, hip)
    if (torso < 0.1f) return null
    if (points[11].visible && points[12].visible && distance(points[11], points[12]) > torso * 0.62f) return null
    if (this == Movement.PUSH_UP) {
        if (abs(shoulder.x - ankle.x) * aspect < abs(shoulder.y - ankle.y)) return null
    } else if (hip.y <= shoulder.y) return null

    val angle = if (this == Movement.SQUAT) angleAt(hip, points[25 + side], ankle, aspect)
        else angleAt(shoulder, elbow, points[15 + side], aspect)
    val alignment = when (this) {
        Movement.SQUAT -> angleAt(shoulder, hip, hip.copy(y = hip.y - 1f), aspect)
        Movement.PUSH_UP -> angleAt(shoulder, hip, ankle, aspect)
        Movement.CURL -> angleAt(elbow, shoulder, hip, aspect)
    }
    return Reading(angle ?: return null, alignment ?: return null, side)
}

internal class RepTracker(private val movement: Movement) {
    private var metrics = SetMetrics()
    private var side: Int? = null
    private var lastSeen = -1L
    private var lastSpoken = -10_000L
    private var candidateSince: Long? = null
    private var deviationSince: Long? = null
    private var startAlignment = 0
    private var bent = false
    private var low = 180
    private var high = 0

    fun frame(points: List<Joint>, aspect: Float, timeMs: Long): TrackingState =
        update(movement.readPose(points, aspect, side), timeMs)

    internal fun update(reading: Reading?, timeMs: Long): TrackingState {
        if (timeMs - lastSeen > 450) {
            side = null
            bent = false
            candidateSince = null
            deviationSince = null
        }
        if (reading == null || (side != null && side != reading.side)) {
            candidateSince = null
            deviationSince = null
            return TrackingState(metrics, message = "Show one person from the side")
        }
        lastSeen = timeMs
        val (angle, alignment, currentSide) = reading
        if (side != null && !bent && angle >= movement.open) {
            low = angle
            high = angle
        } else if (side != null) {
            low = minOf(low, angle)
            high = maxOf(high, angle)
        }
        // Require stable endpoints. A noisy single frame must not finish a rep.
        val target = if (side == null || bent) angle >= movement.open else angle <= movement.bent
        if (!target) candidateSince = null
        else if (candidateSince == null) candidateSince = timeMs
        else if (timeMs - checkNotNull(candidateSince) >= 80) {
            candidateSince = null
            if (side == null || bent) {
                if (bent) metrics = metrics.copy(
                    reps = metrics.reps + 1,
                    minAngle = minOf(metrics.minAngle, low),
                    maxAngle = maxOf(metrics.maxAngle, high),
                )
                side = currentSide
                low = angle
                high = angle
                startAlignment = alignment
                bent = false
            } else bent = true
        }
        if (side == null) return TrackingState(metrics, angle, "Begin in the extended position")
        val changed = when (movement) {
            Movement.SQUAT -> alignment - startAlignment > 45
            Movement.PUSH_UP -> alignment < 155
            Movement.CURL -> alignment - startAlignment > 25
        }
        if (!changed) deviationSince = null
        else if (deviationSince == null) deviationSince = timeMs
        if (changed && timeMs - checkNotNull(deviationSince) >= 350) {
            val speak = timeMs - lastSpoken >= 5_000
            if (speak) {
                lastSpoken = timeMs
                metrics = metrics.copy(cues = metrics.cues + 1)
            }
            return TrackingState(metrics, angle, movement.cue, if (speak) movement.cue else null)
        }
        return TrackingState(metrics, angle, if (bent) "Return to start" else "Tracking · Side view")
    }
}
