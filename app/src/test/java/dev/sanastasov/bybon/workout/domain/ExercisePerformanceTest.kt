package dev.sanastasov.bybon.workout.domain

import dev.sanastasov.bybon.workout.data.completedAssistedExercise
import dev.sanastasov.bybon.workout.data.completedExercise
import dev.sanastasov.bybon.workout.data.completedSession
import java.time.LocalDateTime
import kotlin.test.assertFailsWith
import org.junit.Test

class ExercisePerformanceTest {

    private val now = LocalDateTime.of(2026, 10, 22, 18, 0)

    @Test
    fun `top set is the working set with the highest estimated 1RM`() {
        val exercise = completedExercise("bench-press", 50f to 5, 45f to 12)

        assert(exercise.topSet.weight == Weight.kilograms(45f).toLoggedLoad())
        assert(exercise.topSet.reps == 12)
        assert(exercise.topSet.oneRm == Weight.kilograms(estimateOneRmKg(45f, 12)))
    }

    @Test
    fun `assisted top set is the working set with the highest estimated 1RM`() {
        val exercise = completedAssistedExercise(
            "assisted-pull-ups",
            80f,
            25f to 8,
            20f to 8,
        )

        assert(exercise.topSet.weight == LoggedLoad.kilograms(-20f))
        assert(exercise.topSet.oneRm == Weight.kilograms(estimateOneRmKg(60f, 8)))
    }

    @Test
    fun `assisted top set without body weight cannot rank by 1RM`() {
        val exercise = completedAssistedExercise(
            "assisted-dips",
            bodyWeightKg = null,
            25f to 10,
            15f to 6,
            null to 5,
        )

        assert(exercise.topSet.oneRm == null)
        assert(exercise.topSet.effectiveLoad == null)
        assert(exercise.topSet.reps == 10)
    }

    @Test
    fun `top set ignores warmup sets`() {
        val bench = completedExercise("bench-press", 80f to 8).copy(
            warmupSets = listOf(
                ExerciseSet(
                    exerciseDefinition = catalogExercise("bench-press"),
                    weight = Weight.kilograms(200).toLoggedLoad(),
                    reps = 1,
                    setState = SetState.Completed(),
                ),
            ),
        )

        assert(bench.topSet.weight == Weight.kilograms(80).toLoggedLoad())
        assert(bench.topSet.reps == 8)
    }

