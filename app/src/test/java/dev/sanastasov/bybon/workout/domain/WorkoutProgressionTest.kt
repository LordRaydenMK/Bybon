package dev.sanastasov.bybon.workout.domain

import org.junit.Test

class WorkoutProgressionTest {

    private val bench = catalogExercise("bench-press")
    private val lateralRaise = catalogExercise("lateral-raise")
    private val benchRange = 8..10
    private val lateralRange = 10..16

    @Test
    fun `bench press plus from 50kg x 8 increases reps then weight without dropping 1RM`() {
        val start = benchSet(50f, 8)
        val after1 = start.increase()
        val after2 = after1.increase()
        val after3 = after2.increase()

        assert(after1.weight == Weight.kilograms(50).toLoggedLoad())
        assert(after1.reps == 9)
        assert(after2.weight == Weight.kilograms(50).toLoggedLoad())
        assert(after2.reps == 10)
        assert(Weight.kilograms(estimateOneRmKg(52.5f, 8)) < after2.requireOneRm)
        assert(after3.weight == Weight.kilograms(52.5f).toLoggedLoad())
        assert(after3.reps == 9)
        assert(after1.requireOneRm > start.requireOneRm)
        assert(after2.requireOneRm > after1.requireOneRm)
        assert(after3.requireOneRm > after2.requireOneRm)
    }

    @Test
    fun `bench press plus from 50kg keeps increasing estimated 1RM`() {
        val steps = generateSequence(benchSet(50f, 8)) { it.increase() }.take(12).toList()

        steps.zipWithNext().forEach { (previous, next) ->
            assert(next.requireOneRm > previous.requireOneRm)
        }
        assert(
            steps.map { it.weight to it.reps } == listOf(
                Weight.kilograms(50).toLoggedLoad() to 8,
                Weight.kilograms(50).toLoggedLoad() to 9,
                Weight.kilograms(50).toLoggedLoad() to 10,
                Weight.kilograms(52.5f).toLoggedLoad() to 9,
                Weight.kilograms(52.5f).toLoggedLoad() to 10,
                Weight.kilograms(55).toLoggedLoad() to 9,
                Weight.kilograms(55).toLoggedLoad() to 10,
                Weight.kilograms(57.5f).toLoggedLoad() to 9,
                Weight.kilograms(57.5f).toLoggedLoad() to 10,
                Weight.kilograms(60).toLoggedLoad() to 9,
                Weight.kilograms(60).toLoggedLoad() to 10,
                Weight.kilograms(62.5f).toLoggedLoad() to 9,
            ),
        )
    }

    @Test
    fun `bench press minus from 50kg x 10 decreases reps then weight without raising 1RM`() {
        val start = benchSet(50f, 10)
        val after1 = start.decrease()
        val after2 = after1.decrease()
        val after3 = after2.decrease()

        assert(after1.weight == Weight.kilograms(50).toLoggedLoad())
        assert(after1.reps == 9)
        assert(after2.weight == Weight.kilograms(50).toLoggedLoad())
        assert(after2.reps == 8)
        assert(Weight.kilograms(estimateOneRmKg(47.5f, 10)) > after2.requireOneRm)
        assert(after3.weight == Weight.kilograms(47.5f).toLoggedLoad())
        assert(after3.reps == 9)
        assert(after1.requireOneRm < start.requireOneRm)
        assert(after2.requireOneRm < after1.requireOneRm)
        assert(after3.requireOneRm < after2.requireOneRm)
    }

    @Test
    fun `bench press minus from 50kg x 8 keeps decreasing estimated 1RM`() {
        val steps = generateSequence(benchSet(50f, 8)) { it.decrease() }.take(8).toList()

        steps.zipWithNext().forEach { (previous, next) ->
            assert(next.requireOneRm < previous.requireOneRm)
        }
    }

