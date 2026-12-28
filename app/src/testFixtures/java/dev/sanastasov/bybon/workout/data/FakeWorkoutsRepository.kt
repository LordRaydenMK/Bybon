package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseQuery
import dev.sanastasov.bybon.workout.domain.ExerciseSort
import dev.sanastasov.bybon.workout.domain.matchesExerciseQuery
import dev.sanastasov.bybon.workout.domain.ExerciseState
import dev.sanastasov.bybon.workout.domain.ImportHistoryResult
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutPlan
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId
import dev.sanastasov.bybon.workout.domain.WorkoutPlansFilter
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.WorkoutSessionId
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.WorkoutsRepository
import dev.sanastasov.bybon.workout.domain.duplicate
import dev.sanastasov.bybon.workout.domain.sevenDayBodyWeightAverage
import java.time.LocalDate
import java.util.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

class FakeWorkoutsRepository(
    initialPlans: List<WorkoutPlan> = emptyList(),
    initialSessions: List<WorkoutSession> = emptyList(),
    initialExercises: List<ExerciseDefinition> = emptyList(),
    initialBodyWeights: List<BodyWeightEntry> = emptyList(),
) : WorkoutsRepository {

    private val exercises = MutableStateFlow(initialExercises)
    private val plans = MutableStateFlow(initialPlans)
    private val sessions = MutableStateFlow(initialSessions)
    private val bodyWeights = MutableStateFlow(initialBodyWeights)

    override fun exercises(
        exerciseIds: Set<String>?,
        sort: ExerciseSort,
        query: ExerciseQuery?,
    ): Flow<List<ExerciseDefinition>> {
        val listed = exercises.map { list ->
            val selected = if (exerciseIds == null) list else list.filter { it.id in exerciseIds }
            if (query == null) selected else selected.filter { it.matchesExerciseQuery(query) }
        }
        return when (sort) {
            ExerciseSort.Catalog -> listed
            ExerciseSort.TimesPerformed -> combine(listed, sessions) { list, sessionList ->
                val timesPerformed = sessionList.timesPerformedByExercise()
                list.sortedWith(compareByDescending { timesPerformed[it.id] ?: 0 })
            }
        }
    }

    override fun workoutPlans(
        filter: WorkoutPlansFilter,
        planId: WorkoutPlanId?,
    ): Flow<List<WorkoutPlan>> =
        plans.map { allPlans ->
            val visible = when (filter) {
                WorkoutPlansFilter.UnarchivedPlans -> allPlans.filter { !it.isArchived }
                WorkoutPlansFilter.AllPlans -> allPlans
            }
            if (planId == null) visible else visible.filter { it.id == planId }
        }

    override suspend fun reorderPlans(planIds: List<WorkoutPlanId>) {
        plans.update { list ->
            val byId = list.associateBy { it.id }
            require(planIds.toSet() == byId.keys) { "Plan order must include every plan" }
            planIds.map { byId.getValue(it) }
        }
    }

    override suspend fun archivePlan(planId: WorkoutPlanId, archived: Boolean) {
        plans.update { list ->
            list.map { plan ->
                if (plan.id == planId) plan.copy(isArchived = archived) else plan
            }
        }
    }

    override suspend fun updatePlan(
        planId: WorkoutPlanId,
        transform: (WorkoutPlan) -> WorkoutPlan,
    ) {
        plans.update { list ->
            list.map { plan ->
                if (plan.id == planId) transform(plan) else plan
            }
        }
    }

    override suspend fun duplicatePlan(planId: WorkoutPlanId): WorkoutPlan {
        val newId = WorkoutPlanId(UUID.randomUUID().toString())
        var created: WorkoutPlan? = null
        plans.update { list ->
            val index = list.indexOfFirst { it.id == planId }
            require(index >= 0) { "Plan ${planId.id} does not exist" }
            require(list.none { it.id == newId }) { "Plan ${newId.id} already exists" }
            val copy = list[index].duplicate(newId)
            created = copy
            list.toMutableList().apply { add(index + 1, copy) }
        }
        return checkNotNull(created) { "Plan ${planId.id} does not exist" }
    }

    override suspend fun updateWorkout(session: WorkoutSession) {
        sessions.update { list ->
            val index = list.indexOfFirst {
                it.planId == session.planId && it.state !is WorkoutState.Completed
            }
            if (index >= 0) {
                val existing = list[index]
                if (session.state is WorkoutState.NotStarted &&
                    existing.state is WorkoutState.InProgress
                ) {
                    list
                } else {
                    list.toMutableList().apply { set(index, session) }
                }
            } else {
                list + session
            }
        }
    }

    override suspend fun replaceCompletedWorkout(session: WorkoutSession) {
        require(session.state is WorkoutState.Completed) {
            "Only a completed workout can be replaced"
        }
        sessions.update { list ->
            val index = list.indexOfFirst { it.id == session.id }
            require(index >= 0) {
                "Completed workout ${session.planId.id} at ${session.startedAt} does not exist"
            }
            require(list[index].state is WorkoutState.Completed) {
                "Workout ${session.planId.id} at ${session.startedAt} is not completed"
            }
            list.toMutableList().apply { set(index, session) }
        }
    }

    override suspend fun deleteWorkout(sessionId: WorkoutSessionId) {
        sessions.update { list -> list.filterNot { it.id == sessionId } }
    }

    override fun workoutSessions(
        planId: WorkoutPlanId?,
        state: WorkoutState.Kind?,
    ): Flow<List<WorkoutSession>> =
        when {
            planId == null && state == null -> sessions
            else -> sessions.map { list ->
                list.filter { session ->
                    (planId == null || session.planId == planId) &&
                        (state == null || session.matches(state))
                }
            }
        }

    override fun activeWorkoutSession(): Flow<WorkoutSession?> = sessions.map { list ->
        list.filter { it.state == WorkoutState.InProgress }.maxByOrNull { it.startedAt }
    }

    override suspend fun sevenDayBodyWeight(on: LocalDate): Weight? =
        sevenDayBodyWeightAverage(bodyWeights.value, on)

    override suspend fun importHistory(
        plans: List<WorkoutPlan>,
        sessions: List<WorkoutSession>,
        exercises: List<ExerciseDefinition>,
    ): ImportHistoryResult {
        val addedExercises = this.exercises.appendWithoutExisting(exercises) { it.id }
        val addedPlans = this.plans.appendWithoutExisting(plans) { it.id }
        val addedSessions = this.sessions.appendWithoutExisting(sessions) { it.id }
        return ImportHistoryResult(
            plans = addedPlans,
            sessions = addedSessions,
            exercises = addedExercises,
            sessionsSkipped = sessions.size - addedSessions.size,
        )
    }

    private fun <T, I> MutableStateFlow<List<T>>.appendWithoutExisting(
        incoming: List<T>,
        id: (T) -> I,
    ): List<T> {
        var added = emptyList<T>()
        update { current ->
            added = incoming.withoutExisting(current, id)
            current + added
        }
        return added
    }

    fun emitSessions(value: List<WorkoutSession>) {
        sessions.value = value
    }

    private fun List<WorkoutSession>.timesPerformedByExercise(): Map<String, Int> =
        flatMap { session ->
            session.exercises
                .filter { it.state == ExerciseState.Completed }
                .map { it.id }
                .distinct()
        }.groupingBy { it }.eachCount()
}
