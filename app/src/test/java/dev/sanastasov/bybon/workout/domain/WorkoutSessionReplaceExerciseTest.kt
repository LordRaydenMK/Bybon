package dev.sanastasov.bybon.workout.domain

import dev.sanastasov.bybon.workout.data.completedAssistedExercise
import dev.sanastasov.bybon.workout.data.completedExercise
import java.time.LocalDateTime
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.minutes
import org.junit.Test

class WorkoutSessionReplaceExerciseTest {

    @Test
    fun `replaceExercise keeps the slot and uses equipment defaults without history`() {
        val session = fullBodyA.toOverviewSession().let { draft ->
            draft.updateExercise("bench-press") { bench ->
                bench.copy(
                    restAfterWorkSet = 2.minutes,
                    notes = listOf("Pause"),
                )
            }
        }
        val curl = catalogExercise("incline-db-curl")

        val actual = session.replaceExercise("bench-press", curl)
        val replaced = actual.exercises.first()

        assert(replaced.exerciseDefinition == curl)
        assert(replaced.sets.size == 3)
        assert(replaced.warmupSets?.size == 3)
        assert(replaced.repRange == 8..10)
        assert(replaced.restAfterWorkSet == 2.minutes)
        assert(replaced.notes == listOf("Pause"))
        assert(replaced.sets.all { it.weight == Weight.kilograms(50).toLoggedLoad() })
        assert(replaced.sets.all { it.reps == 8 })
        assert(replaced.sets.all { it.setState == SetState.NotStated })
        assert(replaced.sets.all { it.previous == null })
        assert(
            replaced.warmupSets!!.map { it.weight to it.reps } == listOf(
                Weight.kilograms(10).toLoggedLoad() to 8,
                Weight.kilograms(10).toLoggedLoad() to 4,
                Weight.kilograms(10).toLoggedLoad() to 3,
            ),
        )
        assert(actual.exercises.drop(1) == session.exercises.drop(1))
        assert(actual.exercises.map { it.id }.first() == "incline-db-curl")
    }

    @Test
    fun `replaceExercise rebuilds loads from the new exercise last completed performance`() {
        val session = fullBodyA.toOverviewSession()
        val previous = completedExercise(
            "incline-db-curl",
            12f to 10,
            12f to 9,
            12f to 8,
        )

        val actual = session.replaceExercise(
            "seated-leg-curl",
            catalogExercise("incline-db-curl"),
            previous,
        )
        val replaced = actual.exercises.first { it.id == "incline-db-curl" }

        assert(
            actual.exercises.indexOf(replaced) == session.exercises.indexOfFirst {
                it.id == "seated-leg-curl"
            },
        )
        assert(replaced.sets.size == 3)
        assert(replaced.repRange == 12..14)
        assert(
            replaced.sets.map { it.weight to it.reps } == listOf(
                Weight.kilograms(12).toLoggedLoad() to 10,
                Weight.kilograms(12).toLoggedLoad() to 9,
                Weight.kilograms(12).toLoggedLoad() to 8,
            ),
        )
        assert(
            replaced.sets.map { it.previous } == listOf(
                PreviousSetPerformance(Weight.kilograms(12).toLoggedLoad(), 10),
                PreviousSetPerformance(Weight.kilograms(12).toLoggedLoad(), 9),
                PreviousSetPerformance(Weight.kilograms(12).toLoggedLoad(), 8),
            ),
        )
        assert(replaced.warmupSets == null)
        assert(replaced.sets.all { it.setState == SetState.NotStated })
    }

    @Test
    fun `replaceExercise copies last previous work set onto extra planned sets`() {
        val session = fullBodyA.toOverviewSession()
        val previous = completedExercise("incline-db-curl", 12f to 10, 12f to 9)

        val actual = session.replaceExercise(
            "seated-leg-curl",
            catalogExercise("incline-db-curl"),
            previous,
        )
        val replaced = actual.exercises.first { it.id == "incline-db-curl" }

        assert(
            replaced.sets.map { it.weight to it.reps } == listOf(
                Weight.kilograms(12).toLoggedLoad() to 10,
                Weight.kilograms(12).toLoggedLoad() to 9,
                Weight.kilograms(12).toLoggedLoad() to 9,
            ),
        )
        assert(replaced.sets.last().previous == null)
    }

