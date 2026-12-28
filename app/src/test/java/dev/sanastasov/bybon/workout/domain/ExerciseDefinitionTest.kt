package dev.sanastasov.bybon.workout.domain

import kotlin.test.assertFailsWith
import org.junit.Test

class ExerciseDefinitionTest {

    @Test
    fun `id and name must be non-blank`() {
        assertFailsWith<IllegalArgumentException> {
            ExerciseDefinition(id = " ", name = "Lift")
        }
        assertFailsWith<IllegalArgumentException> {
            ExerciseDefinition(id = "lift", name = "")
        }
    }

    @Test
    fun `strong import nulls stay allowed`() {
        val definition = ExerciseDefinition(
            id = "some-new-lift",
            name = "Some New Lift",
            source = ExerciseSource.Import,
        )

        assert(definition.bodyPart == null)
        assert(definition.source == ExerciseSource.Import)
    }
}
