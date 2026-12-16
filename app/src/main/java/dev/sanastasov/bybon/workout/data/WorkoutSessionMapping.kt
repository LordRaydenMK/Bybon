package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.LoadSign
import dev.sanastasov.bybon.workout.domain.PreviousSetPerformance
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.resolveBodyWeights
import dev.sanastasov.bybon.workout.domain.storedName
import java.util.Locale
import kotlin.time.Duration.Companion.seconds

data class WorkoutSessionWrite(
    val header: WorkoutSessionEntity,
    val exercises: List<WorkoutSessionExerciseWrite>,
)

data class WorkoutSessionExerciseWrite(
    val entity: WorkoutSessionExerciseEntity,
    val sets: List<WorkoutSetEntity>,
)

internal fun WorkoutSession.toWrite(sessionId: Long): WorkoutSessionWrite {
    val durationSeconds = when (val workoutState = state) {
        is WorkoutState.Completed -> workoutState.duration.inWholeSeconds.toInt()
        else -> null
    }
    val header = WorkoutSessionEntity(
        id = sessionId,
        planId = planId.id,
        planName = planName,
        note = note,
        startedAt = startedAt,
        durationSeconds = durationSeconds,
        bodyWeightHundredths = bodyWeight?.toHundredths(),
    )
    val exercises = exercises.mapIndexed { position, exercise ->
        val entity = WorkoutSessionExerciseEntity(
            sessionId = sessionId,
            exerciseId = exercise.exerciseDefinition.id,
            exerciseName = exercise.exerciseDefinition.name,
            position = position,
            repMin = exercise.repRange.first,
            repMax = exercise.repRange.last,
            restAfterWorkSetSeconds = exercise.restAfterWorkSet.inWholeSeconds.toInt(),
            notes = exercise.notes.toJsonArray(),
        )
        val warmupCount = exercise.warmupSets?.size ?: 0
        val sets = exercise.orderedSets.mapIndexed { setPosition, set ->
            require(set.reps > 0) { "reps must be > 0" }
            val previousWeight = set.previous?.weight?.toHundredths()
            val previousReps = set.previous?.reps
            require(previousReps != null || previousWeight == null) {
                "previous_weight requires previous_reps"
            }
            WorkoutSetEntity(
                sessionExerciseId = 0,
                position = setPosition,
                isWarmup = setPosition < warmupCount,
                weight = set.weight?.toHundredths(),
                reps = set.reps,
                setState = set.setState.storedName,
                previousWeight = previousWeight,
                previousReps = previousReps,
                completedAt = set.completedAt,
                loadSign = set.loadSign.toStoredSign(),
                previousLoadSign = (set.previous?.loadSign ?: set.loadSign).toStoredSign(),
            )
        }
        WorkoutSessionExerciseWrite(entity, sets)
    }
    return WorkoutSessionWrite(header, exercises)
}

internal fun List<WorkoutSessionEntity>.toDomainSessions(
    lines: List<WorkoutSessionExerciseEntity>,
    sets: List<WorkoutSetEntity>,
    exercises: List<ExerciseEntity>,
    bodyWeightEntries: List<BodyWeightEntry> = emptyList(),
): List<WorkoutSession> {
    val definitions = exercises.associate { it.id to it.toDefinition() }
    val linesBySession = lines.groupBy { it.sessionId }
    val setsByExercise = sets.groupBy { it.sessionExerciseId }
    return mapNotNull { session ->
        session.toDomainOrNull(
            linesBySession[session.id].orEmpty(),
            setsByExercise,
            definitions,
        )
    }.resolveBodyWeights(bodyWeightEntries)
}

internal fun WorkoutSessionEntity.toDomainOrNull(
    lines: List<WorkoutSessionExerciseEntity>,
    setsByExercise: Map<Long, List<WorkoutSetEntity>>,
    exercises: Map<String, ExerciseDefinition>,
): WorkoutSession? {
    val mapped = lines.sortedBy { it.position }.mapNotNull { line ->
        val definition = exercises[line.exerciseId] ?: return@mapNotNull null
        val setRows = setsByExercise[line.id].orEmpty()
        setRows.takeIf { it.isNotEmpty() }?.let { line.toWorkoutExercise(it, definition) }
    }
    return mapped.takeIf { it.isNotEmpty() && it.size == lines.size }?.let { exercisesMapped ->
        WorkoutSession(
            planId = WorkoutPlanId(planId),
            planName = planName,
            note = note,
            exercises = exercisesMapped,
            startedAt = startedAt,
            duration = durationSeconds?.seconds,
            bodyWeight = bodyWeightHundredths?.toWeightOrNull(),
        )
    }
}

internal fun WorkoutSessionExerciseEntity.toWorkoutExercise(
    setRows: List<WorkoutSetEntity>,
    definition: ExerciseDefinition,
): WorkoutExercise {
    require(repMin > 0 && repMax >= repMin) {
        "rep_min must be > 0 and rep_max must be >= rep_min"
    }
    val ordered = setRows.sortedBy { it.position }
    require(ordered.isNotEmpty()) { "Session exercise $id has no sets" }
    val warmupRows = ordered.filter { it.isWarmup }
    val workRows = ordered.filter { !it.isWarmup }
    require(workRows.isNotEmpty()) { "sets must contain at least one set" }
    return WorkoutExercise(
        exerciseDefinition = definition,
        repRange = repMin..repMax,
        warmupSets = warmupRows.takeIf { it.isNotEmpty() }?.map { it.toExerciseSet(definition) },
        sets = workRows.map { it.toExerciseSet(definition) },
        restAfterWorkSet = restAfterWorkSetSeconds.seconds,
        notes = notes.toStringList(),
    )
}

internal fun WorkoutSetEntity.toExerciseSet(definition: ExerciseDefinition): ExerciseSet {
    require(reps > 0) { "reps must be > 0" }
    require(previousReps != null || previousWeight == null) {
        "previous_weight and previous_reps must both be null, or previous_reps must be set"
    }
    return ExerciseSet(
        exerciseDefinition = definition,
        weight = weight?.toWeightOrNull(),
        reps = reps,
        setState = SetState.fromStored(setState, completedAt),
        previous = previousReps?.let { repsLogged ->
            PreviousSetPerformance(
                weight = previousWeight?.toWeightOrNull(),
                reps = repsLogged,
                loadSign = previousLoadSign.toLoadSign(),
            )
        },
        loadSign = loadSign.toLoadSign(),
    )
}

internal fun LoadSign.toStoredSign(): Int = when (this) {
    LoadSign.Added -> STORED_ADDED_SIGN
    LoadSign.Assistance -> STORED_ASSISTANCE_SIGN
}

internal fun Int.toLoadSign(): LoadSign = if (this < 0) LoadSign.Assistance else LoadSign.Added

private const val STORED_ADDED_SIGN = 1
private const val STORED_ASSISTANCE_SIGN = -1

internal fun Weight.toHundredths(): Int {
    val formatted = "%.2f".format(Locale.US, kilogramsValue)
    val dot = formatted.indexOf('.')
    val whole = formatted.substring(0, dot).toInt()
    val fraction = formatted.substring(dot + 1).padEnd(2, '0').take(2)
    return whole * 100 + fraction.toInt()
}

internal fun Int.toWeightOrNull(): Weight? = if (this > 0) Weight.kilograms(this / 100f) else null
