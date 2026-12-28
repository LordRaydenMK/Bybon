package dev.sanastasov.bybon.backup.domain

import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.FakeBodyWeightRepository
import dev.sanastasov.bybon.workout.domain.ExerciseBackupRepository
import dev.sanastasov.bybon.workout.domain.ExerciseBackupStatus
import dev.sanastasov.bybon.workout.domain.ExerciseSyncCommand
import dev.sanastasov.bybon.workout.domain.ExerciseSyncResult
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Test

class BackupUseCaseTest {

    @Test
    fun `a full run syncs body weight then exercises`() = runTest {
        val bodyWeight = FakeBodyWeightRepository()
        val exercises = FakeExerciseBackupRepository()
        val backup = BackupUseCase(bodyWeight, exercises)

        val result = backup.sync(
            BackupCommand(UserId("uid"), BackupStart.SignIn, BackupScope.Full),
        )

        assert(result.bodyWeight is BackupSliceOutcome.BodyWeight)
        assert(result.exercises is BackupSliceOutcome.Exercises)
        assert(bodyWeight.syncs.size == 1)
        assert(exercises.syncs.size == 1)
    }

    @Test
    fun `a body-weight-only run skips exercises`() = runTest {
        val exercises = FakeExerciseBackupRepository()
        val backup = BackupUseCase(FakeBodyWeightRepository(), exercises)

        backup.sync(BackupCommand(UserId("uid"), BackupStart.Incremental, BackupScope.BodyWeight))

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
