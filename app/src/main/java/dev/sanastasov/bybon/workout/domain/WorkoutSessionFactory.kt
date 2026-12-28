package dev.sanastasov.bybon.workout.domain

import java.time.LocalDateTime
import kotlin.time.Duration

private val defaultWarmupReps = listOf(8, 4, 3)

fun WorkoutPlan.toWorkoutSession(
    previousSession: WorkoutSession? = null,
    startedAt: LocalDateTime = LocalDateTime.now(),
    previousHistory: List<WorkoutSession> = emptyList(),
    bodyWeight: Weight? = null,
): WorkoutSession {
    val history = previousHistory.ifEmpty { listOfNotNull(previousSession) }
    val session = WorkoutSession(
        id,
        name,
        description,
        sets.map { planedExercise ->
            val previousExercise = history.latestCompletedExercise(planedExercise.exercise.id)
            planedExercise.exercise.toSlottedWorkoutExercise(
                warmupCount = planedExercise.warmupSets,
                workSetCount = planedExercise.sets,
                repRange = planedExercise.repRange,
                restAfterWorkSet = previousExercise?.restAfterWorkSet
                    ?: planedExercise.restAfterWorkSet,
                notes = planedExercise.notes,
                previous = previousExercise,
            )
        },
        startedAt,
        bodyWeight = bodyWeight,
    )
    return session.startWorkout(now = startedAt).withBodyWeightOnSets()
}

internal fun ExerciseDefinition.toSlottedWorkoutExercise(
    warmupCount: Int,
    workSetCount: Int,
    repRange: IntRange,
    restAfterWorkSet: Duration,
    notes: List<String>,
    previous: WorkoutExercise?,
): WorkoutExercise = WorkoutExercise(
    exerciseDefinition = this,
    repRange = repRange,
    warmupSets = warmupSetsFromPlan(this, warmupCount, previous?.warmupSets),
    sets = (1..workSetCount).map { setNumber ->
        val previousSet = previousSetAtOrLast(previous?.sets, setNumber - 1)
        ExerciseSet(
            exerciseDefinition = this,
            weight = if (previousSet != null) {
                previousSet.weight
            } else {
                equipment?.defaultWorkWeight?.toLoggedLoad()
            },
            reps = previousSet?.reps ?: repRange.first,
            setState = SetState.NotStated,
        )
    },
    restAfterWorkSet = restAfterWorkSet,
    notes = notes,
).let { exercise ->
    if (previous != null) exercise.withPreviousFrom(previous) else exercise
}

private fun warmupSetsFromPlan(
    exercise: ExerciseDefinition,
    count: Int,
    previousWarmups: List<ExerciseSet>?,
): List<ExerciseSet>? {
    require(count >= 0) { "warmupSets must be >= 0" }
    if (count == 0) return null
    return List(count) { index ->
        val previousWarmup = previousSetAtOrLast(previousWarmups, index)
        ExerciseSet(
            exerciseDefinition = exercise,
            weight = if (previousWarmup != null) {
                previousWarmup.weight
            } else {
                exercise.equipment?.defaultWarmupWeight?.toLoggedLoad()
            },
            reps = previousWarmup?.reps
                ?: defaultWarmupReps.getOrElse(index) { defaultWarmupReps.last() },
            setState = SetState.NotStated,
        )
    }
}

private fun previousSetAtOrLast(previousSets: List<ExerciseSet>?, index: Int): ExerciseSet? =
    previousSets?.getOrNull(index) ?: previousSets?.lastOrNull()

fun WorkoutPlan.toOverviewSession(
    previousSession: WorkoutSession? = null,
    previousHistory: List<WorkoutSession> = emptyList(),
): WorkoutSession = toWorkoutSession(
    previousSession = previousSession,
    previousHistory = previousHistory,
).asOverviewDraft()

fun WorkoutSession.asOverviewDraft(): WorkoutSession = copy(
    duration = null,
    exercises = exercises.map { exercise ->
        exercise.copy(
            sets = exercise.sets.map { it.copy(setState = SetState.NotStated) },
            warmupSets = exercise.warmupSets?.map { it.copy(setState = SetState.NotStated) },
        )
    },
)

fun WorkoutSession.startWorkout(
    now: LocalDateTime = LocalDateTime.now(),
    snapshot: Weight? = bodyWeight,
): WorkoutSession {
    val first = takeUnless {
        it.workoutSets.any { set -> set.setState == SetState.InProgress }
    }?.firstNotStartedSet()
    val started = if (first == null) {
        this
    } else {
        val exercise = exercises.first { it.id == first.exerciseId }
        updateExerciseSet(exercise, first.index, first.isWarmup) {
            it.copy(setState = SetState.InProgress)
        }
    }
    val timed = if (state is WorkoutState.NotStarted) {
        started.copy(startedAt = now)
    } else {
        started
    }
    return timed.freezeBodyWeight(snapshot)
}
