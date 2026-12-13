package dev.sanastasov.bybon.account.ui

import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue
import org.junit.Test

class WeightSyncIssueTextTest {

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
