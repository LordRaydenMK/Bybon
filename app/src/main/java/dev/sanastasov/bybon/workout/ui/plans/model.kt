package dev.sanastasov.bybon.workout.ui.plans

import dev.sanastasov.bybon.domain.toShortDisplayDate
import dev.sanastasov.bybon.workout.domain.ExerciseState
import dev.sanastasov.bybon.workout.domain.PlanedExercise
import dev.sanastasov.bybon.workout.domain.WorkoutPlan
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.formatRestClock
import dev.sanastasov.bybon.workout.domain.label
import dev.sanastasov.bybon.workout.ui.ExerciseOverflow
import kotlin.time.Duration

data class WorkoutPlansUiState(
    val plans: List<WorkoutPlanUi> = emptyList(),
    val showArchived: Boolean = false,
) {
    val unarchivedPlans: List<WorkoutPlanUi>
        get() = plans.filter { !it.plan.isArchived }

    val archivedPlans: List<WorkoutPlanUi> get() = plans.filter { it.plan.isArchived }

    val hasArchivedPlans: Boolean get() = archivedPlans.isNotEmpty()

    val showMyPlansHeading: Boolean get() = showArchived

    val showArchivedPlansHeading: Boolean get() = showArchived && archivedPlans.isNotEmpty()

    val showArchivedPlansButton: Boolean get() = !showArchived && hasArchivedPlans

    val hideArchivedPlansButton: Boolean get() = showArchived
}

sealed class WorkoutPlanUi {
    abstract val plan: WorkoutPlan
    abstract val lastExecutedLabel: String?

    val isActive: Boolean get() = this is Active
    val isDraft: Boolean get() = this is Draft

    val startActionLabel: String
        get() = when (this) {
            is Active -> "Open Workout"
            is Draft -> "Continue Draft"
            is Idle -> "Start Workout"
        }

    data class Idle(
        override val plan: WorkoutPlan,
        override val lastExecutedLabel: String? = null,
    ) : WorkoutPlanUi()

    data class Draft(
        override val plan: WorkoutPlan,
        override val lastExecutedLabel: String? = null,
    ) : WorkoutPlanUi()

    data class Active(
        override val plan: WorkoutPlan,
        override val lastExecutedLabel: String? = null,
        val activeExerciseId: String? = null,
    ) : WorkoutPlanUi()
}

fun WorkoutPlan.toUi(sessions: List<WorkoutSession>): WorkoutPlanUi {
    val forPlan = sessions.filter { it.planId == id }
    val lastCompleted = forPlan
        .filter { it.state is WorkoutState.Completed }
        .maxByOrNull { it.startedAt }
    val lastExecutedLabel = lastCompleted?.startedAt?.toLocalDate()?.toShortDisplayDate()
    val resumable = forPlan.firstOrNull { it.isResumable }
    val draft = forPlan.firstOrNull { it.isDraft }
    return when {
        isArchived -> WorkoutPlanUi.Idle(this, lastExecutedLabel)

        resumable != null -> WorkoutPlanUi.Active(
            plan = this,
            lastExecutedLabel = lastExecutedLabel,
            activeExerciseId = resumable.currentPlanExerciseId(this),
        )

        draft != null -> WorkoutPlanUi.Draft(this, lastExecutedLabel)

        else -> WorkoutPlanUi.Idle(this, lastExecutedLabel)
    }
}

internal fun WorkoutSession.currentPlanExerciseId(plan: WorkoutPlan): String? {
    val currentId = exercises.firstOrNull { it.state != ExerciseState.Completed }?.id
        ?: return null
    return currentId.takeIf { id -> plan.sets.any { it.exercise.id == id } }
}

sealed class WorkoutPlansAction {
    data class OnStartPlan(
        val plan: WorkoutPlan,
    ) : WorkoutPlansAction()

    data class OnEditPlan(
        val plan: WorkoutPlan,
    ) : WorkoutPlansAction()

    data class OnDuplicatePlan(
        val plan: WorkoutPlan,
    ) : WorkoutPlansAction()

    data class OnArchivePlan(
        val plan: WorkoutPlan,
    ) : WorkoutPlansAction()

    data class OnUnarchivePlan(
        val plan: WorkoutPlan,
    ) : WorkoutPlansAction()

    data object OnShowArchivedPlans : WorkoutPlansAction()

