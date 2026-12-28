package dev.sanastasov.bybon.backup

import dev.sanastasov.bybon.backup.domain.BackupNotifier
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue

class RecordingBackupNotifier : BackupNotifier {
    val shown = mutableListOf<WeightSyncIssue>()
    var failureCount = 0
    var cancelCount = 0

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
