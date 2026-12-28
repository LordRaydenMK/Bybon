package dev.sanastasov.bybon.workout.domain

fun WorkoutPlan.replaceExercise(exerciseId: String, replacement: ExerciseDefinition): WorkoutPlan {
    check(sets.any { it.exercise.id == exerciseId }) {
        "Exercise $exerciseId is not in the plan"
    }
    check(sets.none { it.exercise.id == replacement.id }) {
        "Exercise ${replacement.id} is already on the plan"
    }
    return copy(
        sets = sets.map { planned ->
            if (planned.exercise.id == exerciseId) {
                planned.copy(exercise = replacement)
            } else {
                planned
            }
        },
    )
}
