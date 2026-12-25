package dev.sanastasov.bybon.workout.domain

import dev.sanastasov.bybon.workout.data.completedAssistedExercise
import dev.sanastasov.bybon.workout.data.completedExercise
import dev.sanastasov.bybon.workout.data.completedSession
import java.time.LocalDateTime
import kotlin.test.assertFailsWith
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import org.junit.Test

class WorkoutSessionTest {

    @Test
    fun `complete first warmup completes it and makes the next warmup in progress`() {
        val session = fullBodyA.toWorkoutSession()
        val bench = session.exercises.first()

        val actual = session.completeSet(bench, 0, isWarmup = true)
        val actualBench = actual.exercises.first()
        val warmupSets = checkNotNull(actualBench.warmupSets)

        assert(warmupSets[0].setState is SetState.Completed)
        assert(warmupSets[1].setState == SetState.InProgress)
        assert(warmupSets[2].setState == SetState.NotStated)
        assert(actualBench.sets.all { it.setState == SetState.NotStated })
    }

    @Test
    fun `completing last warmup starts the first work set`() {
        val session = fullBodyA.toWorkoutSession().completeWarmups(0)

        val actual = session.completeSet(session.exercises.first(), 2, isWarmup = true)
        val bench = actual.exercises.first()

        assert(checkNotNull(bench.warmupSets).all { it.setState is SetState.Completed })
        assert(bench.sets.first().setState == SetState.InProgress)
    }

    @Test
    fun `completing last work set starts the next exercise warmup`() {
        val session = fullBodyA.toWorkoutSession()
            .completeWarmups(0)
            .completeWorkSets(0, count = 2)

        val actual = session.completeSet(session.exercises.first(), 2)
        val squat = actual.exercises[1]

        assert(actual.exercises.first().sets.all { it.setState is SetState.Completed })
        assert(checkNotNull(squat.warmupSets).first().setState == SetState.InProgress)
        assert(squat.sets.all { it.setState == SetState.NotStated })
        assert(actual.currentExerciseIndex == 1)
    }

    @Test
    fun `currentExerciseIndex is the first exercise that is not completed`() {
        val started = fullBodyA.toWorkoutSession()
        assert(started.currentExerciseIndex == 0)

        val firstDone = started.completeWarmups(0).completeWorkSets(0, count = 3)
        assert(firstDone.exercises.first().state == ExerciseState.Completed)
        assert(firstDone.currentExerciseIndex == 1)

        val completed = completedSession(
            planId = fullBodyA.id.id,
            planName = fullBodyA.name,
            startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
            exercises = listOf(completedExercise("bench-press", 50f to 8)),
        )
        assert(completed.currentExerciseIndex == null)
    }

    @Test
    fun `inProgressSet is the first warmup after start`() {
        val started = fullBodyA.toWorkoutSession()
        val bench = started.exercises.first()

        assert(started.inProgressSet == checkNotNull(bench.numberedWarmupSets).first())
    }

    @Test
    fun `inProgressSet is the first work set after completing warmups`() {
        val afterWarmups = fullBodyA.toWorkoutSession().completeWarmups(0)
        val bench = afterWarmups.exercises.first()

        assert(afterWarmups.inProgressSet == bench.numberedWorkSets.first())
    }

    @Test
    fun `inProgressSetGroup uses warmup count then work set count`() {
        val started = fullBodyA.toWorkoutSession()
        val warmupGroup = checkNotNull(started.inProgressSetGroup())
        assert(warmupGroup.set == started.inProgressSet)
        assert(warmupGroup.totalInGroup == 3)

        val afterWarmups = started.completeWarmups(0)
        val workGroup = checkNotNull(afterWarmups.inProgressSetGroup())
        assert(workGroup.set == afterWarmups.inProgressSet)
        assert(workGroup.totalInGroup == 3)
    }

