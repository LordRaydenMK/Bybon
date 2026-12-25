package dev.sanastasov.bybon.workout.data

import dev.sanastasov.bybon.time.InstantProvider
import dev.sanastasov.bybon.workout.domain.ExerciseBackupRepository
import dev.sanastasov.bybon.workout.domain.ExerciseBackupStatus
import dev.sanastasov.bybon.workout.domain.ExerciseSyncCommand
import dev.sanastasov.bybon.workout.domain.ExerciseSyncResult
import dev.sanastasov.bybon.workout.sync.ExerciseCloud
import kotlinx.coroutines.flow.Flow

class ExerciseBackupRepositoryImpl(
    exerciseDao: ExerciseDao,
    syncDao: ExerciseSyncDao,
    cloud: ExerciseCloud,
    seedCatalog: suspend () -> Unit,
    instantProvider: InstantProvider = InstantProvider.system,
) : ExerciseBackupRepository {

    private val syncEngine = ExerciseSyncEngine(
        exercises = exerciseDao,
        syncDao = syncDao,
        cloud = cloud,
        instantProvider = instantProvider,
        seedCatalog = seedCatalog,
    )

    override fun backupStatus(): Flow<ExerciseBackupStatus> = syncEngine.status()

    override suspend fun sync(command: ExerciseSyncCommand): ExerciseSyncResult =
        syncEngine.sync(command)
}
