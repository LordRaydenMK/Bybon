package dev.sanastasov.bybon.bodyweight.data

import com.google.firebase.FirebaseException
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.BodyWeight
import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import dev.sanastasov.bybon.bodyweight.domain.WeightBackupStatus
import dev.sanastasov.bybon.bodyweight.domain.WeightDateSpan
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncOp
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.bodyweight.domain.toSyncIssue
import dev.sanastasov.bybon.bodyweight.sync.RemoteWeight
import dev.sanastasov.bybon.bodyweight.sync.WeightCloud
import dev.sanastasov.bybon.bodyweight.sync.WeightSyncInput
import dev.sanastasov.bybon.bodyweight.sync.WeightSyncPlan
import dev.sanastasov.bybon.bodyweight.sync.reconcileWeights
import java.io.IOException
import java.time.Clock
import java.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

internal class WeightSyncEngine(
    private val weights: WeightDao,
    private val syncDao: WeightSyncDao,
    private val cloud: WeightCloud,
    private val clock: Clock,
) {
    private val gate = Mutex()
    private val syncIssue = MutableStateFlow<WeightSyncIssue?>(null)

    fun status(): Flow<WeightBackupStatus> = combine(
        syncDao.observeOps(),
        syncDao.observeState(),
        syncIssue,
    ) { ops, state, issue ->
        WeightBackupStatus(
            pending = ops.isNotEmpty(),
            lastSuccess = state?.lastSuccessMillis?.let(Instant::ofEpochMilli),
            summary = state?.toSummary(),
            syncedEntries = state?.syncedEntries,
            syncIssue = issue,
        )
    }

    suspend fun sync(command: WeightSyncCommand): WeightSyncResult = gate.withLock {
        val result = try {
            pull(command)
        } catch (_: FirebaseException) {
            WeightSyncResult.Unavailable
        } catch (_: IOException) {
            WeightSyncResult.Unavailable
        }
        syncIssue.value = result.toSyncIssue()
        result
    }

    suspend fun clearSyncIssue() {
        gate.withLock { syncIssue.value = null }
    }

    suspend fun dismissSummary() {
        gate.withLock {
            val current = syncDao.observeState().first() ?: return@withLock
            syncDao.upsertState(
                current.copy(
                    summaryCount = null,
                    summaryEarliest = null,
                    summaryLatest = null,
                ),
            )
        }
    }

    private suspend fun pull(command: WeightSyncCommand): WeightSyncResult {
        val state = syncDao.observeState().first()
        val previous = state?.lastSyncedUid?.let(::UserId)
        val uidChanged = previous != null && previous != command.uid
        val cursor = state?.cursorMillis?.let(Instant::ofEpochMilli)
        val full = command.start == WeightSyncStart.SignIn ||
            cursor == null ||
            uidChanged
        val remote = if (full) {
            cloud.readAll(command.uid.value)
        } else {
            cloud.readUpdatedAfter(command.uid.value, cursor)
        }
        val local = weights.bodyWeightEntries()
        val pending = pendingOps()
        return applyPlan(command.uid, local, state, remote, full, pending)
    }

    private suspend fun applyPlan(
        uid: UserId,
        local: List<BodyWeightEntry>,
        state: WeightSyncStateEntity?,
        remote: List<RemoteWeight>,
        full: Boolean,
        pending: List<WeightSyncOp>,
    ): WeightSyncResult {
        val plan = reconcileWeights(
            WeightSyncInput(
                local = local,
                remote = remote,
                pending = pending,
                fullSnapshot = full,
                signedInUid = uid,
                lastSyncedUid = state?.lastSyncedUid?.let(::UserId),
            ),
        )
        return when (plan) {
            is WeightSyncPlan.Conflict -> WeightSyncResult.Conflict(plan.conflict)
            is WeightSyncPlan.Apply -> writePlan(uid, state, plan, pending)
        }
    }

    private suspend fun writePlan(
        uid: UserId,
        state: WeightSyncStateEntity?,
        plan: WeightSyncPlan.Apply,
        pending: List<WeightSyncOp>,
    ): WeightSyncResult {
        syncIssue.value = null
        val summary = when (plan) {
            is WeightSyncPlan.UploadPhone -> {
                uploadPhone(uid, plan)
                syncDao.deleteSnapshot(pending)
                null
            }

            is WeightSyncPlan.Merge -> {
                merge(uid, plan)
                if (plan.uploads.isNotEmpty()) syncDao.deleteSnapshot(pending)
                plan.summary
            }

            is WeightSyncPlan.UpToDate -> null
        }
        val entries = plan.syncedEntries()
        saveFinished(
            uid = uid,
            previous = state,
            cursor = plan.cursor,
            wrote = plan.uploads.isNotEmpty(),
            summary = summary,
            entries = entries,
        )
        return WeightSyncResult.Completed(entries)
    }

    private suspend fun uploadPhone(uid: UserId, plan: WeightSyncPlan.UploadPhone) {
        cloud.write(uid.value, plan.uploads)
    }

    private suspend fun merge(uid: UserId, plan: WeightSyncPlan.Merge) {
        if (plan.addLocal.isNotEmpty()) weights.insertWeights(plan.addLocal.map { it.toEntity() })
        if (plan.uploads.isEmpty()) return
        cloud.write(uid.value, plan.uploads)
    }

    private suspend fun pendingOps(): List<WeightSyncOp> =
        syncDao.observeOps().first().map { it.toOp() }

    private suspend fun saveFinished(
        uid: UserId,
        previous: WeightSyncStateEntity?,
        cursor: Instant?,
        wrote: Boolean,
        summary: WeightImportSummary?,
        entries: Int,
    ) {
        val now = clock.instant()
        val cursorMillis = listOfNotNull(
            previous?.cursorMillis?.let(Instant::ofEpochMilli),
            cursor,
            if (wrote || cursor == null) now else null,
        ).max().toEpochMilli()
        val pendingLeft = syncDao.observeOps().first().isNotEmpty()
        val resolved = summary ?: previous?.toSummary()
        syncDao.upsertState(
            WeightSyncStateEntity(
                lastSyncedUid = uid.value,
                cursorMillis = cursorMillis,
                lastSuccessMillis = if (pendingLeft) previous?.lastSuccessMillis else now.toEpochMilli(),
                summaryCount = resolved?.count,
                summaryEarliest = resolved?.span?.earliest,
                summaryLatest = resolved?.span?.latest,
                syncedEntries = if (pendingLeft) previous?.syncedEntries else entries,
            ),
        )
    }
}

