package dev.sanastasov.bybon.workout.domain

import org.junit.Test

class ExerciseQueryTest {

    @Test
    fun `blank query matches every exercise`() {
        assert(row.matchesExerciseQuery(""))
        assert(row.matchesExerciseQuery("   "))
        assert(plank.matchesExerciseQuery(" "))
    }

    @Test
    fun `matches name body part equipment and muscles`() {
        assert(row.matchesExerciseQuery("lateral row"))
        assert(row.matchesExerciseQuery("MACHINE"))
        assert(row.matchesExerciseQuery("biceps"))
        assert(row.matchesExerciseQuery("biceps brachii"))
        assert(row.matchesExerciseQuery("latissimus dorsi"))
        assert(arms.matchesExerciseQuery("upper arms"))
        assert(arms.matchesExerciseQuery("UPPERARMS"))
        assert(pullUp.matchesExerciseQuery("assisted"))
        assert(pullUp.matchesExerciseQuery("pull up"))
        assert(!row.matchesExerciseQuery("pin-loaded"))
        assert(!row.matchesExerciseQuery("pull day"))
        assert(!arms.matchesExerciseQuery("bench"))
    }

    @Test
    fun `like wildcards are literal characters`() {
        assert(!plank.matchesExerciseQuery("%"))
        assert(!plank.matchesExerciseQuery("_"))
        assert(row.matchesExerciseQuery("_"))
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
