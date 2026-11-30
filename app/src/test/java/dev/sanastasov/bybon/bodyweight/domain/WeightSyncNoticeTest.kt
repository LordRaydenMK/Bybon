package dev.sanastasov.bybon.bodyweight.domain

import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.RecordingWeightSyncNotifier
import org.junit.Test

class WeightSyncNoticeTest {

    @Test
    fun `a conflict and a failure post a notice and a success clears it`() {
        val notifier = RecordingWeightSyncNotifier()
        val conflict = WeightConflict.OverlappingDates

        publishWeightSyncNotice(WeightSyncResult.Conflict(conflict), notifier)
        publishWeightSyncNotice(WeightSyncResult.Unavailable, notifier)
        publishWeightSyncNotice(WeightSyncResult.Completed(3), notifier)

        assert(notifier.shown == listOf(WeightSyncIssue.Conflict(conflict), WeightSyncIssue.Failed))
        assert(notifier.cancelCount == 1)
    }

    @Test
    fun `backup failure and a date clash keep their own sentences`() {
        assert(WeightSyncIssue.Failed.detail() == "Backup failed")
        assert(
            WeightSyncIssue.Conflict(WeightConflict.OverlappingDates).detail() ==
                "The backup and this phone have different weights.",
        )
        assert(
            WeightConflict.DifferentAccount(UserId("new"), UserId("old")).detail() ==
                "This phone has weights from another account.",
        )
    }
}
