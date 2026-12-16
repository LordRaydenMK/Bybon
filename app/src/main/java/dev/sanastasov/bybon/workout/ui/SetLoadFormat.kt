package dev.sanastasov.bybon.workout.ui

import dev.sanastasov.bybon.workout.domain.LoadSign
import dev.sanastasov.bybon.workout.domain.OneRmChange
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.oneRmChange
import java.util.*

const val MISSING_LOAD_LABEL = "-"

fun formatOneRmKg(kg: Float): String = "%.2f".format(Locale.US, kg).trimEnd('0').trimEnd('.')

fun Weight.toLoadLabel(sign: LoadSign = LoadSign.Added): String =
    if (sign == LoadSign.Assistance) "-$kilograms" else kilograms

fun Weight.toContentLoadLabel(sign: LoadSign = LoadSign.Added): String = "${toLoadLabel(sign)} kg"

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

fun formatLoadedSet(weight: Weight, reps: Int, sign: LoadSign = LoadSign.Added): String =
    "${weight.toContentLoadLabel(sign)} x $reps"

fun formatLoadedSet(weightKg: String, reps: Int): String = "${weightKg.toDisplayLoad()} x $reps"

fun formatSetPerformance(
    weight: Weight,
    reps: Int,
    oneRm: Weight?,
    sign: LoadSign = LoadSign.Added,
): String {
    val rm = oneRm?.let { "${it.kilograms} kg 1RM" } ?: MISSING_LOAD_LABEL
    return "${formatLoadedSet(weight, reps, sign)} @ $rm"
}

fun formatSetPerformance(weightKg: String, reps: Int, oneRm: Weight?): String {
    val rm = oneRm?.let { "${it.kilograms} kg 1RM" } ?: MISSING_LOAD_LABEL
    return "${formatLoadedSet(weightKg, reps)} @ $rm"
}

private fun String.toDisplayLoad(): String =
    if (this == MISSING_LOAD_LABEL) MISSING_LOAD_LABEL else "$this kg"
