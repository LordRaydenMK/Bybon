package dev.sanastasov.bybon.bodyweight.domain

import dev.sanastasov.bybon.account.domain.UserId
import org.junit.Test

class WeightSyncNoticeTest {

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
