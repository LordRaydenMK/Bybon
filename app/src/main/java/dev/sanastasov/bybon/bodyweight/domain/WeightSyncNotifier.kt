package dev.sanastasov.bybon.bodyweight.domain

interface WeightSyncNotifier {
    fun show(issue: WeightSyncIssue)

    fun cancel()
}

fun publishWeightSyncNotice(result: WeightSyncResult, notifier: WeightSyncNotifier) {
    val issue = result.toSyncIssue()
    if (issue == null) {
        notifier.cancel()
    } else {
        notifier.show(issue)
    }
}
