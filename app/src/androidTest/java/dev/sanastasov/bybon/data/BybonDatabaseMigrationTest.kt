package dev.sanastasov.bybon.data

import androidx.room3.Room
import androidx.room3.testing.MigrationTestHelper
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.sqlite.execSQL
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.sanastasov.bybon.bodyweight.data.DietPhaseEntity
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class BybonDatabaseMigrationTest {

    private val instrumentation = InstrumentationRegistry.getInstrumentation()

    @get:Rule
    val helper = MigrationTestHelper(
        instrumentation = instrumentation,
        file = instrumentation.targetContext.getDatabasePath(TEST_DB),
        driver = AndroidSQLiteDriver(),
        databaseClass = BybonDatabase::class,
    )

    @Before
    fun deleteDatabase() {
        instrumentation.targetContext.deleteDatabase(TEST_DB)
    }

    @Test
    fun migrateFrom1To2PreservesWeightEntriesAndAddsDietPhaseTable() = runBlocking {
        helper.createDatabase(1).use { connection ->
            connection.execSQL(
                "INSERT INTO weight_entry (date, weight) VALUES ('2026-09-09', 6500)",
            )
        }
        helper.runMigrationsAndValidate(2).close()

        val db = openMigratedDatabase()
        try {
            val weights = db.weightEntryDao().weightEntries().first()
            assert(weights.single().date == LocalDate.of(2026, 9, 9))
            assert(weights.single().weight == 6500)

            val dietPhaseDao = db.dietPhaseDao()
            assert(dietPhaseDao.phases().first().isEmpty())

            dietPhaseDao.upsert(
                DietPhaseEntity(
                    kind = "Maintain",
                    startDate = LocalDate.of(2026, 9, 7),
                    startWeight = 6500,
                    targetWeight = 6500,
                    durationWeeks = null,
                    endedAt = null,
                ),
            )
            val phases = dietPhaseDao.phases().first()
            assert(phases.single().kind == "Maintain")
            assert(phases.single().startWeight == 6500)
            assert(phases.single().endedAt == null)
        } finally {
            db.close()
        }
    }

    @Test
    fun migrateFrom2To3CreatesExerciseTableAndKeepsWeightEntries() = runBlocking {
        helper.createDatabase(2).use { connection ->
            connection.execSQL(
                "INSERT INTO weight_entry (date, weight) VALUES ('2026-09-09', 6500)",
            )
            connection.execSQL(
                """
                INSERT INTO diet_phase (kind, startDate, startWeight, targetWeight, durationWeeks, endedAt)
                VALUES ('Maintain', '2026-09-07', 6500, 6500, NULL, NULL)
                """.trimIndent(),
            )
        }
        helper.runMigrationsAndValidate(3).close()

        val db = openMigratedDatabase()
        try {
            val weights = db.weightEntryDao().weightEntries().first()
            assert(weights.single().date == LocalDate.of(2026, 9, 9))
            assert(weights.single().weight == 6500)
            val phases = db.dietPhaseDao().phases().first()
            assert(phases.single().kind == "Maintain")
            assert(db.exerciseDao().observeAll("", "").first().isEmpty())
            assert(db.exerciseDao().catalogCommit() == null)
        } finally {
            db.close()
        }
    }

    @Test
    fun migrateFrom3To4CreatesPlanTablesAndKeepsExerciseCatalog() = runBlocking {
        helper.createDatabase(3).use { connection ->
            connection.execSQL(
                "INSERT INTO weight_entry (date, weight) VALUES ('2026-09-09', 6500)",
            )
            connection.execSQL(
                """
                INSERT INTO diet_phase (kind, startDate, startWeight, targetWeight, durationWeeks, endedAt)
                VALUES ('Maintain', '2026-09-07', 6500, 6500, NULL, NULL)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO exercise (
                    id, name, body_part, equipment, mechanic, primary_muscles, secondary_muscles,
                    equipment_slug, force_type, difficulty, tags, description, instructions, tips,
                    image_start, image_peak, image_main, source, is_archived
                ) VALUES (
                    'bench-press', 'Barbell Bench Press', 'Chest', 'Barbell', 'Compound', '[]', '[]',
                    NULL, NULL, NULL, '[]', NULL, NULL, NULL,
                    NULL, NULL, NULL, 'shipped', 0
                )
                """.trimIndent(),
            )
        }
        helper.runMigrationsAndValidate(4).close()

        val db = openMigratedDatabase()
        try {
            val weights = db.weightEntryDao().weightEntries().first()
            assert(weights.single().date == LocalDate.of(2026, 9, 9))
            assert(weights.single().weight == 6500)
            val phases = db.dietPhaseDao().phases().first()
            assert(phases.single().kind == "Maintain")
            assert(db.exerciseDao().observeAll("", "").first().single().id == "bench-press")
            assert(db.workoutPlanDao().observePlans().first().isEmpty())
            assert(db.workoutPlanDao().observePlanExercises().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun migrateFrom4To5CreatesSessionTablesAndKeepsPlans() = runBlocking {
        helper.createDatabase(4).use { connection ->
            connection.execSQL(
                "INSERT INTO weight_entry (date, weight) VALUES ('2026-09-09', 6500)",
            )
            connection.execSQL(
                """
                INSERT INTO diet_phase (kind, startDate, startWeight, targetWeight, durationWeeks, endedAt)
                VALUES ('Maintain', '2026-09-07', 6500, 6500, NULL, NULL)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO exercise (
                    id, name, body_part, equipment, mechanic, primary_muscles, secondary_muscles,
                    equipment_slug, force_type, difficulty, tags, description, instructions, tips,
                    image_start, image_peak, image_main, source, is_archived
                ) VALUES (
                    'bench-press', 'Barbell Bench Press', 'Chest', 'Barbell', 'Compound', '[]', '[]',
                    NULL, NULL, NULL, '[]', NULL, NULL, NULL,
                    NULL, NULL, NULL, 'shipped', 0
                )
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_plan (id, name, description, is_archived)
                VALUES ('full-body-a', 'Full Body A', 'Full body workout routine variant A', 0)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_plan_exercise (
                    plan_id, exercise_id, position, warmup_sets, work_sets, rep_min, rep_max,
                    rest_after_work_set_seconds, notes
                ) VALUES ('full-body-a', 'bench-press', 0, 3, 3, 8, 10, 120, '[]')
                """.trimIndent(),
            )
        }
        helper.runMigrationsAndValidate(5).close()

        val db = openMigratedDatabase()
        try {
            assert(db.weightEntryDao().weightEntries().first().single().weight == 6500)
            assert(db.workoutPlanDao().observePlans().first().single().id == "full-body-a")
            assert(db.workoutSessionDao().observeSessions().first().isEmpty())
            assert(db.workoutSessionDao().observeSessionExercises().first().isEmpty())
            assert(db.workoutSessionDao().observeSets().first().isEmpty())
        } finally {
            db.close()
        }
    }

    @Test
    fun migrateFrom5To6AddsNullableCompletedAtOnSets() = runBlocking {
        helper.createDatabase(5).use { connection ->
            connection.execSQL(
                "INSERT INTO weight_entry (date, weight) VALUES ('2026-09-09', 6500)",
            )
            connection.execSQL(
                """
                INSERT INTO diet_phase (kind, startDate, startWeight, targetWeight, durationWeeks, endedAt)
                VALUES ('Maintain', '2026-09-07', 6500, 6500, NULL, NULL)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO exercise (
                    id, name, body_part, equipment, mechanic, primary_muscles, secondary_muscles,
                    equipment_slug, force_type, difficulty, tags, description, instructions, tips,
                    image_start, image_peak, image_main, source, is_archived
                ) VALUES (
                    'bench-press', 'Barbell Bench Press', 'Chest', 'Barbell', 'Compound', '[]', '[]',
                    NULL, NULL, NULL, '[]', NULL, NULL, NULL,
                    NULL, NULL, NULL, 'shipped', 0
                )
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_plan (id, name, description, is_archived)
                VALUES ('full-body-a', 'Full Body A', 'Full body workout routine variant A', 0)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_session (id, plan_id, plan_name, note, started_at, duration_seconds)
                VALUES (1, 'full-body-a', 'Full Body A', NULL, '2026-08-20T17:59:34', NULL)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_session_exercise (
                    id, session_id, exercise_id, exercise_name, position, rep_min, rep_max,
                    rest_after_work_set_seconds, notes
                ) VALUES (1, 1, 'bench-press', 'Barbell Bench Press', 0, 8, 10, 120, '[]')
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_set (
                    session_exercise_id, position, is_warmup, weight, reps, set_state,
                    previous_weight, previous_reps
                ) VALUES (1, 0, 0, 8000, 8, 'Completed', NULL, NULL)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                CREATE UNIQUE INDEX IF NOT EXISTS `idx_one_open_session_per_plan`
                ON `workout_session`(`plan_id`) WHERE `duration_seconds` IS NULL
                """.trimIndent(),
            )
        }
        helper.runMigrationsAndValidate(6, listOf(Migration5To6)).close()

        val db = openMigratedDatabase()
        try {
            val set = db.workoutSessionDao().observeSets().first().single()
            assert(set.setState == "Completed")
            assert(set.completedAt == null)
        } finally {
            db.close()
        }
    }

    @Test
    fun migrateFrom6To7AddsNullableBodyWeightOnSessions() = runBlocking {
        helper.createDatabase(6).use { connection ->
            connection.execSQL(
                "INSERT INTO weight_entry (date, weight) VALUES ('2026-09-09', 6500)",
            )
            connection.execSQL(
                """
                INSERT INTO diet_phase (kind, startDate, startWeight, targetWeight, durationWeeks, endedAt)
                VALUES ('Maintain', '2026-09-07', 6500, 6500, NULL, NULL)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO exercise (
                    id, name, body_part, equipment, mechanic, primary_muscles, secondary_muscles,
                    equipment_slug, force_type, difficulty, tags, description, instructions, tips,
                    image_start, image_peak, image_main, source, is_archived
                ) VALUES (
                    'bench-press', 'Barbell Bench Press', 'Chest', 'Barbell', 'Compound', '[]', '[]',
                    NULL, NULL, NULL, '[]', NULL, NULL, NULL,
                    NULL, NULL, NULL, 'shipped', 0
                )
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_plan (id, name, description, is_archived)
                VALUES ('full-body-a', 'Full Body A', 'Full body workout routine variant A', 0)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_session (id, plan_id, plan_name, note, started_at, duration_seconds)
                VALUES (1, 'full-body-a', 'Full Body A', NULL, '2026-08-20T17:59:34', NULL)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_session_exercise (
                    id, session_id, exercise_id, exercise_name, position, rep_min, rep_max,
                    rest_after_work_set_seconds, notes
                ) VALUES (1, 1, 'bench-press', 'Barbell Bench Press', 0, 8, 10, 120, '[]')
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_set (
                    session_exercise_id, position, is_warmup, weight, reps, set_state,
                    previous_weight, previous_reps, completed_at
                ) VALUES (1, 0, 0, 8000, 8, 'Completed', NULL, NULL, NULL)
                """.trimIndent(),
            )
        }
        helper.runMigrationsAndValidate(7).close()

        val db = openMigratedDatabase()
        try {
            val session = db.workoutSessionDao().observeSessions().first().single()
            assert(session.planId == "full-body-a")
            assert(session.planName == "Full Body A")
            assert(session.startedAt.toString() == "2026-08-20T17:59:34")
            assert(session.durationSeconds == null)
            assert(session.bodyWeightHundredths == null)

            val exercise = db.workoutSessionDao().observeSessionExercises().first().single()
            assert(exercise.exerciseId == "bench-press")
            assert(exercise.repMin == 8)
            assert(exercise.repMax == 10)

            val set = db.workoutSessionDao().observeSets().first().single()
            assert(set.weight == 8000)
            assert(set.reps == 8)
            assert(set.setState == "Completed")

            val weight = db.weightEntryDao().weightEntries().first().single()
            assert(weight.weight == 6500)
        } finally {
            db.close()
        }
    }

    @Test
    fun migrateFrom7To8AssignsPlanPositionFromRowIdOrder() = runBlocking {
        helper.createDatabase(7).use { connection ->
            connection.execSQL(
                """
                INSERT INTO workout_plan (id, name, description, is_archived)
                VALUES ('full-body-b', 'Full Body B', NULL, 0)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_plan (id, name, description, is_archived)
                VALUES ('full-body-a', 'Full Body A', NULL, 0)
                """.trimIndent(),
            )
        }
        helper.runMigrationsAndValidate(8, listOf(Migration7To8)).close()

        val db = openMigratedDatabase()
        try {
            val plans = db.workoutPlanDao().observePlans().first()
            assert(plans.map { it.id } == listOf("full-body-b", "full-body-a"))
            assert(plans.map { it.position } == listOf(0, 1))
        } finally {
            db.close()
        }
    }

    @Test
    fun migrateFrom9To10AssignsLoadSignFromEquipment() = runBlocking {
        helper.createDatabase(9).use { connection ->
            connection.execSQL(
                """
                INSERT INTO exercise (
                    id, name, body_part, equipment, mechanic, primary_muscles, secondary_muscles,
                    equipment_slug, force_type, difficulty, tags, description, instructions, tips,
                    image_start, image_peak, image_main, source, is_archived
                ) VALUES (
                    'assisted-pull-ups', 'Assisted Pull Ups', 'Back', 'AssistedBodyWeight',
                    'Compound', '[]', '[]',
                    'assisted_pullup_machine', NULL, NULL, '[]', NULL, NULL, NULL,
                    NULL, NULL, NULL, 'shipped', 0
                )
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO exercise (
                    id, name, body_part, equipment, mechanic, primary_muscles, secondary_muscles,
                    equipment_slug, force_type, difficulty, tags, description, instructions, tips,
                    image_start, image_peak, image_main, source, is_archived
                ) VALUES (
                    'chest-dip', 'Chest Dip', 'Chest', 'Bodyweight', 'Compound', '[]', '[]',
                    NULL, NULL, NULL, '[]', NULL, NULL, NULL,
                    NULL, NULL, NULL, 'shipped', 0
                )
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_plan (id, name, description, is_archived, position)
                VALUES ('full-body-a', 'Full Body A', NULL, 0, 0)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_session (
                    id, plan_id, plan_name, note, started_at, duration_seconds, body_weight
                ) VALUES (1, 'full-body-a', 'Full Body A', NULL, '2026-08-20T17:59:34', 2400, 8000)
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_session_exercise (
                    id, session_id, exercise_id, exercise_name, position, rep_min, rep_max,
                    rest_after_work_set_seconds, notes
                ) VALUES (1, 1, 'assisted-pull-ups', 'Assisted Pull Ups', 0, 6, 10, 120, '[]')
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_session_exercise (
                    id, session_id, exercise_id, exercise_name, position, rep_min, rep_max,
                    rest_after_work_set_seconds, notes
                ) VALUES (2, 1, 'chest-dip', 'Chest Dip', 1, 6, 10, 120, '[]')
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_set (
                    session_exercise_id, position, is_warmup, weight, reps, set_state,
                    previous_weight, previous_reps, completed_at
                ) VALUES (1, 0, 0, 2500, 8, 'Completed', 3000, 8, '2026-08-20T18:10:00')
                """.trimIndent(),
            )
            connection.execSQL(
                """
                INSERT INTO workout_set (
                    session_exercise_id, position, is_warmup, weight, reps, set_state,
                    previous_weight, previous_reps, completed_at
                ) VALUES (2, 0, 0, 1000, 8, 'Completed', NULL, NULL, '2026-08-20T18:20:00')
                """.trimIndent(),
            )
        }
        helper.runMigrationsAndValidate(10, listOf(Migration9To10)).close()

        val db = openMigratedDatabase()
        try {
            val sets = db.workoutSessionDao().observeSets().first().sortedBy { it.sessionExerciseId }
            val assisted = sets.first { it.sessionExerciseId == 1L }
            val dip = sets.first { it.sessionExerciseId == 2L }
            assert(assisted.weight == 2500)
            assert(assisted.loadSign == -1)
            assert(assisted.previousLoadSign == -1)
            assert(dip.weight == 1000)
            assert(dip.loadSign == 1)
            assert(dip.previousLoadSign == 1)
        } finally {
            db.close()
        }
    }

    private fun openMigratedDatabase(): BybonDatabase =
        Room.databaseBuilder<BybonDatabase>(instrumentation.targetContext, TEST_DB)
            .setDriver(AndroidSQLiteDriver())
            .addMigrations(Migration5To6, Migration7To8, Migration9To10)
            .addCallback(OpenSessionIndexCallback())
            .build()

    private companion object {
        const val TEST_DB = "migration-test"
    }
}