    @Test
    fun `lateral raise plus from 10kg x 10 walks the 10-16 range then adds 2kg`() {
        val start = lateralSet(10f, 10)
        val steps = generateSequence(start) { it.increaseLateral() }.take(8).toList()

        assert(
            steps.map { it.weight to it.reps } == listOf(
                Weight.kilograms(10).toLoggedLoad() to 10,
                Weight.kilograms(10).toLoggedLoad() to 11,
                Weight.kilograms(10).toLoggedLoad() to 12,
                Weight.kilograms(10).toLoggedLoad() to 13,
                Weight.kilograms(10).toLoggedLoad() to 14,
                Weight.kilograms(10).toLoggedLoad() to 15,
                Weight.kilograms(10).toLoggedLoad() to 16,
                Weight.kilograms(12).toLoggedLoad() to 10,
            ),
        )
        steps.zipWithNext().forEach { (previous, next) ->
            assert(next.requireOneRm > previous.requireOneRm)
        }
    }

    @Test
    fun `lateral raise plus from 10kg keeps increasing estimated 1RM`() {
        val steps = generateSequence(lateralSet(10f, 10)) { it.increaseLateral() }.take(20).toList()

        steps.zipWithNext().forEach { (previous, next) ->
            assert(next.requireOneRm > previous.requireOneRm)
        }
    }

    @Test
    fun `lateral raise minus from 12kg x 10 drops to 10kg at a lower 1RM`() {
        val start = lateralSet(12f, 10)
        val decreased = start.decreaseLateral()

        assert(decreased.weight == Weight.kilograms(10).toLoggedLoad())
        assert(decreased.reps == 16)
        assert(decreased.requireOneRm < start.requireOneRm)
    }

    @Test
    fun `lateral raise minus from 10kg x 16 keeps decreasing estimated 1RM`() {
        val steps = generateSequence(lateralSet(10f, 16)) { it.decreaseLateral() }.take(7).toList()

        assert(
            steps.map { it.weight to it.reps } == listOf(
                Weight.kilograms(10).toLoggedLoad() to 16,
                Weight.kilograms(10).toLoggedLoad() to 15,
                Weight.kilograms(10).toLoggedLoad() to 14,
                Weight.kilograms(10).toLoggedLoad() to 13,
                Weight.kilograms(10).toLoggedLoad() to 12,
                Weight.kilograms(10).toLoggedLoad() to 11,
                Weight.kilograms(10).toLoggedLoad() to 10,
            ),
        )
        steps.zipWithNext().forEach { (previous, next) ->
            assert(next.requireOneRm < previous.requireOneRm)
        }
    }

    @Test
    fun `bodyweight increase at the top of the range adds load`() {
        val definition = ExerciseDefinition(
            "push-up",
            "Push Up",
            BodyPart.Chest,
            Equipment.Bodyweight,
            Mechanic.Compound,
        )
        val set = ExerciseSet(
            definition,
            Weight.kilograms(70).toLoggedLoad(),
            10,
            SetState.NotStated,
            bodyWeight = Weight.kilograms(80),
        )
        val range = 8..10

        val atTop = set.adjust(range, Equipment.Bodyweight.weightIncrement, increase = true)
        val within = set.copy(reps = 8).adjust(
            range,
            Equipment.Bodyweight.weightIncrement,
            increase = true,
        )

        assert(atTop.weight == Weight.kilograms(72.5f).toLoggedLoad())
        assert(atTop.requireOneRm > set.requireOneRm)
        assert(within.weight == Weight.kilograms(70).toLoggedLoad())
        assert(within.reps == 9)
    }

    @Test
    fun `null weight only changes reps even when a load increment exists`() {
        val set = ExerciseSet(bench, null, 8, SetState.NotStated)

        val increased = set.adjust(benchRange, Equipment.Barbell.weightIncrement, increase = true)
        val atTop = set.copy(reps = 10)
            .adjust(benchRange, Equipment.Barbell.weightIncrement, increase = true)

        assert(increased.weight == null)
        assert(increased.reps == 9)
        assert(increased.oneRm == null)
        assert(atTop.weight == null)
        assert(atTop.reps == 10)
    }

