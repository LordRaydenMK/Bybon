package dev.sanastasov.bybon.account.ui

import dev.sanastasov.bybon.account.FakeAccountAuth
import dev.sanastasov.bybon.account.FakeAccountSignIn
import dev.sanastasov.bybon.account.domain.AccountUser
import dev.sanastasov.bybon.account.domain.SignInFailure
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.BodyWeight
import dev.sanastasov.bybon.bodyweight.BodyWeightEntry
import dev.sanastasov.bybon.bodyweight.FakeBodyWeightRepository
import dev.sanastasov.bybon.bodyweight.RecordingWeightSyncNotifier
import dev.sanastasov.bybon.bodyweight.domain.WeightBackupStatus
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightDateSpan
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncException
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncNotifier
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncScheduler
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.test.BackgroundFailures
import java.io.IOException
import java.time.Instant
import java.time.LocalDate
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.yield
import org.junit.Test

class AccountViewModelTest {

    private val idToken: suspend () -> String = { "token" }

    @Test
    fun `signed out has no email`() = runTest {
        val viewModel = viewModel()

        val state = viewModel.uiState.signedOut()

        assert(state.message == null)
    }

    @Test
    fun `successful sign-in shows the account email`() = runTest {
        val viewModel = viewModel()

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(idToken))

