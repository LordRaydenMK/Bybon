package dev.sanastasov.bybon.backup.domain

import dev.sanastasov.bybon.bodyweight.domain.BodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncException
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.workout.domain.ExerciseBackupRepository
import dev.sanastasov.bybon.workout.domain.ExerciseSyncCommand
import dev.sanastasov.bybon.workout.domain.ExerciseSyncException
import dev.sanastasov.bybon.workout.domain.ExerciseSyncStart

class BackupUseCase(
    private val bodyWeight: BodyWeightRepository,
    private val exercises: ExerciseBackupRepository,
) {

    suspend fun sync(command: BackupCommand): BackupRunResult {
        val bodyWeightOutcome = runBodyWeight(command)
        val exerciseOutcome = if (command.scope == BackupScope.Full) {
            runExercise(command)
        } else {
            BackupSliceOutcome.Skipped
        }
        return BackupRunResult(bodyWeight = bodyWeightOutcome, exercises = exerciseOutcome)
    }

    private suspend fun runBodyWeight(command: BackupCommand): BackupSliceOutcome = try {
        BackupSliceOutcome.BodyWeight(
            bodyWeight.sync(
                WeightSyncCommand(
                    uid = command.uid,
                    start = command.start.toWeightStart(),
                ),
            ),
        )
    } catch (failure: WeightSyncException) {
        BackupSliceOutcome.BodyWeightFailure(failure)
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
