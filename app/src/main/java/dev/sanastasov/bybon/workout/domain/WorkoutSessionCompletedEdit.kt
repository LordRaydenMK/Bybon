package dev.sanastasov.bybon.workout.domain

fun WorkoutSession.updateLoggedWeight(
    exercise: WorkoutExercise,
    setIndex: Int,
    weight: LoggedLoad?,
    isWarmup: Boolean = false,
): WorkoutSession = updateExerciseSet(exercise, setIndex, isWarmup) { set ->
    set.copy(weight = weight)
}

fun WorkoutSession.addCompletedSet(exercise: WorkoutExercise): WorkoutSession =
    updateExercise(exercise.id) { current ->
        val template = current.sets.last()
        current.copy(sets = current.sets + template.copy(previous = null))
    }

fun WorkoutSession.removeCompletedSet(exercise: WorkoutExercise): WorkoutSession =
    updateExercise(exercise.id) { current ->
        if (current.sets.size <= 1) {
            current
        } else {
            current.copy(sets = current.sets.dropLast(1))
        }
    }

fun WorkoutSession.removeCompletedWarmupSet(exercise: WorkoutExercise): WorkoutSession =
    updateExercise(exercise.id) { current ->
        val warmupSets = current.warmupSets
        if (warmupSets == null) {
            current
        } else {
            current.copy(warmupSets = warmupSets.dropLast(1).takeIf { it.isNotEmpty() })
        }
    }
