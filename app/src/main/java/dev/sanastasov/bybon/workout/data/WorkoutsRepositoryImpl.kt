@file:Suppress("TooManyFunctions")

package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.bodyweight.BodyWeight
import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import dev.sanastasov.bybon.bodyweight.data.WeightDao
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseQuery
import dev.sanastasov.bybon.workout.domain.ExerciseSort
import dev.sanastasov.bybon.workout.domain.ImportHistoryResult
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutPlan
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId
import dev.sanastasov.bybon.workout.domain.WorkoutPlansFilter
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.WorkoutSessionId
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.WorkoutsRepository
import dev.sanastasov.bybon.workout.domain.catalogExercises
import dev.sanastasov.bybon.workout.domain.duplicate
import dev.sanastasov.bybon.workout.domain.fullBodyA
import dev.sanastasov.bybon.workout.domain.fullBodyB
import dev.sanastasov.bybon.workout.domain.repdbCatalogCommit
import dev.sanastasov.bybon.workout.domain.resolveBodyWeight
import dev.sanastasov.bybon.workout.domain.sevenDayBodyWeightAverage
import dev.sanastasov.bybon.workout.domain.upperBodyA
import dev.sanastasov.bybon.workout.domain.withPreviousBodyWeights
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.*
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private val noActiveSession: Flow<WorkoutSession?> = flowOf(null)

private val builtInPlans = listOf(fullBodyA, fullBodyB, upperBodyA)
private val builtInPlanExerciseIds = builtInPlans
    .flatMap { plan -> plan.sets.map { planned -> planned.exercise.id } }
    .toSet()