    @Test
    fun `PR is the highest working-set 1RM across completed sessions`() {
        val olderBetter = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = LocalDateTime.of(2026, 6, 1, 18, 0),
            exercises = listOf(completedExercise("bench-press", 80f to 8)),
        )
        val recent = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = LocalDateTime.of(2026, 10, 10, 18, 0),
            exercises = listOf(completedExercise("bench-press", 60f to 8)),
        )

        val performance = listOf(olderBetter, recent).exercisePerformance("bench-press", now)

        assert(performance.personalRecordOneRm == Weight.kilograms(estimateOneRmKg(80f, 8)))
        assert(performance.personalRecord?.achievedAt == olderBetter.startedAt)
        assert(performance.personalRecord?.set?.weight == Weight.kilograms(80f).toLoggedLoad())
        assert(performance.personalRecord?.set?.reps == 8)
        assert(
            performance.recentSessions.map { it.startedAt } ==
                listOf(recent.startedAt, olderBetter.startedAt),
        )
        assert(
            performance.recentSessions.first().topSetOneRm ==
                Weight.kilograms(estimateOneRmKg(60f, 8)),
        )
    }

    @Test
    fun `PR ignores warmup sets and null load`() {
        val bench = completedExercise("bench-press", 50f to 5).copy(
            warmupSets = listOf(
                ExerciseSet(
                    exerciseDefinition = catalogExercise("bench-press"),
                    weight = Weight.kilograms(200).toLoggedLoad(),
                    reps = 1,
                    setState = SetState.Completed(),
                ),
            ),
        )
        val pullUp = WorkoutExercise(
            exerciseDefinition = catalogExercise("assisted-pull-ups"),
            repRange = 6..10,
            sets = listOf(
                ExerciseSet(
                    exerciseDefinition = catalogExercise("assisted-pull-ups"),
                    weight = null,
                    reps = 8,
                    setState = SetState.Completed(),
                ),
            ),
        )
        val session = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusDays(1),
            exercises = listOf(bench, pullUp),
        )

        val benchPerformance = listOf(session).exercisePerformance("bench-press", now)
        val pullUpPerformance = listOf(session).exercisePerformance("assisted-pull-ups", now)

        assert(benchPerformance.personalRecordOneRm == Weight.kilograms(estimateOneRmKg(50f, 5)))
        assert(pullUpPerformance.personalRecordOneRm == null)
        assert(pullUpPerformance.recentSessions.single().topSetOneRm == null)
        assert(pullUpPerformance.recentSessions.single().workSets.single().weight == null)
    }

    @Test
    fun `recent history is limited to the last twelve sessions and newest first`() {
        val excluded = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusDays(20),
            exercises = listOf(completedExercise("bench-press", 90f to 5)),
        )
        val newest = completedSession(
            planId = "full-body-b",
            planName = "Full Body B",
            startedAt = now.minusDays(1),
            exercises = listOf(completedExercise("bench-press", 60f to 8, 60f to 7)),
        )
        val included = (0 until 11).map { index ->
            benchSession(now.minusDays(index.toLong() + 2))
        }

        val performance = (listOf(excluded, newest) + included)
            .exercisePerformance("bench-press", now)

        assert(performance.personalRecordOneRm == Weight.kilograms(estimateOneRmKg(90f, 5)))
        assert(performance.personalRecord?.achievedAt == excluded.startedAt)
        assert(performance.recentSessions.size == 12)
        assert(
            performance.recentSessions.map { it.startedAt } ==
                (listOf(newest) + included).map { it.startedAt },
        )
        assert(performance.recentSessions.none { it.startedAt == excluded.startedAt })
        assert(performance.recentSessions.first().planName == "Full Body B")
        assert(performance.recentSessions.first().workSets.map { it.reps } == listOf(8, 7))
        val newestAverage = listOf(
            estimateOneRmKg(60f, 8),
            estimateOneRmKg(60f, 7),
        ).map { it.toDouble() }.average()
        assert(
            performance.recentSessions.first().averageWorkSetOneRm ==
                Weight.kilograms(newestAverage.toFloat()),
        )
        assert(
            performance.recentSessions.first().averageWorkSetOneRm !=
                performance.recentSessions.first().topSetOneRm,
        )
    }

    @Test
    fun `session history includes every completed session newest first`() {
        val excludedFromRecent = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusDays(20),
            exercises = listOf(completedExercise("bench-press", 90f to 5)),
        )
        val newest = completedSession(
            planId = "full-body-b",
            planName = "Full Body B",
            startedAt = now.minusDays(1),
            exercises = listOf(completedExercise("bench-press", 60f to 8, 60f to 7)),
        )
        val included = (0 until 11).map { index ->
            benchSession(now.minusDays(index.toLong() + 2))
        }
        val sessions = listOf(excludedFromRecent, newest) + included

        val history = sessions.exerciseSessionHistory("bench-press", now)

        assert(history.size == 13)
        assert(
            history.map { it.startedAt } ==
                (listOf(newest) + included + listOf(excludedFromRecent)).map { it.startedAt },
        )
        assert(history.first().planName == "Full Body B")
        assert(history.first().workSets.map { it.reps } == listOf(8, 7))
        assert(history.last().startedAt == excludedFromRecent.startedAt)
        assert(history.last().workSetChanges == listOf(null))
    }

    @Test
    fun `session history ignores sessions after now`() {
        val future = benchSession(now.plusDays(1), weight = 100f)
        val past = benchSession(now.minusDays(1))

        val history = listOf(future, past).exerciseSessionHistory("bench-press", now)

        assert(history.map { it.startedAt } == listOf(past.startedAt))
    }

    @Test
    fun `session history rejects incomplete sessions`() {
        val inProgress = fullBodyA.toWorkoutSession(startedAt = now.minusDays(1))
        val completed = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusDays(4),
            exercises = listOf(completedExercise("bench-press", 70f to 8)),
        )

        val error = assertFailsWith<IllegalArgumentException> {
            listOf(inProgress, completed).exerciseSessionHistory("bench-press", now)
        }
        assert(error.message == "exerciseSessionHistory requires completed sessions")
    }

    @Test
    fun `no sessions has empty recent history`() {
        val performance = emptyList<WorkoutSession>().exercisePerformance("bench-press", now)

        assert(performance.recentSessions.isEmpty())
        assert(performance.personalRecord == null)
    }

    @Test
    fun `history ignores sessions after now`() {
        val future = benchSession(now.plusDays(1), weight = 100f)
        val past = benchSession(now.minusDays(1))

        val performance = listOf(future, past).exercisePerformance("bench-press", now)

        assert(performance.recentSessions.map { it.startedAt } == listOf(past.startedAt))
        assert(performance.personalRecord?.achievedAt == future.startedAt)
    }

    @Test
    fun `PR date is the first session that hit the record`() {
        val first = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = LocalDateTime.of(2026, 7, 1, 18, 0),
            exercises = listOf(completedExercise("bench-press", 80f to 8)),
        )
        val matchedLater = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = LocalDateTime.of(2026, 9, 1, 18, 0),
            exercises = listOf(completedExercise("bench-press", 80f to 8)),
        )

        val performance = listOf(matchedLater, first).exercisePerformance("bench-press", now)

        assert(performance.personalRecord?.achievedAt == first.startedAt)
        assert(performance.personalRecordOneRm == Weight.kilograms(estimateOneRmKg(80f, 8)))
    }

    @Test
    fun `sessions without the exercise are ignored`() {
        val otherLift = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusDays(3),
            exercises = listOf(completedExercise("squat", 100f to 5)),
        )
        val matching = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusDays(4),
            exercises = listOf(completedExercise("bench-press", 70f to 8)),
        )

        val performance = listOf(otherLift, matching).exercisePerformance("bench-press", now)

        assert(performance.personalRecordOneRm == Weight.kilograms(estimateOneRmKg(70f, 8)))
        assert(performance.recentSessions.single().startedAt == matching.startedAt)
    }

    @Test
    fun `incomplete sessions are rejected`() {
        val inProgress = fullBodyA.toWorkoutSession(startedAt = now.minusDays(1))
        val completed = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = now.minusDays(4),
            exercises = listOf(completedExercise("bench-press", 70f to 8)),
        )

        val error = assertFailsWith<IllegalArgumentException> {
            listOf(inProgress, completed).exercisePerformance("bench-press", now)
        }
        assert(error.message == "exercisePerformance requires completed sessions")
    }

    private fun benchSession(startedAt: LocalDateTime, weight: Float = 60f) = completedSession(
        planId = "full-body-a",
        planName = "Full Body A",
        startedAt = startedAt,
        exercises = listOf(completedExercise("bench-press", weight to 8)),
    )
}