    data object OnHideArchivedPlans : WorkoutPlansAction()

    data class OnDiscardDraft(
        val plan: WorkoutPlan,
    ) : WorkoutPlansAction()

    data class OnMovePlanUp(
        val plan: WorkoutPlan,
    ) : WorkoutPlansAction()

    data class OnMovePlanDown(
        val plan: WorkoutPlan,
    ) : WorkoutPlansAction()
}

sealed class WorkoutPlanEffect {
    data class OpenOverview(
        val plan: WorkoutPlan,
    ) : WorkoutPlanEffect()
    data class OpenSession(
        val plan: WorkoutPlan,
    ) : WorkoutPlanEffect()
    data class OpenEditPlan(
        val plan: WorkoutPlan,
    ) : WorkoutPlanEffect()
}

data class EditPlanUiState(
    val plan: WorkoutPlan,
    val loadedPlan: WorkoutPlan,
    val confirmDiscard: Boolean = false,
) {
    val canSave: Boolean
        get() = plan != loadedPlan

    val backHandlerEnabled: Boolean
        get() = canSave && !confirmDiscard
}

sealed class EditPlanAction {
    data object OnBack : EditPlanAction()
    data object OnSave : EditPlanAction()
    data object OnDiscardConfirmed : EditPlanAction()
    data object OnDiscardDismissed : EditPlanAction()
    data object OnArchivePlan : EditPlanAction()
    data class OnRenamePlan(
        val name: String,
    ) : EditPlanAction()
    data class OnUpdateNote(
        val note: String,
    ) : EditPlanAction()
    data object OnAddExercise : EditPlanAction()
    data class OnExercisePicked(
        val exerciseId: String,
    ) : EditPlanAction()
    data class OnAddSet(
        val exerciseId: String,
    ) : EditPlanAction()
    data class OnRemoveLastSet(
        val exerciseId: String,
    ) : EditPlanAction()
    data class OnAddWarmupSet(
        val exerciseId: String,
    ) : EditPlanAction()
    data class OnRemoveLastWarmupSet(
        val exerciseId: String,
    ) : EditPlanAction()
    data class OnRemoveExercise(
        val exerciseId: String,
    ) : EditPlanAction()
    data class OnMoveExerciseUp(
        val exerciseId: String,
    ) : EditPlanAction()
    data class OnMoveExerciseDown(
        val exerciseId: String,
    ) : EditPlanAction()
}

sealed class EditPlanEffect {
    data object NavigateBack : EditPlanEffect()
    data class OpenExerciseLibrary(
        val existingExerciseIds: List<String>,
    ) : EditPlanEffect()
}

data class PlannedSetUi(
    val isWarmup: Boolean,
    val workSetNumber: Int?,
    val repsLabel: String,
    val rest: Duration?,
)

fun PlanedExercise.subtitle(): String = listOfNotNull(
    exercise.bodyPart?.label,
    exercise.equipment?.label,
).joinToString(" · ")

fun PlanedExercise.toPlannedSets(): List<PlannedSetUi> {
    val warmup = List(warmupSets) {
        PlannedSetUi(
            isWarmup = true,
            workSetNumber = null,
            repsLabel = "—",
            rest = null,
        )
    }
    val work = (1..sets).map { number ->
        PlannedSetUi(
            isWarmup = false,
            workSetNumber = number,
            repsLabel = "${repRange.first}–${repRange.last}",
            rest = restAfterWorkSet,
        )
    }
    return warmup + work
}

fun WorkoutPlan.exerciseOverflow(
    index: Int,
    onAction: (EditPlanAction) -> Unit,
): ExerciseOverflow? {
    if (sets.size <= 1) return null
    val exerciseId = sets[index].exercise.id
    return ExerciseOverflow(
        canMoveUp = index > 0,
        canMoveDown = index < sets.lastIndex,
        onMoveUp = { onAction(EditPlanAction.OnMoveExerciseUp(exerciseId)) },
        onMoveDown = { onAction(EditPlanAction.OnMoveExerciseDown(exerciseId)) },
    )
}

fun PlannedSetUi.contentDescription(exerciseName: String): String = if (isWarmup) {
    "$exerciseName warmup set"
} else {
    val restLabel = rest?.let { ", rest ${it.formatRestClock()}" }.orEmpty()
    "$exerciseName set $workSetNumber, $repsLabel reps$restLabel"
}
