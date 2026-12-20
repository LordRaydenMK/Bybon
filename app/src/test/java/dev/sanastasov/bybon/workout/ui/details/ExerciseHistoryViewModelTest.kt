package dev.sanastasov.bybon.workout.ui.details

import app.cash.turbine.test
import dev.sanastasov.bybon.test.BackgroundFailures
import dev.sanastasov.bybon.workout.data.FakeWorkoutsRepository
import dev.sanastasov.bybon.workout.data.completedExercise
import dev.sanastasov.bybon.workout.data.completedSession
import dev.sanastasov.bybon.workout.domain.catalogExercise
import dev.sanastasov.bybon.workout.domain.catalogExercises
import dev.sanastasov.bybon.workout.domain.exerciseSessionHistory
import dev.sanastasov.bybon.workout.domain.fullBodyA
import dev.sanastasov.bybon.workout.domain.toWorkoutSession
import java.time.LocalDateTime
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Test

class ExerciseHistoryViewModelTest {

    @Test
    fun `loads the exercise name with empty history`() = runTest {
        val viewModel = ExerciseHistoryViewModel(
            "bench-press",
            FakeWorkoutsRepository(initialExercises = catalogExercises),
            backgroundScope,
        )

        viewModel.uiState.test {
            assert(awaitItem() == ExerciseHistoryUiState.Loading)
            assert(
                awaitItem() == ExerciseHistoryUiState.Content(
                    name = catalogExercise("bench-press").name,
                ),
            )
        }
    }

    @Test
    fun `loads every past session for the exercise`() = runTest {
        val now = LocalDateTime.of(2026, 10, 22, 18, 0)
        val recent = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusDays(5),
            exercises = listOf(completedExercise("bench-press", 70f to 8)),
        )
        val older = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusMonths(5),
            exercises = listOf(completedExercise("bench-press", 90f to 5)),
        )
        val oldest = completedSession(
            planId = "full-body-b",
            planName = "Full Body B",
            startedAt = now.minusMonths(8),
            exercises = listOf(completedExercise("bench-press", 50f to 8)),
        )
        val sessions = listOf(recent, older, oldest)
        val viewModel = ExerciseHistoryViewModel(
            "bench-press",
            FakeWorkoutsRepository(
                initialExercises = catalogExercises,
                initialSessions = sessions,
            ),
            backgroundScope,
            now = { now },
        )

        viewModel.uiState.test {
            assert(awaitItem() == ExerciseHistoryUiState.Loading)
            assert(
                awaitItem() == ExerciseHistoryUiState.Content(
                    name = catalogExercise("bench-press").name,
                    sessions = sessions
                        .exerciseSessionHistory("bench-press", now)
                        .map { it.toSessionUi() },
                ),
            )
            val content = viewModel.uiState.value as ExerciseHistoryUiState.Content
            assert(content.sessions.size == 3)
            assert(
                content.sessions.map { it.planName } ==
                    listOf("Full Body A", "Full Body A", "Full Body B"),
            )
        }
    }

    @Test
    fun `incomplete sessions are omitted from history`() = runTest {
        val now = LocalDateTime.of(2026, 10, 22, 18, 0)
        val completed = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusDays(5),
            exercises = listOf(completedExercise("bench-press", 70f to 8)),
        )
        val inProgress = fullBodyA.toWorkoutSession(startedAt = now.minusDays(1))
        val viewModel = ExerciseHistoryViewModel(
            "bench-press",
            FakeWorkoutsRepository(
                initialExercises = catalogExercises,
                initialSessions = listOf(completed, inProgress),
            ),
            backgroundScope,
            now = { now },
        )

        viewModel.uiState.test {
            assert(awaitItem() == ExerciseHistoryUiState.Loading)
            assert(
                awaitItem() == ExerciseHistoryUiState.Content(
                    name = catalogExercise("bench-press").name,
                    sessions = listOf(completed)
                        .exerciseSessionHistory("bench-press", now)
                        .map { it.toSessionUi() },
                ),
            )
        }
    }

    @Test
    fun `unknown exercise id is rejected`() = runTest {
        val failures = BackgroundFailures(this)
        val viewModel = ExerciseHistoryViewModel(
            "missing",
            FakeWorkoutsRepository(initialExercises = catalogExercises),
            failures.scope,
        )
        failures.expectFailure("Exercise missing is not in the repository") {
            backgroundScope.launch { viewModel.uiState.collect {} }
        }
    }
}
