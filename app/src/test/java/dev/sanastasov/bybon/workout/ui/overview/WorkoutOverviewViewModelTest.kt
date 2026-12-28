package dev.sanastasov.bybon.workout.ui.overview

import app.cash.turbine.test
import dev.sanastasov.bybon.test.BackgroundFailures
import dev.sanastasov.bybon.workout.data.FakeWorkoutsRepository
import dev.sanastasov.bybon.workout.data.completedExercise
import dev.sanastasov.bybon.workout.data.completedSession
import dev.sanastasov.bybon.workout.domain.PreviousSetPerformance
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.catalogExercise
import dev.sanastasov.bybon.workout.domain.catalogExercises
import dev.sanastasov.bybon.workout.domain.formatRestClock
import dev.sanastasov.bybon.workout.domain.fullBodyA
import dev.sanastasov.bybon.workout.domain.fullBodyB
import dev.sanastasov.bybon.workout.domain.toLoggedLoad
import dev.sanastasov.bybon.workout.domain.toWorkoutSession
import dev.sanastasov.bybon.workout.ui.session.StartMode
import java.time.LocalDateTime
import kotlin.test.assertFailsWith
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WorkoutOverviewViewModelTest {

    @Test
    fun `starting an untouched overview asks for a new session`() = runTest {
        val repository = FakeWorkoutsRepository(initialPlans = listOf(fullBodyA))
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.first { it != null }
        viewModel.onAction(WorkoutOverviewAction.OnStartWorkout)

        assert(
            viewModel.effects.first() == WorkoutOverviewEffect.NavigateToSession(StartMode.Create),
        )
        assert(repository.workoutSessions().first().isEmpty())
    }

    @Test
    fun `adjustments stay in memory until start persists the session`() = runTest {
        val repository = FakeWorkoutsRepository(initialPlans = listOf(fullBodyA))
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!
            assert(repository.workoutSessions().first().isEmpty())
            assert(draft.workoutSets.none { it.setState == SetState.InProgress })

            viewModel.onAction(WorkoutOverviewAction.OnIncreaseWorkout)
            val increased = awaitItem()!!
            assert(repository.workoutSessions().first().isEmpty())
            assert(
                increased.exercises.first().sets.first().reps ==
                    draft.exercises.first().sets.first().reps + 1,
            )
            assert(
                increased.exercises.first().sets.first().oneRm!! >
                    draft.exercises.first().sets.first().oneRm!!,
            )
            assert(
                increased.exercises.first().sets.all {
                    it.weight == increased.exercises.first().sets.first().weight
                },
            )

            viewModel.onAction(WorkoutOverviewAction.OnStartWorkout)
            assert(
                viewModel.effects.first() ==
                    WorkoutOverviewEffect.NavigateToSession(StartMode.StartDraft),
            )
            val saved = repository.workoutSessions().first().single()
            assert(saved.state is WorkoutState.NotStarted)
            assert(saved.workoutSets.none { it.setState == SetState.InProgress })
            assert(
                saved.exercises.first().sets.first().reps ==
                    increased.exercises.first().sets.first().reps,
            )
            assert(saved.exercises.first().warmupSets?.size == 3)
            assert(draft.previousDate == null)
            assert(increased.previousDate == null)
        }
    }

    @Test
    fun `converting set one to warmup stays in memory until start`() = runTest {
        val repository = FakeWorkoutsRepository(initialPlans = listOf(fullBodyA))
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!
            assert(draft.exercises.first().warmupSets?.size == 3)
            assert(draft.exercises.first().sets.size == 3)

            viewModel.onAction(WorkoutOverviewAction.OnConvertToWarmup(draft.exercises.first()))
            val converted = awaitItem()!!
            assert(repository.workoutSessions().first().isEmpty())
            assert(converted.exercises.first().warmupSets?.size == 4)
            assert(converted.exercises.first().sets.size == 2)

            viewModel.onAction(
                WorkoutOverviewAction.OnConvertToWorkSet(converted.exercises.first()),
            )
            val restored = awaitItem()!!
            assert(restored.exercises.first().warmupSets?.size == 3)
            assert(restored.exercises.first().sets.size == 3)

            viewModel.onAction(WorkoutOverviewAction.OnAddSet(restored.exercises.first()))
            val added = awaitItem()!!
            assert(added.exercises.first().warmupSets?.size == 3)
            assert(added.exercises.first().sets.size == 4)

            viewModel.onAction(WorkoutOverviewAction.RemoveLastSet(added.exercises.first()))
            val removed = awaitItem()!!
            assert(removed.exercises.first().sets.size == 3)
            assert(removed.exercises.first().warmupSets?.size == 3)

            viewModel.onAction(WorkoutOverviewAction.RemoveLastWarmupSet(removed.exercises.first()))
            val droppedWarmup = awaitItem()!!
            assert(droppedWarmup.exercises.first().warmupSets?.size == 2)
            assert(droppedWarmup.exercises.first().sets.size == 3)
        }
    }

    @Test
    fun `overview work previous stays aligned after dropping a warmup`() = runTest {
        val previous = fullBodyA.toWorkoutSession().let { session ->
            session.copy(
                exercises = session.exercises.map { exercise ->
                    exercise.copy(
                        sets = exercise.sets.mapIndexed { index, set ->
                            set.copy(
                                weight = Weight.kilograms(80 + index).toLoggedLoad(),
                                reps = 8 + index,
                                setState = SetState.Completed(),
                            )
                        },
                        warmupSets = exercise.warmupSets?.mapIndexed { index, set ->
                            set.copy(
                                weight = Weight.kilograms(20 + index).toLoggedLoad(),
                                reps = 8,
                                setState = SetState.Completed(),
                            )
                        },
                    )
                },
                startedAt = LocalDateTime.of(2026, 10, 1, 12, 0),
                duration = Duration.ZERO,
            )
        }
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialSessions = listOf(previous),
        )
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!
            val bench = draft.exercises.first()
            assert(bench.warmupSets?.size == 3)
            assert(bench.sets.size == 3)

            viewModel.onAction(WorkoutOverviewAction.OnConvertToWorkSet(bench))
            val converted = awaitItem()!!
            viewModel.onAction(WorkoutOverviewAction.RemoveLastSet(converted.exercises.first()))
            val reduced = awaitItem()!!
            val updated = reduced.exercises.first()

            assert(updated.warmupSets?.size == 2)
            assert(updated.sets.size == 3)
            assert(
                updated.sets.map { it.previous } == listOf(
                    PreviousSetPerformance(Weight.kilograms(80).toLoggedLoad(), 8),
                    PreviousSetPerformance(Weight.kilograms(81).toLoggedLoad(), 9),
                    PreviousSetPerformance(Weight.kilograms(82).toLoggedLoad(), 10),
                ),
            )
        }
    }

    @Test
    fun `reset restores previous performance at exercise and set level`() = runTest {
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
                startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
                duration = Duration.ZERO,
            )
        }
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialSessions = listOf(previous),
        )
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!

            viewModel.onAction(WorkoutOverviewAction.OnIncreaseExercise(draft.exercises.first()))
            val exerciseIncreased = awaitItem()!!
            assert(exerciseIncreased.exercises.first() != draft.exercises.first())
            assert(exerciseIncreased.exercises.drop(1) == draft.exercises.drop(1))

            viewModel.onAction(
                WorkoutOverviewAction.OnResetExercise(exerciseIncreased.exercises.first()),
            )
            val exerciseReset = awaitItem()!!
            assert(exerciseReset.exercises.first().sets == draft.exercises.first().sets)

            viewModel.onAction(WorkoutOverviewAction.OnIncreaseExercise(draft.exercises.first()))
            val increasedAgain = awaitItem()!!
            viewModel.onAction(
                WorkoutOverviewAction.OnResetSet(
                    increasedAgain.exercises.first(),
                    index = 0,
                    isWarmup = false,
                ),
            )
            val setReset = awaitItem()!!
            assert(
                setReset.exercises.first().sets.first().weight == Weight.kilograms(
                    40,
                ).toLoggedLoad(),
            )
            assert(setReset.exercises.first().sets.first().reps == 9)
            assert(draft.previousDate == "Previous: 1 Jan 2026")
            assert(setReset.previousDate == "Previous: 1 Jan 2026")
        }
    }

    @Test
    fun `reset restores the last completed session after increasing`() = runTest {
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
                startedAt = LocalDateTime.of(2026, 1, 1, 12, 0),
                duration = Duration.ZERO,
            )
        }
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialSessions = listOf(previous),
        )
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!
            assert(
                draft.exercises.first().sets.first().weight == Weight.kilograms(40).toLoggedLoad(),
            )
            assert(draft.exercises.first().sets.first().reps == 9)

            viewModel.onAction(WorkoutOverviewAction.OnIncreaseWorkout)
            val increased = awaitItem()!!
            assert(increased.exercises.first().sets.first() != draft.exercises.first().sets.first())

            viewModel.onAction(
                WorkoutOverviewAction.OnResetExercise(increased.exercises.first()),
            )
            val reset = awaitItem()!!
            assert(
                reset.exercises.first().sets.first().weight == Weight.kilograms(40).toLoggedLoad(),
            )
            assert(reset.exercises.first().sets.first().reps == 9)
        }
    }

    @Test
    fun `overview session exposes rest timers on work sets only`() = runTest {
        val repository = FakeWorkoutsRepository(initialPlans = listOf(fullBodyA))
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!
            assert(draft.exercises.first().restAfterWorkSet == 2.minutes)
            assert(draft.exercises.first().restAfterWorkSet.formatRestClock() == "2:00")
            assert(
                draft.exercises.first {
                    it.id == "seated-leg-curl"
                }.restAfterWorkSet.formatRestClock() ==
                    "1:00",
            )
            assert(
                draft.exercises.first {
                    it.id == "db-skull-crusher"
                }.restAfterWorkSet.formatRestClock() ==
                    "1:00",
            )
            assert(draft.exercises.first().warmupSets != null)
        }
    }

    @Test
    fun `moving an exercise stays in memory until start persists the session`() = runTest {
        val repository = FakeWorkoutsRepository(initialPlans = listOf(fullBodyA))
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!
            assert(draft.exercises.map { it.id }.take(2) == listOf("bench-press", "squat"))

            viewModel.onAction(WorkoutOverviewAction.OnMoveExerciseDown(draft.exercises.first()))
            val moved = awaitItem()!!
            assert(moved.exercises.map { it.id }.take(2) == listOf("squat", "bench-press"))
            assert(moved.exercises.drop(2) == draft.exercises.drop(2))
            assert(repository.workoutSessions().first().isEmpty())
            assert(
                repository.workoutPlans().first().single().sets.map { it.exercise.id }.take(2) ==
                    listOf("bench-press", "squat"),
            )

            viewModel.onAction(WorkoutOverviewAction.OnStartWorkout)
            assert(
                viewModel.effects.first() ==
                    WorkoutOverviewEffect.NavigateToSession(StartMode.StartDraft),
            )
            val saved = repository.workoutSessions().first().single()
            assert(saved.exercises.map { it.id }.take(2) == listOf("squat", "bench-press"))
            assert(saved.workoutSets.none { it.setState == SetState.InProgress })
            assert(
                saved.exercises.first { it.id == "bench-press" }
                    .warmupSets!!
                    .all { it.setState == SetState.NotStated },
            )
            assert(
                repository.workoutPlans().first().single().sets.map { it.exercise.id }.take(2) ==
                    listOf("bench-press", "squat"),
            )
        }
    }

    @Test
    fun `add exercise opens the library with session exercise ids`() = runTest {
        val viewModel = overviewViewModel(
            fullBodyA.id,
            FakeWorkoutsRepository(initialPlans = listOf(fullBodyA)),
            backgroundScope,
        )

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!

            viewModel.onAction(WorkoutOverviewAction.OnAddExercise)

            assert(
                viewModel.effects.first() == WorkoutOverviewEffect.OpenExerciseLibrary(
                    draft.exercises.map { it.id },
                ),
            )
        }
    }

    @Test
    fun `opening details emits the exercise id`() = runTest {
        val viewModel = overviewViewModel(
            fullBodyA.id,
            FakeWorkoutsRepository(initialPlans = listOf(fullBodyA)),
            backgroundScope,
        )

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!

            viewModel.onAction(
                WorkoutOverviewAction.OnOpenExerciseDetails(draft.exercises.first().id),
            )

            assert(
                viewModel.effects.first() == WorkoutOverviewEffect.OpenExerciseDetails(
                    draft.exercises.first().id,
                ),
            )
        }
    }

    @Test
    fun `replace exercise opens the library with session ids and the target id`() = runTest {
        val viewModel = overviewViewModel(
            fullBodyA.id,
            FakeWorkoutsRepository(initialPlans = listOf(fullBodyA)),
            backgroundScope,
        )

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!

            viewModel.onAction(
                WorkoutOverviewAction.OnReplaceExercise(draft.exercises.first()),
            )

            assert(
                viewModel.effects.first() == WorkoutOverviewEffect.OpenExerciseLibrary(
                    existingExerciseIds = draft.exercises.map { it.id },
                    replaceExerciseId = "bench-press",
                ),
            )
        }
    }

    @Test
    fun `picked replacement stays in memory until start and rematches previous`() = runTest {
        val previousCurl = completedSession(
            planId = fullBodyB.id.id,
            planName = fullBodyB.name,
            startedAt = LocalDateTime.of(2026, 8, 13, 18, 0),
            exercises = listOf(
                completedExercise("incline-db-curl", 12f to 10, 12f to 9, 12f to 8),
            ),
        )
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialSessions = listOf(previousCurl),
            initialExercises = catalogExercises,
        )
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!
            val original = draft.exercises.first()

            viewModel.onAction(
                WorkoutOverviewAction.OnExercisePicked(
                    "incline-db-curl",
                    replaceExerciseId = "bench-press",
                ),
            )
            val updated = awaitItem()!!
            val replaced = updated.exercises.first()
            assert(replaced.id == "incline-db-curl")
            assert(replaced.sets.size == original.sets.size)
            assert(replaced.warmupSets?.size == original.warmupSets?.size)
            assert(replaced.repRange == original.repRange)
            assert(updated.exercises.drop(1).map { it.id } == draft.exercises.drop(1).map { it.id })
            assert(updated.exercises.none { it.id == "bench-press" })
            assert(
                replaced.sets[0].previous == PreviousSetPerformance(
                    Weight.kilograms(12).toLoggedLoad(),
                    10,
                ),
            )
            assert(replaced.sets[0].weight == Weight.kilograms(12).toLoggedLoad())
            assert(repository.workoutSessions().first() == listOf(previousCurl))
            assert(repository.workoutPlans().first() == listOf(fullBodyA))

            viewModel.onAction(WorkoutOverviewAction.OnStartWorkout)
            assert(
                viewModel.effects.first() ==
                    WorkoutOverviewEffect.NavigateToSession(StartMode.StartDraft),
            )
            val saved = repository.workoutSessions().first { sessions ->
                sessions.any { it.isDraft }
            }.first { it.isDraft }
            assert(saved.exercises.first().id == "incline-db-curl")
            assert(repository.workoutPlans().first() == listOf(fullBodyA))
        }
    }

    @Test
    fun `picked exercise stays in memory until start and does not change the plan`() = runTest {
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialExercises = catalogExercises,
        )
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!

            viewModel.onAction(WorkoutOverviewAction.OnExercisePicked("incline-db-curl"))
            val added = awaitItem()!!
            assert(added.exercises.last().id == "incline-db-curl")
            assert(added.exercises.last().sets.size == 3)
            assert(added.exercises.last().warmupSets == null)
            assert(added.exercises.last().repRange == 8..12)
            assert(added.exercises.dropLast(1) == draft.exercises)
            assert(repository.workoutSessions().first().isEmpty())
            assert(repository.workoutPlans().first() == listOf(fullBodyA))

            viewModel.onAction(WorkoutOverviewAction.OnStartWorkout)
            assert(
                viewModel.effects.first() ==
                    WorkoutOverviewEffect.NavigateToSession(StartMode.StartDraft),
            )
            val saved = repository.workoutSessions().first().single()
            assert(saved.exercises.last().id == "incline-db-curl")
            assert(saved.exercises.last().sets.all { it.setState == SetState.NotStated })
            assert(repository.workoutPlans().first() == listOf(fullBodyA))
        }
    }

    @Test
    fun `picked exercise previous performance comes from the last time it was logged`() = runTest {
        val previousCurl = completedSession(
            planId = fullBodyB.id.id,
            planName = fullBodyB.name,
            startedAt = LocalDateTime.of(2026, 8, 13, 18, 0),
            exercises = listOf(
                completedExercise("incline-db-curl", 12f to 10, 12f to 9, 12f to 8),
            ),
        )
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialSessions = listOf(previousCurl),
            initialExercises = catalogExercises,
        )
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            awaitItem()!!
            viewModel.onAction(WorkoutOverviewAction.OnExercisePicked("incline-db-curl"))
            val added = awaitItem()!!
            val curl = added.exercises.last()
            assert(
                curl.sets[0].previous == PreviousSetPerformance(
                    Weight.kilograms(12).toLoggedLoad(),
                    10,
                ),
            )
            assert(curl.sets[0].weight == Weight.kilograms(12).toLoggedLoad())
            assert(curl.sets.map { it.reps } == listOf(10, 9, 8))
            assert(added.previousDate == null)
        }
    }

    @Test
    fun `picked exercise is applied even if received before the draft loads`() = runTest {
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialExercises = catalogExercises,
        )
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.onAction(WorkoutOverviewAction.OnExercisePicked("incline-db-curl"))

        viewModel.uiState.test {
            assert(awaitItem() == null)
            var session = awaitItem()!!
            if (session.exercises.none { it.id == "incline-db-curl" }) {
                session = awaitItem()!!
            }
            assert(session.exercises.last().id == "incline-db-curl")
            assert(repository.workoutPlans().first() == listOf(fullBodyA))
        }
    }

    @Test
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun `picked exercise is applied after overview collectors unsubscribe`() = runTest {
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialExercises = catalogExercises,
        )
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            awaitItem()
        }
        advanceTimeBy(6_000)

        viewModel.onAction(WorkoutOverviewAction.OnExercisePicked("incline-db-curl"))

        viewModel.uiState.test {
            var session = awaitItem()!!
            while (session.exercises.none { it.id == "incline-db-curl" }) {
                session = awaitItem()!!
            }
            assert(session.exercises.last().id == "incline-db-curl")
            assert(repository.workoutPlans().first() == listOf(fullBodyA))
        }
    }

    @Test
    fun `removed exercise stays in memory until start and does not change the plan`() = runTest {
        val repository = FakeWorkoutsRepository(initialPlans = listOf(fullBodyA))
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!
            val removed = draft.exercises.first { it.id == "seated-leg-curl" }

            viewModel.onAction(WorkoutOverviewAction.OnRemoveExercise(removed))
            val updated = awaitItem()!!
            assert(updated.exercises.none { it.id == "seated-leg-curl" })
            assert(updated.exercises.size == draft.exercises.size - 1)
            assert(repository.workoutSessions().first().isEmpty())
            assert(repository.workoutPlans().first() == listOf(fullBodyA))

            viewModel.onAction(WorkoutOverviewAction.OnStartWorkout)
            assert(
                viewModel.effects.first() ==
                    WorkoutOverviewEffect.NavigateToSession(StartMode.StartDraft),
            )
            val saved = repository.workoutSessions().first().single()
            assert(saved.exercises.none { it.id == "seated-leg-curl" })
            assert(saved.exercises.size == draft.exercises.size - 1)
            assert(repository.workoutPlans().first() == listOf(fullBodyA))
        }
    }

    @Test
    fun `removing the last remaining exercise is rejected`() = runTest {
        val repository = FakeWorkoutsRepository(initialPlans = listOf(fullBodyA))
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            var session = awaitItem()!!
            session.exercises.drop(1).forEach { exercise ->
                viewModel.onAction(WorkoutOverviewAction.OnRemoveExercise(exercise))
                session = awaitItem()!!
            }
            assert(session.exercises.size == 1)

            val last = session.exercises.single()
            val error = assertFailsWith<IllegalStateException> {
                viewModel.onAction(WorkoutOverviewAction.OnRemoveExercise(last))
            }
            assert(error.message == "Cannot remove last exercise from the session")
            assert(repository.workoutPlans().first() == listOf(fullBodyA))
        }
    }

    @Test
    fun `unknown picked exercise is rejected`() = runTest {
        val failures = BackgroundFailures(this)
        val viewModel = overviewViewModel(
            fullBodyA.id,
            FakeWorkoutsRepository(
                initialPlans = listOf(fullBodyA),
                initialExercises = catalogExercises,
            ),
            failures.scope,
        )
        viewModel.uiState.first { it != null }
        failures.expectFailure("Exercise missing is not in the repository") {
            viewModel.onAction(WorkoutOverviewAction.OnExercisePicked("missing"))
        }
    }

    @Test
    fun `picked exercise already in the session is rejected`() = runTest {
        val failures = BackgroundFailures(this)
        val viewModel = overviewViewModel(
            fullBodyA.id,
            FakeWorkoutsRepository(
                initialPlans = listOf(fullBodyA),
                initialExercises = catalogExercises,
            ),
            failures.scope,
        )
        viewModel.uiState.first { it != null }
        failures.expectFailure("Exercise bench-press is already in the session") {
            viewModel.onAction(WorkoutOverviewAction.OnExercisePicked("bench-press"))
        }
    }

    @Test
    fun `removing an unknown exercise is rejected`() = runTest {
        val viewModel = overviewViewModel(
            fullBodyA.id,
            FakeWorkoutsRepository(initialPlans = listOf(fullBodyA)),
            backgroundScope,
        )
        val draft = viewModel.uiState.first { it != null }!!
        val missing = draft.exercises.first().copy(
            exerciseDefinition = catalogExercise("incline-db-curl"),
        )
        val error = assertFailsWith<IllegalStateException> {
            viewModel.onAction(WorkoutOverviewAction.OnRemoveExercise(missing))
        }
        assert(error.message == "Exercise incline-db-curl is not in the session")
    }

    @Test
    fun `overview shows the last completed date for this plan`() = runTest {
        val older = completedFullBodyA(LocalDateTime.of(2026, 1, 1, 12, 0))
        val newer = completedFullBodyA(LocalDateTime.of(2026, 8, 13, 18, 0))
        val repository = FakeWorkoutsRepository(
            initialPlans = listOf(fullBodyA),
            initialSessions = listOf(older, newer),
        )
        val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

        viewModel.uiState.test {
            assert(awaitItem() == null)
            val draft = awaitItem()!!
            assert(draft.previousDate == "Previous: 13 Aug 2026")
        }
    }

    @Test
    fun `overview previous performance comes from the last time that exercise was logged`() =
        runTest {
            val lastPlanRun = completedFullBodyA(LocalDateTime.of(2026, 8, 1, 12, 0))
                .let { session ->
                    session.copy(
                        exercises = session.exercises.filter { it.id != "bench-press" },
                    )
                }
            val otherPlanBench = completedSession(
                planId = fullBodyB.id.id,
                planName = fullBodyB.name,
                startedAt = LocalDateTime.of(2026, 8, 13, 18, 0),
                exercises = listOf(
                    completedExercise("bench-press", 55f to 7, 55f to 6, 55f to 5),
                ),
            )
            val repository = FakeWorkoutsRepository(
                initialPlans = listOf(fullBodyA),
                initialSessions = listOf(lastPlanRun, otherPlanBench),
                initialExercises = catalogExercises,
            )
            val viewModel = overviewViewModel(fullBodyA.id, repository, backgroundScope)

            viewModel.uiState.test {
                assert(awaitItem() == null)
                val draft = awaitItem()!!
                val bench = draft.exercises.first { it.id == "bench-press" }
                assert(draft.previousDate == "Previous: 1 Aug 2026")
                assert(
                    bench.sets[0].previous == PreviousSetPerformance(
                        Weight.kilograms(55).toLoggedLoad(),
                        7,
                    ),
                )
                assert(bench.sets[0].weight == Weight.kilograms(55).toLoggedLoad())
                assert(bench.sets[0].reps == 7)
            }
        }
}

private fun completedFullBodyA(startedAt: LocalDateTime) =
    fullBodyA.toWorkoutSession().let { session ->
        session.copy(
            exercises = session.exercises.map { exercise ->
                exercise.copy(
                    sets = exercise.sets.map { it.copy(setState = SetState.Completed()) },
                    warmupSets = exercise.warmupSets?.map {
                        it.copy(setState = SetState.Completed())
                    },
                )
            },
            startedAt = startedAt,
            duration = Duration.ZERO,
        )
    }
