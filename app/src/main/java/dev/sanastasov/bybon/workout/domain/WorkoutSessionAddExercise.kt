package dev.sanastasov.bybon.workout.domain

fun WorkoutSession.addExercise(
    exercise: ExerciseDefinition,
    previous: WorkoutExercise? = null,
): WorkoutSession {
    check(exercises.none { it.id == exercise.id }) {
        "Exercise ${exercise.id} is already in the session"
    }
    return copy(exercises = exercises + exercise.toAddedWorkoutExercise(previous))
}

@Suppress("ReturnCount")
fun WorkoutSession.removeExercise(exerciseId: String): WorkoutSession {
    val exercise = exercises.firstOrNull { it.id == exerciseId }
        ?: error("Exercise $exerciseId is not in the session")
    check(exercises.size > 1) {
        "Cannot remove last exercise from the session"
    }
    check(exercise.state != ExerciseState.Completed) {
        "Cannot remove completed exercise $exerciseId"
    }
    val hadInProgress = workoutSets.any { it.setState == SetState.InProgress }
    val updated = copy(exercises = exercises.filter { it.id != exerciseId })
    if (!hadInProgress || updated.workoutSets.any { it.setState == SetState.InProgress }) {
        return updated.withDurationIfCompleted()
    }
    val next = updated.firstNotStartedSet() ?: return updated.withDurationIfCompleted()
    val nextExercise = updated.exercises.first { it.id == next.exerciseId }
    return updated.updateExerciseSet(nextExercise, next.index, next.isWarmup) {
        it.copy(setState = SetState.InProgress)
    }
}

fun WorkoutSession.canRemoveExercise(exercise: WorkoutExercise): Boolean = exercises.size > 1 &&
    exercise.state != ExerciseState.Completed &&
    exercises.any { it.id == exercise.id }

fun WorkoutSession.replaceExercise(
    exerciseId: String,
    replacement: ExerciseDefinition,
    previous: WorkoutExercise? = null,
): WorkoutSession {
    val current = exercises.firstOrNull { it.id == exerciseId }
        ?: error("Exercise $exerciseId is not in the session")
    check(current.state != ExerciseState.Completed) {
        "Cannot replace completed exercise $exerciseId"
    }
    check(exercises.none { it.id == replacement.id }) {
        "Exercise ${replacement.id} is already in the session"
    }
    val index = exercises.indexOfFirst { it.id == exerciseId }
    val rebuilt = replacement.toSlottedWorkoutExercise(
        warmupCount = current.warmupSets?.size ?: 0,
        workSetCount = current.sets.size,
        repRange = current.repRange,
        restAfterWorkSet = current.restAfterWorkSet,
        notes = current.notes,
        previous = previous,
    ).withSlotBodyWeight(current.orderedSets.firstOrNull()?.bodyWeight)
    val replaced = copy(
        exercises = exercises.toMutableList().apply { set(index, rebuilt) },
    )
    return if (current.state == ExerciseState.InProgress) {
        replaced.withInProgressOn(replacement.id)
    } else {
        replaced
    }
}

fun WorkoutSession.canReplaceExercise(exercise: WorkoutExercise): Boolean =
    exercise.state != ExerciseState.Completed &&
        exercises.any { it.id == exercise.id }

private fun WorkoutExercise.withSlotBodyWeight(bodyWeight: Weight?): WorkoutExercise =
    if (bodyWeight == null) {
        this
    } else {
        copy(
            warmupSets = warmupSets?.map { it.copy(bodyWeight = bodyWeight) },
            sets = sets.map { it.copy(bodyWeight = bodyWeight) },
        )
    }

private fun WorkoutSession.withInProgressOn(exerciseId: String): WorkoutSession {
    val cleared = copy(
        exercises = exercises.map { exercise ->
            exercise.copy(
                warmupSets = exercise.warmupSets?.map { set ->
                    if (set.setState == SetState.InProgress) {
                        set.copy(setState = SetState.NotStated)
                    } else {
                        set
                    }
                },
                sets = exercise.sets.map { set ->
                    if (set.setState == SetState.InProgress) {
                        set.copy(setState = SetState.NotStated)
                    } else {
                        set
                    }
                },
            )
        },
    )
    val exercise = cleared.exercises.first { it.id == exerciseId }
    val startsWithWarmup = exercise.warmupSets?.isNotEmpty() == true
    return cleared.updateExerciseSet(exercise, 0, isWarmup = startsWithWarmup) {
        it.copy(setState = SetState.InProgress)
    }
}

private fun ExerciseDefinition.toAddedWorkoutExercise(
    previous: WorkoutExercise?,
): WorkoutExercise = WorkoutExercise(
    exerciseDefinition = this,
    repRange = DEFAULT_ADDED_REP_RANGE,
    warmupSets = null,
    sets = List(DEFAULT_ADDED_WORK_SETS) { index ->
        val previousSet = previous?.sets?.getOrNull(index)
        ExerciseSet(
            exerciseDefinition = this,
            weight = previousSet?.weight ?: equipment?.defaultWorkWeight?.toLoggedLoad(),
            reps = previousSet?.reps ?: DEFAULT_ADDED_REP_RANGE.first,
            setState = SetState.NotStated,
        )
    },
).let { exercise ->
    if (previous != null) exercise.withPreviousFrom(previous) else exercise
}
