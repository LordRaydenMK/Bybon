package dev.sanastasov.bybon.bodyweight.sync

import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult

sealed interface WeightConflictNotice {
    data class Show(
        val conflict: WeightConflict,
    ) : WeightConflictNotice

    data object Clear : WeightConflictNotice

    data object Keep : WeightConflictNotice
}

fun WeightSyncResult?.toConflictNotice(): WeightConflictNotice = when (this) {
    is WeightSyncResult.Conflict -> WeightConflictNotice.Show(conflict)
    WeightSyncResult.Completed -> WeightConflictNotice.Clear
    WeightSyncResult.Unavailable, null -> WeightConflictNotice.Keep
}

fun publishConflictNotice(result: WeightSyncResult?, notifier: WeightConflictNotifier) {
    when (val notice = result.toConflictNotice()) {
        is WeightConflictNotice.Show -> notifier.show(notice.conflict)
        WeightConflictNotice.Clear -> notifier.cancel()
        WeightConflictNotice.Keep -> Unit
    }
}

interface WeightConflictNotifier {
    fun show(conflict: WeightConflict)

    fun cancel()
}

fun WeightConflict.detail(): String = when (this) {
    is WeightConflict.DifferentAccount -> "This phone has weights from another account."
    WeightConflict.OverlappingDates -> "The backup and this phone have different weights."
}
