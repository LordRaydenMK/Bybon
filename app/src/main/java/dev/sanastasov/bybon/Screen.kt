package dev.sanastasov.bybon

import androidx.navigation3.runtime.NavKey
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId
import dev.sanastasov.bybon.workout.domain.WorkoutSessionId
import dev.sanastasov.bybon.workout.ui.session.StartMode
import kotlinx.serialization.Serializable

@Serializable
sealed interface Screen : NavKey {

    @Serializable
    data object MainScreen : Screen

    @Serializable
    data class WorkoutOverview(
        val planId: WorkoutPlanId,
    ) : Screen

    @Serializable
    data class EditPlan(
        val planId: WorkoutPlanId,
    ) : Screen

    @Serializable
    data class ExerciseLibrary(
        val existingExerciseIds: List<String> = emptyList(),
        val picker: Boolean = true,
        val replaceExerciseId: String? = null,
    ) : Screen

    @Serializable
    data class ExerciseDetails(
        val exerciseId: String,
    ) : Screen

    @Serializable
    data class ExerciseHistory(
        val exerciseId: String,
    ) : Screen

    @Serializable
    data class WorkoutSession(
        val planId: WorkoutPlanId,
        val start: StartMode,
    ) : Screen

    @Serializable
    data object WeightEntryScreen : Screen

    @Serializable
    data object OneRmCalculator : Screen

    @Serializable
    data object Account : Screen

    @Serializable
    data class WorkoutSummary(
        val sessionId: WorkoutSessionId,
    ) : Screen

    @Serializable
    data class EditWorkoutExercise(
        val sessionId: WorkoutSessionId,
        val exerciseId: String,
    ) : Screen
}
