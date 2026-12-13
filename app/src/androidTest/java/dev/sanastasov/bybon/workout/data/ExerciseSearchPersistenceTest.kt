package dev.sanastasov.bybon.workout.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.sanastasov.bybon.data.BybonDatabase
import dev.sanastasov.bybon.data.OpenSessionIndexCallback
import dev.sanastasov.bybon.workout.domain.ExerciseSort
import dev.sanastasov.bybon.workout.domain.matchesExerciseQuery
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseSearchPersistenceTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private val db = Room.inMemoryDatabaseBuilder<BybonDatabase>(context)
        .setDriver(AndroidSQLiteDriver())
        .addCallback(OpenSessionIndexCallback())
        .build()

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun searchMatchesNameMuscleGroupAndEquipment() = runBlocking {
        val repository = WorkoutsRepositoryImpl(
            db.exerciseDao(),
            db.workoutPlanDao(),
            db.workoutSessionDao(),
            db.weightEntryDao(),
        )
        val catalog = repository.exercises().first()
        val byTimes = repository.exercises(sort = ExerciseSort.TimesPerformed).first()
        for (query in queries) {
            assertEquals(
                catalog.filter { it.matchesExerciseQuery(query) }.map { it.id },
                repository.exercises(query = query).first().map { it.id },
                query,
            )
            assertEquals(
                byTimes.filter { it.matchesExerciseQuery(query) }.map { it.id },
                repository.exercises(sort = ExerciseSort.TimesPerformed, query = query)
                    .first()
                    .map { it.id },
                query,
            )
        }
        val ids = setOf("bench-press", "incline-db-curl", "squat")
        assertEquals(
            catalog.filter { it.id in ids && it.matchesExerciseQuery("curl") }.map { it.id },
            repository.exercises(ids, query = "curl").first().map { it.id },
        )
    }

    private val queries = listOf(
        "",
        "   ",
        "curl",
        "CURL",
        "upper arms",
        "UpperArms",
        "machine",
        "assisted",
        "biceps",
        "biceps brachii",
        "pectoralis major",
        "pull up",
        "smith",
        "%",
        "_",
        "\\",
        "pin-loaded",
        "powerlifting",
    )
}
