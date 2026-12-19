package dev.sanastasov.bybon.bodyweight

import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncNotifier

class RecordingWeightSyncNotifier : WeightSyncNotifier {
    val shown = mutableListOf<WeightSyncIssue>()
    var failureCount = 0
        private set
    var cancelCount = 0
        private set

    override fun show(issue: WeightSyncIssue) {
        shown += issue
    }

    override fun showFailure() {
        failureCount += 1
    }

    override fun cancel() {
        cancelCount += 1
    }
}
