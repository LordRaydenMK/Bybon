package dev.sanastasov.bybon.workout.domain

internal val performanceSetOrder: Comparator<ExerciseSet> = compareBy(
    { it.oneRm },
    { it.effectiveLoad },
    { it.externalHundredths() },
    { it.reps },
)

fun WorkoutExercise.performanceTopSet(): ExerciseSet = checkNotNull(
    sets.maxWithOrNull(performanceSetOrder),
) { "sets must contain at least one set" }

fun ExerciseSet.performanceChange(previous: ExerciseSet): OneRmChange? {
    val currentOneRm = oneRm
    val previousOneRm = previous.oneRm
    return when {
        currentOneRm != null && previousOneRm != null ->
            oneRmChange(currentOneRm, previousOneRm)

        exerciseDefinition.equipment?.usesBodyWeightLoad == true -> externalLoadChange(previous)

        else -> currentOneRm?.let { oneRmChange(it, previousOneRm) }
    }
}

private fun ExerciseSet.externalLoadChange(previous: ExerciseSet): OneRmChange {
    val current = externalHundredths()
    val earlier = previous.externalHundredths()
    val delta = current - earlier
    return when {
        delta > 0 -> OneRmChange.Improved(loadChangeHow(delta, current, earlier))
        delta < 0 -> OneRmChange.Declined(loadChangeHow(-delta, current, earlier))
        reps > previous.reps -> OneRmChange.Improved(OneRmChange.How.Reps)
        reps < previous.reps -> OneRmChange.Declined(OneRmChange.How.Reps)
        else -> OneRmChange.Maintained
    }
}

private fun loadChangeHow(deltaHundredths: Int, current: Int, earlier: Int): OneRmChange.How {
    val delta = Weight.hundredths(deltaHundredths)
    return if (current <= 0 && earlier <= 0) {
        OneRmChange.How.Assistance(delta)
    } else {
        OneRmChange.How.ExternalLoad(delta)
    }
}
