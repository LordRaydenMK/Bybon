package dev.sanastasov.bybon.workout.domain

fun ExerciseSet.adjust(repRange: IntRange, increment: Weight?, increase: Boolean): ExerciseSet =
    when {
        increase && reps < repRange.last -> copy(reps = reps + 1)

        !increase && reps > repRange.first -> copy(reps = reps - 1)

        increment == null -> this

        exerciseDefinition.equipment.usesBodyWeightLoad ->
            adjustExternalLoad(repRange, increment, increase)

        weight == null -> this

        else -> adjustLoggedWeight(
            repRange = repRange,
            increment = increment,
            increase = increase,
            decreasingLoad = !increase,
            start = weight,
        )
    }

internal fun ExerciseSet.followFirstWorkSet(
    originalFirst: ExerciseSet,
    adjustedFirst: ExerciseSet,
    repRange: IntRange,
    increase: Boolean,
): ExerciseSet {
    val expandedRange = repRange.expanded()
    val sameLoad = adjustedFirst.weight == originalFirst.weight &&
        adjustedFirst.loadSign == originalFirst.loadSign
    if (sameLoad) {
        val delta = adjustedFirst.reps - originalFirst.reps
        return copy(reps = (reps + delta).coerceIn(expandedRange))
    }
    return if (exerciseDefinition.equipment.usesBodyWeightLoad) {
        withExternalLoadPreservingOneRm(
            load = ExternalLoad(adjustedFirst.weight, adjustedFirst.loadSign),
            preferredRange = expandedRange,
            fallbackRange = expandedRange,
            increase = increase,
        ) ?: copy(weight = adjustedFirst.weight, loadSign = adjustedFirst.loadSign)
    } else {
        withWeightPreservingOneRm(
            adjustedFirst.weight,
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
    ).firstNotNullOfOrNull { load ->
        withExternalLoadPreservingOneRm(
            load = load,
            preferredRange = repRange,
            fallbackRange = expandedRange,
            increase = increase,
        )
    } ?: this
}

private fun ExerciseSet.withExternalLoadPreservingOneRm(
    load: ExternalLoad,
    preferredRange: IntRange,
    fallbackRange: IntRange,
    increase: Boolean,
): ExerciseSet? {
    val applied = copy(weight = load.weight, loadSign = load.sign)
    val currentOneRm = oneRmFor(
        loggedWeight = weight,
        reps = reps,
        loadSign = loadSign,
        blankIsBodyWeight = true,
    ) ?: return applied
    fun pick(range: IntRange): Int? {
        val candidates = range.filter { candidateReps ->
            val candidateOneRm = oneRmFor(
                loggedWeight = load.weight,
                reps = candidateReps,
                loadSign = load.sign,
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

private data class ExternalLoad(
    val weight: Weight?,
    val sign: LoadSign,
)

private fun externalLoadSteps(
    startHundredths: Int,
    increment: Weight,
    increase: Boolean,
): List<ExternalLoad> {
    val step = if (increase) increment.hundredths else -increment.hundredths
    val steps = ArrayList<ExternalLoad>(EXTERNAL_LOAD_STEP_LIMIT)
    var current = startHundredths
    repeat(EXTERNAL_LOAD_STEP_LIMIT) {
        current += step
        steps.add(externalLoad(current))
    }
    return steps
}

private fun externalLoad(hundredths: Int): ExternalLoad = when {
    hundredths > 0 -> ExternalLoad(Weight.hundredths(hundredths), LoadSign.Added)
    hundredths < 0 -> ExternalLoad(Weight.hundredths(-hundredths), LoadSign.Assistance)
    else -> ExternalLoad(null, LoadSign.Added)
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
    val currentOneRm = oneRm ?: return copy(weight = newWeight)
    fun pick(range: IntRange): Int? {
        val candidates = range.filter { candidateReps ->
            val candidateOneRm = oneRmFor(newWeight, candidateReps) ?: return@filter false
            if (increase) candidateOneRm > currentOneRm else candidateOneRm < currentOneRm
        }
        return if (increase) candidates.minOrNull() else candidates.maxOrNull()
    }
    return (pick(preferredRange) ?: pick(fallbackRange))?.let { reps ->
        copy(weight = newWeight, reps = reps)
    }
}

private fun IntRange.expanded(amount: Int = 2): IntRange =
    (first - amount).coerceAtLeast(1)..(last + amount)
