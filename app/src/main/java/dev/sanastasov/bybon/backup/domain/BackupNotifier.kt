package dev.sanastasov.bybon.backup.domain

import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue

interface BackupNotifier {
    fun show(issue: WeightSyncIssue)

    fun showFailure()

    fun cancel()
}
