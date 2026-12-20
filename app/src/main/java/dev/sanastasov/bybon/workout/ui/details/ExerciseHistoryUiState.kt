package dev.sanastasov.bybon.workout.ui.details

sealed class ExerciseHistoryUiState {
    data object Loading : ExerciseHistoryUiState()
    data class Content(
        val name: String,
        val sessions: List<ExerciseDetailsSessionUi> = emptyList(),
    ) : ExerciseHistoryUiState()
}

internal const val EMPTY_EXERCISE_HISTORY_MESSAGE = "No working sets yet."
