package dev.sanastasov.bybon.workout.domain

import java.time.LocalDate
import kotlinx.coroutines.flow.Flow

interface WorkoutPlanRepository {

    fun workoutPlans(
        filter: WorkoutPlansFilter = WorkoutPlansFilter.UnarchivedPlans,
        planId: WorkoutPlanId? = null,
    ): Flow<List<WorkoutPlan>>

    suspend fun archivePlan(planId: WorkoutPlanId, archived: Boolean)

    suspend fun reorderPlans(planIds: List<WorkoutPlanId>)

    suspend fun updatePlan(planId: WorkoutPlanId, transform: (WorkoutPlan) -> WorkoutPlan)

    suspend fun duplicatePlan(planId: WorkoutPlanId): WorkoutPlan
}

interface WorkoutSessionRepository {

    fun exercises(
        exerciseIds: Set<String>? = null,
        sort: ExerciseSort = ExerciseSort.Catalog,
        query: ExerciseQuery? = null,
    ): Flow<List<ExerciseDefinition>>

    suspend fun updateWorkout(session: WorkoutSession)

    suspend fun replaceCompletedWorkout(session: WorkoutSession)

    suspend fun deleteWorkout(sessionId: WorkoutSessionId)

    fun workoutSessions(
        planId: WorkoutPlanId? = null,
        state: WorkoutState.Kind? = null,
    ): Flow<List<WorkoutSession>>

    fun activeWorkoutSession(): Flow<WorkoutSession?>

    suspend fun sevenDayBodyWeight(on: LocalDate): Weight?

    suspend fun importHistory(
        plans: List<WorkoutPlan>,
        sessions: List<WorkoutSession>,
        exercises: List<ExerciseDefinition>,
    ): ImportHistoryResult
}

interface WorkoutsRepository :
    WorkoutPlanRepository,
    WorkoutSessionRepository

data class ImportHistoryResult(
    val plans: List<WorkoutPlan>,
    val sessions: List<WorkoutSession>,
    val exercises: List<ExerciseDefinition>,
    val sessionsSkipped: Int,
)
