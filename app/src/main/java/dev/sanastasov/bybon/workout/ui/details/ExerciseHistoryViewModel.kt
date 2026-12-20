package dev.sanastasov.bybon.workout.ui.details

import dev.sanastasov.bybon.ui.stateInWhileInForeground
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.WorkoutsRepository
import dev.sanastasov.bybon.workout.domain.exerciseSessionHistory
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine

class ExerciseHistoryViewModel(
    private val exerciseId: String,
    repository: WorkoutsRepository,
    coroutineScope: CoroutineScope,
    now: () -> LocalDateTime = { LocalDateTime.now() },
) {

    val uiState: StateFlow<ExerciseHistoryUiState> =
        combine(
            repository.exercises(setOf(exerciseId)),
            repository.workoutSessions(state = WorkoutState.Kind.Completed),
        ) { exercises, sessions ->
            val exercise = checkNotNull(exercises.singleOrNull()) {
                "Exercise $exerciseId is not in the repository"
            }
            ExerciseHistoryUiState.Content(
                name = exercise.name,
                sessions = sessions
                    .exerciseSessionHistory(exerciseId, now())
                    .map { it.toSessionUi() },
            )
        }.stateInWhileInForeground(coroutineScope, ExerciseHistoryUiState.Loading)
}
