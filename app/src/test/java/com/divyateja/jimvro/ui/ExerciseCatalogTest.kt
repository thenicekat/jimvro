package com.divyateja.jimvro.ui

import com.divyateja.jimvro.data.ExerciseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExerciseCatalogTest {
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
