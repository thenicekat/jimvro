package com.divyateja.jimvro.data

import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MigrationTest {
    private val databaseName = "migration-test"

    @Test fun migration3To4KeepsDatabaseValid() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        context.deleteDatabase(databaseName)
        val factory = FrameworkSQLiteOpenHelperFactory()
        factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(databaseName).callback(object : SupportSQLiteOpenHelper.Callback(3) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE exercises (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, name TEXT NOT NULL, muscleGroup TEXT NOT NULL, sourceId TEXT, bodyPart TEXT, equipment TEXT, target TEXT, secondaryMuscles TEXT, instructions TEXT)")
                db.execSQL("CREATE TABLE workouts (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, performedOn TEXT NOT NULL, name TEXT, notes TEXT, createdAt INTEGER NOT NULL)")
                db.execSQL("CREATE TABLE workout_sets (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, workoutId INTEGER NOT NULL, exerciseId INTEGER NOT NULL, setNumber INTEGER NOT NULL, reps INTEGER, weightKg REAL, rpe REAL)")
                db.execSQL("CREATE TABLE template_exercises (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, templateId INTEGER NOT NULL, exerciseId INTEGER NOT NULL, position INTEGER NOT NULL, targetSets INTEGER NOT NULL, repLow INTEGER, repHigh INTEGER)")
            }
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build()).writableDatabase.close()
        val migrated = factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(databaseName).callback(object : SupportSQLiteOpenHelper.Callback(4) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = JimvroDatabase.MIGRATION_3_4.migrate(db)
        }).build())
        val db = migrated.writableDatabase
        val columns = mutableSetOf<String>()
        db.query("PRAGMA table_info(workout_sets)").use { cursor -> while (cursor.moveToNext()) columns += cursor.getString(cursor.getColumnIndexOrThrow("name")) }
        assertTrue(columns.containsAll(listOf("setType", "supersetGroup")))
        db.query("SELECT name FROM sqlite_master WHERE type='table' AND name='progress_photos'").use { assertTrue(it.moveToFirst()) }
        migrated.close()
    }

    @Test fun migration4To5AddsWorkoutRepTargets() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-4-5-test"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(4) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE workout_sets (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, workoutId INTEGER NOT NULL, exerciseId INTEGER NOT NULL, setNumber INTEGER NOT NULL, reps INTEGER, weightKg REAL, rpe REAL, setType TEXT NOT NULL, supersetGroup INTEGER)")
            }
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build()).writableDatabase.close()
        val migrated = factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(5) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = JimvroDatabase.MIGRATION_4_5.migrate(db)
        }).build())

        val columns = mutableSetOf<String>()
        migrated.writableDatabase.query("PRAGMA table_info(workout_sets)").use { cursor ->
            while (cursor.moveToNext()) columns += cursor.getString(cursor.getColumnIndexOrThrow("name"))
        }
        assertTrue(columns.containsAll(listOf("targetRepLow", "targetRepHigh")))
        migrated.close()
        context.deleteDatabase(name)
    }

    @Test fun migration5To6AddsFoodEditTimestamp() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-5-6-test"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(5) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE food_entries (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, consumedOn TEXT NOT NULL, meal TEXT NOT NULL, name TEXT NOT NULL, calories REAL, proteinG REAL, carbsG REAL, fatG REAL, barcode TEXT, createdAt INTEGER NOT NULL)")
            }
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build()).writableDatabase.close()
        val migrated = factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(6) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = JimvroDatabase.MIGRATION_5_6.migrate(db)
        }).build())
        val columns = mutableSetOf<String>()
        migrated.writableDatabase.query("PRAGMA table_info(food_entries)").use { cursor ->
            while (cursor.moveToNext()) columns += cursor.getString(cursor.getColumnIndexOrThrow("name"))
        }
        assertTrue(columns.contains("updatedAt"))
        migrated.close()
        context.deleteDatabase(name)
    }

    @Test fun migration6To7AddsInBodyFields() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-6-7-test"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(6) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE measurements (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, measuredOn TEXT NOT NULL, weightKg REAL, bodyFatPct REAL, chestCm REAL, waistCm REAL, hipsCm REAL, leftArmCm REAL, rightArmCm REAL, leftThighCm REAL, rightThighCm REAL, notes TEXT, createdAt INTEGER NOT NULL)")
            }
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build()).writableDatabase.close()
        val migrated = factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(7) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = JimvroDatabase.MIGRATION_6_7.migrate(db)
        }).build())
        val columns = mutableSetOf<String>()
        migrated.writableDatabase.query("PRAGMA table_info(measurements)").use { cursor ->
            while (cursor.moveToNext()) columns += cursor.getString(cursor.getColumnIndexOrThrow("name"))
        }
        assertTrue(columns.containsAll(listOf("skeletalMuscleKg", "bodyFatMassKg", "basalMetabolicRateKcal", "inBodyScore", "visceralFatLevel", "sourceId")))
        migrated.close()
        context.deleteDatabase(name)
    }

    @Test fun migration7To8PreservesLegacyLoggedSets() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-7-8-test"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(7) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE workout_sets (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, workoutId INTEGER NOT NULL, exerciseId INTEGER NOT NULL, setNumber INTEGER NOT NULL, reps INTEGER, weightKg REAL, rpe REAL, setType TEXT NOT NULL, supersetGroup INTEGER, targetRepLow INTEGER, targetRepHigh INTEGER)")
                db.execSQL("INSERT INTO workout_sets (workoutId, exerciseId, setNumber, setType, reps) VALUES (1, 1, 1, 'working', 8)")
                db.execSQL("INSERT INTO workout_sets (workoutId, exerciseId, setNumber, setType) VALUES (1, 1, 2, 'working')")
            }
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build()).writableDatabase.close()
        val migrated = factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(8) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = JimvroDatabase.MIGRATION_7_8.migrate(db)
        }).build())
        migrated.writableDatabase.query("SELECT isCompleted FROM workout_sets ORDER BY id").use { cursor ->
            assertTrue(cursor.moveToNext())
            assertEquals(1, cursor.getInt(0))
            assertTrue(cursor.moveToNext())
            assertEquals(0, cursor.getInt(0))
        }
        migrated.close()
        context.deleteDatabase(name)
    }

    @Test fun migration8To9KeepsExistingExercisesWithoutSetup() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "migration-8-9-test"
        context.deleteDatabase(name)
        val factory = FrameworkSQLiteOpenHelperFactory()
        factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(8) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("CREATE TABLE exercises (id INTEGER PRIMARY KEY, name TEXT NOT NULL)")
                db.execSQL("INSERT INTO exercises VALUES (1, 'Row')")
            }
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = Unit
        }).build()).writableDatabase.close()
        factory.create(SupportSQLiteOpenHelper.Configuration.builder(context).name(name).callback(object : SupportSQLiteOpenHelper.Callback(9) {
            override fun onCreate(db: androidx.sqlite.db.SupportSQLiteDatabase) = Unit
            override fun onUpgrade(db: androidx.sqlite.db.SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = JimvroDatabase.MIGRATION_8_9.migrate(db)
        }).build()).use { migrated ->
            migrated.writableDatabase.query("SELECT name, machineSetup FROM exercises WHERE id = 1").use { cursor ->
                assertTrue(cursor.moveToNext())
                assertEquals("Row", cursor.getString(0))
                assertTrue(cursor.isNull(1))
            }
        }
        context.deleteDatabase(name)
    }
}
