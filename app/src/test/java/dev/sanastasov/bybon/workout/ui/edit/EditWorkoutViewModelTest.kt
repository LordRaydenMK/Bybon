package dev.sanastasov.bybon.workout.ui.edit

import app.cash.turbine.ReceiveTurbine
import app.cash.turbine.test
import dev.sanastasov.bybon.workout.data.FakeWorkoutsRepository
import dev.sanastasov.bybon.workout.data.completedExercise
import dev.sanastasov.bybon.workout.data.completedSession
import dev.sanastasov.bybon.workout.domain.ExerciseState
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.toLoggedLoad
import java.time.LocalDateTime
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class EditWorkoutViewModelTest {

    @Test
    fun `save persists the edited set and leaves the other exercise`() = runTest {
        val session = history()
        val repository = FakeWorkoutsRepository(initialSessions = listOf(session))
        val viewModel = editWorkoutViewModel(session.id, "bench-press", repository, backgroundScope)

        viewModel.effects.test {
            val exercise = viewModel.uiState.first { it != null }!!
            viewModel.onAction(EditWorkoutAction.OnRepsUpdated("5", index = 1, isWarmup = false))
            viewModel.onAction(
                EditWorkoutAction.OnWeightUpdated("82.5", index = 0, isWarmup = false),
            )
            val edited = viewModel.uiState.first { current ->
                current?.sets?.get(0)?.weight == Weight.kilograms(82.5f).toLoggedLoad()
            }!!
            assert(edited.sets[1].reps == 5)
            assert(edited.sets[1].weight == exercise.sets[1].weight)
            assert(edited.sets.all { it.setState is SetState.Completed })
            viewModel.onAction(EditWorkoutAction.OnSave)
            assert(awaitItem() == EditWorkoutEffect.NavigateBack)
        }

        val stored = repository.workoutSessions().first().single()
        assert(stored.exercises.first().sets[0].weight == Weight.kilograms(82.5f).toLoggedLoad())
        assert(stored.exercises.first().sets[1].reps == 5)
        assert(stored.exercises.first().sets[1].weight == session.exercises.first().sets[1].weight)
        assert(stored.exercises.last() == session.exercises.last())
        assert(stored.state is WorkoutState.Completed)
        assert(stored.duration == session.duration)
        assert(stored.startedAt == session.startedAt)
    }

    @Test
    fun `adding and removing sets keeps the workout completed`() = runTest {
        val session = history(warmup = true)
        val repository = FakeWorkoutsRepository(initialSessions = listOf(session))
        val viewModel = editWorkoutViewModel(session.id, "bench-press", repository, backgroundScope)

        viewModel.uiState.test {
            awaitExercise()
            viewModel.onAction(EditWorkoutAction.OnAddSet)
            val added = awaitExercise()
            assert(added.sets.size == 3)
            assert(added.sets.last().setState is SetState.Completed)
            assert(added.state == ExerciseState.Completed)
            viewModel.onAction(EditWorkoutAction.OnRemoveLastSet)
            val removed = awaitExercise()
            assert(removed.sets.size == 2)
            viewModel.onAction(EditWorkoutAction.OnRemoveLastWarmupSet)
            val withoutWarmup = awaitExercise()
            assert(withoutWarmup.warmupSets == null)
            viewModel.onAction(EditWorkoutAction.OnConvertToWarmup)
            val converted = awaitExercise()
            assert(converted.warmupSets?.size == 1)
            assert(converted.sets.size == 1)
            cancelAndIgnoreRemainingEvents()
        }

        viewModel.effects.test {
            viewModel.onAction(EditWorkoutAction.OnSave)
            assert(awaitItem() == EditWorkoutEffect.NavigateBack)
        }
        val stored = repository.workoutSessions().first().single()
        assert(stored.state is WorkoutState.Completed)
        assert(stored.exercises.first().sets.size == 1)
        assert(stored.exercises.first().warmupSets?.size == 1)
    }

    @Test
    fun `the last remaining work set stays`() = runTest {
        val session = history(sets = arrayOf(80f to 8))
        val repository = FakeWorkoutsRepository(initialSessions = listOf(session))
        val viewModel = editWorkoutViewModel(session.id, "bench-press", repository, backgroundScope)

        viewModel.uiState.test {
            val loaded = awaitExercise()
            viewModel.onAction(EditWorkoutAction.OnRemoveLastSet)
            expectNoEvents()
            assert(viewModel.uiState.value == loaded)
            assert(loaded.sets.single().reps == 8)
        }
    }

    @Test
    fun `a missing session navigates back`() = runTest {
        val session = history()
        val repository = FakeWorkoutsRepository()
        val viewModel = editWorkoutViewModel(session.id, "bench-press", repository, backgroundScope)

        viewModel.effects.test {
            assert(awaitItem() == EditWorkoutEffect.NavigateBack)
        }
        assert(viewModel.uiState.value == null)
    }

    @Test
    fun `a missing exercise navigates back`() = runTest {
        val session = history()
        val repository = FakeWorkoutsRepository(initialSessions = listOf(session))
        val viewModel = editWorkoutViewModel(session.id, "curl", repository, backgroundScope)

        viewModel.effects.test {
            assert(awaitItem() == EditWorkoutEffect.NavigateBack)
        }
    }

    private fun history(
        warmup: Boolean = false,
        sets: Array<Pair<Float, Int>> = arrayOf(80f to 8, 80f to 6),
    ): WorkoutSession {
        val bench = completedExercise("bench-press", *sets).withWarmup(warmup)
        return completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = LocalDateTime.of(2026, 8, 20, 18, 0),
            exercises = listOf(bench, completedExercise("squat", 100f to 5)),
        )
    }
}

private fun WorkoutExercise.withWarmup(enabled: Boolean): WorkoutExercise = if (!enabled) {
    this
} else {
    copy(
        warmupSets = listOf(
            sets.first().copy(weight = Weight.kilograms(40f).toLoggedLoad(), reps = 5),
        ),
    )
}

private suspend fun ReceiveTurbine<WorkoutExercise?>.awaitExercise(): WorkoutExercise {
    val item = awaitItem()
    return item ?: awaitItem()!!
}
