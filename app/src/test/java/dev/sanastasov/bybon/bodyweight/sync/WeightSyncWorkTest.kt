package dev.sanastasov.bybon.bodyweight.sync

import dev.sanastasov.bybon.account.domain.AccountUser
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.FakeBodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WeightSyncWorkTest {

    @Test
    fun `a weight change and sign-in enqueue the same immediate job`() {
        val change = immediateWeightSyncSpec(signIn = false)
        val signIn = immediateWeightSyncSpec(signIn = true)

        assert(change.uniqueName == signIn.uniqueName)
        assert(change.uniqueName == IMMEDIATE_WEIGHT_SYNC)
        assert(!change.periodic)
        assert(!change.signIn)
        assert(signIn.signIn)
        assert(!change.networkRequired)
    }

    @Test
    fun `the daily job is the cursor path and requires a network`() {
        val daily = dailyWeightSyncSpec()

        assert(daily.uniqueName == DAILY_WEIGHT_SYNC)
        assert(daily.periodic)
        assert(!daily.signIn)
        assert(daily.networkRequired)
    }

    @Test
    fun `a signed-out sync does nothing`() = runTest {
        val repository = FakeBodyWeightRepository()

        val result = runWeightSync(user = null, signIn = false, repository = repository)

        assert(result == null)
        assert(result.toConflictNotice() == WeightConflictNotice.Keep)
        assert(repository.syncs.isEmpty())
    }

    @Test
    fun `a worker conflict posts a notification and a finished sync clears it`() = runTest {
        val conflict = WeightConflict.OverlappingDates
        val notifier = RecordingWeightConflictNotifier()

        publishConflictNotice(WeightSyncResult.Conflict(conflict), notifier)
        publishConflictNotice(WeightSyncResult.Completed, notifier)
        publishConflictNotice(WeightSyncResult.Unavailable, notifier)

        assert(notifier.shown == listOf(conflict))
        assert(notifier.cancelCount == 1)
    }

    @Test
    fun `a signed-in daily sync does not force a full read`() = runTest {
        val repository = FakeBodyWeightRepository()

        runWeightSync(
            user = AccountUser(UserId("uid"), "stolea@gmail.com"),
            signIn = dailyWeightSyncSpec().signIn,
            repository = repository,
        )

        assert(
            repository.syncs.single() == WeightSyncCommand(
                UserId("uid"),
                WeightSyncStart.Incremental,
            ),
        )
    }
}
