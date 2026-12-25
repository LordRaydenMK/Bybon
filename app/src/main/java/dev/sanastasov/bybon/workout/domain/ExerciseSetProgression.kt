package dev.sanastasov.bybon.workout.domain

fun ExerciseSet.adjust(repRange: IntRange, increment: Weight?, increase: Boolean): ExerciseSet =
    when {
        increase && reps < repRange.last -> copy(reps = reps + 1)

        !increase && reps > repRange.first -> copy(reps = reps - 1)

        increment == null -> this

        exerciseDefinition.equipment?.usesBodyWeightLoad == true ->
            adjustExternalLoad(repRange, increment, increase)

        weight == null -> this

        else -> adjustLoggedWeight(
            repRange = repRange,
            increment = increment,
            increase = increase,
            decreasingLoad = !increase,
            start = weight.magnitude,
        )
    }

internal fun ExerciseSet.followFirstWorkSet(
    originalFirst: ExerciseSet,
    adjustedFirst: ExerciseSet,
    repRange: IntRange,
    increase: Boolean,
): ExerciseSet {
    val expandedRange = repRange.expanded()
    val sameLoad = adjustedFirst.weight == originalFirst.weight
    if (sameLoad) {
        val delta = adjustedFirst.reps - originalFirst.reps
        return copy(reps = (reps + delta).coerceIn(expandedRange))
    }
    return if (exerciseDefinition.equipment?.usesBodyWeightLoad == true) {
        withExternalLoadPreservingOneRm(
            load = adjustedFirst.weight,
            preferredRange = expandedRange,
            fallbackRange = expandedRange,
            increase = increase,
        ) ?: copy(weight = adjustedFirst.weight)
    } else {
        withWeightPreservingOneRm(
            adjustedFirst.weight?.magnitude,
            preferredRange = expandedRange,
            fallbackRange = expandedRange,
            increase = increase,
        ) ?: copy(weight = adjustedFirst.weight)
    }
}

private fun ExerciseSet.adjustExternalLoad(
    repRange: IntRange,
    increment: Weight,
    increase: Boolean,
): ExerciseSet {
    val expandedRange = repRange.expanded()
    return externalLoadSteps(
        externalHundredths(),
        increment,
        increase,
    ).firstNotNullOfOrNull { hundredths ->
        withExternalLoadPreservingOneRm(
            load = LoggedLoad.fromHundredths(hundredths),
            preferredRange = repRange,
            fallbackRange = expandedRange,
            increase = increase,
        )
    } ?: this
}

private fun ExerciseSet.withExternalLoadPreservingOneRm(
    load: LoggedLoad?,
    preferredRange: IntRange,
    fallbackRange: IntRange,
    increase: Boolean,
): ExerciseSet? {
    val applied = copy(weight = load)
    val currentOneRm = oneRmFor(
        loggedLoad = weight,
        reps = reps,
        blankIsBodyWeight = true,
    ) ?: return applied
    fun pick(range: IntRange): Int? {
        val candidates = range.filter { candidateReps ->
            val candidateOneRm = oneRmFor(
                loggedLoad = load,
                reps = candidateReps,
                blankIsBodyWeight = true,
            ) ?: return@filter false
            if (increase) candidateOneRm > currentOneRm else candidateOneRm < currentOneRm
        }
        return if (increase) candidates.minOrNull() else candidates.maxOrNull()
    }
    return (pick(preferredRange) ?: pick(fallbackRange))?.let { picked ->
        applied.copy(reps = picked)
    }
}

private fun externalLoadSteps(
    startHundredths: Int,
    increment: Weight,
    increase: Boolean,
): List<Int> {
    val step = if (increase) increment.hundredths else -increment.hundredths
    val steps = ArrayList<Int>(EXTERNAL_LOAD_STEP_LIMIT)
    var current = startHundredths
    repeat(EXTERNAL_LOAD_STEP_LIMIT) {
        current += step
        steps.add(current)
    }
    return steps
}

private const val EXTERNAL_LOAD_STEP_LIMIT = 64

internal fun ExerciseSet.adjustLoggedWeight(
    repRange: IntRange,
    increment: Weight,
    increase: Boolean,
    decreasingLoad: Boolean,
    start: Weight?,
): ExerciseSet {
    val expandedRange = repRange.expanded()
    return loggedWeightSteps(start, increment, decreasingLoad).firstNotNullOfOrNull { newWeight ->
        withWeightPreservingOneRm(
            newWeight,
            preferredRange = repRange,
            fallbackRange = expandedRange,
            increase = increase,
        )
    } ?: this
}

private fun loggedWeightSteps(
    start: Weight?,
    increment: Weight,
    decreasing: Boolean,
): List<Weight?> {
    val steps = mutableListOf<Weight?>()
    var current = start
    repeat(64) {
        current = if (decreasing) {
            current?.minusOrNull(increment)
        } else if (current == null) {
            increment
        } else {
            current + increment
        }
        steps.add(current)
        if (decreasing && current == null) return steps
    }
    return steps
}

private fun ExerciseSet.withWeightPreservingOneRm(
    newWeight: Weight?,
    preferredRange: IntRange,
    fallbackRange: IntRange,
    increase: Boolean,
): ExerciseSet? {
    val currentOneRm = oneRm ?: return copy(weight = newWeight?.toLoggedLoad())
    fun pick(range: IntRange): Int? {
        val candidates = range.filter { candidateReps ->
            val candidateOneRm = oneRmFor(
                newWeight?.toLoggedLoad(),
                candidateReps,
            ) ?: return@filter false
            if (increase) candidateOneRm > currentOneRm else candidateOneRm < currentOneRm
        }
        return if (increase) candidates.minOrNull() else candidates.maxOrNull()
    }
    return (pick(preferredRange) ?: pick(fallbackRange))?.let { reps ->
        copy(weight = newWeight?.toLoggedLoad(), reps = reps)
    }
}

private fun IntRange.expanded(amount: Int = 2): IntRange =
    (first - amount).coerceAtLeast(1)..(last + amount)
