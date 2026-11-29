package dev.sanastasov.bybon.bodyweight.sync

import app.cash.turbine.test
import dev.sanastasov.bybon.account.FakeAccountAuth
import dev.sanastasov.bybon.account.domain.AccountUser
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.FakeBodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightBackupStatus
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightDateSpan
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import java.time.LocalDate
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Test

class WeightSyncPromptViewModelTest {

    @Test
    fun `a stored conflict does not replace the import summary`() = runTest {
        val weights = FakeBodyWeightRepository()
        val summary = WeightImportSummary(
            count = 1,
            span = WeightDateSpan(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1)),
        )
        weights.backup.value = WeightBackupStatus(
            conflict = WeightConflict.OverlappingDates,
            summary = summary,
        )
        val viewModel = viewModel(weights)

        val showing = viewModel.prompt.first { it is WeightSyncPrompt.Summary }

        assert((showing as WeightSyncPrompt.Summary).summary == summary)
    }

    @Test
    fun `a stored summary shows once`() = runTest {
        val weights = FakeBodyWeightRepository()
        val summary = WeightImportSummary(
            count = 2,
            span = WeightDateSpan(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1)),
        )
        weights.backup.value = WeightBackupStatus(summary = summary)
        val viewModel = viewModel(weights)

        val showing = viewModel.prompt.first { it is WeightSyncPrompt.Summary }
        assert((showing as WeightSyncPrompt.Summary).summary.count == 2)

        viewModel.onAction(WeightSyncPromptAction.DismissSummary)
        val dismissed = viewModel.prompt.first { it is WeightSyncPrompt.None }
        assert(dismissed is WeightSyncPrompt.None)
    }

    @Test
    fun `a stored summary waits until the user is signed in`() = runTest {
        val weights = FakeBodyWeightRepository()
        val summary = WeightImportSummary(
            count = 1,
            span = WeightDateSpan(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 1, 1)),
        )
        weights.backup.value = WeightBackupStatus(summary = summary)
        val auth = FakeAccountAuth()
        val viewModel = viewModel(weights, auth)

        viewModel.prompt.test {
            assert(awaitItem() is WeightSyncPrompt.None)
            auth.setUser(AccountUser(UserId("uid"), "stolea@gmail.com"))
            val prompt = awaitItem()
            assert((prompt as WeightSyncPrompt.Summary).summary == summary)
        }
    }

    private fun kotlinx.coroutines.test.TestScope.viewModel(
        weights: FakeBodyWeightRepository,
        auth: FakeAccountAuth = FakeAccountAuth(AccountUser(UserId("uid"), "stolea@gmail.com")),
    ) = WeightSyncPromptViewModel(weights, auth, backgroundScope)
}
