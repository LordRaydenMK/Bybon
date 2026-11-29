package dev.sanastasov.bybon.bodyweight.sync

import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightDateSpan
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncOp
import java.time.Instant
import java.time.LocalDate

data class WeightUpload(
    val date: LocalDate,
    val weight: Int?,
    val deleted: Boolean,
)

data class WeightSyncInput(
    val local: List<BodyWeightEntry>,
    val remote: List<RemoteWeight>,
    val pending: List<WeightSyncOp>,
    val fullSnapshot: Boolean,
    val signedInUid: UserId,
    val lastSyncedUid: UserId?,
)

sealed interface WeightSyncPlan {
    data class Conflict(
        val conflict: WeightConflict,
    ) : WeightSyncPlan

    sealed interface Apply : WeightSyncPlan {
        val uploads: List<WeightUpload>
        val cursor: Instant?
    }

    /** Nothing to move in either direction; only the sync cursor moves on. */
    data class UpToDate(
        override val cursor: Instant?,
    ) : Apply {
        override val uploads: List<WeightUpload> = emptyList()
    }

    /** The cloud holds no live weights, so the phone is the source of truth. */
    data class UploadPhone(
        override val uploads: List<WeightUpload>,
        override val cursor: Instant?,
    ) : Apply {
        init {
            require(uploads.isNotEmpty()) { "UploadPhone requires at least one weight" }
        }
    }

    /** The cloud holds weights the phone is missing; pending ops go up as they are. */
    data class Merge(
        val addLocal: List<BodyWeightEntry>,
        override val uploads: List<WeightUpload>,
        override val cursor: Instant?,
    ) : Apply {
        val summary: WeightImportSummary? get() = addLocal.toImportSummary()

        init {
            require(addLocal.isNotEmpty() || uploads.isNotEmpty()) {
                "Both addLocal and upload can NOT be empty"
            }
        }
    }
}

fun reconcileWeights(input: WeightSyncInput): WeightSyncPlan = when {
    differentAccount(input) -> WeightSyncPlan.Conflict(
        WeightConflict.DifferentAccount(
            signedIn = input.signedInUid,
            previous = checkNotNull(input.lastSyncedUid),
        ),
    )

    else -> conflictOrChanges(input)
}

private fun differentAccount(input: WeightSyncInput): Boolean {
    val previous = input.lastSyncedUid
    return previous != null && previous != input.signedInUid && input.local.isNotEmpty()
}

private fun conflictOrChanges(input: WeightSyncInput): WeightSyncPlan =
    if (hasDateClash(input.local, input.remote)) {
        WeightSyncPlan.Conflict(WeightConflict.OverlappingDates)
    } else {
        planChanges(input)
    }

internal fun List<BodyWeightEntry>.toImportSummary(): WeightImportSummary? {
    if (isEmpty()) return null
    val dates = map { it.date }
    return WeightImportSummary(
        count = size,
        span = WeightDateSpan(dates.min(), dates.max()),
    )
}

private fun planChanges(input: WeightSyncInput): WeightSyncPlan.Apply {
    val live = liveEntries(input.remote)
    val deletes = input.pending.filterIsInstance<WeightSyncOp.Delete>()
    val cursor = input.remote.maxOfOrNull { it.updatedAt }
    if (input.fullSnapshot && live.isEmpty()) {
        val uploads = input.local.map { it.toUpload() } + deletes.toUploads()
        return if (uploads.isEmpty()) {
            WeightSyncPlan.UpToDate(cursor)
        } else {
            WeightSyncPlan.UploadPhone(uploads = uploads, cursor = cursor)
        }
    }
    val addLocal = adds(input.local, live, deletes.map { it.date }.toSet())
    val uploads = input.pending.toUploads()
    return if (addLocal.isEmpty() && uploads.isEmpty()) {
        WeightSyncPlan.UpToDate(cursor)
    } else {
        WeightSyncPlan.Merge(addLocal = addLocal, uploads = uploads, cursor = cursor)
    }
}

private fun hasDateClash(local: List<BodyWeightEntry>, remote: List<RemoteWeight>): Boolean {
    val byDate = remote.associateBy { it.date }
    return local.any { entry ->
        val doc = byDate[entry.date] ?: return@any false
        val backup = doc.weight
        doc.deleted || (backup != null && backup != entry.weight)
    }
}

private fun liveEntries(remote: List<RemoteWeight>): List<BodyWeightEntry> =
    remote.mapNotNull { doc ->
        val weight = doc.weight
        if (doc.deleted || weight == null) null else BodyWeightEntry(doc.date, weight)
    }

private fun adds(
    local: List<BodyWeightEntry>,
    live: List<BodyWeightEntry>,
    pendingDeletes: Set<LocalDate>,
): List<BodyWeightEntry> {
    val localDates = local.map { it.date }.toSet()
    return live.filter { it.date !in localDates && it.date !in pendingDeletes }
}

private fun BodyWeightEntry.toUpload(): WeightUpload = WeightUpload(
    date = date,
    weight = weight.value,
    deleted = false,
)

private fun List<WeightSyncOp>.toUploads(): List<WeightUpload> = map { op ->
    when (op) {
        is WeightSyncOp.Upsert -> WeightUpload(
            date = op.date,
            weight = op.weight.value,
            deleted = false,
        )

        is WeightSyncOp.Delete -> WeightUpload(
            date = op.date,
            weight = null,
            deleted = true,
        )
    }
}
