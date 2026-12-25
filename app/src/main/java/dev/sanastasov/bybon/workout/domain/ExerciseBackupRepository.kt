package dev.sanastasov.bybon.workout.domain

import kotlinx.coroutines.flow.Flow

interface ExerciseBackupRepository {

    fun backupStatus(): Flow<ExerciseBackupStatus>

    /**
     * Upload local import and user exercises when the cloud has no live documents.
     * A known remote failure throws [ExerciseSyncException]. Pending rows stay.
     */
    suspend fun sync(command: ExerciseSyncCommand): ExerciseSyncResult
}
