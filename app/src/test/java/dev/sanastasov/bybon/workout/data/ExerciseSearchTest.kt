package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.workout.domain.ExerciseQuery
import org.junit.Test

class ExerciseSearchTest {

    @Test
    fun `escapes like wildcards and compacts spaces`() {
        val query = ExerciseQuery("upper arms")
        assert(query.escapedQuery == "upper arms")
        assert(query.compactQuery == "upperarms")
        val wildcards = ExerciseQuery("""%_\""")
        assert(wildcards.escapedQuery == """\%\_\\""")
        assert(wildcards.compactQuery == """\%\_\\""")
        assert(wildcards.escapedQuery.unescapeLike() == """%_\""")
    }
}
