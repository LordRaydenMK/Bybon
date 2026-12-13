package dev.sanastasov.bybon.workout.data

internal data class ExerciseSearch(
    val escaped: String,
    val compact: String,
)

internal fun String.toExerciseSearch(): ExerciseSearch? {
    val trimmed = trim()
    if (trimmed.isEmpty()) return null
    val escaped = trimmed.escapeLike()
    return ExerciseSearch(
        escaped = escaped,
        compact = escaped.replace(" ", ""),
    )
}

internal fun String.unescapeLike(): String = buildString {
    var index = 0
    while (index < this@unescapeLike.length) {
        val char = this@unescapeLike[index]
        if (char == '\\' && index + 1 < this@unescapeLike.length) {
            append(this@unescapeLike[index + 1])
            index += 2
        } else {
            append(char)
            index += 1
        }
    }
}

private fun String.escapeLike(): String = buildString {
    for (char in this@escapeLike) {
        if (char == '\\' || char == '%' || char == '_') append('\\')
        append(char)
    }
}
