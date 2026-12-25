package dev.sanastasov.bybon.backup.data

import dev.sanastasov.bybon.backup.domain.BackupCommand
import dev.sanastasov.bybon.backup.domain.BackupRepository
import dev.sanastasov.bybon.backup.domain.BackupRunResult
import dev.sanastasov.bybon.backup.domain.BackupScope
import dev.sanastasov.bybon.backup.domain.BackupSliceOutcome
import dev.sanastasov.bybon.backup.domain.BackupStart
import dev.sanastasov.bybon.bodyweight.domain.BodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncException
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.workout.domain.ExerciseBackupRepository
import dev.sanastasov.bybon.workout.domain.ExerciseSyncCommand
import dev.sanastasov.bybon.workout.domain.ExerciseSyncException
import dev.sanastasov.bybon.workout.domain.ExerciseSyncStart

class BackupRepositoryImpl(
    private val weights: BodyWeightRepository,
    private val exercises: ExerciseBackupRepository,
) : BackupRepository {

    override suspend fun sync(command: BackupCommand): BackupRunResult {
        val weightOutcome = runWeight(command)
        val exerciseOutcome = if (command.scope == BackupScope.Full) {
            runExercise(command)
        } else {
            BackupSliceOutcome.Skipped
        }
        return BackupRunResult(weights = weightOutcome, exercises = exerciseOutcome)
    }

    private suspend fun runWeight(command: BackupCommand): BackupSliceOutcome = try {
        BackupSliceOutcome.Weights(
            weights.sync(
                WeightSyncCommand(
                    uid = command.uid,
                    start = command.start.toWeightStart(),
                ),
            ),
        )
    } catch (failure: WeightSyncException) {
        BackupSliceOutcome.WeightFailure(failure)
    }

    private suspend fun runExercise(command: BackupCommand): BackupSliceOutcome = try {
        BackupSliceOutcome.Exercises(
            exercises.sync(
                ExerciseSyncCommand(
                    uid = command.uid,
                    start = command.start.toExerciseStart(),
                ),
            ),
        )
    } catch (failure: ExerciseSyncException) {
        BackupSliceOutcome.ExerciseFailure(failure)
    }
}

private fun BackupStart.toWeightStart(): WeightSyncStart = when (this) {
    BackupStart.SignIn -> WeightSyncStart.SignIn
    BackupStart.Incremental -> WeightSyncStart.Incremental
}

private fun BackupStart.toExerciseStart(): ExerciseSyncStart = when (this) {
    BackupStart.SignIn -> ExerciseSyncStart.SignIn
    BackupStart.Incremental -> ExerciseSyncStart.Incremental
}
