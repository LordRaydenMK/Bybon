package dev.sanastasov.bybon.workout.ui.edit

import dev.sanastasov.bybon.ui.stateInWhileInForeground
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.WorkoutSessionId
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.WorkoutsRepository
import dev.sanastasov.bybon.workout.domain.addCompletedSet
import dev.sanastasov.bybon.workout.domain.adjustExercise
import dev.sanastasov.bybon.workout.domain.convertFirstWorkSetToWarmup
import dev.sanastasov.bybon.workout.domain.convertLastWarmupToWorkSet
import dev.sanastasov.bybon.workout.domain.removeCompletedSet
import dev.sanastasov.bybon.workout.domain.removeCompletedWarmupSet
import dev.sanastasov.bybon.workout.domain.resetExerciseToPrevious
import dev.sanastasov.bybon.workout.domain.resetSetToPrevious
import dev.sanastasov.bybon.workout.domain.switchLoadSign
import dev.sanastasov.bybon.workout.domain.updateLoggedWeightFromField
import dev.sanastasov.bybon.workout.domain.updateReps
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

class EditWorkoutViewModel(
    private val sessionId: WorkoutSessionId,
    private val exerciseId: String,
    private val repository: WorkoutsRepository,
    private val coroutineScope: CoroutineScope,
) {
    private val draft = MutableStateFlow<WorkoutSession?>(null)
    private val _effects = Channel<EditWorkoutEffect>(Channel.BUFFERED)
    val effects: Flow<EditWorkoutEffect> = _effects.receiveAsFlow()
    private val saveLock = Mutex()
    private var saved = false

    val uiState: StateFlow<WorkoutExercise?> = draft
        .map { session -> session?.exercises?.firstOrNull { it.id == exerciseId } }
        .stateInWhileInForeground(coroutineScope, null)

    init {
        coroutineScope.launch { load() }
    }

    fun onAction(action: EditWorkoutAction) {
        if (action is EditWorkoutAction.OnSave) {
            coroutineScope.launch { save() }
            return
        }
        draft.update { current ->
            if (current == null) {
                current
            } else {
                reduce(current, action)
            }
        }
    }

    private suspend fun load() {
        val session = repository.workoutSessions(state = WorkoutState.Kind.Completed)
            .first()
            .firstOrNull { it.id == sessionId }
        if (session == null || session.exercises.none { it.id == exerciseId }) {
            _effects.trySend(EditWorkoutEffect.NavigateBack)
            return
        }
        draft.compareAndSet(null, session)
    }

    private suspend fun save() {
        val shouldLeave = saveLock.withLock {
            persistDraft()
        }
        if (shouldLeave) {
            _effects.trySend(EditWorkoutEffect.NavigateBack)
        }
    }

    private suspend fun persistDraft(): Boolean {
        val current = draft.value
        return if (saved || current == null) {
            false
        } else {
            repository.replaceCompletedWorkout(current)
            saved = true
            true
        }
    }

    private fun reduce(session: WorkoutSession, action: EditWorkoutAction): WorkoutSession {
        val exercise = session.exercises.first { it.id == exerciseId }
        val updated = apply(session, exercise, action)
        check(updated.state is WorkoutState.Completed) {
            "Editing a completed workout must leave it completed"
        }
        return updated
    }

    private fun apply(
        session: WorkoutSession,
        exercise: WorkoutExercise,
        action: EditWorkoutAction,
    ): WorkoutSession = when (action) {
        EditWorkoutAction.OnSave -> session

        is EditWorkoutAction.OnWeightUpdated -> session.updateLoggedWeightFromField(
            exercise,
            action.index,
            action.newWeight,
            action.isWarmup,
        )

        is EditWorkoutAction.OnRepsUpdated -> updatedReps(session, exercise, action)

        EditWorkoutAction.OnAddSet -> session.addCompletedSet(exercise)

        EditWorkoutAction.OnRemoveLastSet -> session.removeCompletedSet(exercise)

        EditWorkoutAction.OnRemoveLastWarmupSet -> session.removeCompletedWarmupSet(exercise)

        EditWorkoutAction.OnConvertToWarmup -> session.convertFirstWorkSetToWarmup(exercise)

        EditWorkoutAction.OnConvertToWorkSet -> session.convertLastWarmupToWorkSet(exercise)

        EditWorkoutAction.OnIncrease -> session.adjustExercise(exercise, increase = true)

        EditWorkoutAction.OnDecrease -> session.adjustExercise(exercise, increase = false)

        is EditWorkoutAction.OnResetSet -> session.resetSetToPrevious(
            exercise,
            action.index,
            action.isWarmup,
        )

        EditWorkoutAction.OnResetAllSets -> session.resetExerciseToPrevious(exercise)

        EditWorkoutAction.OnSwitchLoadSign -> session.switchLoadSign(exercise)
    }

    private fun updatedReps(
        session: WorkoutSession,
        exercise: WorkoutExercise,
        action: EditWorkoutAction.OnRepsUpdated,
    ): WorkoutSession {
        val reps = action.newReps.toIntOrNull()?.takeIf { it > 0 } ?: return session
        return session.updateReps(exercise, action.index, reps, action.isWarmup)
    }
}
