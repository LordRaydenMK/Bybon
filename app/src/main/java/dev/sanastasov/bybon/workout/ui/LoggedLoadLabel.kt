package dev.sanastasov.bybon.workout.ui

import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.LoggedLoad
import dev.sanastasov.bybon.workout.domain.usesBodyWeightLoad

fun ExerciseSet.loggedLoadLabel(): String = weight.toLoggedLabel(
    exerciseDefinition.equipment.usesBodyWeightLoad,
)

fun ExerciseSet.contentLoadLabel(): String {
    val label = loggedLoadLabel()
    return if (label == MISSING_LOAD_LABEL) MISSING_LOAD_LABEL else "$label kg"
}

fun LoggedLoad?.toLoggedLabel(usesBodyWeight: Boolean): String = when {
    this == null && usesBodyWeight -> "0"
    this == null -> MISSING_LOAD_LABEL
    else -> toLoadLabel()
}