    @Test
    fun `update first work set reps - first exercise - reps updated`() {
        val session = fullBodyA.toWorkoutSession()

        val actual = session.updateReps(session.exercises.first(), 0, 10)

        val expected = ExerciseSet(
            session.exercises.first().exerciseDefinition,
            Weight.kilograms(50).toLoggedLoad(),
            10,
            SetState.NotStated,
        )
        assert(actual.exercises.first().sets.first() == expected)
        assert(actual.exercises.drop(1) == session.exercises.drop(1))
    }

    @Test
    fun `remove last remaining work set is a no-op`() {
        val session = fullBodyA.toOverviewSession().let { draft ->
            draft.updateExercise(draft.exercises.first().id) { exercise ->
                exercise.copy(sets = listOf(exercise.sets.first()))
            }
        }

        val actual = session.removeLastSet(session.exercises.first())

        assert(actual.exercises.first().sets.size == 1)
        assert(actual.exercises.first().warmupSets?.size == 3)
    }

    @Test
    fun `remove last not completed work set promotes the next exercise warmup`() {
        val session = fullBodyA.toWorkoutSession()
            .completeWarmups(0)
            .completeWorkSets(0, count = 2)
        // Bench work sets: [Completed, Completed, InProgress]

        val actual = session.removeLastSet(session.exercises.first())

        assert(actual.exercises.first().sets.size == 2)
        assert(actual.workoutSets.count { it.setState == SetState.InProgress } == 1)
        assert(checkNotNull(actual.exercises[1].warmupSets).first().setState == SetState.InProgress)
    }

    @Test
    fun `toWorkoutSession attaches previous work and warmup sets from same plan history`() {
        val previous = fullBodyA.toWorkoutSession().let { session ->
            session.copy(
                exercises = session.exercises.map { exercise ->
                    exercise.copy(
                        sets = exercise.sets.mapIndexed { index, set ->
                            set.copy(
                                weight = Weight.kilograms(40 + index).toLoggedLoad(),
                                reps = 9,
                                setState = SetState.Completed(),
                            )
                        },
                        warmupSets = exercise.warmupSets?.mapIndexed { index, set ->
                            set.copy(
                                weight = Weight.kilograms(22 + index).toLoggedLoad(),
                                reps = 6,
                                setState = SetState.Completed(),
                            )
                        },
                    )
                },
                duration = kotlin.time.Duration.ZERO,
                startedAt = java.time.LocalDateTime.of(2026, 1, 1, 12, 0),
            )
        }

        val actual = fullBodyA.toWorkoutSession(previous)

        val firstSet = actual.exercises.first().sets.first()
        assert(
            firstSet.previous == PreviousSetPerformance(Weight.kilograms(40).toLoggedLoad(), 9),
        )
        assert(firstSet.weight == Weight.kilograms(40).toLoggedLoad())
        assert(firstSet.reps == 9)
        assert(
            actual.exercises.first().sets[1].previous?.weight == Weight.kilograms(
                41,
            ).toLoggedLoad(),
        )
        assert(actual.exercises.first().sets[1].weight == Weight.kilograms(41).toLoggedLoad())
        assert(actual.exercises.first().sets[1].reps == 9)
        val firstWarmup = checkNotNull(actual.exercises.first().warmupSets).first()
        assert(firstWarmup.weight == Weight.kilograms(22).toLoggedLoad())
        assert(firstWarmup.reps == 6)
        assert(
            firstWarmup.previous == PreviousSetPerformance(Weight.kilograms(22).toLoggedLoad(), 6),
        )
        assert(
            checkNotNull(
                actual.exercises.first().warmupSets,
            )[1].weight == Weight.kilograms(23).toLoggedLoad(),
        )
    }

