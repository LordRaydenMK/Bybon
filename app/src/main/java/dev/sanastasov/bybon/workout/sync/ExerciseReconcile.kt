package dev.sanastasov.bybon.workout.sync

import dev.sanastasov.bybon.workout.domain.ExerciseDefinition
import dev.sanastasov.bybon.workout.domain.ExerciseSource
import java.time.Instant

data class ExerciseSyncInput(
    val local: List<ExerciseDefinition>,
    val remote: List<RemoteExercise>,
)

sealed interface ExerciseSyncPlan {
    val uploads: List<ExerciseUpload>
    val cursor: Instant?

    data class UpToDate(
        override val cursor: Instant?,
    ) : ExerciseSyncPlan {
        override val uploads: List<ExerciseUpload> = emptyList()
    }

    data class UploadPhone(
        override val uploads: List<ExerciseUpload>,
        override val cursor: Instant?,
    ) : ExerciseSyncPlan {
        init {
            require(uploads.isNotEmpty()) { "UploadPhone requires at least one exercise" }
        }
    }
}

fun reconcileExercises(input: ExerciseSyncInput): ExerciseSyncPlan {
    val live = input.remote.filter { doc -> !doc.deleted }
    val cursor = input.remote.maxOfOrNull { it.updatedAt }
    if (live.isNotEmpty()) {
        return ExerciseSyncPlan.UpToDate(cursor)
    }
    val uploads = input.local
        .filter { it.source != ExerciseSource.Shipped }
        .map { definition ->
            ExerciseUpload(
                id = definition.id,
                definition = definition,
                deleted = false,
            )
        }
    return if (uploads.isEmpty()) {
        ExerciseSyncPlan.UpToDate(cursor)
    } else {
        ExerciseSyncPlan.UploadPhone(uploads = uploads, cursor = cursor)
    }
}
