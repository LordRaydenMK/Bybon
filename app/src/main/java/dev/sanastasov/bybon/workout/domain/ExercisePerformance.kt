package dev.sanastasov.bybon.workout.domain

import java.time.LocalDateTime

data class ExercisePerformance(
    val personalRecord: PersonalRecord?,
    val recentSessions: List<ExerciseSessionLog>,
) {
    val personalRecordOneRm: Weight? get() = personalRecord?.oneRm
}

data class PersonalRecord(
    val set: ExerciseSet,
    val achievedAt: LocalDateTime,
) {
    val oneRm: Weight get() = checkNotNull(set.oneRm) { "PR set must have a 1RM" }
}

data class ExerciseSessionLog(
    val startedAt: LocalDateTime,
    val planName: String,
    val topSet: ExerciseSet,
    val workSets: List<ExerciseSet>,
    val workSetChanges: List<OneRmChange?> = emptyList(),
) {
    val topSetOneRm: Weight? get() = topSet.oneRm

    val averageWorkSetOneRm: Weight?
        get() {
            val estimates = workSets.mapNotNull { it.oneRm }
            if (estimates.isEmpty()) return null
            val averageKg = estimates.map { it.kilogramsValue.toDouble() }.average()
            return Weight.kilograms(averageKg.toFloat())
        }
}

fun List<WorkoutSession>.exercisePerformance(
    exerciseId: String,
    now: LocalDateTime,
): ExercisePerformance {
    require(all { it.state is WorkoutState.Completed }) {
        "exercisePerformance requires completed sessions"
    }
    val matching = matchingExercises(exerciseId)
    val personalRecord = matching.personalRecord()
    val recentSessions = matching.recentHistory(now).toSessionLogs(this, exerciseId)
    return ExercisePerformance(personalRecord, recentSessions)
}

fun List<WorkoutSession>.exerciseSessionHistory(
    exerciseId: String,
    now: LocalDateTime,
): List<ExerciseSessionLog> {
    require(all { it.state is WorkoutState.Completed }) {
        "exerciseSessionHistory requires completed sessions"
    }
    return matchingExercises(exerciseId).history(now).toSessionLogs(this, exerciseId)
}

private fun List<ExerciseSet>.changesFrom(previousSets: List<ExerciseSet>): List<OneRmChange?> =
    mapIndexed { index, set ->
        previousSets.getOrNull(index)?.let(set::performanceChange)
    }

private const val SESSION_HISTORY_LIMIT = 12

private fun List<WorkoutSession>.matchingExercises(
    exerciseId: String,
): List<Pair<WorkoutSession, WorkoutExercise>> = mapNotNull { session ->
    val exercise = session.exercises.firstOrNull { candidate ->
        candidate.id == exerciseId
    } ?: return@mapNotNull null
    session to exercise
}

private fun List<Pair<WorkoutSession, WorkoutExercise>>.toSessionLogs(
    sessions: List<WorkoutSession>,
    exerciseId: String,
): List<ExerciseSessionLog> = map { (session, exercise) ->
    val previousSets = sessions
        .latestCompletedExercise(exerciseId, before = session.startedAt)
        ?.sets
        .orEmpty()
    ExerciseSessionLog(
        startedAt = session.startedAt,
        planName = session.planName,
        topSet = exercise.topSet,
        workSets = exercise.sets,
        workSetChanges = exercise.sets.changesFrom(previousSets),
    )
}

private fun List<Pair<WorkoutSession, WorkoutExercise>>.recentHistory(
    now: LocalDateTime,
): List<Pair<WorkoutSession, WorkoutExercise>> = history(now).take(SESSION_HISTORY_LIMIT)

private fun List<Pair<WorkoutSession, WorkoutExercise>>.history(
    now: LocalDateTime,
): List<Pair<WorkoutSession, WorkoutExercise>> =
    filter { (session, _) -> !session.startedAt.isAfter(now) }
        .sortedByDescending { it.first.startedAt }

private fun List<Pair<WorkoutSession, WorkoutExercise>>.personalRecord(): PersonalRecord? {
    val oneRm = flatMap { it.second.sets }.mapNotNull { it.oneRm }.maxOrNull() ?: return null
    val (session, exercise) = filter { (_, candidate) ->
        candidate.sets.any { set -> set.oneRm == oneRm }
    }.minBy { it.first.startedAt }
    return PersonalRecord(
        set = exercise.sets.first { it.oneRm == oneRm },
        achievedAt = session.startedAt,
    )
}