    @Test
    fun `adjustExercise copies first work set weight to other sets`() {
        val session = fullBodyA.toOverviewSession().let { overview ->
            overview.updateReps(overview.exercises.first(), 0, 10)
        }
        val benchExercise = session.exercises.first()

        val actual = session.adjustExercise(benchExercise, increase = true)
        val sets = actual.exercises.first().sets

        assert(sets[0].weight == Weight.kilograms(52.5f).toLoggedLoad())
        assert(sets[0].reps == 9)
        assert(sets[0].reps in benchRange)
        assert(sets.all { it.weight == sets[0].weight })
        assert(sets[1].reps == 7)
        assert(sets[1].reps !in benchRange)
        assert(actual.exercises.drop(1) == session.exercises.drop(1))
        assert(sets[0].requireOneRm > benchExercise.sets[0].requireOneRm)
        assert(sets[1].requireOneRm > benchExercise.sets[1].requireOneRm)
        assert(actual.exercises.first().warmupSets == benchExercise.warmupSets)
    }

    @Test
    fun `adjustExercise keeps matching weights when first set only adds a rep`() {
        val session = fullBodyA.toOverviewSession()
        val benchExercise = session.exercises.first()

        val actual = session.adjustExercise(benchExercise, increase = true)
        val sets = actual.exercises.first().sets

        assert(sets.all { it.weight == Weight.kilograms(50).toLoggedLoad() })
        assert(sets.all { it.reps == 9 })
        assert(sets[0].requireOneRm > benchExercise.sets[0].requireOneRm)
    }

    @Test
    fun `first set can leave the range when needed to increase 1RM`() {
        val session = fullBodyA.toOverviewSession().let { overview ->
            overview.updateReps(overview.exercises.first(), 0, 12)
        }
        val start = session.exercises.first().sets.first()

        val actual = session.adjustExercise(session.exercises.first(), increase = true)
        val first = actual.exercises.first().sets.first()

        assert(first.weight == Weight.kilograms(52.5f).toLoggedLoad())
        assert(first.reps == 11)
        assert(first.reps !in benchRange)
        assert(first.requireOneRm > start.requireOneRm)
        assert(actual.exercises.first().sets.all { it.weight == first.weight })
    }

    @Test
    fun `adjustExercise decrease keeps shared weight and can leave later sets outside range`() {
        val session = fullBodyA.toOverviewSession().let { overview ->
            overview.updateReps(overview.exercises.first(), 1, 10)
        }
        val benchExercise = session.exercises.first()

        val actual = session.adjustExercise(benchExercise, increase = false)
        val sets = actual.exercises.first().sets

        assert(sets[0].weight == Weight.kilograms(47.5f).toLoggedLoad())
        assert(sets[0].reps == 9)
        assert(sets[0].reps in benchRange)
        assert(sets.all { it.weight == sets[0].weight })
        assert(sets[1].reps == 12)
        assert(sets[1].reps !in benchRange)
        assert(sets[0].requireOneRm < benchExercise.sets[0].requireOneRm)
        assert(sets[1].requireOneRm < benchExercise.sets[1].requireOneRm)
    }

    @Test
    fun `assisted plus at the top of the range reduces assistance`() {
        val start = assistedSet(Weight.kilograms(25), 10)
        val increased = start.increaseAssisted()

        assert(increased.weight == LoggedLoad.kilograms(-22.5f))
        assert(increased.requireOneRm > start.requireOneRm)
        assert(increased.oneRm == Weight.kilograms(estimateOneRmKg(57.5f, increased.reps)))
    }

    @Test
    fun `assisted plus crosses zero into added weight`() {
        val midRange = assistedSet(null, 8)
        val atTop = assistedSet(null, 10)
        val increased = atTop.increaseAssisted()

        assert(midRange.increaseAssisted().reps == 9)
        assert(midRange.increaseAssisted().weight == null)
        assert(increased.weight == LoggedLoad.kilograms(2.5f))
        assert(increased.reps == 10)
        assert(
            increased.requireOneRm > atTop.oneRmFor(
                loggedLoad = null,
                reps = 10,
                blankIsBodyWeight = true,
            )!!,
        )
    }

