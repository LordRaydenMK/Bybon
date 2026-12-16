package dev.sanastasov.bybon.workout.domain

import org.junit.Test

class OneRmChangeTest {

    @Test
    fun `oneRmChange is improved when the new estimate is higher`() {
        val set = benchSet(
            50f,
            10,
            previous = PreviousSetPerformance(Weight.kilograms(45).toLoggedLoad(), 8),
        )
        val current = checkNotNull(set.oneRm)
        val previous = checkNotNull(set.previousOneRm)

        assert(
            set.oneRmChange() == OneRmChange.Improved(OneRmChange.How.OneRm(current - previous)),
        )
    }

    @Test
    fun `oneRmChange is declined when the new estimate is lower`() {
        val set = benchSet(
            45f,
            8,
            previous = PreviousSetPerformance(Weight.kilograms(45).toLoggedLoad(), 10),
        )
        val current = checkNotNull(set.oneRm)
        val previous = checkNotNull(set.previousOneRm)

        assert(
            set.oneRmChange() == OneRmChange.Declined(OneRmChange.How.OneRm(previous - current)),
        )
    }

    @Test
    fun `oneRmChange is maintained when the estimates match`() {
        val previous = PreviousSetPerformance(Weight.kilograms(45).toLoggedLoad(), 9)

        assert(benchSet(45f, 9, previous).oneRmChange() == OneRmChange.Maintained)
    }

    @Test
    fun `oneRmChange is absent when either estimate is missing`() {
        val previous = PreviousSetPerformance(Weight.kilograms(45).toLoggedLoad(), 9)

        assert(benchSet(weight = null, reps = 8, previous = previous).oneRmChange() == null)
        assert(benchSet(45f, 9, previous = null).oneRmChange() == null)
    }

    private fun benchSet(
        weight: Float?,
        reps: Int,
        previous: PreviousSetPerformance?,
    ): ExerciseSet = ExerciseSet(
        catalogExercise("bench-press"),
        weight?.let { LoggedLoad.kilogramsOrNull(it) },
        reps,
        SetState.NotStated,
        previous = previous,
    )
}