    @Test
    fun `toWorkoutSession preserves a previous set with no load`() {
        val previous = fullBodyA.toWorkoutSession().let { session ->
            session.copy(
                exercises = session.exercises.map { exercise ->
                    if (exercise.id != "assisted-pull-ups") {
                        exercise.copy(
                            sets = exercise.sets.map { it.copy(setState = SetState.Completed()) },
                            warmupSets = exercise.warmupSets?.map {
                                it.copy(setState = SetState.Completed())
                            },
                        )
                    } else {
                        exercise.copy(
                            sets = exercise.sets.map { set ->
                                set.copy(
                                    weight = null,
                                    reps = 8,
                                    setState = SetState.Completed(),
                                )
                            },
                            warmupSets = exercise.warmupSets?.map { set ->
                                set.copy(
                                    weight = null,
                                    reps = 6,
                                    setState = SetState.Completed(),
                                )
                            },
                        )
                    }
                },
                duration = kotlin.time.Duration.ZERO,
                startedAt = java.time.LocalDateTime.of(2026, 1, 1, 12, 0),
            )
        }

        val actual = fullBodyA.toWorkoutSession(previous)
        val pullUp = actual.exercises.first { it.id == "assisted-pull-ups" }

        assert(pullUp.sets.all { it.weight == null && it.reps == 8 })
        assert(pullUp.warmupSets!!.all { it.weight == null && it.reps == 6 })
        assert(
            pullUp.sets.first().previous == PreviousSetPerformance(
                weight = null,
                reps = 8,
            ),
        )
    }

    @Test
    fun `toWorkoutSession copies last previous work set onto extra planned sets`() {
        val previous = completedSession(
            planId = fullBodyA.id.id,
            planName = fullBodyA.name,
            startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
            exercises = listOf(
                completedExercise("bench-press", 55f to 10, 55f to 9),
            ),
        )

        val actual = fullBodyA.toWorkoutSession(previous)
        val bench = actual.exercises.first { it.id == "bench-press" }

        assert(
            bench.sets.map { it.weight to it.reps } == listOf(
                Weight.kilograms(55).toLoggedLoad() to 10,
                Weight.kilograms(55).toLoggedLoad() to 9,
                Weight.kilograms(55).toLoggedLoad() to 9,
            ),
        )
        assert(
            bench.sets.map { it.previous } == listOf(
                PreviousSetPerformance(Weight.kilograms(55).toLoggedLoad(), 10),
                PreviousSetPerformance(Weight.kilograms(55).toLoggedLoad(), 9),
                null,
            ),
        )
    }

    @Test
    fun `toOverviewSession copies last previous work set onto extra planned sets`() {
        val previous = completedSession(
            planId = fullBodyA.id.id,
            planName = fullBodyA.name,
            startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
            exercises = listOf(
                completedExercise("bench-press", 55f to 10, 55f to 9),
            ),
        )

        val actual = fullBodyA.toOverviewSession(previous)
        val bench = actual.exercises.first { it.id == "bench-press" }

        assert(
            bench.sets.map { it.weight to it.reps } == listOf(
                Weight.kilograms(55).toLoggedLoad() to 10,
                Weight.kilograms(55).toLoggedLoad() to 9,
                Weight.kilograms(55).toLoggedLoad() to 9,
            ),
        )
        assert(bench.sets.last().previous == null)
        assert(actual.state == WorkoutState.NotStarted)
    }