private fun WeightSyncPlan.Apply.syncedEntries(): Int = when (this) {
    is WeightSyncPlan.UpToDate -> 0
    is WeightSyncPlan.UploadPhone -> uploads.size
    is WeightSyncPlan.Merge -> addLocal.size + uploads.size
}

private fun WeightSyncStateEntity.toSummary(): WeightImportSummary? {
    val count = summaryCount
    val earliest = summaryEarliest
    val latest = summaryLatest
    return if (count == null || earliest == null || latest == null) {
        null
    } else if (count < 1) {
        null
    } else {
        WeightImportSummary(count, WeightDateSpan(earliest, latest))
    }
}

private fun WeightSyncOpEntity.toOp(): WeightSyncOp = when (kind) {
    WeightSyncOpEntity.DELETE -> WeightSyncOp.Delete(date)

    WeightSyncOpEntity.UPSERT -> WeightSyncOp.Upsert(
        date = date,
        weight = BodyWeight(checkNotNull(weight) { "Upsert is missing its weight" }),
    )

    else -> error("Unknown weight sync op '$kind'")
}

private fun BodyWeightEntry.toEntity(): WeightEntryEntity = WeightEntryEntity(date, weight.value)

private suspend fun WeightDao.bodyWeightEntries(): List<BodyWeightEntry> = weightEntries().first()
    .map { BodyWeightEntry(it.date, BodyWeight(it.weight)) }

private suspend fun WeightSyncDao.deleteSnapshot(pending: List<WeightSyncOp>) {
    pending.forEach { op ->
        when (op) {
            is WeightSyncOp.Delete -> deleteMatchingWithoutWeight(
                op.date,
                WeightSyncOpEntity.DELETE,
            )

            is WeightSyncOp.Upsert -> deleteMatching(
                op.date,
                WeightSyncOpEntity.UPSERT,
                op.weight.value,
            )
        }
    }
}
