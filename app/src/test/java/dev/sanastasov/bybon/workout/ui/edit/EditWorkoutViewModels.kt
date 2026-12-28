package dev.sanastasov.bybon.workout.ui.edit

import dev.sanastasov.bybon.workout.domain.WorkoutSessionId
import dev.sanastasov.bybon.workout.domain.WorkoutsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.test.TestScope

internal fun TestScope.editWorkoutViewModel(
    sessionId: WorkoutSessionId,
    exerciseId: String,
    repository: WorkoutsRepository,
    coroutineScope: CoroutineScope = backgroundScope,
) = EditWorkoutViewModel(
    sessionId,
    exerciseId,
    repository,
    coroutineScope,
)
