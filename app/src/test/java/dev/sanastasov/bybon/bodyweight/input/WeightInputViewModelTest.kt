package dev.sanastasov.bybon.bodyweight.input

import dev.sanastasov.bybon.account.FakeAccountAuth
import dev.sanastasov.bybon.account.domain.AccountUser
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.backup.RecordingBackupScheduler
import dev.sanastasov.bybon.backup.domain.BackupScope
import dev.sanastasov.bybon.backup.domain.BackupStart
import dev.sanastasov.bybon.bodyweight.BodyWeight
import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import dev.sanastasov.bybon.bodyweight.FakeBodyWeightRepository
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Test

class WeightInputViewModelTest {

    private val date = LocalDate.of(2026, 11, 8)

    @Test
    fun `saving a weight requests an incremental sync for the signed-in user`() = runTest {
        val weights = FakeBodyWeightRepository()
        val scheduler = RecordingBackupScheduler()
        val viewModel = viewModel(weights, signedInAuth(), scheduler)

        viewModel.onAction(WeightInputAction.OnSaveWeight(date, "65.0"))
        yield()

        assert(weights.entries().first().single().date == date)
        assert(
            scheduler.requests.single() ==
                Triple(UserId("uid"), BackupStart.Incremental, BackupScope.BodyWeight),
        )
    }

    @Test
    fun `deleting a weight requests an incremental sync for the signed-in user`() = runTest {
        val weights = FakeBodyWeightRepository()
        val entry = BodyWeightEntry(date, BodyWeight(6500))
        weights.insert(entry)
        val scheduler = RecordingBackupScheduler()
        val viewModel = viewModel(weights, signedInAuth(), scheduler)

        viewModel.onAction(WeightInputAction.DeleteWeightEntry(entry))
        yield()

        assert(weights.entries().first().isEmpty())
        assert(
            scheduler.requests.single() ==
                Triple(UserId("uid"), BackupStart.Incremental, BackupScope.BodyWeight),
        )
    }

    @Test
    fun `a signed-out save keeps the weight and does not request a sync`() = runTest {
        val weights = FakeBodyWeightRepository()
        val scheduler = RecordingBackupScheduler()
        val viewModel = viewModel(weights, FakeAccountAuth(), scheduler)

        viewModel.onAction(WeightInputAction.OnSaveWeight(date, "65.0"))
        yield()

        assert(weights.entries().first().single().date == date)
        assert(scheduler.requests.isEmpty())
    }

    private fun kotlinx.coroutines.test.TestScope.viewModel(
        weights: FakeBodyWeightRepository,
        auth: FakeAccountAuth,
        scheduler: RecordingBackupScheduler,
    ) = WeightInputViewModel(weights, auth, scheduler, backgroundScope)

    private fun signedInAuth(): FakeAccountAuth =
        FakeAccountAuth(AccountUser(UserId("uid"), "stolea@gmail.com"))
}