    @Test
    fun `replaceExercise copies last previous warmup onto extra planned warmups`() {
        val session = fullBodyA.toOverviewSession()
        val previous = completedExercise("incline-db-curl", 12f to 10).copy(
            warmupSets = listOf(
                ExerciseSet(
                    catalogExercise("incline-db-curl"),
                    Weight.kilograms(8).toLoggedLoad(),
                    8,
                    SetState.Completed(),
                ),
                ExerciseSet(
                    catalogExercise("incline-db-curl"),
                    Weight.kilograms(10).toLoggedLoad(),
                    4,
                    SetState.Completed(),
                ),
            ),
        )

        val actual = session.replaceExercise(
            "bench-press",
            catalogExercise("incline-db-curl"),
            previous,
        )
        val warmups = checkNotNull(actual.exercises.first().warmupSets)

        assert(warmups.size == 3)
        assert(
            warmups.map { it.weight to it.reps } == listOf(
                Weight.kilograms(8).toLoggedLoad() to 8,
                Weight.kilograms(10).toLoggedLoad() to 4,
                Weight.kilograms(10).toLoggedLoad() to 4,
            ),
        )
        assert(warmups.last().previous == null)
    }

    @Test
    fun `replaceExercise keeps slot rest instead of previous rest`() {
        val session = fullBodyA.toOverviewSession()
        val previous = completedExercise("incline-db-curl", 12f to 10).copy(
            restAfterWorkSet = 3.minutes,
        )

        val actual = session.replaceExercise(
            "seated-leg-curl",
            catalogExercise("incline-db-curl"),
            previous,
        )

        assert(
            actual.exercises.first { it.id == "incline-db-curl" }.restAfterWorkSet ==
                session.exercises.first { it.id == "seated-leg-curl" }.restAfterWorkSet,
        )
    }

    @Test
    fun `replaceExercise discards sets already logged on the old exercise`() {
        val started = fullBodyA.toWorkoutSession()
        val afterWarmup = started.completeSet(
            started.exercises.first(),
            0,
            isWarmup = true,
        )
        val previous = completedExercise("incline-db-curl", 12f to 11)

        val actual = afterWarmup.replaceExercise(
            "bench-press",
            catalogExercise("incline-db-curl"),
            previous,
        )
        val replaced = actual.exercises.first()

        assert(replaced.id == "incline-db-curl")
        assert(replaced.orderedSets.none { it.setState is SetState.Completed })
        assert(replaced.sets.all { it.weight == Weight.kilograms(12).toLoggedLoad() })
        assert(replaced.sets.all { it.reps == 11 })
        assert(checkNotNull(replaced.warmupSets).first().setState == SetState.InProgress)
        assert(replaced.sets.all { it.setState == SetState.NotStated })
    }

    @Test
    fun `replaceExercise leaves assisted loads empty without history`() {
        val session = fullBodyB.toOverviewSession()
        val pullUp = catalogExercise("assisted-pull-ups")

        val actual = session.replaceExercise("incline-db-press", pullUp)
        val replaced = actual.exercises.first { it.id == "assisted-pull-ups" }

        assert(replaced.exerciseDefinition == pullUp)
        assert(replaced.sets.all { it.weight == null })
        assert(replaced.sets.all { it.reps == 10 })
        assert(replaced.warmupSets!!.all { it.weight == null })
    }

    @Test
    fun `replaceExercise preserves a previous assisted set with no load`() {
        val session = fullBodyB.toOverviewSession()
        val previous = completedAssistedExercise("assisted-pull-ups", 80f, null to 8, null to 7)

        val actual = session.replaceExercise(
            "incline-db-press",
            catalogExercise("assisted-pull-ups"),
            previous,
        )
        val replaced = actual.exercises.first { it.id == "assisted-pull-ups" }

        assert(replaced.sets.all { it.weight == null })
        assert(replaced.sets.map { it.reps } == listOf(8, 7, 7))
        assert(replaced.sets.last().previous == null)
    }

    @Test
    fun `replaceExercise copies body weight from the replaced slot`() {
        val session = fullBodyA.toOverviewSession().withBodyWeightOnSets(Weight.kilograms(80))

        val actual = session.replaceExercise(
            "bench-press",
            catalogExercise("incline-db-curl"),
        )
        val replaced = actual.exercises.first()

        assert(replaced.orderedSets.all { it.bodyWeight == Weight.kilograms(80) })
        assert(
            actual.exercises.drop(1).all { exercise ->
                exercise.orderedSets.all { it.bodyWeight == Weight.kilograms(80) }
            },
        )
    }

    @Test
    fun `replaceExercise throws when the replacement is already in the session`() {
        val session = fullBodyA.toOverviewSession()
        val error = assertFailsWith<IllegalStateException> {
            session.replaceExercise("bench-press", catalogExercise("squat"))
        }
        assert(error.message == "Exercise squat is already in the session")
    }

    @Test
    fun `replaceExercise throws when replacing an exercise with itself`() {
        val session = fullBodyA.toOverviewSession()
        val error = assertFailsWith<IllegalStateException> {
            session.replaceExercise("bench-press", catalogExercise("bench-press"))
        }
        assert(error.message == "Exercise bench-press is already in the session")
    }

