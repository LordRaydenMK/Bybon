package dev.sanastasov.bybon.workout.domain

import java.time.LocalDateTime

data class PreviousSetPerformance(
    val weight: LoggedLoad?,
    val reps: Int,
    val bodyWeight: Weight? = null,
) {
    init {
        require(reps > 0) { "reps must be positive" }
    }

    fun oneRm(equipment: Equipment): Weight? = oneRmFor(
        equipment = equipment,
        loggedLoad = weight,
        reps = reps,
        bodyWeight = bodyWeight,
        blankIsBodyWeight = true,
    )
}

data class ExerciseSet(
    val exerciseDefinition: ExerciseDefinition,
    val weight: LoggedLoad?,
    val reps: Int,
    val setState: SetState,
    val previous: PreviousSetPerformance? = null,
    val bodyWeight: Weight? = null,
) {
    init {
        require(reps > 0) { "reps must be positive" }
    }

    val completedAt: LocalDateTime?
        get() = (setState as? SetState.Completed)?.at

    val oneRm: Weight?
        get() = oneRmFor(weight, reps)

    val effectiveLoad: Weight?
        get() = effectiveLoadFor(weight, setState is SetState.Completed)

    val previousOneRm: Weight?
        get() {
            val previous = previous ?: return null
            val equipment = exerciseDefinition.equipment ?: return previous.weight
                ?.takeIf { it.hundredths > 0 }
                ?.magnitude
                ?.let { estimatedOneRm(it, previous.reps) }
            return previous.oneRm(equipment)
        }

    internal fun oneRmFor(
        loggedLoad: LoggedLoad?,
        reps: Int,
        blankIsBodyWeight: Boolean = setState is SetState.Completed,
    ): Weight? {
        val load = effectiveLoadFor(loggedLoad, blankIsBodyWeight) ?: return null
        return estimatedOneRm(load, reps)
    }

    internal fun effectiveLoadFor(loggedLoad: LoggedLoad?, blankIsBodyWeight: Boolean): Weight? =
        effectiveLoadOf(
            equipment = exerciseDefinition.equipment,
            loggedLoad = loggedLoad,
            bodyWeight = bodyWeight,
            blankIsBodyWeight = blankIsBodyWeight,
        )

    internal fun externalHundredths(): Int = weight?.hundredths ?: 0
}

internal fun effectiveLoadOf(
    equipment: Equipment?,
    loggedLoad: LoggedLoad?,
    bodyWeight: Weight?,
    blankIsBodyWeight: Boolean,
): Weight? = if (equipment?.usesBodyWeightLoad == true) {
    bodyWeightExternalLoad(bodyWeight, loggedLoad, blankIsBodyWeight)
} else {
    loggedLoad?.takeIf { it.hundredths > 0 }?.magnitude
}

internal fun oneRmFor(
    equipment: Equipment,
    loggedLoad: LoggedLoad?,
    reps: Int,
    bodyWeight: Weight?,
    blankIsBodyWeight: Boolean,
): Weight? {
    val load = effectiveLoadOf(equipment, loggedLoad, bodyWeight, blankIsBodyWeight) ?: return null
    return estimatedOneRm(load, reps)
}

internal fun List<ExerciseSet>.volumeLoad(): Weight? {
    val kilograms = sumOf { set ->
        (set.effectiveLoad?.kilogramsValue ?: 0f).toDouble() * set.reps
    }.toFloat()
    return Weight.kilogramsOrNull(kilograms)
}
