package com.divyateja.jimvro.ui

import com.divyateja.jimvro.data.ExerciseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogTest {
    @Test fun alternativesRespectEquipmentAndRankMovementBeforeGeneralMuscleMatches() {
        val source = ExerciseEntity(1, "Machine chest press", "chest", equipment = "leverage machine")
        val press = ExerciseEntity(2, "Dumbbell bench press", "chest", equipment = "dumbbell")
        val fly = ExerciseEntity(3, "Dumbbell fly", "chest", equipment = "dumbbell", favorite = true)
        val other = ExerciseEntity(4, "Cable row", "back", equipment = "cable")
        val catalog = ExerciseCatalog(listOf(fly, other, press))
        val ranked = catalog.alternatives(source, "", null, null, emptyList())
        assertEquals(listOf(press, fly), ranked.shortcuts)
        assertEquals(listOf(other), ranked.exercises)
        val cable = catalog.alternatives(source, "", null, "Cable", emptyList())
        assertEquals(listOf(other), cable.shortcuts + cable.exercises)
        assertFalse(catalog.alternatives(source, "unknown", null, null, emptyList()).canCreate)
    }

    @Test fun swapsPreferAvailableEquipmentOverCameraAnglesAndSameEquipmentVariations() {
        val source = ExerciseEntity(1, "Barbell full squat", "glutes", equipment = "barbell")
        val alternateView = source.copy(id = 2, name = "Barbell full squat (side pov)")
        val sameEquipment = source.copy(id = 3, name = "Barbell full zercher squat")
        val dumbbell = source.copy(id = 4, name = "Dumbbell squat", equipment = "dumbbell")
        val smith = source.copy(id = 5, name = "Smith full squat", equipment = "smith machine")
        val catalog = ExerciseCatalog(listOf(alternateView, sameEquipment, dumbbell, smith))
        val results = catalog.alternatives(source, "", null, null, emptyList())
        assertEquals(listOf(smith, dumbbell, sameEquipment), results.shortcuts)
        assertEquals(listOf(alternateView), results.exercises)
    }

    @Test fun recognizesShortNamesAndReorderedEquipment() {
        val barbellRdl = ExerciseEntity(1, "Barbell Romanian deadlift", "hamstrings", equipment = "barbell")
        val dumbbellRdl = ExerciseEntity(2, "Dumbbell Romanian deadlift", "hamstrings", equipment = "dumbbell")
        val lateralRaise = ExerciseEntity(3, "Dumbbell lateral raise", "shoulders", equipment = "dumbbell")
        val pullUp = ExerciseEntity(4, "Pull-up", "back", equipment = "body weight")
        val catalog = ExerciseCatalog(listOf(dumbbellRdl, barbellRdl, lateralRaise, pullUp))

        assertEquals(listOf(barbellRdl, dumbbellRdl), catalog.browse("RDL").exercises)
        assertEquals(listOf(lateralRaise), catalog.browse("lateral raise db").exercises)
        assertEquals(listOf(pullUp), catalog.browse("pull-ups").exercises)
        assertFalse(catalog.browse("RDL").canCreate)
    }

    @Test fun knownNamesWinAndFiltersDoNotOfferDuplicateCreation() {
        val favoriteVariant = ExerciseEntity(1, "Band bench press", "chest", equipment = "band", favorite = true)
        val barbell = ExerciseEntity(2, "Barbell bench press", "chest", equipment = "barbell")
        val exact = ExerciseEntity(3, "Bench press", "chest")
        val catalog = ExerciseCatalog(listOf(favoriteVariant, barbell, exact))

        assertEquals(listOf(exact, barbell, favoriteVariant), catalog.browse("bench press").exercises)
        val filtered = catalog.browse("bench press", muscle = "chest", equipment = "Barbell")
        assertEquals(listOf(barbell), filtered.exercises)
        assertFalse(filtered.canCreate)
        assertFalse(catalog.browse("bench press", muscle = "back").canCreate)
        assertTrue(catalog.browse("My tempo press").canCreate)
    }

    @Test fun browsingSurfacesSavedLiftsAndKeepsTheEntireCatalog() {
        val favorite = ExerciseEntity(1, "Favorite row", "back", favorite = true)
        val recent = ExerciseEntity(2, "Recent curl", "biceps")
        val common = ExerciseEntity(3, "Barbell bench press", "chest")
        val others = (4L..154L).map { ExerciseEntity(it, "Exercise $it") }
        val catalog = ExerciseCatalog(others + listOf(recent, common, favorite))

        val saved = catalog.browse("", recent = listOf(recent))
        assertEquals(listOf(favorite, recent), saved.shortcuts)
        assertEquals(154, (saved.shortcuts + saved.exercises).map { it.id }.toSet().size)
        assertEquals(151, catalog.browse("Exercise").exercises.size)
        assertEquals(listOf(common), ExerciseCatalog(others + common).browse("").shortcuts)
    }
}
