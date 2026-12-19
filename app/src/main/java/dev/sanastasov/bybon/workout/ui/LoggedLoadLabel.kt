package dev.sanastasov.bybon.workout.ui

import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.LoggedLoad
import dev.sanastasov.bybon.workout.domain.usesBodyWeightLoad

fun ExerciseSet.loggedLoadLabel(): String = loggedLoadLabel(weight)

fun ExerciseSet.loggedLoadLabel(weight: LoggedLoad?): String =
    weight?.toLoggedLabel() ?: blankLoadLabel()

fun ExerciseSet.contentLoadLabel(): String {
    val label = loggedLoadLabel()
    return if (label == MISSING_LOAD_LABEL) MISSING_LOAD_LABEL else "$label kg"
}

fun LoggedLoad.toLoggedLabel(): String = toLoadLabel()

private fun ExerciseSet.blankLoadLabel(): String =
    if (exerciseDefinition.equipment?.usesBodyWeightLoad == true) "0" else MISSING_LOAD_LABEL
