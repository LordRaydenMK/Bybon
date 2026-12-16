package dev.sanastasov.bybon.workout.domain

import org.junit.Test

class BodyWeightLoadTest {

    private val bodyWeight = Weight.kilograms(80)
    private val dip = ExerciseDefinition(
        "chest-dip",
        "Chest Dip",
        BodyPart.Chest,
        Equipment.Bodyweight,
        Mechanic.Compound,
    )
    private val pullUp = catalogExercise("assisted-pull-ups")

    @Test
    fun `bodyweight added load is body weight plus the plates`() {
        val set = dipSet(weight = Weight.kilograms(10), sign = LoadSign.Added)

        assert(set.effectiveLoad == Weight.kilograms(90))
        assert(set.oneRm == Weight.kilograms(estimateOneRmKg(90f, 8)))
    }

    @Test
    fun `bodyweight assistance is body weight minus the assistance`() {
        val set = dipSet(weight = Weight.kilograms(10), sign = LoadSign.Assistance)

        assert(set.effectiveLoad == Weight.kilograms(70))
        assert(set.oneRm == Weight.kilograms(estimateOneRmKg(70f, 8)))
    }

    @Test
    fun `completed bodyweight set with no external load uses body weight`() {
        val set = dipSet(weight = null, sign = LoadSign.Added)

        assert(set.effectiveLoad == bodyWeight)
        assert(listOf(set).volumeLoad() == Weight.kilograms(80f * 8))
    }

    @Test
    fun `live bodyweight set with no external load has no effective load`() {
        val set = dipSet(weight = null, sign = LoadSign.Added, state = SetState.NotStated)

        assert(set.effectiveLoad == null)
        assert(set.oneRm == null)
    }

    @Test
    fun `bodyweight load is missing without a body weight`() {
        val set = dipSet(weight = Weight.kilograms(10), sign = LoadSign.Added, bodyWeight = null)

        assert(set.effectiveLoad == null)
        assert(set.oneRm == null)
        assert(listOf(set).volumeLoad() == null)
    }

    @Test
    fun `assisted added weight is body weight plus the plates`() {
        val set = ExerciseSet(
            pullUp,
            Weight.kilograms(5),
            8,
            SetState.Completed(),
            bodyWeight = bodyWeight,
            loadSign = LoadSign.Added,
        )

        assert(set.effectiveLoad == Weight.kilograms(85))
        assert(set.oneRm == Weight.kilograms(estimateOneRmKg(85f, 8)))
    }

    @Test
    fun `assistance at or above body weight has no effective load`() {
        val set = dipSet(weight = Weight.kilograms(80), sign = LoadSign.Assistance)

        assert(set.effectiveLoad == null)
        assert(set.oneRm == null)
    }

    @Test
    fun `missing body weight ranks a higher external load as better`() {
        val assisted = dipSet(
            weight = Weight.kilograms(10),
            sign = LoadSign.Assistance,
            bodyWeight = null,
        )
        val added = dipSet(weight = Weight.kilograms(5), sign = LoadSign.Added, bodyWeight = null)

        assert(
            added.performanceChange(assisted) == OneRmChange.Improved(
                OneRmChange.How.ExternalLoad(Weight.kilograms(15)),
            ),
        )
    }

    private fun dipSet(
        weight: Weight?,
        sign: LoadSign,
        bodyWeight: Weight? = this.bodyWeight,
        state: SetState = SetState.Completed(),
    ): ExerciseSet = ExerciseSet(
        exerciseDefinition = dip,
        weight = weight,
        reps = 8,
        setState = state,
        bodyWeight = bodyWeight,
        loadSign = sign,
    )
}
