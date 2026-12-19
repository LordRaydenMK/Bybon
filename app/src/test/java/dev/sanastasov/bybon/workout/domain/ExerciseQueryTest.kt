package dev.sanastasov.bybon.workout.domain

import kotlin.test.assertFailsWith
import org.junit.Test

class ExerciseQueryTest {

    @Test
    fun `query is trimmed and never empty`() {
        assert("".toExerciseQueryOrNull() == null)
        assert("   ".toExerciseQueryOrNull() == null)
        assert("  curl  ".toExerciseQueryOrNull() == ExerciseQuery("curl"))
        assertFailsWith<IllegalArgumentException> { ExerciseQuery("") }
        assertFailsWith<IllegalArgumentException> { ExerciseQuery("   ") }
        assertFailsWith<IllegalArgumentException> { ExerciseQuery(" curl") }
    }

    @Test
    fun `matches name body part equipment and muscles`() {
        assert(row.matchesExerciseQuery(ExerciseQuery("lateral row")))
        assert(row.matchesExerciseQuery(ExerciseQuery("MACHINE")))
        assert(row.matchesExerciseQuery(ExerciseQuery("biceps")))
        assert(row.matchesExerciseQuery(ExerciseQuery("biceps brachii")))
        assert(row.matchesExerciseQuery(ExerciseQuery("latissimus dorsi")))
        assert(arms.matchesExerciseQuery(ExerciseQuery("upper arms")))
        assert(arms.matchesExerciseQuery(ExerciseQuery("UPPERARMS")))
        assert(pullUp.matchesExerciseQuery(ExerciseQuery("assisted")))
        assert(pullUp.matchesExerciseQuery(ExerciseQuery("pull up")))
        assert(!row.matchesExerciseQuery(ExerciseQuery("pin-loaded")))
        assert(!row.matchesExerciseQuery(ExerciseQuery("pull day")))
        assert(!arms.matchesExerciseQuery(ExerciseQuery("bench")))
    }

    @Test
    fun `like wildcards are literal characters`() {
        assert(!plank.matchesExerciseQuery(ExerciseQuery("%")))
        assert(!plank.matchesExerciseQuery(ExerciseQuery("_")))
        assert(row.matchesExerciseQuery(ExerciseQuery("_")))
    }

    private val row = ExerciseDefinition(
        id = "iso-lat-row",
        name = "Iso-Lateral Row (machine)",
        bodyPart = BodyPart.Back,
        equipment = Equipment.Machine,
        mechanic = Mechanic.Compound,
        primaryMuscles = listOf("latissimus_dorsi", "rhomboids"),
        secondaryMuscles = listOf("biceps_brachii", "posterior_deltoid"),
        equipmentSlug = "iso_lateral_row_machine",
        tags = listOf("pull_day"),
        description = "A pin-loaded row that loads the lats and upper back.",
    )

    private val arms = ExerciseDefinition(
        id = "curl",
        name = "Incline Curl",
        bodyPart = BodyPart.UpperArms,
        equipment = Equipment.Dumbbell,
        mechanic = Mechanic.Isolation,
        primaryMuscles = listOf("biceps_brachii"),
    )

    private val plank = ExerciseDefinition(
        id = "plank",
        name = "Plank",
        bodyPart = BodyPart.Core,
        equipment = Equipment.Bodyweight,
        mechanic = Mechanic.Isolation,
    )

    private val pullUp = ExerciseDefinition(
        id = "assisted-pull-ups",
        name = "Pull Up (assisted)",
        bodyPart = BodyPart.Back,
        equipment = Equipment.AssistedBodyWeight,
        mechanic = Mechanic.Compound,
        equipmentSlug = "assisted_pullup_machine",
    )
}
