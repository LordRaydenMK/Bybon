package dev.sanastasov.bybon.bodyweight.sync

import dev.sanastasov.bybon.bodyweight.domain.WeightConflict

class RecordingWeightConflictNotifier : WeightConflictNotifier {
    val shown = mutableListOf<WeightConflict>()
    var cancelCount = 0
        private set

    override fun show(conflict: WeightConflict) {
        shown += conflict
    }

    override fun cancel() {
        cancelCount += 1
    }
}