    @Test
    fun `toWorkoutSession copies last previous warmup onto extra planned warmups`() {
        val previous = fullBodyA.toWorkoutSession().let { session ->
            session.copy(
                exercises = session.exercises.map { exercise ->
                    if (exercise.id != "bench-press") {
                        exercise.copy(
                            sets = exercise.sets.map { it.copy(setState = SetState.Completed()) },
                            warmupSets = exercise.warmupSets?.map {
                                it.copy(setState = SetState.Completed())
                            },
                        )
                    } else {
                        exercise.copy(
                            warmupSets = listOf(
                                ExerciseSet(
                                    exercise.exerciseDefinition,
                                    Weight.kilograms(30).toLoggedLoad(),
                                    8,
                                    SetState.Completed(),
                                ),
                                ExerciseSet(
                                    exercise.exerciseDefinition,
                                    Weight.kilograms(40).toLoggedLoad(),
                                    4,
                                    SetState.Completed(),
                                ),
                            ),
                            sets = exercise.sets.map { it.copy(setState = SetState.Completed()) },
                        )
                    }
                },
                duration = kotlin.time.Duration.ZERO,
                startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
            )
        }

        val actual = fullBodyA.toWorkoutSession(previous)
        val warmups = checkNotNull(actual.exercises.first().warmupSets)

        assert(warmups.size == 3)
        assert(
            warmups.map { it.weight to it.reps } == listOf(
                Weight.kilograms(30).toLoggedLoad() to 8,
                Weight.kilograms(40).toLoggedLoad() to 4,
                Weight.kilograms(40).toLoggedLoad() to 4,
            ),
        )
        assert(warmups.last().previous == null)
    }

    @Test
    fun `toWorkoutSession copies a previous set with no load onto extra planned sets`() {
        val previous = completedSession(
            planId = fullBodyA.id.id,
            planName = fullBodyA.name,
            startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
            exercises = listOf(
                completedAssistedExercise("assisted-pull-ups", 80f, null to 8, null to 7),
            ),
        )

        val actual = fullBodyA.toWorkoutSession(previous)
        val pullUp = actual.exercises.first { it.id == "assisted-pull-ups" }

        assert(pullUp.sets.all { it.weight == null })
        assert(pullUp.sets.map { it.reps } == listOf(8, 7, 7))
        assert(pullUp.sets.last().previous == null)
    }

    @Test
    fun `toWorkoutSession copies plan description and exercise notes`() {
        val plan = fullBodyA.copy(
            sets = fullBodyA.sets.mapIndexed { index, exercise ->
                if (index == 0) exercise.copy(notes = listOf("Cue: elbows in")) else exercise
            },
        )

        val actual = plan.toWorkoutSession()

        assert(actual.note == fullBodyA.description)
        assert(actual.exercises.first().notes == listOf("Cue: elbows in"))
        assert(actual.exercises.drop(1).all { it.notes.isEmpty() })
    }

    @Test
    fun `toOverviewSession clears in-progress sets and keeps previous performance`() {
        val previous = fullBodyA.toWorkoutSession().let { session ->
            session.copy(
                exercises = session.exercises.map { exercise ->
                    exercise.copy(
                        sets = exercise.sets.map { set ->
                            set.copy(
                                weight = Weight.kilograms(40).toLoggedLoad(),
                                reps = 9,
                                setState = SetState.Completed(),
                            )
                        },
                        warmupSets = exercise.warmupSets?.map { set ->
                            set.copy(setState = SetState.Completed())
                        },
                    )
                },
                duration = kotlin.time.Duration.ZERO,
                startedAt = java.time.LocalDateTime.of(2026, 1, 1, 12, 0),
            )
        }

        val actual = fullBodyA.toOverviewSession(previous)

        assert(actual.state == WorkoutState.NotStarted)
        assert(actual.workoutSets.none { it.setState == SetState.InProgress })
        assert(actual.exercises.first().sets.first().weight == Weight.kilograms(40).toLoggedLoad())
        assert(actual.exercises.first().sets.first().reps == 9)
        assert(
            actual.exercises.first().sets.first().previous == PreviousSetPerformance(
                Weight.kilograms(40).toLoggedLoad(),
                9,
            ),
        )
    }

    @Test
    fun `remove last set on overview draft does not start another set`() {
        val overview = fullBodyA.toOverviewSession()

        val actual = overview.removeLastSet(overview.exercises.first())

        assert(actual.exercises.first().sets.size == 2)
        assert(actual.exercises.first().warmupSets?.size == 3)
        assert(actual.workoutSets.none { it.setState == SetState.InProgress })
    }

