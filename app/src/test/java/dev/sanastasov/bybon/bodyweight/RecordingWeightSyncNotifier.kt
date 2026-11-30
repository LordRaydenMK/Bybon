package dev.sanastasov.bybon.bodyweight

import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncNotifier

class RecordingWeightSyncNotifier : WeightSyncNotifier {
    val shown = mutableListOf<WeightSyncIssue>()
    var cancelCount = 0
        private set

    override fun show(issue: WeightSyncIssue) {
        shown += issue
    }

    override fun cancel() {
        cancelCount += 1
    }
}
