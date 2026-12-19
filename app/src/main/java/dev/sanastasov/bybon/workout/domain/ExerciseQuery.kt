package dev.sanastasov.bybon.workout.domain

import java.util.Locale

/**
 * A search query. The stored text is trimmed and never empty.
 */
@JvmInline
value class ExerciseQuery(
    val value: String,
) {
    init {
        require(value.isNotEmpty()) { "Exercise query must not be empty" }
        require(value == value.trim()) { "Exercise query must be trimmed" }
    }
}

/**
 * Trims [raw] and returns null when nothing is left. A query is never empty.
 */
fun String.toExerciseQueryOrNull(): ExerciseQuery? {
    val trimmed = trim()
    return if (trimmed.isEmpty()) null else ExerciseQuery(trimmed)
}

/**
 * Matching is case-insensitive and covers the name, body part, equipment,
 * equipment slug, and primary and secondary muscles.
 * Spaces in the query also match stored camel case and underscores.
 */
fun ExerciseDefinition.matchesExerciseQuery(query: ExerciseQuery): Boolean {
    require(query.value.isNotEmpty())
    val needle = query.value.lowercase(Locale.ROOT)
    val compactNeedle = needle.replace(" ", "")
    val inFields = name.matchesQuery(needle, compactNeedle, strip = ' ') ||
        listOfNotNull(bodyPart?.name, equipment?.name).any { field ->
            field.matchesQuery(needle, compactNeedle, strip = ' ')
        }
    val inSlug = equipmentSlug?.matchesQuery(needle, compactNeedle, strip = '_') ?: false
    val inMuscles = (primaryMuscles + secondaryMuscles).any { muscle ->
        muscle.matchesQuery(needle, compactNeedle, strip = '_')
    }
    return inFields || inSlug || inMuscles
}

private fun String.matchesQuery(needle: String, compactNeedle: String, strip: Char): Boolean {
    val value = lowercase(Locale.ROOT)
    return value.contains(needle) || value.filterNot { it == strip }.contains(compactNeedle)
}