        val state = viewModel.uiState.signedIn()
        assert(state.email == "token@example.com")
    }

    @Test
    fun `canceling sign-in stays signed out and shows a short message`() = runTest {
        val auth = FakeAccountAuth()
        val viewModel = viewModel(auth, FakeAccountSignIn(auth, SignInFailure.Canceled()))

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(idToken))

        val state = viewModel.uiState.signedOut { it.message != null }
        assert(state.message == "Sign-in canceled")
    }

    @Test
    fun `failed sign-in stays signed out and shows a short message`() = runTest {
        val auth = FakeAccountAuth()
        val viewModel = viewModel(auth, FakeAccountSignIn(auth, SignInFailure.Failed()))

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(idToken))

        val state = viewModel.uiState.signedOut { it.message != null }
        assert(state.message == "Sign-in failed")
    }

    @Test
    fun `failed firebase sign-in stays signed out and shows a short message`() = runTest {
        val cause = IllegalStateException("auth rejected")
        val auth = FakeAccountAuth()
        val viewModel = viewModel(auth, FakeAccountSignIn(auth, SignInFailure.Failed(cause)))

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(idToken))

        val state = viewModel.uiState.signedOut { it.message != null }
        assert(state.message == "Sign-in failed")
    }

    @Test
    fun `misconfigured google sign-in crashes instead of showing failed`() = runTest {
        val failures = BackgroundFailures(this)
        val auth = FakeAccountAuth()
        val viewModel = viewModel(
            auth,
            FakeAccountSignIn(auth, IllegalStateException("Missing default_web_client_id")),
            coroutineScope = failures.scope,
        )

        viewModel.uiState.signedOut()
        failures.expectFailure("Missing default_web_client_id") {
            viewModel.onAction(AccountAction.OnSignInClicked(idToken))
        }
    }

    @Test
    fun `misconfigured firebase sign-in crashes instead of showing failed`() = runTest {
        val failures = BackgroundFailures(this)
        val auth = FakeAccountAuth()
        val viewModel = viewModel(
            auth,
            FakeAccountSignIn(auth, IllegalStateException("FirebaseApp not initialized")),
            coroutineScope = failures.scope,
        )

        viewModel.uiState.signedOut()
        failures.expectFailure("FirebaseApp not initialized") {
            viewModel.onAction(AccountAction.OnSignInClicked(idToken))
        }
    }

    @Test
    fun `sign-out asks first and dismissing keeps the session`() = runTest {
        val viewModel = viewModel(FakeAccountAuth(AccountUser(UserId("uid"), "stolea@gmail.com")))

        viewModel.uiState.signedIn()
        viewModel.onAction(AccountAction.OnSignOutClicked)
        assert(viewModel.uiState.signedIn { it.confirmSignOut }.email == "stolea@gmail.com")

        viewModel.onAction(AccountAction.OnSignOutDismissed)
        val dismissed = viewModel.uiState.signedIn { !it.confirmSignOut }
        assert(dismissed.email == "stolea@gmail.com")
    }

    @Test
    fun `confirming sign-out returns to signed out`() = runTest {
        val auth = FakeAccountAuth(AccountUser(UserId("uid"), "stolea@gmail.com"))
        val signIn = FakeAccountSignIn(auth)
        val weights = FakeBodyWeightRepository()
        val scheduler = RecordingWeightSyncScheduler()
        val notifier = RecordingWeightSyncNotifier()
        val viewModel = viewModel(auth, signIn, weights, scheduler, notifier)

        viewModel.uiState.signedIn()
        viewModel.onAction(AccountAction.OnSignOutClicked)
        viewModel.uiState.signedIn { it.confirmSignOut }
        viewModel.onAction(AccountAction.OnSignOutConfirmed)

        val signedOut = viewModel.uiState.signedOut()
        assert(signedOut.message == null)
        assert(auth.signedOut)
        assert(signIn.cleared)
        assert(scheduler.cancelled)
        assert(notifier.cancelCount == 1)
    }

    @Test
    fun `pending backup shows pending and the last success time`() = runTest {
        val weights = FakeBodyWeightRepository()
        weights.backup.value = WeightBackupStatus(
            pending = true,
            lastSuccess = Instant.ofEpochMilli(50),
        )
        val viewModel = viewModel(auth = signedInAuth(), weights = weights)

        val state = viewModel.uiState.signedIn()

        assert(state.backup == BackupUi.PendingSince(Instant.ofEpochMilli(50)))
    }

    @Test
    fun `finished sync shows the last success time without pending`() = runTest {
        val weights = FakeBodyWeightRepository()
        weights.backup.value = WeightBackupStatus(
            pending = false,
            lastSuccess = Instant.ofEpochMilli(99),
        )
        val viewModel = viewModel(auth = signedInAuth(), weights = weights)

        val state = viewModel.uiState.signedIn()

        assert(state.backup == BackupUi.UpToDate(Instant.ofEpochMilli(99), weightCount = 0))
    }

    @Test
    fun `an up to date backup shows the weight count`() = runTest {
        val weights = FakeBodyWeightRepository(
            listOf(
                BodyWeightEntry(LocalDate.of(2026, 1, 1), BodyWeight(6500)),
                BodyWeightEntry(LocalDate.of(2026, 1, 2), BodyWeight(6550)),
                BodyWeightEntry(LocalDate.of(2026, 1, 3), BodyWeight(6600)),
                BodyWeightEntry(LocalDate.of(2026, 1, 4), BodyWeight(6650)),
            ),
        )
        weights.backup.value = WeightBackupStatus(lastSuccess = Instant.ofEpochMilli(99))
        val viewModel = viewModel(auth = signedInAuth(), weights = weights)

        val state = viewModel.uiState.signedIn()

        assert(state.backup == BackupUi.UpToDate(Instant.ofEpochMilli(99), weightCount = 4))
        assert(weightCountLabel(4) == "4 weights")
        assert(weightCountLabel(1) == "1 weight")
    }

    @Test
    fun `a failed sync and a conflict stay on the account`() = runTest {
        val weights = FakeBodyWeightRepository()
        weights.backup.value = WeightBackupStatus(
            syncFailure = WeightSyncException(IOException("offline")),
        )
        val viewModel = viewModel(auth = signedInAuth(), weights = weights)

        val failed = viewModel.uiState.signedIn { it.syncFailed }
        assert(failed.syncFailed)

        val conflict = WeightSyncIssue.Conflict(WeightConflict.OverlappingDates)
        weights.backup.value = WeightBackupStatus(syncIssue = conflict)
        val clashed = viewModel.uiState.signedIn { it.syncIssue == conflict }
        assert(clashed.syncIssue == conflict)
    }

    @Test
    fun `showing account while signed in clears the sync notification`() = runTest {
        val notifier = RecordingWeightSyncNotifier()
        val viewModel = viewModel(auth = signedInAuth(), notifier = notifier)

        viewModel.onAccountShown()
        yield()

        assert(notifier.cancelCount == 1)
    }

    @Test
    fun `showing account while signed out leaves the sync notification`() = runTest {
        val notifier = RecordingWeightSyncNotifier()
        val viewModel = viewModel(notifier = notifier)

        viewModel.uiState.signedOut()
        viewModel.onAccountShown()
        yield()

        assert(notifier.cancelCount == 0)
    }

    @Test
    fun `a backup that never ran is pending on its own`() = runTest {
        val weights = FakeBodyWeightRepository()
        weights.backup.value = WeightBackupStatus(pending = true)
        val viewModel = viewModel(auth = signedInAuth(), weights = weights)

        val state = viewModel.uiState.signedIn()

        assert(state.backup == BackupUi.Pending)
    }

    @Test
    fun `opening account while signed in does not request a sync`() = runTest {
        val scheduler = RecordingWeightSyncScheduler()
        val viewModel = viewModel(auth = signedInAuth(), scheduler = scheduler)

        viewModel.uiState.signedIn()
        yield()

        assert(scheduler.requests.isEmpty())
    }

    @Test
    fun `sign-in requests a full sync`() = runTest {
        val scheduler = RecordingWeightSyncScheduler()
        val viewModel = viewModel(scheduler = scheduler)

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(idToken))
        viewModel.uiState.signedIn()
        yield()

        assert(scheduler.requests.single() == (UserId("token") to WeightSyncStart.SignIn))
    }

    @Test
    fun `import summary is offered until it is dismissed`() = runTest {
        val weights = FakeBodyWeightRepository()
        val summary = WeightImportSummary(
            count = 2,
            span = WeightDateSpan(LocalDate.of(2026, 1, 1), LocalDate.of(2026, 2, 1)),
        )
        weights.backup.value = WeightBackupStatus(summary = summary)
        val viewModel = viewModel(auth = signedInAuth(), weights = weights)

        val showing = viewModel.uiState.signedIn { it.summary != null }
        assert(showing.summary?.count == 2)

        viewModel.onAction(AccountAction.DismissImportSummary)
        val dismissed = viewModel.uiState.signedIn { it.summary == null }
        assert(dismissed.summary == null)
    }

    private fun signedInAuth(): FakeAccountAuth =
        FakeAccountAuth(AccountUser(UserId("uid"), "stolea@gmail.com"))

    private suspend fun Flow<AccountUiState>.signedIn(
        predicate: (AccountUiState.SignedIn) -> Boolean = { true },
    ): AccountUiState.SignedIn = filterIsInstance<AccountUiState.SignedIn>().first(predicate)

    private suspend fun Flow<AccountUiState>.signedOut(
        predicate: (AccountUiState.SignedOut) -> Boolean = { true },
    ): AccountUiState.SignedOut = filterIsInstance<AccountUiState.SignedOut>().first(predicate)

    private fun kotlinx.coroutines.test.TestScope.viewModel(
        auth: FakeAccountAuth = FakeAccountAuth(),
        signIn: FakeAccountSignIn = FakeAccountSignIn(auth),
        weights: FakeBodyWeightRepository = FakeBodyWeightRepository(),
        scheduler: WeightSyncScheduler = RecordingWeightSyncScheduler(),
        notifier: WeightSyncNotifier = RecordingWeightSyncNotifier(),
        coroutineScope: CoroutineScope = backgroundScope,
    ) = AccountViewModel(auth, signIn, weights, scheduler, notifier, coroutineScope)
}

private class RecordingWeightSyncScheduler : WeightSyncScheduler {
    val requests = mutableListOf<Pair<UserId, WeightSyncStart>>()
    var cancelled = false

    override fun request(uid: UserId, start: WeightSyncStart) {
        requests += uid to start
    }

    override fun cancel() {
        cancelled = true
    }
}
