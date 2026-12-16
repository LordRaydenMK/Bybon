package dev.sanastasov.bybon.workout.domain

import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import java.time.LocalDate
import kotlin.math.roundToInt

/** Brzycki when reps &lt; 10, otherwise Epley. */
fun estimateOneRmKg(weightKg: Float, reps: Int): Float = if (reps < 10) {
    weightKg * 36f / (37 - reps)
} else {
    weightKg * (1 + reps / 30f)
}

fun estimatedOneRm(weight: Weight, reps: Int): Weight =
    Weight.kilograms(estimateOneRmKg(weight.kilogramsValue, reps))

fun bodyWeightExternalLoad(
    bodyWeight: Weight?,
    external: Weight?,
    sign: LoadSign,
    blankIsBodyWeight: Boolean,
): Weight? {
    val known = bodyWeight ?: return null
    return if (external == null) {
        if (blankIsBodyWeight) known else null
    } else {
        when (sign) {
            LoadSign.Assistance -> known.minusOrNull(external)
            LoadSign.Added -> known + external
        }
    }
}

fun assistedEffectiveLoad(
    bodyWeight: Weight,
    assistance: Weight?,
    blankIsUnassisted: Boolean,
): Weight? = bodyWeightExternalLoad(
    bodyWeight = bodyWeight,
    external = assistance,
    sign = LoadSign.Assistance,
    blankIsBodyWeight = blankIsUnassisted,
)

fun estimatedAssistedOneRm(
    bodyWeight: Weight,
    assistance: Weight?,
    reps: Int,
    blankIsUnassisted: Boolean,
): Weight? {
    val load = assistedEffectiveLoad(bodyWeight, assistance, blankIsUnassisted) ?: return null
    return estimatedOneRm(load, reps)
}

fun sevenDayBodyWeightAverage(entries: List<BodyWeightEntry>, on: LocalDate): Weight? {
    val start = on.minusDays(6)
    val window = entries.filter { it.date in start..on }
    if (window.size < 3) return null
    val meanHundredths = window.map { it.weight.value }.average()
    val rounded = meanHundredths.roundToInt()
    return if (rounded > 0) Weight.hundredths(rounded) else null
}
