package dev.sanastasov.bybon.workout.data

import org.junit.Test

class ExerciseSearchTest {

    @Test
    fun `blank query has no pattern`() {
        assert("".toExerciseSearch() == null)
        assert("   ".toExerciseSearch() == null)
    }

    @Test
    fun `escapes like wildcards and compacts spaces`() {
        assert(
            "upper arms".toExerciseSearch() == ExerciseSearch(
                escaped = "upper arms",
                compact = "upperarms",
            ),
        )
        val wildcards = """%_\""".toExerciseSearch()
        assert(wildcards == ExerciseSearch(escaped = """\%\_\\""", compact = """\%\_\\"""))
        assert(wildcards?.escaped?.unescapeLike() == """%_\""")
    }
}
