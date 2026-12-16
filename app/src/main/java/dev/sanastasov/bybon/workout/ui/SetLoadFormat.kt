package dev.sanastasov.bybon.workout.ui

import dev.sanastasov.bybon.workout.domain.LoggedLoad
import dev.sanastasov.bybon.workout.domain.OneRmChange
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.oneRmChange
import java.util.*

const val MISSING_LOAD_LABEL = "-"

fun formatOneRmKg(kg: Float): String = "%.2f".format(Locale.US, kg).trimEnd('0').trimEnd('.')

fun LoggedLoad.toLoadLabel(): String = kilograms

fun LoggedLoad.toContentLoadLabel(): String = "$kilograms kg"

fun Weight?.toOneRmColumnLabel(): String =
    this?.let { formatOneRmKg(it.kilogramsValue) } ?: MISSING_LOAD_LABEL

fun Weight?.toOneRmLabel(): String =
    this?.let { "@ ${formatOneRmKg(it.kilogramsValue)} kg 1RM" } ?: MISSING_LOAD_LABEL

fun formatOneRmDelta(current: Weight?, previous: Weight?): String {
    val currentWeight = current ?: return MISSING_LOAD_LABEL
    return when (val change = oneRmChange(currentWeight, previous)) {
        is OneRmChange.Improved -> when (val how = change.how) {
            is OneRmChange.How.OneRm -> "+${how.delta.kilograms}kg"
            else -> MISSING_LOAD_LABEL
        }

        is OneRmChange.Declined -> when (val how = change.how) {
            is OneRmChange.How.OneRm -> "-${how.delta.kilograms}kg"
            else -> MISSING_LOAD_LABEL
        }

        else -> MISSING_LOAD_LABEL
    }
}

fun formatLoadedSet(load: LoggedLoad, reps: Int): String = "${load.toContentLoadLabel()} x $reps"

fun formatLoadedSet(weightKg: String, reps: Int): String = "${weightKg.toDisplayLoad()} x $reps"

fun formatSetPerformance(load: LoggedLoad, reps: Int, oneRm: Weight?): String {
    val rm = oneRm?.let { "${it.kilograms} kg 1RM" } ?: MISSING_LOAD_LABEL
    return "${formatLoadedSet(load, reps)} @ $rm"
}

fun formatSetPerformance(weightKg: String, reps: Int, oneRm: Weight?): String {
    val rm = oneRm?.let { "${it.kilograms} kg 1RM" } ?: MISSING_LOAD_LABEL
    return "${formatLoadedSet(weightKg, reps)} @ $rm"
}

private fun String.toDisplayLoad(): String =
    if (this == MISSING_LOAD_LABEL) MISSING_LOAD_LABEL else "$this kg"
