@file:OptIn(ExperimentalCoroutinesApi::class)

package dev.sanastasov.bybon.bodyweight.input

import dev.sanastasov.bybon.account.FakeAccountAuth
import dev.sanastasov.bybon.account.domain.AccountUser
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.BodyWeight
import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import dev.sanastasov.bybon.bodyweight.FakeBodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncScheduler
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WeightInputViewModelTest {

    private val date = LocalDate.of(2026, 11, 8)

    @Test
    fun `saving a weight requests an incremental sync for the signed-in user`() = runTest {
        val weights = FakeBodyWeightRepository()
        val scheduler = RecordingWeightSyncScheduler()
        val viewModel = viewModel(weights, signedInAuth(), scheduler)

        viewModel.onAction(WeightInputAction.OnSaveWeight(date, "65.0"))

        assert(weights.entries().first().single().date == date)
        assert(scheduler.requests.single() == (UserId("uid") to WeightSyncStart.Incremental))
    }

    @Test
    fun `deleting a weight requests an incremental sync for the signed-in user`() = runTest {
        val weights = FakeBodyWeightRepository()
        val entry = BodyWeightEntry(date, BodyWeight(6500))
        weights.insert(entry)
        val scheduler = RecordingWeightSyncScheduler()
        val viewModel = viewModel(weights, signedInAuth(), scheduler)

        viewModel.onAction(WeightInputAction.DeleteWeightEntry(entry))

        assert(weights.entries().first().isEmpty())
        assert(scheduler.requests.single() == (UserId("uid") to WeightSyncStart.Incremental))
    }

    @Test
    fun `a signed-out save keeps the weight and does not request a sync`() = runTest {
        val weights = FakeBodyWeightRepository()
        val scheduler = RecordingWeightSyncScheduler()
        val viewModel = viewModel(weights, FakeAccountAuth(), scheduler)

        viewModel.onAction(WeightInputAction.OnSaveWeight(date, "65.0"))

        assert(weights.entries().first().single().date == date)
        assert(scheduler.requests.isEmpty())
    }

    private fun kotlinx.coroutines.test.TestScope.viewModel(
        weights: FakeBodyWeightRepository,
        auth: FakeAccountAuth,
        scheduler: RecordingWeightSyncScheduler,
    ) = WeightInputViewModel(
        weights,
        auth,
        scheduler,
        CoroutineScope(UnconfinedTestDispatcher(testScheduler)),
    )

    private fun signedInAuth(): FakeAccountAuth =
        FakeAccountAuth(AccountUser(UserId("uid"), "stolea@gmail.com"))
}

private class RecordingWeightSyncScheduler : WeightSyncScheduler {
    val requests = mutableListOf<Pair<UserId, WeightSyncStart>>()

    override fun request(uid: UserId, start: WeightSyncStart) {
        requests += uid to start
    }

    override fun cancel() = Unit
}
