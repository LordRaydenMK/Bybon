package dev.sanastasov.bybon.workout.domain

fun List<WorkoutSession>.timesPerformedByExercise(): Map<String, Int> = flatMap { session ->
    session.exercises
        .filter { it.state == ExerciseState.Completed }
        .map { it.id }
        .distinct()
}.groupingBy { it }.eachCount()

fun List<ExerciseDefinition>.orderedByTimesPerformed(
    timesPerformed: Map<String, Int>,
): List<ExerciseDefinition> = sortedWith(
    compareByDescending { timesPerformed[it.id] ?: 0 },
)
