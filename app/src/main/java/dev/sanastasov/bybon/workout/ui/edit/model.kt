package dev.sanastasov.bybon.workout.ui.edit

sealed class EditWorkoutAction {
    data object OnSave : EditWorkoutAction()

    data class OnWeightUpdated(
        val newWeight: String,
        val index: Int,
        val isWarmup: Boolean,
    ) : EditWorkoutAction()

    data class OnRepsUpdated(
        val newReps: String,
        val index: Int,
        val isWarmup: Boolean,
    ) : EditWorkoutAction()

    data object OnAddSet : EditWorkoutAction()
    data object OnRemoveLastSet : EditWorkoutAction()
    data object OnRemoveLastWarmupSet : EditWorkoutAction()
    data object OnConvertToWarmup : EditWorkoutAction()
    data object OnConvertToWorkSet : EditWorkoutAction()
    data object OnIncrease : EditWorkoutAction()
    data object OnDecrease : EditWorkoutAction()

    data class OnResetSet(
        val index: Int,
        val isWarmup: Boolean,
    ) : EditWorkoutAction()

    data object OnResetAllSets : EditWorkoutAction()
    data object OnSwitchLoadSign : EditWorkoutAction()
}

sealed class EditWorkoutEffect {
    data object NavigateBack : EditWorkoutEffect()
}
