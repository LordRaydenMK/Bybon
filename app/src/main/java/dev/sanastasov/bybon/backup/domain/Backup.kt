package dev.sanastasov.bybon.backup.domain

import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncException
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.workout.domain.ExerciseSyncException
import dev.sanastasov.bybon.workout.domain.ExerciseSyncResult

enum class BackupStart { SignIn, Incremental }

enum class BackupScope { Full, Weights }

data class BackupCommand(
    val uid: UserId,
    val start: BackupStart,
    val scope: BackupScope,
)

sealed interface BackupSliceOutcome {
    data object Skipped : BackupSliceOutcome

    data class Weights(
        val result: WeightSyncResult,
    ) : BackupSliceOutcome

    data class Exercises(
        val result: ExerciseSyncResult,
    ) : BackupSliceOutcome

    data class WeightFailure(
        val failure: WeightSyncException,
    ) : BackupSliceOutcome

    data class ExerciseFailure(
        val failure: ExerciseSyncException,
    ) : BackupSliceOutcome
}

data class BackupRunResult(
    val weights: BackupSliceOutcome,
    val exercises: BackupSliceOutcome,
) {
    val retry: Boolean
        get() = weights is BackupSliceOutcome.WeightFailure ||
            exercises is BackupSliceOutcome.ExerciseFailure

    val weightIssue: WeightSyncIssue?
        get() = (weights as? BackupSliceOutcome.Weights)
            ?.result
            ?.let { result ->
                (result as? WeightSyncResult.Conflict)?.let {
                    WeightSyncIssue.Conflict(it.conflict)
                }
            }

    val weightFailed: Boolean
        get() = weights is BackupSliceOutcome.WeightFailure
}
