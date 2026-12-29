package com.divyateja.jimvro.data

import com.divyateja.jimvro.domain.Movement
import com.divyateja.jimvro.domain.SetMetrics
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal fun reviewPayload(movement: Movement, metrics: SetMetrics): JSONObject {
    require(metrics.reps > 0)
    val text = """
        Review one set using only these approximate side-view measurements.
        Movement: ${movement.label}. Completed cycles: ${metrics.reps}.
        Observed ${movement.joint.lowercase()} angle across completed cycles: ${metrics.minAngle} to ${metrics.maxAngle} degrees.
        Local alignment reminders during the set: ${metrics.cues}. Reminder text: "${movement.cue}"
        Counts can miss reps and reminders can repeat. No images or individual reps are available.
        Give one observation and one practical suggestion for the next set in under 50 words.
        Do not infer unmeasured details, diagnose, recommend loads, prescribe a target angle or certify safety.
        If evidence is insufficient, say so. Plain text only.
    """.trimIndent()
    val parts = JSONArray().put(JSONObject().put("text", text))
    return JSONObject().put("contents", JSONArray().put(JSONObject().put("parts", parts)))
}

internal suspend fun reviewForm(apiKey: String, movement: Movement, metrics: SetMetrics): String =
    withContext(Dispatchers.IO) {
        require(apiKey.isNotBlank())
        generateGeminiText(apiKey.trim(), reviewPayload(movement, metrics)).trim().also { check(it.isNotEmpty()) }
    }
