package dev.sanastasov.bybon.workout.domain

import dev.sanastasov.bybon.workout.data.completedExercise
import dev.sanastasov.bybon.workout.data.completedSession
import java.time.LocalDateTime
import org.junit.Test

class WorkoutSessionCompletedEditTest {

    @Test
    fun `logged weight changes only the selected set`() {
        val session = history()
        val bench = session.exercises.first()

        val actual = session.updateLoggedWeight(
            bench,
            0,
            Weight.kilograms(82.5f).toLoggedLoad(),
        )

        val sets = actual.exercises.first().sets
        assert(sets[0].weight == Weight.kilograms(82.5f).toLoggedLoad())
        assert(sets[1] == bench.sets[1])
        assert(actual.exercises.drop(1) == session.exercises.drop(1))
        assert(actual.state is WorkoutState.Completed)
    }

    @Test
    fun `logged weight field clears one set without copying forward`() {
        val session = history()
        val bench = session.exercises.first()

        val actual = session.updateLoggedWeightFromField(bench, 0, "")

        assert(actual.exercises.first().sets[0].weight == null)
        assert(actual.exercises.first().sets[1].weight == bench.sets[1].weight)
    }

    @Test
    fun `adding a completed set copies the last work set and stays completed`() {
        val session = history()
        val bench = session.exercises.first().let { exercise ->
            exercise.copy(sets = exercise.sets.map { it.copy(previous = previous()) })
        }
        val withPrevious = session.copy(exercises = listOf(bench) + session.exercises.drop(1))

        val actual = withPrevious.addCompletedSet(bench)
        val sets = actual.exercises.first().sets

        assert(sets.size == 3)
        assert(sets.last().weight == sets[1].weight)
        assert(sets.last().reps == sets[1].reps)
        assert(sets.last().setState == SetState.Completed())
        assert(sets.last().previous == null)
        assert(sets[1].previous == previous())
        assert(actual.state is WorkoutState.Completed)
        assert(actual.duration == session.duration)
    }

    @Test
    fun `removing a completed set keeps the earlier sets and at least one`() {
        val session = history()
        val bench = session.exercises.first()

        val removed = session.removeCompletedSet(bench)
        val again = removed.removeCompletedSet(removed.exercises.first())

        assert(removed.exercises.first().sets == listOf(bench.sets.first()))
        assert(again.exercises.first().sets == listOf(bench.sets.first()))
        assert(again.state is WorkoutState.Completed)
    }

    @Test
    fun `progression and warmup conversion keep the session completed`() {
        val session = history(warmup = true)
        val bench = session.exercises.first()

        val increased = session.adjustExercise(bench, increase = true)
        val converted = increased.convertFirstWorkSetToWarmup(increased.exercises.first())

        assert(increased.state is WorkoutState.Completed)
        assert(converted.state is WorkoutState.Completed)
        assert(converted.exercises.first().sets.size == 1)
        assert(converted.exercises.first().warmupSets?.size == 2)
    }

    @Test
    fun `removing the last warmup clears the warmup list`() {
        val session = history(warmup = true)
        val bench = session.exercises.first()

        val actual = session.removeCompletedWarmupSet(bench)

        assert(actual.exercises.first().warmupSets == null)
        assert(actual.exercises.first().sets == bench.sets)
        assert(actual.state is WorkoutState.Completed)
    }

    private fun history(warmup: Boolean = false): WorkoutSession {
        val bench = completedExercise("bench-press", 80f to 8, 80f to 6).let { exercise ->
            if (!warmup) {
                exercise
            } else {
                exercise.copy(
                    warmupSets = listOf(
                        exercise.sets.first().copy(
                            weight = Weight.kilograms(40f).toLoggedLoad(),
                            reps = 5,
                        ),
                    ),
                )
            }
        }
        return completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = LocalDateTime.of(2026, 8, 20, 18, 0),
            exercises = listOf(bench, completedExercise("squat", 100f to 5)),
        )
    }

    private fun previous(): PreviousSetPerformance = PreviousSetPerformance(
        weight = Weight.kilograms(75f).toLoggedLoad(),
        reps = 8,
    )
}
