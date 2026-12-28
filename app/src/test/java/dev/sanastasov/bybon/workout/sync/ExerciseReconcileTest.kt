package dev.sanastasov.bybon.workout.sync

import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseSource
import dev.sanastasov.bybon.workout.domain.InvalidExerciseDocument
import java.time.Instant
import kotlin.test.assertFailsWith
import org.junit.Test

class ExerciseReconcileTest {

    @Test
    fun `empty cloud uploads import and user rows and skips shipped`() {
        val plan = reconcileExercises(
            ExerciseSyncInput(
                local = listOf(shipped(), imported(), user()),
                remote = emptyList(),
            ),
        )

        val upload = plan as ExerciseSyncPlan.UploadPhone
        assert(upload.uploads.map { it.id } == listOf("some-new-lift", "my-curl"))
        assert(upload.uploads.none { it.id == "bench-press" })
    }

    @Test
    fun `a live cloud document does not upload or restore`() {
        val plan = reconcileExercises(
            ExerciseSyncInput(
                local = listOf(shipped()),
                remote = listOf(remote(imported())),
            ),
        )

        assert(plan is ExerciseSyncPlan.UpToDate)
    }

    @Test
    fun `parse rejects a shipped source and a blank id`() {
        assertFailsWith<InvalidExerciseDocument> {
            parseExerciseDocument(" ", liveFields())
        }
        assertFailsWith<InvalidExerciseDocument> {
            parseExerciseDocument("some-new-lift", liveFields(source = "shipped"))
        }
        assertFailsWith<InvalidExerciseDocument> {
            parseExerciseDocument("some-new-lift", liveFields(updatedAt = null))
        }
    }

    @Test
    fun `parse reads a live import document`() {
        val remote = parseExerciseDocument("some-new-lift", liveFields())

        assert(remote.definition == imported())
        assert(!remote.deleted)
    }

    private fun shipped() = ExerciseDefinition(id = "bench-press", name = "Bench Press")

    private fun imported() = ExerciseDefinition(
        id = "some-new-lift",
        name = "Some New Lift",
        source = ExerciseSource.Import,
    )

    private fun user() = ExerciseDefinition(
        id = "my-curl",
        name = "My Curl",
        source = ExerciseSource.User,
    )

    private fun remote(definition: ExerciseDefinition) = RemoteExercise(
        id = definition.id,
        definition = definition,
        deleted = false,
        updatedAt = Instant.ofEpochMilli(1),
    )

    private fun liveFields(
        source: String = "import",
        updatedAt: Instant? = Instant.ofEpochMilli(1),
    ) = ExerciseDocumentFields(
        name = "Some New Lift",
        source = source,
        bodyPart = null,
        equipment = null,
        mechanic = null,
        primaryMuscles = emptyList(),
        secondaryMuscles = emptyList(),
        equipmentSlug = null,
        forceType = null,
        difficulty = null,
        tags = emptyList(),
        description = null,
        instructions = null,
        tips = null,
        imageStart = null,
        imagePeak = null,
        imageMain = null,
        deleted = false,
        updatedAt = updatedAt,
    )
}