class WorkoutsRepositoryImpl internal constructor(
    private val exerciseDao: ExerciseDao,
    private val workoutPlanDao: WorkoutPlanDao,
    private val workoutSessionDao: WorkoutSessionDao,
    private val weightDao: WeightDao,
    private val catalog: List<ExerciseDefinition> = catalogExercises,
    private val repdbCommit: String = repdbCatalogCommit,
    private val defaultDispatcher: CoroutineDispatcher = Dispatchers.Default,
) : WorkoutsRepository {

    private val seedLock = Mutex()

    @Volatile
    private var seededCommit: String? = null

    override fun exercises(
        exerciseIds: Set<String>?,
        sort: ExerciseSort,
        query: ExerciseQuery?,
    ): Flow<List<ExerciseDefinition>> = flow {
        ensureCatalog()
        val escapedQuery = query?.escapedQuery.orEmpty()
        val compactQuery = query?.compactQuery.orEmpty()
        val rows = when (sort) {
            ExerciseSort.Catalog -> if (exerciseIds == null) {
                exerciseDao.observeAll(escapedQuery, compactQuery)
            } else {
                exerciseDao.observeExercisesByIds(
                    exerciseIds.toList(),
                    escapedQuery,
                    compactQuery,
                )
            }

            ExerciseSort.TimesPerformed ->
                exerciseDao.observeAllByTimesPerformed(escapedQuery, compactQuery)
        }
        emitAll(
            rows.map { entities ->
                val selected = if (exerciseIds == null || sort == ExerciseSort.Catalog) {
                    entities
                } else {
                    entities.filter { it.id in exerciseIds }
                }
                selected.map { it.toDefinition() }
            },
        )
    }.flowOn(defaultDispatcher)

    override fun workoutPlans(
        filter: WorkoutPlansFilter,
        planId: WorkoutPlanId?,
    ): Flow<List<WorkoutPlan>> = flow {
        ensureCatalog()
        val id = planId?.id
        emitAll(
            combine(
                workoutPlanDao.observePlans(id),
                workoutPlanDao.observePlanExercises(id),
                exerciseDao.observeAll("", ""),
            ) { plans, lines, exercises ->
                val mapped = plans.toDomainPlans(lines, exercises)
                when (filter) {
                    WorkoutPlansFilter.UnarchivedPlans -> mapped.filter { !it.isArchived }
                    WorkoutPlansFilter.AllPlans -> mapped
                }
            },
        )
    }.flowOn(defaultDispatcher)

    override suspend fun archivePlan(planId: WorkoutPlanId, archived: Boolean) {
        withContext(defaultDispatcher) {
            seedLock.withLock {
                seedLocked()
                workoutPlanDao.setArchived(planId.id, archived)
            }
        }
    }

    override suspend fun reorderPlans(planIds: List<WorkoutPlanId>) {
        withContext(defaultDispatcher) {
            seedLock.withLock {
                seedLocked()
                val ids = planIds.map { it.id }
                require(ids.toSet() == workoutPlanDao.ids().toSet()) {
                    "Plan order must include every plan"
                }
                workoutPlanDao.setPositions(ids)
            }
        }
    }

    override suspend fun updatePlan(
        planId: WorkoutPlanId,
        transform: (WorkoutPlan) -> WorkoutPlan,
    ) {
        withContext(defaultDispatcher) {
            seedLock.withLock {
                seedLocked()
                val entity = requireNotNull(workoutPlanDao.planById(planId.id)) {
                    "Plan ${planId.id} does not exist"
                }
                val lines = workoutPlanDao.exercisesForPlan(planId.id)
                val exercises = exerciseDao.observeAll("", "").first()
                    .map { it.toDefinition() }
                    .associateBy { it.id }
                val current = entity.toDomain(lines, exercises)
                val updated = transform(current)
                workoutPlanDao.replacePlan(
                    updated.toEntity(position = entity.position),
                    updated.toExerciseEntities(),
                )
            }
        }
    }

    override suspend fun duplicatePlan(planId: WorkoutPlanId): WorkoutPlan =
        withContext(defaultDispatcher) {
            seedLock.withLock {
                seedLocked()
                val entity = requireNotNull(workoutPlanDao.planById(planId.id)) {
                    "Plan ${planId.id} does not exist"
                }
                val lines = workoutPlanDao.exercisesForPlan(planId.id)
                val exercises = exerciseDao.observeAll("", "").first()
                    .map { it.toDefinition() }
                    .associateBy { it.id }
                val current = entity.toDomain(lines, exercises)
                val newId = WorkoutPlanId(UUID.randomUUID().toString())
                require(newId.id !in workoutPlanDao.ids()) {
                    "Plan ${newId.id} already exists"
                }
                val copy = current.duplicate(newId)
                workoutPlanDao.insertPlanWithExercisesAt(
                    copy.toEntity(position = entity.position + 1),
                    copy.toExerciseEntities(),
                )
                copy
            }
        }

    override suspend fun updateWorkout(session: WorkoutSession) {
        withContext(defaultDispatcher) {
            seedLock.withLock {
                seedLocked()
                val existing = workoutSessionDao.openSessionForPlan(session.planId.id)
                if (existing != null) {
                    val current = existing.toDomainSession()
                    if (session.state is WorkoutState.NotStarted &&
                        current.state is WorkoutState.InProgress
                    ) {
                        return@withContext
                    }
                    workoutSessionDao.replaceSessionTree(existing.id, session.toWrite(existing.id))
                } else {
                    workoutSessionDao.insertSessionTree(session.toWrite(sessionId = 0))
                }
            }
        }
    }

    override suspend fun replaceCompletedWorkout(session: WorkoutSession) {
        require(session.state is WorkoutState.Completed) {
            "Only a completed workout can be replaced"
        }
        withContext(defaultDispatcher) {
            seedLock.withLock {
                seedLocked()
                val existing = workoutSessionDao.sessionByIdentity(
                    session.planId.id,
                    session.startedAt,
                )
                requireNotNull(existing) {
                    "Completed workout ${session.planId.id} at ${session.startedAt} does not exist"
                }
                requireNotNull(existing.durationSeconds) {
                    "Workout ${session.planId.id} at ${session.startedAt} is not completed"
                }
                workoutSessionDao.replaceSessionTree(existing.id, session.toWrite(existing.id))
            }
        }
    }

    override suspend fun deleteWorkout(sessionId: WorkoutSessionId) {
        withContext(defaultDispatcher) {
            seedLock.withLock {
                seedLocked()
                workoutSessionDao.deleteSession(sessionId.planId.id, sessionId.startedAt)
            }
        }
    }

    override fun workoutSessions(
        planId: WorkoutPlanId?,
        state: WorkoutState.Kind?,
    ): Flow<List<WorkoutSession>> = flow {
        ensureCatalog()
        emitAll(
            combine(
                workoutSessionDao.observeSessions(planId?.id, state?.name),
                workoutSessionDao.observeSessionExercises(),
                workoutSessionDao.observeSets(),
                exerciseDao.observeAll("", ""),
                bodyWeightEntries(),
            ) { sessions, lines, sets, exercises, weights ->
                sessions.toDomainSessions(lines, sets, exercises, weights)
            },
        )
    }.flowOn(defaultDispatcher)

    @OptIn(ExperimentalCoroutinesApi::class)
    override fun activeWorkoutSession(): Flow<WorkoutSession?> =
        workoutSessionDao.observeActiveSession()
            .onStart { ensureCatalog() }
            .distinctUntilChanged()
            .flatMapLatest { header ->
                if (header == null) noActiveSession else observeOpenSession(header)
            }
            .distinctUntilChanged()
            .flowOn(defaultDispatcher)

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun observeOpenSession(header: WorkoutSessionEntity): Flow<WorkoutSession?> =
        workoutSessionDao.observeExercises(header.id)
            .distinctUntilChanged()
            .flatMapLatest { lines ->
                if (lines.isEmpty()) {
                    noActiveSession
                } else {
                    val exerciseIds = lines.map { it.exerciseId }.distinct()
                    val entries = bodyWeightEntries().first()
                    val previous = previousBodyWeights(header.startedAt, exerciseIds, entries)
                    combine(
                        workoutSessionDao.observeSetsForExercises(lines.map { it.id }),
                        exerciseDao.observeExercisesByIds(exerciseIds, "", ""),
                    ) { sets, definitions ->
                        header.toActiveSession(lines, sets, definitions, entries, previous)
                    }
                }
            }

    private suspend fun previousBodyWeights(
        before: LocalDateTime,
        exerciseIds: List<String>,
        entries: List<BodyWeightEntry>,
    ): Map<String, Weight> {
        require(exerciseIds.isNotEmpty()) { "exerciseIds must not be empty" }
        return workoutSessionDao.completedExerciseBodyWeights(before, exerciseIds)
            .groupBy { it.exerciseId }
            .mapNotNull { (exerciseId, matches) ->
                val latest = matches.maxBy { it.startedAt }
                val weight = latest.bodyWeightHundredths?.toWeightOrNull()
                    ?: sevenDayBodyWeightAverage(entries, latest.startedAt.toLocalDate())
                weight?.let { exerciseId to it }
            }
            .toMap()
    }

    private fun WorkoutSessionEntity.toActiveSession(
        lines: List<WorkoutSessionExerciseEntity>,
        sets: List<WorkoutSetEntity>,
        definitions: List<ExerciseEntity>,
        entries: List<BodyWeightEntry>,
        previousBodyWeights: Map<String, Weight>,
    ): WorkoutSession? = toDomainOrNull(
        lines,
        sets.groupBy { it.sessionExerciseId },
        definitions.associate { it.id to it.toDefinition() },
    )?.resolveBodyWeight(entries)?.withPreviousBodyWeights(previousBodyWeights)

    override suspend fun importHistory(
        plans: List<WorkoutPlan>,
        sessions: List<WorkoutSession>,
        exercises: List<ExerciseDefinition>,
    ): ImportHistoryResult = withContext(defaultDispatcher) {
        seedLock.withLock {
            seedLocked()
            val addedExercises = exercises.withoutExistingIds(exerciseDao.ids().toSet()) { it.id }
            val addedPlans = plans.withoutExistingIds(workoutPlanDao.ids().toSet()) { it.id.id }
            val existingSessionIds = workoutSessionDao.sessionIdentities()
                .map { WorkoutSessionId(WorkoutPlanId(it.planId), it.startedAt) }
                .toSet()
            val addedSessions = sessions.withoutExistingIds(existingSessionIds) { it.id }
            workoutSessionDao.importAdded(
                exercises = addedExercises.map { it.toEntity(source = ExerciseSource.IMPORT) },
                plans = addedPlans.withAppendedPositions(),
                planExercises = addedPlans.flatMap { it.toExerciseEntities() },
                sessions = addedSessions.map { it.toWrite(sessionId = 0) },
            )
            ImportHistoryResult(
                plans = addedPlans,
                sessions = addedSessions,
                exercises = addedExercises,
                sessionsSkipped = sessions.size - addedSessions.size,
            )
        }
    }

    private suspend fun ensureCatalog() {
        if (seededCommit == repdbCommit) return
        seedLock.withLock { seedLocked() }
    }

    private suspend fun seedLocked() {
        if (seededCommit == repdbCommit) return
        val existingPlans = workoutPlanDao.ids().toSet()
        val newPlans = builtInPlans.filter { it.id.id !in existingPlans }
        if (exerciseDao.catalogCommit() != repdbCommit) {
            val protectedIds = exerciseDao.idsWhereSourceIsNot(ExerciseSource.SHIPPED).toSet()
            val shipped = catalog
                .map { it.toEntity(source = ExerciseSource.SHIPPED) }
                .filter { it.id !in protectedIds }
            val planExercises = shipped.filter { it.id in builtInPlanExerciseIds }
            val remainingCatalog = shipped.filter { it.id !in builtInPlanExerciseIds }
            if (planExercises.isNotEmpty()) {
                exerciseDao.upsertAll(planExercises)
            }
            if (newPlans.isNotEmpty()) {
                workoutPlanDao.insertPlansWithExercises(
                    newPlans.withAppendedPositions(),
                    newPlans.flatMap { it.toExerciseEntities() },
                )
            }
            if (remainingCatalog.isNotEmpty()) {
                exerciseDao.upsertAll(remainingCatalog)
            }
            exerciseDao.insertCatalog(RepdbCatalogEntity(commit = repdbCommit))
        } else if (newPlans.isNotEmpty()) {
            workoutPlanDao.insertPlansWithExercises(
                newPlans.withAppendedPositions(),
                newPlans.flatMap { it.toExerciseEntities() },
            )
        }
        seededCommit = repdbCommit
    }

    private suspend fun List<WorkoutPlan>.withAppendedPositions(): List<WorkoutPlanEntity> {
        val start = workoutPlanDao.maxPosition()?.plus(1) ?: 0
        return mapIndexed { index, plan -> plan.toEntity(position = start + index) }
    }

    private suspend fun WorkoutSessionEntity.toDomainSession(): WorkoutSession {
        val lines = workoutSessionDao.exercisesForSession(id)
        val sets = if (lines.isEmpty()) {
            emptyList()
        } else {
            workoutSessionDao.setsForExercises(lines.map { it.id })
        }
        val exercises = exerciseDao.observeAll("", "").first()
        val weights = bodyWeightEntries().first()
        return checkNotNull(
            listOf(this).toDomainSessions(lines, sets, exercises, weights).singleOrNull(),
        ) { "Session $id has no exercises" }
    }

    override suspend fun sevenDayBodyWeight(on: LocalDate): Weight? =
        withContext(defaultDispatcher) {
            sevenDayBodyWeightAverage(bodyWeightEntries().first(), on)
        }

    private fun bodyWeightEntries(): Flow<List<BodyWeightEntry>> =
        weightDao.weightEntries().map { entities ->
            entities.map { BodyWeightEntry(it.date, BodyWeight(it.weight)) }
        }
}