    @Test
    fun `remove last warmup drops it without converting to a work set`() {
        val overview = fullBodyA.toOverviewSession()

        val actual = overview.removeLastWarmupSet(overview.exercises.first())
        val bench = actual.exercises.first()

        assert(bench.warmupSets?.size == 2)
        assert(bench.sets.size == 3)
        assert(actual.workoutSets.none { it.setState == SetState.InProgress })
    }

    @Test
    fun `remove last remaining warmup leaves warmup sets null`() {
        val overview = fullBodyB.toOverviewSession()
        val splitSquat = overview.exercises.first { it.id == "bulgarian-split-squat" }
        assert(splitSquat.warmupSets?.size == 1)

        val actual = overview.removeLastWarmupSet(splitSquat)
        val updated = actual.exercises.first { it.id == "bulgarian-split-squat" }

        assert(updated.warmupSets == null)
        assert(updated.sets.size == 3)
    }

    @Test
    fun `remove last warmup promotes the next set when it was in progress`() {
        val session = fullBodyA.toWorkoutSession()
        val bench = session.exercises.first()
        val afterFirst = session.completeSet(bench, 0, isWarmup = true)
        val afterSecond = afterFirst.completeSet(afterFirst.exercises.first(), 1, isWarmup = true)
        assert(afterSecond.exercises.first().warmupSets!![2].setState == SetState.InProgress)

        val actual = afterSecond.removeLastWarmupSet(afterSecond.exercises.first())
        val updated = actual.exercises.first()

        assert(updated.warmupSets?.size == 2)
        assert(updated.warmupSets!!.all { it.setState is SetState.Completed })
        assert(updated.sets.first().setState == SetState.InProgress)
    }

    @Test
    fun `resetTo restores the previous overview draft`() {
        val previous = fullBodyA.toOverviewSession()
        val increased = previous.adjustAll(increase = true)

        val actual = increased.resetTo(previous)

        assert(actual == previous)
    }

    @Test
    fun `resetExercise restores only that exercise from the previous draft`() {
        val previous = fullBodyA.toOverviewSession()
        val increased = previous.adjustAll(increase = true)

        val actual = increased.resetExercise(increased.exercises.first(), previous)

        assert(actual.exercises.first() == previous.exercises.first())
        assert(actual.exercises.drop(1) == increased.exercises.drop(1))
    }

    @Test
    fun `resetSetToPrevious restores weight and reps from previous performance`() {
        val session = fullBodyA.toOverviewSession().let { draft ->
            draft.copy(
                exercises = draft.exercises.map { exercise ->
                    exercise.copy(
                        sets = exercise.sets.mapIndexed { index, set ->
                            set.copy(
                                weight = Weight.kilograms(60).toLoggedLoad(),
                                reps = 10,
                                previous = PreviousSetPerformance(
                                    Weight.kilograms(40 + index).toLoggedLoad(),
                                    9,
                                ),
                            )
                        },
                    )
                },
            )
        }

        val actual = session.resetSetToPrevious(session.exercises.first(), 0, isWarmup = false)

        assert(actual.exercises.first().sets.first().weight == Weight.kilograms(40).toLoggedLoad())
        assert(actual.exercises.first().sets.first().reps == 9)
        assert(actual.exercises.first().sets[1].weight == Weight.kilograms(60).toLoggedLoad())
    }

