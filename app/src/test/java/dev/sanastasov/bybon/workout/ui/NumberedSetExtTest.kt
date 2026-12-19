package dev.sanastasov.bybon.workout.ui

import dev.sanastasov.bybon.workout.domain.ExerciseSet
import dev.sanastasov.bybon.workout.domain.LoggedLoad
import dev.sanastasov.bybon.workout.domain.NumberedSet
import dev.sanastasov.bybon.workout.domain.PreviousSetPerformance
import dev.sanastasov.bybon.workout.domain.SetState
import dev.sanastasov.bybon.workout.domain.Weight
import dev.sanastasov.bybon.workout.domain.catalogExercise
import dev.sanastasov.bybon.workout.domain.toLoggedLoad
import org.junit.Test

class NumberedSetExtTest {

    private val bench = catalogExercise("bench-press")

    @Test
    fun `work set labels use set number and 1RM`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                bench,
                Weight.kilograms(50).toLoggedLoad(),
                8,
                SetState.NotStated,
                PreviousSetPerformance(Weight.kilograms(45).toLoggedLoad(), 9),
            ),
            isWarmup = false,
            index = 0,
        )

        assert(numbered.workSetNumber == 1)
        assert(numbered.warmupSetNumber == null)
        assert(numbered.setNumber == 1)
        assert(numbered.setTitle == "Set 1")
        assert(numbered.oneRmLabel == "@ 62.07 kg 1RM")
        assert(numbered.oneRmDeltaLabel == "+4.21kg")
        assert(numbered.previousLabel == "45 x 9, @ 57.86 kg 1RM")
        assert(
            numbered.overviewContentDescription ==
                "Set 1, 50 kg by 8, @ 62.07 kg 1RM, +4.21kg. Previous: 45 x 9, @ 57.86 kg 1RM",
        )
        assert(numbered.completedContentDescription == "1. 50 kg x 8 @ 62.07 kg 1RM")
    }

    @Test
    fun `assisted load labels use a minus prefix`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                catalogExercise("assisted-pull-ups"),
                LoggedLoad.kilograms(-25f),
                8,
                SetState.NotStated,
                bodyWeight = Weight.kilograms(80),
            ),
            isWarmup = false,
            index = 0,
        )

        assert(numbered.weightRepsLabel == "-25 kg x 8")
        assert(numbered.overviewContentDescription.contains("-25 kg by 8"))
    }

    @Test
    fun `previous assisted blank load is zero kilograms`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                catalogExercise("assisted-pull-ups"),
                Weight.kilograms(20).toLoggedLoad(),
                8,
                SetState.NotStated,
                PreviousSetPerformance(null, 8),
            ),
            isWarmup = false,
            index = 0,
        )

        assert(numbered.previousLabel == "0 x 8, -")
    }

    @Test
    fun `missing load renders as dash and has no 1RM`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                catalogExercise("assisted-pull-ups"),
                null,
                8,
                SetState.Completed(),
            ),
            isWarmup = false,
            index = 0,
        )

        assert(numbered.oneRmLabel == "-")
        assert(numbered.weightRepsLabel == "0 kg x 8")
        assert(numbered.oneRmDeltaLabel == "-")
        assert(numbered.overviewContentDescription == "Set 1, 0 kg by 8, -, -")
        assert(numbered.completedContentDescription == "1. 0 kg x 8 @ -")
    }

    @Test
    fun `in-progress warmup description omits 1RM`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                bench,
                Weight.kilograms(20).toLoggedLoad(),
                8,
                SetState.InProgress,
            ),
            isWarmup = true,
            index = 0,
        )

        assert(numbered.warmupSetNumber == 1)
        assert(numbered.workSetNumber == null)
        assert(numbered.setNumber == 1)
        assert(numbered.setTitle == "Warmup set")
        assert(numbered.sessionContentDescription == "Warmup set in progress, 20 kg by 8")
        assert(numbered.completeSetContentDescription == "Mark Warmup set complete")
        assert(numbered.weightFieldContentDescription == "Warmup set weight")
        assert(numbered.repsFieldContentDescription == "Warmup set reps")
        assert(numbered.overviewContentDescription == "Warmup set, 20 kg by 8")
    }

    @Test
    fun `in-progress work set complete action names the set number`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                bench,
                Weight.kilograms(50).toLoggedLoad(),
                8,
                SetState.InProgress,
            ),
            isWarmup = false,
            index = 0,
        )

        assert(
            numbered.sessionContentDescription ==
                "Set 1 in progress, 50 kg by 8, @ 62.07 kg 1RM, -",
        )
        assert(numbered.completeSetContentDescription == "Mark Set 1 complete")
        assert(numbered.weightFieldContentDescription == "Set 1 weight")
        assert(numbered.repsFieldContentDescription == "Set 1 reps")
    }

    @Test
    fun `warmup notification text prefixes w and uses weight times reps`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                bench,
                Weight.kilograms(40).toLoggedLoad(),
                8,
                SetState.InProgress,
            ),
            isWarmup = true,
            index = 0,
        )

        assert(numbered.notificationText(2) == "[w] 1/2 Barbell Bench Press 40 kg x 8")
    }

    @Test
    fun `second warmup notification text uses warmup index over warmup count`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                bench,
                Weight.kilograms(40).toLoggedLoad(),
                4,
                SetState.InProgress,
            ),
            isWarmup = true,
            index = 1,
        )

        assert(numbered.setNumber == 2)
        assert(numbered.notificationText(3) == "[w] 2/3 Barbell Bench Press 40 kg x 4")
    }

    @Test
    fun `work notification text uses exercise name and weight times reps`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                bench,
                Weight.kilograms(50).toLoggedLoad(),
                9,
                SetState.InProgress,
            ),
            isWarmup = false,
            index = 0,
        )

        assert(numbered.notificationText(3) == "1/3 Barbell Bench Press 50 kg x 9")
    }

    @Test
    fun `second work notification text uses set index over work count`() {
        val numbered = NumberedSet(
            set = ExerciseSet(
                bench,
                Weight.kilograms(50).toLoggedLoad(),
                9,
                SetState.InProgress,
            ),
            isWarmup = false,
            index = 1,
        )

        assert(numbered.setNumber == 2)
        assert(numbered.notificationText(3) == "2/3 Barbell Bench Press 50 kg x 9")
    }

    @Test
    fun `notification text uses dash when load is missing`() {
        val pullUp = catalogExercise("assisted-pull-ups")
        val numbered = NumberedSet(
            set = ExerciseSet(
                pullUp,
                null,
                8,
                SetState.InProgress,
            ),
            isWarmup = false,
            index = 0,
        )

        assert(numbered.notificationText(3) == "1/3 ${pullUp.name} 0 kg x 8")
    }
}
