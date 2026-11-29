package dev.sanastasov.bybon.account.ui

import dev.sanastasov.bybon.account.FakeAccountAuth
import dev.sanastasov.bybon.account.FakeAccountSignIn
import dev.sanastasov.bybon.account.domain.AccountSignInHost
import dev.sanastasov.bybon.account.domain.AccountUser
import dev.sanastasov.bybon.account.domain.SignInFailure
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.FakeBodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightBackupStatus
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightDateSpan
import dev.sanastasov.bybon.bodyweight.domain.WeightImportSummary
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.test.BackgroundFailures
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

    private val signInHost = object : AccountSignInHost {}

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
        viewModel.onAction(AccountAction.OnSignInClicked(signInHost))

        val state = viewModel.uiState.signedIn()
        assert(state.email == "token@example.com")
    }

    @Test
    fun `canceling sign-in stays signed out and shows a short message`() = runTest {
        val auth = FakeAccountAuth()
        val viewModel = viewModel(auth, FakeAccountSignIn(auth, SignInFailure.Canceled()))

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(signInHost))

        val state = viewModel.uiState.signedOut { it.message != null }
        assert(state.message == "Sign-in canceled")
    }

    @Test
    fun `failed sign-in stays signed out and shows a short message`() = runTest {
        val auth = FakeAccountAuth()
        val viewModel = viewModel(auth, FakeAccountSignIn(auth, SignInFailure.Failed()))

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(signInHost))

        val state = viewModel.uiState.signedOut { it.message != null }
        assert(state.message == "Sign-in failed")
    }

    @Test
    fun `failed firebase sign-in stays signed out and shows a short message`() = runTest {
        val cause = IllegalStateException("auth rejected")
        val auth = FakeAccountAuth()
        val viewModel = viewModel(auth, FakeAccountSignIn(auth, SignInFailure.Failed(cause)))

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(signInHost))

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
            viewModel.onAction(AccountAction.OnSignInClicked(signInHost))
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
            viewModel.onAction(AccountAction.OnSignInClicked(signInHost))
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
    fun `a conflict is shown without a choice`() = runTest {
        val weights = FakeBodyWeightRepository()
        val conflict = WeightConflict.OverlappingDates
        weights.nextSyncResult = WeightSyncResult.Conflict(conflict)
        val viewModel = viewModel(auth = signedInAuth(), weights = weights)

        val state = viewModel.uiState.signedIn { it.conflict != null }

        assert(state.conflict == conflict)
        assert(conflict.detail() == "The backup and this phone have different weights.")
    }

    @Test
    fun `opening account while signed in syncs without a full sign-in read`() = runTest {
        val weights = FakeBodyWeightRepository()
        val viewModel = viewModel(auth = signedInAuth(), weights = weights)

        viewModel.uiState.signedIn()
        yield()

        assert(
            weights.syncs.single() == WeightSyncCommand(
                UserId("uid"),
                WeightSyncStart.Incremental,
            ),
        )
    }

    @Test
    fun `sign-in starts a full sync for that uid`() = runTest {
        val weights = FakeBodyWeightRepository()
        val viewModel = viewModel(weights = weights)

        viewModel.uiState.signedOut()
        viewModel.onAction(AccountAction.OnSignInClicked(signInHost))
        viewModel.uiState.signedIn()
        yield()

        assert(
            weights.syncs.single() == WeightSyncCommand(
                UserId("token"),
                WeightSyncStart.SignIn,
            ),
        )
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
        coroutineScope: CoroutineScope = backgroundScope,
    ) = AccountViewModel(auth, signIn, weights, coroutineScope)
}
