package dev.sanastasov.bybon.workout.ui

import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.usesBodyWeightLoad

fun ExerciseSet.loggedLoadLabel(): String {
    val usesBodyWeight = exerciseDefinition.equipment.usesBodyWeightLoad
    return weight?.toLoadLabel(loadSign)
        ?: if (usesBodyWeight) "0" else MISSING_LOAD_LABEL
}

fun ExerciseSet.contentLoadLabel(): String {
    val label = loggedLoadLabel()
    return if (label == MISSING_LOAD_LABEL) MISSING_LOAD_LABEL else "$label kg"
}