    @Test
    fun `resetExerciseToPrevious restores all sets with previous performance`() {
        val session = fullBodyA.toOverviewSession().let { draft ->
            draft.copy(
                exercises = draft.exercises.map { exercise ->
                    exercise.copy(
                        sets = exercise.sets.map { set ->
                            set.copy(
                                weight = Weight.kilograms(60).toLoggedLoad(),
                                reps = 10,
                                previous = PreviousSetPerformance(
                                    Weight.kilograms(40).toLoggedLoad(),
                                    9,
                                ),
                            )
                        },
                    )
                },
            )
        }

        val actual = session.resetExerciseToPrevious(session.exercises.first())

        assert(
            actual.exercises.first().sets.all {
                it.weight == Weight.kilograms(
                    40,
                ).toLoggedLoad() && it.reps == 9
            },
        )
        assert(actual.exercises[1].sets.first().weight == Weight.kilograms(60).toLoggedLoad())
    }

    @Test
    fun `weight formats whole kilos one decimal and two decimal values`() {
        assert(Weight.kilograms(50).kilograms == "50")
        assert(Weight.kilograms(52.5f).kilograms == "52.5")
        assert(Weight.kilograms(50.50f) == Weight.kilograms(50.5f))
        assert(Weight.kilograms(50.50f).kilograms == "50.5")
        assert(Weight.parseString("50.50").kilograms == "50.5")
        assert(Weight.kilograms(50.25f).kilograms == "50.25")
        assert(Weight.kilograms(74.48f).kilograms == "74.48")
        assertFailsWith<IllegalArgumentException> { Weight.kilograms(0) }
        assertFailsWith<IllegalArgumentException> { Weight.kilograms(0f) }
        assertFailsWith<IllegalArgumentException> { Weight.kilograms(-2.5f) }
        assert(Weight.kilogramsOrNull(0f) == null)
        assertFailsWith<IllegalArgumentException> {
            Weight.kilograms(2.5f) - Weight.kilograms(2.5f)
        }
    }

    @Test
    fun `estimated one RM is a Weight`() {
        val set = ExerciseSet(
            catalogExercise("bench-press"),
            Weight.kilograms(60).toLoggedLoad(),
            8,
            SetState.Completed(),
        )
        assert(set.oneRm == Weight.kilograms(estimateOneRmKg(60f, 8)))
        assert(set.oneRm?.kilograms == "74.48")
    }

    @Test
    fun `estimated one RM is null when the set has no load`() {
        val set = ExerciseSet(
            catalogExercise("assisted-pull-ups"),
            null,
            8,
            SetState.Completed(),
        )
        assert(set.oneRm == null)
    }

    @Test
    fun `estimated assisted one RM uses body weight when assist is omitted`() {
        val set = ExerciseSet(
            catalogExercise("assisted-pull-ups"),
            null,
            8,
            SetState.Completed(),
            bodyWeight = Weight.kilograms(80),
        )
        assert(set.oneRm == Weight.kilograms(estimateOneRmKg(80f, 8)))
    }

    @Test
    fun `toWorkoutSession leaves assisted loads empty`() {
        val session = fullBodyA.toWorkoutSession()
        val pullUp = session.exercises.first { it.id == "assisted-pull-ups" }
        assert(pullUp.warmupSets!!.all { it.weight == null })
        assert(pullUp.sets.all { it.weight == null })
    }

    @Test
    fun `add set still adds a work set after warmups`() {
        val session = fullBodyA.toOverviewSession()

        val actual = session.addSet(session.exercises.first())
        val bench = actual.exercises.first()

        assert(bench.warmupSets?.size == 3)
        assert(bench.sets.size == 4)
    }

    @Test
    fun `toWorkoutSession seeds planned warmup weights`() {
        val session = fullBodyA.toWorkoutSession()
        val bench = session.exercises.first()

        val warmupSets = checkNotNull(bench.warmupSets)
        assert(warmupSets.size == 3)
        assert(
            warmupSets.map { it.weight } == listOf(
                Weight.kilograms(20).toLoggedLoad(),
                Weight.kilograms(20).toLoggedLoad(),
                Weight.kilograms(20).toLoggedLoad(),
            ),
        )
        assert(warmupSets.map { it.reps } == listOf(8, 4, 3))
        assert(warmupSets.first().setState == SetState.InProgress)
        assert(bench.sets.all { it.setState == SetState.NotStated })
        assert(session.exercises.first { it.id == "seated-leg-curl" }.warmupSets == null)
    }

