package dev.sanastasov.bybon.workout.data

import androidx.room3.Room
import androidx.sqlite.driver.AndroidSQLiteDriver
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import dev.sanastasov.bybon.data.BybonDatabase
import dev.sanastasov.bybon.data.OpenSessionIndexCallback
import dev.sanastasov.bybon.workout.domain.ExerciseSort
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class ExerciseSortPersistenceTest {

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
    fun timesPerformedOrderComesFromCompletedSets() = runBlocking {
        val repository = WorkoutsRepositoryImpl(
            db.exerciseDao(),
            db.workoutPlanDao(),
            db.workoutSessionDao(),
            db.weightEntryDao(),
        )
        val ids = setOf("incline-db-curl", "machine-bicep-curl")
        val catalogOrder = repository.exercises(ids).first().map { it.id }
        repository.importHistory(
            plans = emptyList(),
            sessions = listOf(
                performed("machine-bicep-curl", LocalDateTime.of(2026, 1, 1, 10, 0)),
                performed("machine-bicep-curl", LocalDateTime.of(2026, 1, 2, 10, 0)),
                performed("incline-db-curl", LocalDateTime.of(2026, 1, 3, 10, 0)),
                performed(
                    "incline-db-curl",
                    LocalDateTime.of(2026, 1, 4, 10, 0),
                    completed = false,
                ),
            ),
            exercises = emptyList(),
        )

        assert(
            repository.exercises(ids, ExerciseSort.TimesPerformed).first().map { it.id } ==
                listOf("machine-bicep-curl", "incline-db-curl"),
        )
        assert(repository.exercises(ids).first().map { it.id } == catalogOrder)

        repository.importHistory(
            plans = emptyList(),
            sessions = listOf(
                performed("incline-db-curl", LocalDateTime.of(2026, 1, 5, 10, 0)),
            ),
            exercises = emptyList(),
        )
        assert(
            repository.exercises(ids, ExerciseSort.TimesPerformed).first().map { it.id } ==
                catalogOrder,
        )
    }

    private fun performed(
        exerciseId: String,
        startedAt: LocalDateTime,
        completed: Boolean = true,
    ): WorkoutSession {
        val exercise = completedExercise(exerciseId, 20f to 10).let { line ->
            if (completed) {
                line
            } else {
                line.copy(sets = line.sets.map { it.copy(setState = SetState.NotStated) })
            }
        }
        return completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = startedAt,
            exercises = listOf(exercise),
        )
    }
}
