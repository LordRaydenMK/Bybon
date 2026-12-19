package dev.sanastasov.bybon.workout.domain

fun WorkoutSession.updateWeightFromField(
    exercise: WorkoutExercise,
    setIndex: Int,
    text: String,
    isWarmup: Boolean = false,
): WorkoutSession {
    val current = exercises.firstOrNull { it.id == exercise.id }
    val set = if (isWarmup) {
        current?.warmupSets?.getOrNull(setIndex)
    } else {
        current?.sets?.getOrNull(setIndex)
    }
    val parsed = set?.let {
        parseExternalLoadField(text, it.weight, it.exerciseDefinition.equipment)
    }
    return if (parsed == null) {
        this
    } else {
        updateWeight(exercise, setIndex, parsed.load, isWarmup)
    }
}

internal class ParsedExternalLoad(
    val load: LoggedLoad?,
)

internal fun parseExternalLoadField(
    text: String,
    current: LoggedLoad?,
    equipment: Equipment?,
): ParsedExternalLoad? {
    val trimmed = text.trim()
    val sign = explicitSign(trimmed)
    val magnitudeText = if (sign == ExplicitSign.None) trimmed else trimmed.drop(1).trim()
    return externalLoadOrNull(
        cleared = trimmed.isEmpty() || magnitudeText.isEmpty(),
        kilograms = magnitudeText.toFloatOrNull(),
        negative = isNegative(sign, current),
        equipment = equipment,
    )
}

private enum class ExplicitSign {
    Negative,
    Positive,
    None,
}

private fun explicitSign(trimmed: String): ExplicitSign = when {
    trimmed.startsWith('-') -> ExplicitSign.Negative
    trimmed.startsWith('+') -> ExplicitSign.Positive
    else -> ExplicitSign.None
}

private fun isNegative(sign: ExplicitSign, current: LoggedLoad?): Boolean = when (sign) {
    ExplicitSign.Negative -> true
    ExplicitSign.Positive -> false
    ExplicitSign.None -> (current?.hundredths ?: 0) < 0
}

private fun externalLoadOrNull(
    cleared: Boolean,
    kilograms: Float?,
    negative: Boolean,
    equipment: Equipment?,
): ParsedExternalLoad? = when {
    cleared -> ParsedExternalLoad(null)
    kilograms == null || kilograms < 0f -> null
    kilograms == 0f -> ParsedExternalLoad(null)
    negative && equipment?.usesBodyWeightLoad != true -> null
    else -> ParsedExternalLoad(LoggedLoad.kilogramsOrNull(signedKilograms(kilograms, negative)))
}

private fun signedKilograms(kilograms: Float, negative: Boolean): Float =
    if (negative) -kilograms else kilograms
