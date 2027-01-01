package com.divyateja.jimvro.ui

import com.divyateja.jimvro.data.ExerciseEntity
import com.divyateja.jimvro.data.MUSCLE_GROUPS
import com.divyateja.jimvro.domain.Lift
import java.util.Locale

internal data class ExerciseCatalogResults(
    val shortcuts: List<ExerciseEntity>,
    val exercises: List<ExerciseEntity>,
    val canCreate: Boolean,
)

internal class ExerciseCatalog(exercises: List<ExerciseEntity>) {
    private val entries = exercises.map(::Entry)
    private val commonOrder = commonLifts.keys.withIndex().associate { (index, name) -> name to index }
    val muscleGroups = entries.map { it.exercise.muscleGroup }.distinct().sortedWith(
        compareBy<String> { MUSCLE_GROUPS.indexOf(it).takeIf { index -> index >= 0 } ?: Int.MAX_VALUE }
            .thenBy { it },
    )
    val equipmentOptions = entries.mapNotNull { it.equipment }.distinct().sorted()

    fun browse(
        query: String,
        muscle: String? = null,
        equipment: String? = null,
        recent: List<ExerciseEntity> = emptyList(),
    ): ExerciseCatalogResults {
        val queryWords = searchWords(query)
        val phrase = queryWords.joinToString(" ")
        val recentOrder = recent.withIndex().associate { (index, exercise) -> exercise.id to index }
        val byName = compareBy<Entry> { it.name }
        val byPreference = compareByDescending<Entry> { it.exercise.favorite }
            .thenBy { recentOrder[it.exercise.id] ?: Int.MAX_VALUE }
        val byCommonLift = compareBy<Entry> { commonOrder[it.name] ?: Int.MAX_VALUE }
        val filtered = entries.filter {
            (muscle == null || it.exercise.muscleGroup == muscle) &&
                (equipment == null || it.equipment == equipment)
        }

        if (queryWords.isNotEmpty()) {
            val matches = filtered.mapNotNull { entry ->
                entry.rank(queryWords, phrase)?.let { rank -> entry to rank }
            }.sortedWith(
                compareBy<Pair<Entry, Int>> { it.second }
                    .thenComparator { a, b -> byPreference.compare(a.first, b.first) }
                    .thenComparator { a, b -> byCommonLift.compare(a.first, b.first) }
                    .thenBy { it.first.words.size }
                    .thenBy { it.first.name },
            )
            // A filter can hide an exact match, but it should never turn that name into a new exercise.
            val knownName = entries.any { it.name == phrase || phrase in it.aliases }
            return ExerciseCatalogResults(emptyList(), matches.map { it.first.exercise }, canCreate = !knownName)
        }

        if (muscle != null || equipment != null) {
            return ExerciseCatalogResults(emptyList(), filtered.sortedWith(byPreference.then(byName)).map { it.exercise }, false)
        }

        val saved = entries.filter { it.exercise.favorite || it.exercise.id in recentOrder }
            .sortedWith(byPreference.then(byName))
        val shortcuts = saved.ifEmpty { entries.filter { it.name in commonOrder }.sortedWith(byCommonLift) }.take(8)
        val shortcutIds = shortcuts.map { it.exercise.id }.toSet()
        return ExerciseCatalogResults(
            shortcuts.map { it.exercise },
            entries.filterNot { it.exercise.id in shortcutIds }.sortedWith(byName).map { it.exercise },
            canCreate = query.isNotBlank() && entries.none { it.exercise.name.equals(query.trim(), ignoreCase = true) },
        )
    }

