package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.storedName
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

class FakeWorkoutSessionDao(
    private val exerciseDao: ExerciseDao = FakeExerciseDao(),
    private val workoutPlanDao: WorkoutPlanDao = FakeWorkoutPlanDao(),
) : WorkoutSessionDao {

    private val sessions = MutableStateFlow<List<WorkoutSessionEntity>>(emptyList())
    private val exercises = MutableStateFlow<List<WorkoutSessionExerciseEntity>>(emptyList())
    private val sets = MutableStateFlow<List<WorkoutSetEntity>>(emptyList())
    private var nextSessionId = 1L
    private var nextExerciseId = 1L
    private var nextSetId = 1L

    override fun observeSessions(
        planId: String?,
        state: String?,
    ): Flow<List<WorkoutSessionEntity>> = combine(
        sessions,
        exercises,
        sets,
    ) { sessionRows, lines, setRows ->
        sessionRows.filter { session ->
            (planId == null || session.planId == planId) &&
                session.matchesState(state, lines, setRows)
        }
    }

    override fun observeSessionExercises(): Flow<List<WorkoutSessionExerciseEntity>> = exercises

    override fun observeSets(): Flow<List<WorkoutSetEntity>> = sets

    fun timesPerformedCounts(): Flow<Map<String, Int>> = combine(
        exercises,
        sets,
    ) { lines, setRows ->
        lines.mapNotNull { line ->
            val lineSets = setRows.filter { it.sessionExerciseId == line.id }
            val finished = lineSets.isNotEmpty() && lineSets.all { set ->
                set.setState == SetState.Completed().storedName
            }
            if (finished) line.exerciseId else null
        }.groupingBy { it }.eachCount()
    }

    override fun observeActiveSession(): Flow<WorkoutSessionEntity?> = combine(
        sessions,
        exercises,
        sets,
    ) { sessionRows, lines, setRows ->
        sessionRows.filter { it.isInProgress(lines, setRows) }.maxByOrNull { it.startedAt }
    }

    override fun observeExercises(sessionId: Long): Flow<List<WorkoutSessionExerciseEntity>> =
        exercises.map { list ->
            list.filter { it.sessionId == sessionId }.sortedBy { it.position }
        }

    override fun observeSetsForExercises(
        sessionExerciseIds: List<Long>,
    ): Flow<List<WorkoutSetEntity>> = sets.map { list ->
        val ids = sessionExerciseIds.toSet()
        list.filter { it.sessionExerciseId in ids }.sortedBy { it.position }
    }

    override suspend fun completedExerciseBodyWeights(
        before: LocalDateTime,
        exerciseIds: List<String>,
    ): List<CompletedExerciseBodyWeight> {
        val ids = exerciseIds.toSet()
        return exercises.value.mapNotNull { line ->
            val session = sessions.value.firstOrNull { it.id == line.sessionId }
            if (session == null || line.exerciseId !in ids) {
                null
            } else if (session.durationSeconds == null || !session.startedAt.isBefore(before)) {
                null
            } else {
                CompletedExerciseBodyWeight(
                    exerciseId = line.exerciseId,
                    startedAt = session.startedAt,
                    bodyWeightHundredths = session.bodyWeightHundredths,
                )
            }
        }
    }

    override suspend fun sessionIdentities(): List<WorkoutSessionIdentity> =
        sessions.value.map { WorkoutSessionIdentity(it.planId, it.startedAt) }

    override suspend fun openSessionForPlan(planId: String): WorkoutSessionEntity? =
        sessions.value.firstOrNull { it.planId == planId && it.durationSeconds == null }

    override suspend fun sessionByIdentity(
        planId: String,
        startedAt: LocalDateTime,
    ): WorkoutSessionEntity? = sessions.value.firstOrNull { session ->
        session.planId == planId && session.startedAt == startedAt
    }

    override suspend fun exercisesForSession(sessionId: Long): List<WorkoutSessionExerciseEntity> =
        exercises.value.filter { it.sessionId == sessionId }.sortedBy { it.position }

    override suspend fun setsForExercises(sessionExerciseIds: List<Long>): List<WorkoutSetEntity> =
        sets.value.filter { it.sessionExerciseId in sessionExerciseIds }.sortedBy { it.position }

    override suspend fun insertSession(session: WorkoutSessionEntity): Long {
        val id = if (session.id != 0L) session.id else nextSessionId++
        sessions.value = sessions.value + session.copy(id = id)
        return id
    }

    override suspend fun insertSessionExercise(exercise: WorkoutSessionExerciseEntity): Long {
        val id = if (exercise.id != 0L) exercise.id else nextExerciseId++
        exercises.value = exercises.value + exercise.copy(id = id)
        return id
    }

    override suspend fun insertSets(sets: List<WorkoutSetEntity>) {
        if (sets.isEmpty()) return
        this.sets.value = this.sets.value + sets.map { entity ->
            if (entity.id != 0L) entity else entity.copy(id = nextSetId++)
        }
    }

    override suspend fun updateSessionHeader(
        id: Long,
        planName: String,
        note: String?,
        startedAt: LocalDateTime,
        durationSeconds: Int?,
        bodyWeightHundredths: Int?,
    ) {
        val current = sessions.value
        val index = current.indexOfFirst { it.id == id }
        if (index < 0) return
        sessions.value = current.toMutableList().apply {
            set(
                index,
                current[index].copy(
                    planName = planName,
                    note = note,
                    startedAt = startedAt,
                    durationSeconds = durationSeconds,
                    bodyWeightHundredths = bodyWeightHundredths,
                ),
            )
        }
    }

    private fun WorkoutSessionEntity.matchesState(
        state: String?,
        lines: List<WorkoutSessionExerciseEntity>,
        setRows: List<WorkoutSetEntity>,
    ): Boolean = state == null || storedKind(lines, setRows) == state

    private fun WorkoutSessionEntity.storedKind(
        lines: List<WorkoutSessionExerciseEntity>,
        setRows: List<WorkoutSetEntity>,
    ): String {
        val lineIds = lines.filter { it.sessionId == id }.map { it.id }.toSet()
        val sessionSets = setRows.filter { it.sessionExerciseId in lineIds }
        val anyStarted = sessionSets.any { it.setState != SetState.NotStated.storedName }
        val anyOpen = sessionSets.any { it.setState != SetState.Completed().storedName }
        return when {
            !anyStarted -> WorkoutState.Kind.Draft.name
            sessionSets.isNotEmpty() && !anyOpen -> WorkoutState.Kind.Completed.name
            else -> WorkoutState.Kind.InProgress.name
        }
    }

    private fun WorkoutSessionEntity.isInProgress(
        lines: List<WorkoutSessionExerciseEntity>,
        setRows: List<WorkoutSetEntity>,
    ): Boolean {
        if (durationSeconds != null) return false
        val lineIds = lines.filter { it.sessionId == id }.map { it.id }.toSet()
        val sessionSets = setRows.filter { it.sessionExerciseId in lineIds }
        return sessionSets.any { it.setState != SetState.NotStated.storedName } &&
            sessionSets.any { it.setState != SetState.Completed().storedName }
    }

    override suspend fun deleteExercisesForSession(sessionId: Long) {
        val removed = exercises.value.filter { it.sessionId == sessionId }.map { it.id }.toSet()
        exercises.value = exercises.value.filterNot { it.sessionId == sessionId }
        sets.value = sets.value.filterNot { it.sessionExerciseId in removed }
    }

    override suspend fun deleteSession(planId: String, startedAt: LocalDateTime) {
        val removed = sessions.value.filter { session ->
            session.planId == planId && session.startedAt == startedAt
        }
        sessions.value = sessions.value.filterNot { session ->
            session.planId == planId && session.startedAt == startedAt
        }
        removed.forEach { deleteExercisesForSession(it.id) }
    }

    override suspend fun insertImportedExercises(exercises: List<ExerciseEntity>) {
        if (exercises.isEmpty()) return
        exerciseDao.upsertAll(exercises)
    }

    override suspend fun insertImportedPlans(plans: List<WorkoutPlanEntity>) {
        workoutPlanDao.insertPlans(plans)
    }

    override suspend fun insertImportedPlanExercises(exercises: List<WorkoutPlanExerciseEntity>) {
        workoutPlanDao.insertPlanExercises(exercises)
    }
}