    @Test
    fun `replaceExercise throws when the exercise is not in the session`() {
        val session = fullBodyA.toOverviewSession()
        val error = assertFailsWith<IllegalStateException> {
            session.replaceExercise("missing", catalogExercise("incline-db-curl"))
        }
        assert(error.message == "Exercise missing is not in the session")
    }

    @Test
    fun `replaceExercise throws when the exercise is completed`() {
        val session = twoExerciseSession(
            firstState = SetState.Completed(),
            secondState = SetState.InProgress,
        )

        val error = assertFailsWith<IllegalStateException> {
            session.replaceExercise("bench-press", catalogExercise("ohp"))
        }
        assert(error.message == "Cannot replace completed exercise bench-press")
    }

    @Test
    fun `replaceExercise can swap the last remaining exercise`() {
        val session = fullBodyA.toOverviewSession().let { draft ->
            draft.copy(exercises = listOf(draft.exercises.first()))
        }

        val actual = session.replaceExercise(
            "bench-press",
            catalogExercise("incline-db-curl"),
        )

        assert(actual.exercises.single().id == "incline-db-curl")
        assert(actual.exercises.single().sets.size == 3)
        assert(actual.exercises.single().warmupSets?.size == 3)
    }

    @Test
    fun `replaceExercise starts the replacement when the old exercise was in progress`() {
        val session = fullBodyA.toWorkoutSession()

        val actual = session.replaceExercise(
            "bench-press",
            catalogExercise("incline-db-curl"),
        )

        assert(actual.exercises.first().id == "incline-db-curl")
        assert(
            checkNotNull(actual.exercises.first().warmupSets).first().setState ==
                SetState.InProgress,
        )
        assert(actual.workoutSets.count { it.setState == SetState.InProgress } == 1)
        assert(
            actual.exercises.drop(1).all { exercise ->
                exercise.orderedSets.all { it.setState == SetState.NotStated }
            },
        )
    }

    @Test
    fun `replaceExercise starts the first work set when the replacement has no warmups`() {
        val session = twoExerciseSession(
            firstState = SetState.Completed(),
            secondState = SetState.InProgress,
        )

        val actual = session.replaceExercise(
            "incline-db-curl",
            catalogExercise("ohp"),
        )
        val replaced = actual.exercises.last()

        assert(replaced.id == "ohp")
        assert(replaced.warmupSets == null)
        assert(replaced.sets.first().setState == SetState.InProgress)
        assert(actual.exercises.first().state == ExerciseState.Completed)
        assert(actual.workoutSets.count { it.setState == SetState.InProgress } == 1)
    }

    @Test
    fun `replaceExercise keeps a not started replacement not started`() {
        val session = fullBodyA.toWorkoutSession()

        val actual = session.replaceExercise(
            "seated-leg-curl",
            catalogExercise("incline-db-curl"),
        )
        val replaced = actual.exercises.first { it.id == "incline-db-curl" }

        assert(replaced.orderedSets.all { it.setState == SetState.NotStated })
        assert(
            actual.exercises.first().warmupSets!!.first().setState == SetState.InProgress,
        )
    }

    @Test
    fun `replaceExercise does not start an overview draft`() {
        val session = fullBodyA.toOverviewSession()

        val actual = session.replaceExercise(
            "bench-press",
            catalogExercise("incline-db-curl"),
        )

        assert(actual.state == WorkoutState.NotStarted)
        assert(actual.exercises.first().orderedSets.all { it.setState == SetState.NotStated })
    }

    @Test
    fun `canReplaceExercise is false for completed exercises and true for the last remaining`() {
        val session = twoExerciseSession(
            firstState = SetState.Completed(),
            secondState = SetState.InProgress,
        )
        val completed = session.exercises.first()
        val inProgress = session.exercises.last()
        val single = session.copy(exercises = listOf(inProgress))

        assert(!session.canReplaceExercise(completed))
        assert(session.canReplaceExercise(inProgress))
        assert(single.canReplaceExercise(inProgress))
        assert(
            !session.canReplaceExercise(
                inProgress.copy(exerciseDefinition = catalogExercise("ohp")),
            ),
        )
    }
}

private fun twoExerciseSession(firstState: SetState, secondState: SetState): WorkoutSession {
    val bench = catalogExercise("bench-press")
    val curl = catalogExercise("incline-db-curl")
    return WorkoutSession(
        planId = fullBodyA.id,
        planName = fullBodyA.name,
        note = null,
        exercises = listOf(
            WorkoutExercise(
                exerciseDefinition = bench,
                repRange = 8..10,
                sets = listOf(
                    ExerciseSet(bench, Weight.kilograms(50).toLoggedLoad(), 8, firstState),
                ),
            ),
            WorkoutExercise(
                exerciseDefinition = curl,
                repRange = 8..12,
                sets = listOf(
                    ExerciseSet(curl, Weight.kilograms(12).toLoggedLoad(), 8, secondState),
                ),
            ),
        ),
        startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
    )
}
