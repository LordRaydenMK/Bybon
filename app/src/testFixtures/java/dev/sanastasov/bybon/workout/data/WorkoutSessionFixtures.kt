package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.LoggedLoad
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.toLoggedLoad
import dev.sanastasov.bybon.workout.domain.WorkoutExercise
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.catalogExercise
import java.time.LocalDateTime
import kotlin.time.Duration.Companion.minutes

fun completedSession(
    planId: String,
    planName: String,
    startedAt: LocalDateTime,
    exercises: List<WorkoutExercise>,
    note: String? = null,
): WorkoutSession = WorkoutSession(
    planId = WorkoutPlanId(planId),
    planName = planName,
    note = note,
    exercises = exercises,
    startedAt = startedAt,
    duration = 40.minutes,
)

fun completedExercise(
    exerciseId: String,
    vararg weightAndReps: Pair<Float, Int>,
    notes: List<String> = emptyList(),
): WorkoutExercise {
    val definition = catalogExercise(exerciseId)
    return WorkoutExercise(
        exerciseDefinition = definition,
        repRange = 8..12,
        sets = weightAndReps.map { (kg, reps) ->
            ExerciseSet(
                exerciseDefinition = definition,
                weight = Weight.kilograms(kg).toLoggedLoad(),
                reps = reps,
                setState = SetState.Completed(),
            )
        },
        notes = notes,
    )
}

fun completedAssistedExercise(
    exerciseId: String,
    bodyWeightKg: Float?,
    vararg assistKgAndReps: Pair<Float?, Int>,
): WorkoutExercise {
    val definition = catalogExercise(exerciseId)
    val bodyWeight = bodyWeightKg?.let { Weight.kilograms(it) }
    return WorkoutExercise(
        exerciseDefinition = definition,
        repRange = 6..10,
        sets = assistKgAndReps.map { (assistKg, reps) ->
            ExerciseSet(
                exerciseDefinition = definition,
                weight = assistKg?.let { LoggedLoad.kilogramsOrNull(-it) },
                reps = reps,
                setState = SetState.Completed(),
                bodyWeight = bodyWeight,
            )
        },
    )
}