    @Test
    fun `numbered sets expose warmup and work indexes`() {
        val bench = fullBodyA.toWorkoutSession().exercises.first()
        val legCurl = fullBodyA.toWorkoutSession().exercises.first { it.id == "seated-leg-curl" }

        assert(
            checkNotNull(bench.numberedWarmupSets).map { it.isWarmup to it.index } ==
                listOf(true to 0, true to 1, true to 2),
        )
        assert(bench.numberedWorkSets.map { it.workSetNumber } == listOf(1, 2, 3))
        assert(legCurl.numberedWarmupSets == null)
        assert(legCurl.numberedWorkSets.size == legCurl.sets.size)
    }

    @Test
    fun `default rest follows mechanic`() {
        assert(catalogExercise("bench-press").defaultRest == 2.minutes)
        assert(catalogExercise("squat").defaultRest == 2.minutes)
        assert(catalogExercise("romanian-deadlift").defaultRest == 2.minutes)
        assert(catalogExercise("face-pull").defaultRest == 2.minutes)
        assert(catalogExercise("db-skull-crusher").defaultRest == 1.minutes)
        assert(catalogExercise("incline-db-curl").defaultRest == 1.minutes)
        assert(catalogExercise("seated-leg-curl").defaultRest == 1.minutes)
        assert(catalogExercise("leg-extension").defaultRest == 1.minutes)
        assert(
            ExerciseDefinition(
                "custom",
                "Custom",
                BodyPart.UpperArms,
                Equipment.Dumbbell,
            ).defaultRest == 90.seconds,
        )
        assert(2.minutes.formatRestClock() == "2:00")
        assert(90.seconds.formatRestClock() == "1:30")
        assert(1.minutes.formatRestClock() == "1:00")
    }

    @Test
    fun `toWorkoutSession copies plan rest onto each exercise`() {
        val session = fullBodyA.toWorkoutSession()

        assert(
            session.exercises.map { it.id to it.restAfterWorkSet } == listOf(
                "bench-press" to 2.minutes,
                "squat" to 2.minutes,
                "assisted-pull-ups" to 2.minutes,
                "seated-leg-curl" to 1.minutes,
                "dumbbell-upright-row" to 2.minutes,
                "db-skull-crusher" to 1.minutes,
            ),
        )
    }

    @Test
    fun `toWorkoutSession takes previous performance from the last time that exercise was logged`() {
        val olderSamePlan = completedSession(
            planId = fullBodyA.id.id,
            planName = fullBodyA.name,
            startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
            exercises = listOf(
                completedExercise("bench-press", 40f to 9, 40f to 9, 40f to 9),
            ),
        )
        val latestSamePlanWithoutBench = completedSession(
            planId = fullBodyA.id.id,
            planName = fullBodyA.name,
            startedAt = LocalDateTime.of(2026, 8, 1, 12, 0),
            exercises = listOf(
                completedExercise("squat", 80f to 8, 80f to 8, 80f to 8),
            ),
        )
        val otherPlanBench = completedSession(
            planId = fullBodyB.id.id,
            planName = fullBodyB.name,
            startedAt = LocalDateTime.of(2026, 8, 13, 12, 0),
            exercises = listOf(
                completedExercise("bench-press", 55f to 7, 55f to 6, 55f to 5),
            ),
        )

        val actual = fullBodyA.toWorkoutSession(
            previousHistory = listOf(
                olderSamePlan,
                latestSamePlanWithoutBench,
                otherPlanBench,
            ),
        )

        val bench = actual.exercises.first { it.id == "bench-press" }
        assert(
            bench.sets[0].previous == PreviousSetPerformance(
                Weight.kilograms(55).toLoggedLoad(),
                7,
            ),
        )
        assert(bench.sets[0].weight == Weight.kilograms(55).toLoggedLoad())
        assert(bench.sets[0].reps == 7)
        assert(
            bench.sets[2].previous == PreviousSetPerformance(
                Weight.kilograms(55).toLoggedLoad(),
                5,
            ),
        )
        val squat = actual.exercises.first { it.id == "squat" }
        assert(
            squat.sets.first().previous == PreviousSetPerformance(
                Weight.kilograms(80).toLoggedLoad(),
                8,
            ),
        )
        assert(squat.sets.first().weight == Weight.kilograms(80).toLoggedLoad())
    }

