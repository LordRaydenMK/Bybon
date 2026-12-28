package dev.sanastasov.bybon.workout.data

import app.cash.turbine.test
import dev.sanastasov.bybon.bodyweight.data.WeightDao
import dev.sanastasov.bybon.bodyweight.data.WeightEntryEntity
import dev.sanastasov.bybon.workout.domain.BodyPart
import dev.sanastasov.bybon.workout.domain.Equipment
import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseQuery
import dev.sanastasov.bybon.workout.domain.ExerciseSort
import dev.sanastasov.bybon.workout.domain.LoggedLoad
import dev.sanastasov.bybon.workout.domain.Mechanic
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.WorkoutPlanId
import dev.sanastasov.bybon.workout.domain.WorkoutPlansFilter
import dev.sanastasov.bybon.workout.domain.WorkoutSession
import dev.sanastasov.bybon.workout.domain.WorkoutState
import dev.sanastasov.bybon.workout.domain.WorkoutsRepository
import dev.sanastasov.bybon.workout.domain.addCompletedSet
import dev.sanastasov.bybon.workout.domain.addWorkSet
import dev.sanastasov.bybon.workout.domain.catalogExercises
import dev.sanastasov.bybon.workout.domain.estimateOneRmKg
import dev.sanastasov.bybon.workout.domain.fullBodyA
import dev.sanastasov.bybon.workout.domain.fullBodyB
import dev.sanastasov.bybon.workout.domain.matchesExerciseQuery
import dev.sanastasov.bybon.workout.domain.removeLastWarmupSet
import dev.sanastasov.bybon.workout.domain.repdbCatalogCommit
import dev.sanastasov.bybon.workout.domain.startWorkout
import dev.sanastasov.bybon.workout.domain.toLoggedLoad
import dev.sanastasov.bybon.workout.domain.toOverviewSession
import dev.sanastasov.bybon.workout.domain.toWorkoutSession
import dev.sanastasov.bybon.workout.domain.updateLoggedWeight
import dev.sanastasov.bybon.workout.domain.updateReps
import dev.sanastasov.bybon.workout.domain.updateWeight
import dev.sanastasov.bybon.workout.domain.upperBodyA
import java.time.LocalDate
import java.time.LocalDateTime
import kotlin.test.assertFailsWith
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WorkoutsRepositoryImplTest {

    @Test
    fun `exposes the built-in exercise catalog`() = runTest {
        val repository: WorkoutsRepository = repository()

        assert(repository.exercises().first() == catalogAfterBuiltInPlans())
    }

    @Test
    fun `exercises returns the requested exercise`() = runTest {
        val repository = repository()
        val bench = catalogAfterBuiltInPlans().single { it.id == "bench-press" }

        assert(repository.exercises(setOf(bench.id)).first() == listOf(bench))
    }

    @Test
    fun `exercises returns every exercise matching any requested id`() = runTest {
        val repository = repository()
        val catalog = catalogAfterBuiltInPlans()
        val ids = setOf(catalog.first().id, catalog.last().id)

        assert(repository.exercises(ids).first() == catalog.filter { it.id in ids })
    }

    @Test
    fun `exercises returns nothing for an empty id set`() = runTest {
        assert(repository().exercises(emptySet()).first().isEmpty())
    }

    @Test
    fun `exercises query matches name muscle group and equipment`() = runTest {
        val repository = repository()
        val all = repository.exercises().first()

        assert(repository.exercises(query = null).first() == all)
        val curls = repository.exercises(query = ExerciseQuery("curl")).first()
        assert(curls.any { it.id == "incline-db-curl" })
        assert(curls.none { it.id == "bench-press" })
        assert(curls.all { it.matchesExerciseQuery(ExerciseQuery("curl")) })

        val arms = repository.exercises(query = ExerciseQuery("upper arms")).first()
        assert(arms.any { it.bodyPart == BodyPart.UpperArms })
        assert(arms.none { it.id == "squat" })

        val biceps = repository.exercises(query = ExerciseQuery("biceps brachii")).first()
        assert(
            biceps.any { exercise ->
                "biceps_brachii" in exercise.primaryMuscles ||
                    "biceps_brachii" in exercise.secondaryMuscles
            },
        )
        assert(repository.exercises(query = ExerciseQuery("pin-loaded")).first().isEmpty())
        assert(repository.exercises(query = ExerciseQuery("%")).first().isEmpty())

        val ids = setOf("bench-press", "incline-db-curl")
        assert(
            repository.exercises(ids, query = ExerciseQuery("curl")).first().map { it.id } ==
                listOf("incline-db-curl"),
        )
        val timesPerformed = repository.exercises(
            ids,
            ExerciseSort.TimesPerformed,
            ExerciseQuery("curl"),
        ).first().map { it.id }
        assert(timesPerformed == listOf("incline-db-curl"))
    }

    @Test
    fun `times performed sort counts finished exercises and keeps catalog order on ties`() =
        runTest {
            val repository = repository()
            val ids = setOf("incline-db-curl", "machine-bicep-curl")
            val catalogOrder = repository.exercises(ids).first().map { it.id }
            repository.importHistory(
                plans = emptyList(),
                sessions = listOf(
                    performed("machine-bicep-curl", LocalDateTime.of(2026, 1, 1, 10, 0)),
                    performed("machine-bicep-curl", LocalDateTime.of(2026, 1, 2, 10, 0)),
                    performed("incline-db-curl", LocalDateTime.of(2026, 1, 3, 10, 0)),
                    performed(
                        "incline-db-curl",
                        LocalDateTime.of(2026, 1, 4, 10, 0),
                        completed = false,
                    ),
                ),
                exercises = emptyList(),
            )

            assert(
                repository.exercises(ids, ExerciseSort.TimesPerformed).first().map { it.id } ==
                    listOf("machine-bicep-curl", "incline-db-curl"),
            )
            assert(repository.exercises(ids).first().map { it.id } == catalogOrder)

            repository.importHistory(
                plans = emptyList(),
                sessions = listOf(
                    performed("incline-db-curl", LocalDateTime.of(2026, 1, 5, 10, 0)),
                ),
                exercises = emptyList(),
            )
            assert(
                repository.exercises(ids, ExerciseSort.TimesPerformed).first().map { it.id } ==
                    catalogOrder,
            )
        }

    @Test
    fun `seeds built-in plan exercises before the rest of the catalog`() = runTest {
        val stored = repository().exercises().first().map { it.id }
        val planExerciseIds = listOf(fullBodyA, fullBodyB, upperBodyA)
            .flatMap { plan -> plan.sets.map { planned -> planned.exercise.id } }
            .toSet()

        assert(stored.take(planExerciseIds.size).toSet() == planExerciseIds)
        assert(stored.drop(planExerciseIds.size).none { it in planExerciseIds })
    }

    @Test
    fun `importHistory appends new exercises to the catalog`() = runTest {
        val repository: WorkoutsRepository = repository()
        val crunch = ExerciseDefinition(
            "crunch-machine",
            "Crunch (Machine)",
            BodyPart.Core,
            Equipment.Machine,
            Mechanic.Isolation,
        )

        repository.importHistory(
            plans = emptyList(),
            sessions = emptyList(),
            exercises = listOf(crunch),
        )

        val stored = repository.exercises().first()
        assert(stored.containsAll(catalogExercises))
        assert(stored.last() == crunch)
    }

    @Test
    fun `default workoutPlans omit the archived plan`() = runTest {
        val repository: WorkoutsRepository = repository()

        assert(
            repository.workoutPlans().first() ==
                listOf(fullBodyA, fullBodyB),
        )
        assert(
            repository.workoutPlans(WorkoutPlansFilter.AllPlans).first() ==
                listOf(fullBodyA, fullBodyB, upperBodyA),
        )
    }

    @Test
    fun `archivePlan hides the plan from default workoutPlans`() = runTest {
        val repository: WorkoutsRepository = repository()
        val before = repository.workoutPlans().first()
        val planId = before.first().id

        repository.archivePlan(planId, archived = true)

        assert(
            repository.workoutPlans().first() == before.drop(1),
        )
        assert(
            repository.workoutPlans(WorkoutPlansFilter.AllPlans).first().first().isArchived,
        )
    }

    @Test
    fun `archivePlan false unarchives a plan`() = runTest {
        val repository: WorkoutsRepository = repository()

        repository.archivePlan(upperBodyA.id, archived = false)

        assert(
            repository.workoutPlans().first() ==
                listOf(fullBodyA, fullBodyB, upperBodyA.copy(isArchived = false)),
        )
    }

    @Test
    fun `updatePlan transforms only the matching plan`() = runTest {
        val repository: WorkoutsRepository = repository()

        repository.updatePlan(fullBodyA.id) { it.addWorkSet("bench-press") }

        val updated = repository.workoutPlans().first().first()
        assert(updated.sets.first().sets == 4)
        assert(repository.workoutPlans().first()[1] == fullBodyB)
        assert(
            repository.workoutPlans(WorkoutPlansFilter.AllPlans).first().last() == upperBodyA,
        )
    }

    @Test
    fun `updatePlan fails when the plan does not exist`() = runTest {
        val repository: WorkoutsRepository = repository()

        val thrown = runCatching {
            repository.updatePlan(WorkoutPlanId("missing")) { it }
        }.exceptionOrNull()

        assert(thrown is IllegalArgumentException)
        assert(thrown?.message == "Plan missing does not exist")
        assert(
            repository.workoutPlans(WorkoutPlansFilter.AllPlans).first() ==
                listOf(fullBodyA, fullBodyB, upperBodyA),
        )
    }

    @Test
    fun `deleteWorkout removes the session`() = runTest {
        val repository: WorkoutsRepository = repository()
        val started = fullBodyA.toWorkoutSession()
        repository.updateWorkout(started)

        repository.deleteWorkout(started.id)

        assert(repository.workoutSessions().first().isEmpty())
    }

    @Test
    fun `updateWorkout stores an overview draft and restamps startedAt on start`() = runTest {
        val repository: WorkoutsRepository = repository()
        val draft = fullBodyA.toOverviewSession()
        repository.updateWorkout(draft)

        val storedDraft = repository.workoutSessions().first().single()
        assert(storedDraft.state is WorkoutState.NotStarted)
        assert(storedDraft.isDraft)
        assert(repository.workoutSessions(fullBodyA.id).first() == listOf(storedDraft))
        assert(
            repository.workoutSessions(fullBodyA.id, WorkoutState.Kind.Draft).first() ==
                listOf(storedDraft),
        )
        assert(repository.workoutSessions(state = WorkoutState.Kind.InProgress).first().isEmpty())
        assert(repository.workoutSessions(state = WorkoutState.Kind.Completed).first().isEmpty())

        val startedAt = LocalDateTime.of(2026, 10, 23, 18, 5, 12)
        repository.updateWorkout(storedDraft.startWorkout(now = startedAt))

        val started = repository.workoutSessions().first().single()
        assert(started.state is WorkoutState.InProgress)
        assert(!started.isDraft)
        assert(started.startedAt == startedAt)
        assert(started.id.startedAt == startedAt)
        assert(repository.workoutSessions(fullBodyA.id).first() == listOf(started))
        assert(
            repository.workoutSessions(fullBodyA.id, WorkoutState.Kind.InProgress).first() ==
                listOf(started),
        )
        assert(repository.workoutSessions(fullBodyA.id, WorkoutState.Kind.Draft).first().isEmpty())
        assert(
            repository.workoutSessions(
                fullBodyB.id,
                WorkoutState.Kind.InProgress,
            ).first().isEmpty(),
        )
    }

    @Test
    fun `updateWorkout does not replace an in-progress session with an overview draft`() = runTest {
        val repository: WorkoutsRepository = repository()
        val started = fullBodyA.toWorkoutSession()
        repository.updateWorkout(started)

        repository.updateWorkout(fullBodyA.toOverviewSession())

        assert(repository.workoutSessions().first().single() == started)
    }

    @Test
    fun `updateWorkout keeps a draft after dropping a warmup`() = runTest {
        val repository: WorkoutsRepository = repository()
        val draft = fullBodyA.toOverviewSession()
        val reduced = draft.removeLastWarmupSet(draft.exercises.first())
        repository.updateWorkout(reduced)

        val stored = repository.workoutSessions().first().single()
        assert(stored.isDraft)
        assert(stored.exercises.first().warmupSets?.size == 2)
        assert(stored.exercises.first().sets.size == 3)
        assert(
            repository.workoutSessions(fullBodyA.id, WorkoutState.Kind.Draft).first() ==
                listOf(stored),
        )
    }

    @Test
    fun `importHistory skips a session that is already stored`() = runTest {
        val repository: WorkoutsRepository = repository()
        val session = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = LocalDateTime.of(2026, 8, 20, 17, 59, 34),
            exercises = listOf(completedExercise("bench-press", 80f to 8)),
            note = "kept",
        )

        val first = repository.importHistory(
            plans = emptyList(),
            sessions = listOf(session),
            exercises = emptyList(),
        )
        val second = repository.importHistory(
            plans = emptyList(),
            sessions = listOf(session.copy(note = "from csv")),
            exercises = emptyList(),
        )

        assert(first.sessions == listOf(session))
        assert(first.sessionsSkipped == 0)
        assert(second.sessions.isEmpty())
        assert(second.sessionsSkipped == 1)
        assert(repository.workoutSessions().first() == listOf(session))
    }

    @Test
    fun `importHistory appends only the session whose id is new`() = runTest {
        val repository: WorkoutsRepository = repository()
        val startedAt = LocalDateTime.of(2026, 8, 20, 17, 59, 34)
        val kept = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = startedAt,
            exercises = listOf(completedExercise("bench-press", 80f to 8)),
            note = "kept",
        )
        repository.importHistory(
            plans = emptyList(),
            sessions = listOf(kept),
            exercises = emptyList(),
        )
        val fresh = completedSession(
            planId = "full-body-b",
            planName = "Full Body B",
            startedAt = startedAt.plusDays(1),
            exercises = listOf(completedExercise("romanian-deadlift", 45f to 12)),
        )

        val result = repository.importHistory(
            plans = emptyList(),
            sessions = listOf(kept.copy(note = "from csv"), fresh),
            exercises = emptyList(),
        )

        assert(result.sessions == listOf(fresh))
        assert(result.sessionsSkipped == 1)
        assert(repository.workoutSessions().first() == listOf(kept, fresh))
    }

    @Test
    fun `importHistory keeps the first session when one file repeats an id`() = runTest {
        val repository: WorkoutsRepository = repository()
        val first = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = LocalDateTime.of(2026, 8, 20, 17, 59, 34),
            exercises = listOf(completedExercise("bench-press", 80f to 8)),
            note = "first",
        )

        val result = repository.importHistory(
            plans = emptyList(),
            sessions = listOf(first, first.copy(note = "second")),
            exercises = emptyList(),
        )

        assert(result.sessions == listOf(first))
        assert(result.sessionsSkipped == 1)
        assert(repository.workoutSessions().first() == listOf(first))
    }

    @Test
    fun `importHistory keeps sessions that share a start time on different plans`() = runTest {
        val repository: WorkoutsRepository = repository()
        val startedAt = LocalDateTime.of(2026, 8, 20, 17, 59, 34)
        val fullBody = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = startedAt,
            exercises = listOf(completedExercise("bench-press", 80f to 8)),
        )
        repository.importHistory(
            plans = emptyList(),
            sessions = listOf(fullBody),
            exercises = emptyList(),
        )
        val upperBodyPlan = fullBodyA.copy(
            id = WorkoutPlanId("upper-body-a"),
            name = "Upper body A",
        )
        val upperBody = completedSession(
            planId = "upper-body-a",
            planName = "Upper body A",
            startedAt = startedAt,
            exercises = listOf(completedExercise("bench-press", 30f to 10)),
        )

        val result = repository.importHistory(
            plans = listOf(upperBodyPlan),
            sessions = listOf(upperBody),
            exercises = emptyList(),
        )

        assert(result.sessions == listOf(upperBody))
        assert(result.sessionsSkipped == 0)
        assert(repository.workoutSessions().first() == listOf(fullBody, upperBody))
    }

    @Test
    fun `importHistory does not crash collectors that see a plan before its exercises`() = runTest {
        val repository: WorkoutsRepository = repository()
        val extra = fullBodyA.copy(id = WorkoutPlanId("extra"), name = "Extra")
        repository.workoutPlans(WorkoutPlansFilter.AllPlans).test {
            awaitItem()
            repository.importHistory(
                plans = listOf(extra),
                sessions = emptyList(),
                exercises = emptyList(),
            )
            assert(expectMostRecentItem().last() == extra)
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `importHistory does not insert a plan or exercise id that already exists`() = runTest {
        val repository: WorkoutsRepository = repository()
        val extra = fullBodyA.copy(id = WorkoutPlanId("extra"), name = "Extra")
        val created = repository.importHistory(
            plans = listOf(extra),
            sessions = emptyList(),
            exercises = emptyList(),
        )
        val bench = catalogExercises.first { it.id == "bench-press" }

        val again = repository.importHistory(
            plans = listOf(extra.copy(name = "Renamed")),
            sessions = emptyList(),
            exercises = listOf(bench.copy(name = "Other")),
        )

        assert(created.plans == listOf(extra))
        assert(again.plans.isEmpty())
        assert(again.exercises.isEmpty())
        assert(repository.workoutPlans(WorkoutPlansFilter.AllPlans).first().last() == extra)
        assert(repository.exercises().first().single { it.id == bench.id } == bench)
    }

    @Test
    fun `importHistory keeps the first exercise when one file repeats an id`() = runTest {
        val repository = repository()
        val first = ExerciseDefinition(
            "crunch-machine",
            "Crunch (Machine)",
            BodyPart.Core,
            Equipment.Machine,
            Mechanic.Isolation,
        )

        val result = repository.importHistory(
            plans = emptyList(),
            sessions = emptyList(),
            exercises = listOf(first, first.copy(name = "Second")),
        )

        assert(result.exercises == listOf(first))
        assert(repository.exercises().first().last() == first)
        assert(repository.exercises().first().count { it.id == first.id } == 1)
    }

    @Test
    fun `reading plans seeds the shipped catalog once for this repdb commit`() = runTest {
        val dao = FakeExerciseDao()
        val repository = repository(dao, repdbCommit = "commit-a")

        repository.workoutPlans().first()

        assert(dao.catalogCommit() == "commit-a")
        assert(
            dao.observeAll("", "").first().map { it.toDefinition() } ==
                catalogAfterBuiltInPlans(),
        )
        assert(repository.exercises().first() == catalogAfterBuiltInPlans())
    }

    @Test
    fun `the same repdb commit does not overwrite shipped rows`() = runTest {
        val dao = FakeExerciseDao()
        val bench = catalogExercises.first { it.id == "bench-press" }
        val seeded = repository(dao, repdbCommit = "commit-a")
        seeded.exercises().first()
        val local = bench.toEntity(source = ExerciseSource.SHIPPED).copy(name = "Local Name")
        dao.upsertAll(listOf(local))

        val again = repository(
            dao,
            catalog = catalogExercises.map { exercise ->
                if (exercise.id == bench.id) exercise.copy(name = "Updated Bench") else exercise
            },
            repdbCommit = "commit-a",
        )

        assert(again.exercises().first().single { it.id == bench.id }.name == "Local Name")
    }

    @Test
    fun `catalog refresh updates shipped rows and leaves import and user rows`() = runTest {
        val dao = FakeExerciseDao()
        val bench = catalogExercises.first { it.id == "bench-press" }
        val imported = ExerciseDefinition(
            "crunch-machine",
            "Crunch (Machine)",
            BodyPart.Core,
            Equipment.Machine,
            Mechanic.Isolation,
        )
        val user = ExerciseDefinition(id = "my-curl", name = "My Curl")
        dao.upsertAll(listOf(user.toEntity(source = ExerciseSource.USER, isArchived = true)))
        val seeded = repository(dao, repdbCommit = "commit-a")
        seeded.importHistory(
            plans = emptyList(),
            sessions = emptyList(),
            exercises = listOf(imported),
        )

        val refreshed = repository(
            dao,
            catalog = catalogExercises.map { exercise ->
                when (exercise.id) {
                    bench.id -> exercise.copy(name = "Updated Bench")
                    else -> exercise
                }
            } + imported.copy(name = "Shipped Crunch") + user.copy(name = "Shipped Curl"),
            repdbCommit = "commit-b",
        )

        val stored = refreshed.exercises().first()
        assert(stored.single { it.id == bench.id }.name == "Updated Bench")
        assert(stored.single { it.id == imported.id } == imported)
        assert(stored.single { it.id == user.id } == user)
        val entities = dao.observeAll("", "").first()
        assert(entities.single { it.id == bench.id }.source == ExerciseSource.SHIPPED)
        assert(entities.single { it.id == bench.id }.isArchived == false)
        assert(entities.single { it.id == imported.id }.source == ExerciseSource.IMPORT)
        assert(entities.single { it.id == user.id }.source == ExerciseSource.USER)
        assert(entities.single { it.id == user.id }.isArchived)
        assert(dao.catalogCommit() == "commit-b")
    }

    @Test
    fun `completed history and an in-progress session survive a new repository instance`() =
        runTest {
            val exerciseDao = FakeExerciseDao()
            val planDao = FakeWorkoutPlanDao()
            val sessionDao = FakeWorkoutSessionDao(exerciseDao, planDao)
            val first = repository(exerciseDao, planDao, sessionDao)
            val history = completedSession(
                planId = "full-body-a",
                planName = "Full Body A",
                startedAt = LocalDateTime.of(2026, 8, 20, 17, 59, 34),
                exercises = listOf(completedExercise("bench-press", 80f to 8)),
            )
            val live = fullBodyA.toWorkoutSession(
                startedAt = LocalDateTime.of(2026, 8, 21, 18, 0, 0),
            )
            first.importHistory(
                plans = emptyList(),
                sessions = listOf(history),
                exercises = emptyList(),
            )
            first.updateWorkout(live)

            val second = repository(exerciseDao, planDao, sessionDao)

            assert(second.workoutSessions().first() == listOf(history, live))
        }

    @Test
    fun `edited and archived plans survive a new repository instance`() = runTest {
        val exerciseDao = FakeExerciseDao()
        val planDao = FakeWorkoutPlanDao()
        val first = repository(exerciseDao, planDao)

        first.updatePlan(fullBodyA.id) { it.addWorkSet("bench-press") }
        first.archivePlan(fullBodyA.id, archived = true)

        val second = repository(exerciseDao, planDao)
        val stored = second.workoutPlans(WorkoutPlansFilter.AllPlans).first()

        assert(stored.first().isArchived)
        assert(stored.first().sets.first().sets == 4)
        assert(stored[1] == fullBodyB)
        assert(stored.last() == upperBodyA)
        assert(second.workoutPlans().first() == listOf(fullBodyB))
    }

    @Test
    fun `resolves seven day body weight onto sets without a snapshot`() = runTest {
        val date = LocalDate.of(2026, 8, 20)
        val repository = repository(
            weightDao = FakeWeightDao(
                listOf(
                    WeightEntryEntity(date.minusDays(2), 8000),
                    WeightEntryEntity(date.minusDays(1), 8000),
                    WeightEntryEntity(date, 8000),
                ),
            ),
        )
        repository.importHistory(
            plans = emptyList(),
            sessions = listOf(
                completedSession(
                    planId = "full-body-a",
                    planName = "Full Body A",
                    startedAt = date.atTime(18, 0),
                    exercises = listOf(
                        completedAssistedExercise("assisted-pull-ups", null, 25f to 8),
                    ),
                ),
            ),
            exercises = emptyList(),
        )

        val session = repository.workoutSessions().first().single()
        val pullUp = session.exercises.single { it.id == "assisted-pull-ups" }
        assert(pullUp.sets.single().bodyWeight == Weight.kilograms(80))
        assert(session.bodyWeight == null)
        assert(
            pullUp.sets.single().oneRm ==
                Weight.kilograms(estimateOneRmKg(55f, 8)),
        )
    }

    @Test
    fun `activeWorkoutSession follows only the in-progress session`() = runTest {
        val repository = repository()
        val draft = fullBodyA.toOverviewSession()
        repository.updateWorkout(draft)
        assert(repository.activeWorkoutSession().first() == null)

        val startedAt = LocalDateTime.of(2026, 10, 23, 18, 5, 12)
        repository.updateWorkout(draft.startWorkout(now = startedAt))
        val earlier = fullBodyB.toWorkoutSession(
            startedAt = LocalDateTime.of(2026, 10, 22, 18, 0),
        )
        repository.updateWorkout(earlier)

        repository.activeWorkoutSession().test {
            val active = awaitItem()!!
            assert(active.planId == fullBodyA.id)
            assert(active == inProgressSession(repository, fullBodyA.id))

            val bench = active.exercises.first()
            repository.updateWorkout(
                active.updateWeight(
                    bench,
                    setIndex = 0,
                    weight = Weight.kilograms(40).toLoggedLoad(),
                    isWarmup = true,
                ),
            )
            var updated = awaitItem()
            while (updated.firstWarmupWeight() != Weight.kilograms(40).toLoggedLoad()) {
                updated = awaitItem()
            }
            assert(updated == inProgressSession(repository, fullBodyA.id))
            cancelAndIgnoreRemainingEvents()
        }
    }

    @Test
    fun `activeWorkoutSession stamps previous body weight from completed history`() = runTest {
        val date = LocalDate.of(2026, 8, 20)
        val repository = repository(
            weightDao = FakeWeightDao(
                listOf(
                    WeightEntryEntity(date.minusDays(2), 8000),
                    WeightEntryEntity(date.minusDays(1), 8000),
                    WeightEntryEntity(date, 8000),
                ),
            ),
        )
        val completed = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = date.atTime(18, 0),
            exercises = listOf(
                completedAssistedExercise("assisted-pull-ups", null, 25f to 8),
            ),
        )
        val current = fullBodyA.toWorkoutSession(
            previousHistory = listOf(completed),
            startedAt = date.plusDays(1).atTime(18, 0),
            bodyWeight = Weight.kilograms(81),
        )
        repository.importHistory(
            plans = emptyList(),
            sessions = listOf(completed, current),
            exercises = emptyList(),
        )

        val active = repository.activeWorkoutSession().first()!!
        val stored = repository.workoutSessions().first().first { session ->
            session.state is WorkoutState.InProgress
        }
        assert(active == stored)
        val pullUp = active.exercises.first { it.id == "assisted-pull-ups" }
        assert(pullUp.sets.first().previous?.bodyWeight == Weight.kilograms(80))
        assert(pullUp.sets.first().bodyWeight == Weight.kilograms(81))
    }

    @Test
    fun `editing a plan keeps its position`() = runTest {
        val repository = repository()

        repository.updatePlan(fullBodyB.id) { it.addWorkSet("romanian-deadlift") }
        val plans = repository.workoutPlans(WorkoutPlansFilter.AllPlans).first()

        assert(plans.map { it.id } == listOf(fullBodyA.id, fullBodyB.id, upperBodyA.id))
        assert(plans[1].sets.first { it.exercise.id == "romanian-deadlift" }.sets == 4)
    }

    @Test
    fun `reorderPlans stores the given order`() = runTest {
        val exerciseDao = FakeExerciseDao()
        val planDao = FakeWorkoutPlanDao()
        val first = repository(exerciseDao, planDao)
        val order = listOf(upperBodyA.id, fullBodyB.id, fullBodyA.id)

        first.reorderPlans(order)

        val second = repository(exerciseDao, planDao)
        val stored = second.workoutPlans(WorkoutPlansFilter.AllPlans).first().map { it.id }
        assert(stored == order)
    }

    @Test
    fun `an open session does not change stored plan order`() = runTest {
        val repository = repository()

        repository.updateWorkout(fullBodyB.toWorkoutSession())

        val stored = repository.workoutPlans(WorkoutPlansFilter.AllPlans).first().map { it.id }
        assert(stored == listOf(fullBodyA.id, fullBodyB.id, upperBodyA.id))
    }

    @Test
    fun `replaceCompletedWorkout updates one exercise and leaves the open session`() = runTest {
        val repository = repository()
        val startedAt = LocalDateTime.of(2026, 8, 20, 17, 59, 34)
        val history = completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = startedAt,
            exercises = listOf(
                completedExercise("bench-press", 80f to 8, 80f to 6),
                completedExercise("squat", 100f to 5),
            ),
        )
        repository.importHistory(emptyList(), listOf(history), emptyList())
        val live = fullBodyA.toWorkoutSession(startedAt = startedAt.plusDays(1))
        repository.updateWorkout(live)
        val bench = history.exercises.first()
        val edited = history.updateReps(bench, 1, 7)
            .updateLoggedWeight(bench, 0, Weight.kilograms(82.5f).toLoggedLoad())
            .addCompletedSet(bench)

        repository.replaceCompletedWorkout(edited)

        assert(repository.workoutSessions().first() == listOf(edited, live))
    }

    @Test
    fun `replaceCompletedWorkout rejects a workout that is not stored or not completed`() =
        runTest {
            val repository = repository()
            val missing = completedSession(
                planId = "full-body-a",
                planName = "Full Body A",
                startedAt = LocalDateTime.of(2026, 8, 20, 17, 59, 34),
                exercises = listOf(completedExercise("bench-press", 80f to 8)),
            )

            assertFailsWith<IllegalArgumentException> {
                repository.replaceCompletedWorkout(fullBodyA.toWorkoutSession())
            }
            assertFailsWith<IllegalArgumentException> {
                repository.replaceCompletedWorkout(missing)
            }
        }

    private suspend fun inProgressSession(
        repository: WorkoutsRepository,
        planId: WorkoutPlanId,
    ): WorkoutSession = repository.workoutSessions().first().first { session ->
        session.planId == planId && session.state is WorkoutState.InProgress
    }

    private fun WorkoutSession?.firstWarmupWeight(): LoggedLoad? =
        this?.exercises?.first()?.warmupSets?.first()?.weight

    @OptIn(ExperimentalCoroutinesApi::class)
    private fun TestScope.repository(
        exerciseDao: ExerciseDao = FakeExerciseDao(),
        workoutPlanDao: WorkoutPlanDao = FakeWorkoutPlanDao(),
        workoutSessionDao: WorkoutSessionDao = FakeWorkoutSessionDao(exerciseDao, workoutPlanDao),
        weightDao: WeightDao = FakeWeightDao(),
        catalog: List<ExerciseDefinition> = catalogExercises,
        repdbCommit: String = repdbCatalogCommit,
        defaultDispatcher: CoroutineDispatcher = UnconfinedTestDispatcher(testScheduler),
    ): WorkoutsRepository {
        if (exerciseDao is FakeExerciseDao && workoutSessionDao is FakeWorkoutSessionDao) {
            exerciseDao.timesPerformed = workoutSessionDao.timesPerformedCounts()
        }
        return WorkoutsRepositoryImpl(
            exerciseDao = exerciseDao,
            workoutPlanDao = workoutPlanDao,
            workoutSessionDao = workoutSessionDao,
            weightDao = weightDao,
            catalog = catalog,
            repdbCommit = repdbCommit,
            defaultDispatcher = defaultDispatcher,
        )
    }

    private fun performed(
        exerciseId: String,
        startedAt: LocalDateTime,
        completed: Boolean = true,
    ): WorkoutSession {
        val exercise = completedExercise(exerciseId, 20f to 10).let { line ->
            if (completed) {
                line
            } else {
                line.copy(sets = line.sets.map { it.copy(setState = SetState.NotStated) })
            }
        }
        return completedSession(
            planId = "full-body-a",
            planName = "Full Body A",
            startedAt = startedAt,
            exercises = listOf(exercise),
        )
    }

    private fun catalogAfterBuiltInPlans(
        catalog: List<ExerciseDefinition> = catalogExercises,
    ): List<ExerciseDefinition> {
        val planIds = listOf(fullBodyA, fullBodyB, upperBodyA)
            .flatMap { plan -> plan.sets.map { planned -> planned.exercise.id } }
            .toSet()
        return catalog.filter { it.id in planIds } + catalog.filter { it.id !in planIds }
    }
}
