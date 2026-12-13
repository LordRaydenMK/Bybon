package dev.sanastasov.bybon.workout.domain

import java.util.Locale

/**
 * A blank query matches everything. Matching is case-insensitive and covers the name,
 * body part, equipment, equipment slug, and primary and secondary muscles.
 * Spaces in the query also match stored camel case and underscores.
 */
fun ExerciseDefinition.matchesExerciseQuery(query: String): Boolean {
    val needle = query.trim().lowercase(Locale.ROOT)
    if (needle.isEmpty()) return true
    val compactNeedle = needle.replace(" ", "")
    val inFields = listOf(name, bodyPart?.name, equipment?.name).any { field ->
        field.matchesQuery(needle, compactNeedle, strip = ' ')
    }
    val inSlug = equipmentSlug.matchesQuery(needle, compactNeedle, strip = '_')
    val inMuscles = (primaryMuscles + secondaryMuscles).any { muscle ->
        muscle.matchesQuery(needle, compactNeedle, strip = '_')
    }
    return inFields || inSlug || inMuscles
}

private fun String?.matchesQuery(needle: String, compactNeedle: String, strip: Char): Boolean {
    val value = this?.lowercase(Locale.ROOT) ?: return false
    return value.contains(needle) || value.filterNot { it == strip }.contains(compactNeedle)
}
