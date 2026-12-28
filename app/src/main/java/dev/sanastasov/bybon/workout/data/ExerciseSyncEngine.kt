package dev.sanastasov.bybon.workout.data

import com.google.firebase.FirebaseException
import dev.sanastasov.bybon.time.InstantProvider
import dev.sanastasov.bybon.workout.domain.ExerciseBackupStatus
import dev.sanastasov.bybon.workout.domain.ExerciseSyncCommand
import dev.sanastasov.bybon.workout.domain.ExerciseSyncException
import dev.sanastasov.bybon.workout.domain.ExerciseSyncOp
import dev.sanastasov.bybon.workout.domain.ExerciseSyncResult
import dev.sanastasov.bybon.workout.domain.InvalidExerciseDocument
import dev.sanastasov.bybon.workout.sync.ExerciseCloud
import dev.sanastasov.bybon.workout.sync.ExerciseSyncInput
import dev.sanastasov.bybon.workout.sync.ExerciseSyncPlan
import dev.sanastasov.bybon.workout.sync.reconcileExercises
import java.io.IOException
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class ExerciseSyncEngine(
    private val exercises: ExerciseDao,
    private val syncDao: ExerciseSyncDao,
    private val cloud: ExerciseCloud,
    private val instantProvider: InstantProvider,
    private val seedCatalog: suspend () -> Unit,
) {
    private val gate = Mutex()
    private val syncFailure = MutableStateFlow<ExerciseSyncException?>(null)

    fun status(): Flow<ExerciseBackupStatus> = combine(
        syncDao.observeOps(),
        syncDao.observeState(),
        syncFailure,
    ) { ops, state, failure ->
        ExerciseBackupStatus(
            pending = ops.isNotEmpty(),
            lastSuccess = state?.lastSuccessMillis?.let(Instant::ofEpochMilli),
            syncFailure = failure,
        )
    }

    suspend fun sync(command: ExerciseSyncCommand): ExerciseSyncResult = gate.withLock {
        try {
            val result = uploadIfCloudEmpty(command)
            syncFailure.value = null
            result
        } catch (cause: InvalidExerciseDocument) {
            rememberFailure(cause)
        } catch (cause: FirebaseException) {
            rememberFailure(cause)
        } catch (cause: IOException) {
            rememberFailure(cause)
        }
    }

    private fun rememberFailure(cause: Exception): Nothing {
        val failure = ExerciseSyncException(cause)
        syncFailure.value = failure
        throw failure
    }

    private suspend fun uploadIfCloudEmpty(command: ExerciseSyncCommand): ExerciseSyncResult {
        seedCatalog()
        val remote = cloud.readAll(command.uid.value)
        val local = exercises.all().map { it.toDefinition() }
        val pending = pendingOps()
        val plan = reconcileExercises(
            ExerciseSyncInput(
                local = local,
                remote = remote,
            ),
        )
        if (plan is ExerciseSyncPlan.UploadPhone) {
            cloud.write(command.uid.value, plan.uploads)
            clearUploadedPending(pending, plan.uploads.map { it.id }.toSet())
        }
        val instant = instantProvider.now()
        val pendingLeft = syncDao.observeOps().first().isNotEmpty()
        val previous = syncDao.observeState().first()
        syncDao.upsertState(
            ExerciseSyncStateEntity(
                lastSyncedUid = command.uid.value,
                lastSuccessMillis = if (pendingLeft) {
                    previous?.lastSuccessMillis
                } else {
                    instant.toEpochMilli()
                },
            ),
        )
        return ExerciseSyncResult.Completed
    }

    private suspend fun pendingOps(): List<ExerciseSyncOp> =
        syncDao.observeOps().first().map { it.toOp() }

    private suspend fun clearUploadedPending(
        pending: List<ExerciseSyncOp>,
        uploadedIds: Set<String>,
    ) {
        pending.filter { it.exerciseId in uploadedIds }.forEach { op ->
            when (op) {
                is ExerciseSyncOp.Delete ->
                    syncDao.deleteMatching(op.exerciseId, ExerciseSyncOpEntity.DELETE)

                is ExerciseSyncOp.Upsert ->
                    syncDao.deleteMatching(op.exerciseId, ExerciseSyncOpEntity.UPSERT)
            }
        }
    }
}

private fun ExerciseSyncOpEntity.toOp(): ExerciseSyncOp = when (kind) {
    ExerciseSyncOpEntity.DELETE -> ExerciseSyncOp.Delete(exerciseId)
    ExerciseSyncOpEntity.UPSERT -> ExerciseSyncOp.Upsert(exerciseId)
    else -> error("Unknown exercise sync op '$kind'")
}
