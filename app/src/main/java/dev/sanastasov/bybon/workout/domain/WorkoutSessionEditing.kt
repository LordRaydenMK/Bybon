package dev.sanastasov.bybon.workout.domain

fun WorkoutSession.addSet(exercise: WorkoutExercise): WorkoutSession =
    updateExercise(exercise.id) { current ->
        val lastWorkSet = current.sets.lastOrNull()
        val template =
            lastWorkSet ?: current.warmupSets?.lastOrNull() ?: return@updateExercise current
        val newSetState = if (lastWorkSet?.setState is SetState.Completed ||
            (lastWorkSet == null && template.setState is SetState.Completed)
        ) {
            SetState.InProgress
        } else {
            SetState.NotStated
        }
        current.copy(
            sets = current.sets + template.copy(setState = newSetState, previous = null),
        )
    }

@Suppress("ReturnCount")
fun WorkoutSession.removeLastSet(exercise: WorkoutExercise): WorkoutSession {
    val hadInProgress = workoutSets.any { it.setState == SetState.InProgress }
    val updated = updateExercise(exercise.id) { current ->
        val lastWork = current.sets.last()
        val lastWarmup = current.warmupSets?.lastOrNull()
        when {
            current.sets.size > 1 && lastWork.setState !is SetState.Completed ->
                current.copy(sets = current.sets.dropLast(1))

            lastWork.setState is SetState.Completed &&
                lastWarmup != null &&
                lastWarmup.setState !is SetState.Completed ->
                current.copy(
                    warmupSets = current.warmupSets.orEmpty().dropLast(1).nullIfEmpty(),
                )

            else -> current
        }
    }
    return updated.restoreInProgressIfNeeded(hadInProgress)
}

fun WorkoutSession.removeLastWarmupSet(exercise: WorkoutExercise): WorkoutSession {
    val hadInProgress = workoutSets.any { it.setState == SetState.InProgress }
    val updated = updateExercise(exercise.id) { current ->
        val warmupSets = current.warmupSets ?: return@updateExercise current
        if (warmupSets.last().setState is SetState.Completed) return@updateExercise current
        current.copy(warmupSets = warmupSets.dropLast(1).nullIfEmpty())
    }
    return updated.restoreInProgressIfNeeded(hadInProgress)
}

private fun WorkoutSession.restoreInProgressIfNeeded(hadInProgress: Boolean): WorkoutSession {
    val next = firstNotStartedSet().takeIf {
        hadInProgress && workoutSets.none { set -> set.setState == SetState.InProgress }
    }
    return if (next == null) {
        this
    } else {
        val nextExercise = exercises.first { it.id == next.exerciseId }
        updateExerciseSet(nextExercise, next.index, next.isWarmup) {
            it.copy(setState = SetState.InProgress)
        }
    }
}

fun WorkoutSession.updateWeight(
    exercise: WorkoutExercise,
    setIndex: Int,
    weight: LoggedLoad?,
    isWarmup: Boolean = false,
): WorkoutSession {
    if (isWarmup) {
        return updateExerciseSet(exercise, setIndex, isWarmup = true) { set ->
            set.copy(weight = weight)
        }
    }
    return updateExercise(exercise.id) { current ->
        if (current.sets.getOrNull(setIndex) == null) return@updateExercise current
        current.copy(
            sets = current.sets.mapIndexed { index, set ->
                when {
                    index == setIndex -> set.copy(weight = weight)
                    weight != null && index > setIndex -> set.copy(weight = weight)
                    else -> set
                }
            },
        )
    }
}

fun WorkoutSession.switchLoadSign(exercise: WorkoutExercise): WorkoutSession =
    updateExercise(exercise.id) { current ->
        val negative = (current.sets.first().weight?.hundredths ?: 0) >= 0
        current.copy(
            warmupSets = current.warmupSets?.map {
                it.copy(
                    weight = it.weight?.withSign(negative),
                )
            },
            sets = current.sets.map { it.copy(weight = it.weight?.withSign(negative)) },
        )
    }

fun WorkoutSession.updateReps(
    exercise: WorkoutExercise,
    setIndex: Int,
    count: Int,
    isWarmup: Boolean = false,
): WorkoutSession = updateExerciseSet(exercise, setIndex, isWarmup) {
    it.copy(reps = count)
}

private fun List<ExerciseSet>.nullIfEmpty(): List<ExerciseSet>? = takeIf { it.isNotEmpty() }
