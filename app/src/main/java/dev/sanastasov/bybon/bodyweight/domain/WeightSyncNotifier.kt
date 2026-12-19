package dev.sanastasov.bybon.bodyweight.domain

interface WeightSyncNotifier {
    fun show(issue: WeightSyncIssue)

    fun showFailure()

    fun cancel()
}