    @Test
    fun `toWorkoutSession has no previous when the exercise was never logged`() {
        val squatOnly = completedSession(
            planId = fullBodyA.id.id,
            planName = fullBodyA.name,
            startedAt = LocalDateTime.of(2026, 8, 1, 12, 0),
            exercises = listOf(
                completedExercise("squat", 80f to 8, 80f to 8, 80f to 8),
            ),
        )

        val actual = fullBodyA.toWorkoutSession(previousHistory = listOf(squatOnly))
        val bench = actual.exercises.first { it.id == "bench-press" }

        assert(bench.sets.all { it.previous == null })
        assert(bench.sets.all { it.weight == Weight.kilograms(50).toLoggedLoad() })
    }

    @Test
    fun `toWorkoutSession ignores draft history when attaching previous`() {
        val completed = completedSession(
            planId = fullBodyA.id.id,
            planName = fullBodyA.name,
            startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
            exercises = listOf(
                completedExercise("bench-press", 40f to 9, 40f to 9, 40f to 9),
            ),
        )
        val draft = fullBodyA.toOverviewSession().let { session ->
            session.copy(
                exercises = session.exercises.map { exercise ->
                    exercise.copy(
                        sets = exercise.sets.map {
                            it.copy(weight = Weight.kilograms(99).toLoggedLoad(), reps = 1)
                        },
                    )
                },
                startedAt = LocalDateTime.of(2026, 2, 1, 12, 0),
            )
        }

        val actual = fullBodyA.toWorkoutSession(previousHistory = listOf(completed, draft))
        val bench = actual.exercises.first { it.id == "bench-press" }

        assert(
            bench.sets[0].previous == PreviousSetPerformance(
                Weight.kilograms(40).toLoggedLoad(),
                9,
            ),
        )
        assert(bench.sets[0].weight == Weight.kilograms(40).toLoggedLoad())
        assert(bench.sets[0].reps == 9)
    }

    @Test
    fun `toWorkoutSession ignores in-progress history when attaching previous`() {
        val inProgress = fullBodyA.toWorkoutSession().let { session ->
            session.copy(
                exercises = session.exercises.map { exercise ->
                    exercise.copy(
                        sets = exercise.sets.map {
                            it.copy(weight = Weight.kilograms(99).toLoggedLoad(), reps = 1)
                        },
                    )
                },
            )
        }

        val actual = fullBodyA.toWorkoutSession(previousHistory = listOf(inProgress))
        val bench = actual.exercises.first { it.id == "bench-press" }

        assert(bench.sets.all { it.previous == null })
        assert(bench.sets.all { it.weight == Weight.kilograms(50).toLoggedLoad() })
    }
}

private fun WorkoutSession.completeWarmups(exerciseIndex: Int): WorkoutSession {
    val warmupCount = exercises[exerciseIndex].warmupSets?.size ?: 0
    return (0 until warmupCount).fold(this) { session, index ->
        session.completeSet(session.exercises[exerciseIndex], index, isWarmup = true)
    }
}

private fun WorkoutSession.completeWorkSets(exerciseIndex: Int, count: Int): WorkoutSession =
    (0 until count).fold(this) { session, index ->
        session.completeSet(session.exercises[exerciseIndex], index)
    }
