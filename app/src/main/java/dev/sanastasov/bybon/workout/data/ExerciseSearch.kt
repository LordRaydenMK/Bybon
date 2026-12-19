package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.workout.domain.ExerciseQuery

internal val ExerciseQuery.escapedQuery: String
    get() = value.escapeLike()

internal val ExerciseQuery.compactQuery: String
    get() = escapedQuery.replace(" ", "")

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
