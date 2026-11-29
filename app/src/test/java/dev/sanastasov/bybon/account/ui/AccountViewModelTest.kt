package dev.sanastasov.bybon.account.ui

import dev.sanastasov.bybon.account.FakeAccountAuth
import dev.sanastasov.bybon.account.FakeAccountSignIn
import dev.sanastasov.bybon.account.domain.AccountUser
import dev.sanastasov.bybon.account.domain.SignInFailure
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.FakeBodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightBackupStatus
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.bodyweight.sync.RecordingWeightConflictNotifier
import dev.sanastasov.bybon.bodyweight.sync.RecordingWeightSyncScheduler
import dev.sanastasov.bybon.bodyweight.sync.detail
import dev.sanastasov.bybon.test.BackgroundFailures
import java.time.Instant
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
        val viewModel = viewModel(auth, signIn)

        viewModel.uiState.signedIn()
        viewModel.onAction(AccountAction.OnSignOutClicked)
        viewModel.uiState.signedIn { it.confirmSignOut }
        viewModel.onAction(AccountAction.OnSignOutConfirmed)

        val signedOut = viewModel.uiState.signedOut()
        assert(signedOut.message == null)
        assert(auth.signedOut)
        assert(signIn.cleared)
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

        assert(state.backup == BackupUi.UpToDate(Instant.ofEpochMilli(99)))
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
    fun `a stored conflict is shown without a choice and clears the notification`() = runTest {
        val weights = FakeBodyWeightRepository()
        val conflict = WeightConflict.OverlappingDates
        weights.backup.value = WeightBackupStatus(conflict = conflict)
        weights.nextSyncResult = WeightSyncResult.Conflict(conflict)
        val notifier = RecordingWeightConflictNotifier()
        val viewModel = viewModel(auth = signedInAuth(), weights = weights, notifier = notifier)

        val state = viewModel.uiState.signedIn { it.conflict != null }
        yield()

        assert(state.conflict == conflict)
        assert(conflict.detail() == "The backup and this phone have different weights.")
        assert(notifier.cancelCount == 0)
        viewModel.onConflictShown()
        assert(notifier.cancelCount == 1)
        assert(notifier.shown.isEmpty())
    }

    @Test
    fun `a finished sync clears the conflict notification`() = runTest {
        val notifier = RecordingWeightConflictNotifier()
        val viewModel = viewModel(auth = signedInAuth(), notifier = notifier)

        viewModel.uiState.signedIn()
        yield()

        assert(notifier.cancelCount == 1)
        assert(notifier.shown.isEmpty())
    }

    @Test
    fun `opening account while signed in syncs without a full sign-in read`() = runTest {
        val weights = FakeBodyWeightRepository()
        val scheduler = RecordingWeightSyncScheduler()
        val viewModel = viewModel(auth = signedInAuth(), weights = weights, scheduler = scheduler)

        viewModel.uiState.signedIn()
        yield()

        assert(
            weights.syncs.single() == WeightSyncCommand(
                UserId("uid"),
                WeightSyncStart.Incremental,
            ),
        )
        assert(scheduler.immediate.isEmpty())
    }

    @Test
    fun `sign-in starts a full sync and enqueues the immediate job`() = runTest {
        val weights = FakeBodyWeightRepository()
        val scheduler = RecordingWeightSyncScheduler()
        val viewModel = viewModel(weights = weights, scheduler = scheduler)

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(idToken))
        viewModel.uiState.signedIn()
        yield()

        assert(
            weights.syncs.single() == WeightSyncCommand(
                UserId("token"),
                WeightSyncStart.SignIn,
            ),
        )
        assert(scheduler.immediate == listOf(true))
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
        scheduler: RecordingWeightSyncScheduler = RecordingWeightSyncScheduler(),
        notifier: RecordingWeightConflictNotifier = RecordingWeightConflictNotifier(),
        coroutineScope: CoroutineScope = backgroundScope,
    ) = AccountViewModel(auth, signIn, weights, scheduler, notifier, coroutineScope)
}