    @Test
    fun `assisted plus at the last assistance step clears the external load`() {
        val start = assistedSet(Weight.kilograms(2.5f), 10)
        val increased = start.increaseAssisted()

        assert(increased.weight == null)
        assert(
            increased.oneRmFor(
                loggedLoad = null,
                reps = increased.reps,
                blankIsBodyWeight = true,
            )!! > start.requireOneRm,
        )
    }

    @Test
    fun `bodyweight minus crosses zero into assistance`() {
        val start = ExerciseSet(
            ExerciseDefinition(
                "chest-dip",
                "Chest Dip",
                BodyPart.Chest,
                Equipment.Bodyweight,
                Mechanic.Compound,
            ),
            null,
            6,
            SetState.NotStated,
            bodyWeight = Weight.kilograms(80),
        )
        val decreased = start.adjust(6..10, Equipment.Bodyweight.weightIncrement, increase = false)

        assert(decreased.weight == LoggedLoad.kilograms(-2.5f))
        assert(
            decreased.requireOneRm < start.oneRmFor(
                loggedLoad = null,
                reps = 6,
                blankIsBodyWeight = true,
            )!!,
        )
    }

    @Test
    fun `assisted minus at the bottom of the range adds assistance`() {
        val start = assistedSet(Weight.kilograms(25), 6)
        val decreased = start.decreaseAssisted()

        assert(decreased.weight == LoggedLoad.kilograms(-27.5f))
        assert(decreased.requireOneRm < start.requireOneRm)
    }

    @Test
    fun `adjust preserves previous performance`() {
        val previous = PreviousSetPerformance(Weight.kilograms(45).toLoggedLoad(), 12)
        val session = fullBodyA.toOverviewSession().let { overview ->
            overview.copy(
                exercises = overview.exercises.mapIndexed { index, exercise ->
                    if (index != 0) {
                        exercise
                    } else {
                        exercise.copy(
                            sets = exercise.sets.mapIndexed { setIndex, set ->
                                if (setIndex != 0) set else set.copy(previous = previous)
                            },
                        )
                    }
                },
            )
        }

        val actual = session.adjustExercise(session.exercises.first(), increase = true)

        assert(actual.exercises.first().sets.first().previous == previous)
        assert(actual.exercises.first().sets[1].previous == null)
    }

    private fun benchSet(kg: Float, reps: Int) = ExerciseSet(
        bench,
        Weight.kilograms(kg).toLoggedLoad(),
        reps,
        SetState.NotStated,
    )

    private fun lateralSet(kg: Float, reps: Int) = ExerciseSet(
        lateralRaise,
        Weight.kilograms(kg).toLoggedLoad(),
        reps,
        SetState.NotStated,
    )

    private fun ExerciseSet.increase() =
        adjust(benchRange, Equipment.Barbell.weightIncrement, increase = true)

    private fun ExerciseSet.decrease() =
        adjust(benchRange, Equipment.Barbell.weightIncrement, increase = false)

    private fun ExerciseSet.increaseLateral() =
        adjust(lateralRange, Equipment.Dumbbell.weightIncrement, increase = true)

    private fun ExerciseSet.decreaseLateral() =
        adjust(lateralRange, Equipment.Dumbbell.weightIncrement, increase = false)

    private fun assistedSet(weight: Weight?, reps: Int) = ExerciseSet(
        catalogExercise("assisted-pull-ups"),
        weight?.toLoggedLoad(Equipment.AssistedBodyWeight),
        reps,
        SetState.NotStated,
        bodyWeight = Weight.kilograms(80),
    )

    private fun ExerciseSet.increaseAssisted() =
        adjust(6..10, Equipment.AssistedBodyWeight.weightIncrement, increase = true)

    private fun ExerciseSet.decreaseAssisted() =
        adjust(6..10, Equipment.AssistedBodyWeight.weightIncrement, increase = false)
}

private val ExerciseSet.requireOneRm: Weight
    get() = checkNotNull(oneRm)
