package dev.sanastasov.bybon.backup.data

import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.backup.domain.BackupCommand
import dev.sanastasov.bybon.backup.domain.BackupScope
import dev.sanastasov.bybon.backup.domain.BackupSliceOutcome
import dev.sanastasov.bybon.backup.domain.BackupStart
import dev.sanastasov.bybon.bodyweight.FakeBodyWeightRepository
import dev.sanastasov.bybon.workout.domain.ExerciseBackupRepository
import dev.sanastasov.bybon.workout.domain.ExerciseBackupStatus
import dev.sanastasov.bybon.workout.domain.ExerciseSyncCommand
import dev.sanastasov.bybon.workout.domain.ExerciseSyncResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BackupRepositoryImplTest {

    @Test
    fun `a full run syncs weights then exercises`() = runTest {
        val weights = FakeBodyWeightRepository()
        val exercises = FakeExerciseBackupRepository()
        val backup = BackupRepositoryImpl(weights, exercises)

        val result = backup.sync(
            BackupCommand(UserId("uid"), BackupStart.SignIn, BackupScope.Full),
        )

        assert(result.weights is BackupSliceOutcome.Weights)
        assert(result.exercises is BackupSliceOutcome.Exercises)
        assert(weights.syncs.size == 1)
        assert(exercises.syncs.size == 1)
    }

    @Test
    fun `a weights-only run skips exercises`() = runTest {
        val exercises = FakeExerciseBackupRepository()
        val backup = BackupRepositoryImpl(FakeBodyWeightRepository(), exercises)

        backup.sync(BackupCommand(UserId("uid"), BackupStart.Incremental, BackupScope.Weights))

        assert(exercises.syncs.isEmpty())
    }
}

private class FakeExerciseBackupRepository : ExerciseBackupRepository {
    val syncs = mutableListOf<ExerciseSyncCommand>()
    private val status = MutableStateFlow(ExerciseBackupStatus())

    override fun backupStatus(): Flow<ExerciseBackupStatus> = status

    override suspend fun sync(command: ExerciseSyncCommand): ExerciseSyncResult {
        syncs += command
        return ExerciseSyncResult.Completed
    }
}
