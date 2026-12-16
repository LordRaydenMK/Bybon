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
    val parsed = set?.let { parseExternalLoadField(text, it.loadSign) }
    return if (parsed == null) {
        this
    } else {
        updateWeight(exercise, setIndex, parsed.weight, isWarmup, parsed.sign)
    }
}

internal data class ParsedExternalLoad(
    val weight: Weight?,
    val sign: LoadSign,
)

internal fun parseExternalLoadField(text: String, currentSign: LoadSign): ParsedExternalLoad? {
    val trimmed = text.trim()
    val explicit = when (trimmed.firstOrNull()) {
        '+' -> LoadSign.Added
        '-' -> LoadSign.Assistance
        else -> null
    }
    val magnitudeText = if (explicit == null) trimmed else trimmed.drop(1).trim()
    val sign = explicit ?: currentSign
    val kilograms = magnitudeText.toFloatOrNull()
    return when {
        trimmed.isEmpty() -> ParsedExternalLoad(weight = null, sign = currentSign)
        magnitudeText.isEmpty() -> ParsedExternalLoad(weight = null, sign = sign)
        kilograms == null || kilograms < 0f -> null
        else -> ParsedExternalLoad(Weight.kilogramsOrNull(kilograms), sign)
    }
}