    fun alternatives(
        source: ExerciseEntity,
        query: String,
        muscle: String?,
        equipment: String?,
        recent: List<ExerciseEntity>,
    ): ExerciseCatalogResults {
        val result = browse(query, muscle, equipment, recent)
        if (query.isNotBlank()) return result.copy(canCreate = false)
        val candidates = result.shortcuts + result.exercises
        val sourceWords = searchWords(source.name).toSet()
        val movementWords = sourceWords.filter { it.length > 2 && it !in equipmentWords && it !in positionWords }
        val sourceEquipment = source.catalogEquipment()
        val preferred = recent.map { it.id }.toSet()
        val candidateIds = candidates.mapTo(mutableSetOf()) { it.id }
        // Keep reviewed swaps within the same movement. All other lifts remain searchable.
        val lift = Lift.match(source)
        val similar = entries.filter {
            (lift == null || Lift.match(it.exercise) == lift) &&
            it.exercise.id in candidateIds && it.exercise.muscleGroup == source.muscleGroup &&
                source.muscleGroup != "other" && "pov" !in it.words
        }.sortedWith(
            compareByDescending<Entry> { entry -> movementWords.count { it in entry.words } }
                .thenByDescending { it.equipment != null && it.equipment != sourceEquipment }
                .thenByDescending { it.exercise.target != null && it.exercise.target == source.target }
                .thenByDescending { it.exercise.favorite || it.exercise.id in preferred }
                .thenByDescending { entry -> entry.words.count { it in positionWords && it in sourceWords } }
                .thenBy { entry -> entry.words.count { it !in equipmentWords && it !in sourceWords } }
                .thenBy { it.name.length },
        ).take(6).map { it.exercise }
        return ExerciseCatalogResults(similar, candidates - similar.toSet(), false)
    }

    private class Entry(val exercise: ExerciseEntity) {
        val words = searchWords(exercise.name)
        val name = words.joinToString(" ")
        val aliases = commonLifts[name].orEmpty()
        val equipment = exercise.catalogEquipment()
        val nameAndAliasWords = words + aliases.flatMap(::searchWords)
        val searchableWords = nameAndAliasWords + listOfNotNull(exercise.muscleGroup, exercise.target, equipment, exercise.equipment)
            .flatMap(::searchWords)

        fun rank(query: List<String>, phrase: String): Int? = when {
            name == phrase -> 0
            phrase in aliases -> 1
            name.startsWith("$phrase ") -> 2
            " $phrase " in " $name " -> 3
            nameAndAliasWords.containsAll(query) -> 4
            query.all { word -> searchableWords.any { it.startsWith(word) } } -> 5
            else -> null
        }
    }
}

internal fun ExerciseEntity.catalogEquipment(): String? = when (val value = equipment?.trim()?.lowercase(Locale.ROOT)) {
    null, "" -> null
    "body weight" -> "Bodyweight"
    "leverage machine", "sled machine" -> "Machine"
    "resistance band" -> "Band"
    "olympic barbell" -> "Barbell"
    "ez barbell" -> "EZ bar"
    else -> value.replaceFirstChar(Char::uppercase)
}

private val searchWord = Regex("[\\p{L}\\p{N}]+")
private val equipmentWords = setOf("dumbbell", "barbell", "cable", "smith", "machine", "band", "lever", "bodyweight", "kettlebell", "sled")
private val positionWords = setOf("full", "seated", "standing", "lying", "kneeling")
private val shorthand = mapOf(
    "db" to listOf("dumbbell"), "bb" to listOf("barbell"),
    "bw" to listOf("bodyweight"), "ups" to listOf("up"),
    "pullup" to listOf("pull", "up"), "pullups" to listOf("pull", "up"),
    "pushup" to listOf("push", "up"), "pushups" to listOf("push", "up"),
    "pulldowns" to listOf("pulldown"),
)

private fun searchWords(value: String): List<String> =
    searchWord.findAll(value.lowercase(Locale.ROOT)).flatMap { shorthand[it.value] ?: listOf(it.value) }.toList()

// Match alternate names to existing exercises so history and template references keep the same IDs.
private val commonLifts = linkedMapOf(
    "barbell bench press" to listOf("bench press", "flat bench press"),
    "barbell full squat" to listOf("squat", "back squat", "barbell back squat"),
    "barbell deadlift" to listOf("deadlift", "conventional deadlift"),
    "cable pulldown" to listOf("lat pulldown", "cable lat pulldown"),
    "dumbbell lateral raise" to listOf("lateral raise", "side raise", "dumbbell side raise"),
    "barbell romanian deadlift" to listOf("rdl", "barbell rdl"),
    "pull up" to listOf("pullup"),
    "dumbbell bench press" to listOf("flat dumbbell bench press"),
    "dumbbell romanian deadlift" to listOf("rdl", "dumbbell rdl"),
    "cable seated row" to listOf("seated row", "seated cable row"),
    "barbell seated overhead press" to listOf("ohp", "overhead press"),
    "push up" to listOf("pushup"),
)
