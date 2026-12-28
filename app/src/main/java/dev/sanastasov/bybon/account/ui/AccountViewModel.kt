package dev.sanastasov.bybon.account.ui

import androidx.credentials.exceptions.ClearCredentialException
import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.account.domain.AccountSignIn
import dev.sanastasov.bybon.account.domain.SignInFailure
import dev.sanastasov.bybon.backup.domain.BackupNotifier
import dev.sanastasov.bybon.backup.domain.BackupScheduler
import dev.sanastasov.bybon.backup.domain.BackupScope
import dev.sanastasov.bybon.backup.domain.BackupStart
import dev.sanastasov.bybon.bodyweight.domain.BodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightBackupStatus
import dev.sanastasov.bybon.ui.stateInWhileInForeground
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class AccountViewModel(
    private val accountAuth: AccountAuth,
    private val accountSignIn: AccountSignIn,
    private val repository: BodyWeightRepository,
    private val backupScheduler: BackupScheduler,
    private val backupNotifier: BackupNotifier,
    private val coroutineScope: CoroutineScope,
) {

    private val session = MutableStateFlow(SessionUi())

    val uiState = combine(
        accountAuth.user(),
        session,
        repository.backupStatus(),
        repository.entries(),
    ) { user, sessionUi, backupStatus, weights ->
        when {
            user != null -> AccountUiState.SignedIn(
                email = user.email,
                backup = backupStatus.toBackupUi(weights.size),
                confirmSignOut = sessionUi.confirmSignOut,
                syncIssue = backupStatus.syncIssue,
                syncFailed = backupStatus.syncFailure != null,
                summary = backupStatus.summary,
            )

            sessionUi.signingIn -> AccountUiState.SigningIn

            else -> AccountUiState.SignedOut(sessionUi.message)
        }
    }.stateInWhileInForeground(
        coroutineScope,
        AccountUiState.SignedOut(),
    )

    fun onAccountShown() {
        coroutineScope.launch {
            if (accountAuth.user().first() != null) backupNotifier.cancel()
        }
    }

    fun onAction(action: AccountAction) {
        when (action) {
            is AccountAction.OnSignInClicked -> signIn(action.idToken)
            AccountAction.OnSignOutClicked -> session.update { it.copy(confirmSignOut = true) }
            AccountAction.OnSignOutConfirmed -> signOut()
            AccountAction.OnSignOutDismissed -> session.update { it.copy(confirmSignOut = false) }
            AccountAction.DismissImportSummary -> dismissSummary()
        }
    }

    private fun signIn(idToken: suspend () -> String) {
        if (session.value.signingIn) return
        session.update { it.copy(signingIn = true, message = null) }
        coroutineScope.launch {
            try {
                accountSignIn.signIn(idToken)
                val uid = requireNotNull(accountAuth.user().first()?.uid) {
                    "Signed-in user is missing"
                }
                backupScheduler.request(uid, BackupStart.SignIn, BackupScope.Full)
                session.update { it.copy(signingIn = false, message = null) }
            } catch (_: SignInFailure.Canceled) {
                session.update { it.copy(signingIn = false, message = "Sign-in canceled") }
            } catch (_: SignInFailure.Failed) {
                session.update { it.copy(signingIn = false, message = "Sign-in failed") }
            }
        }
    }

    private fun signOut() {
        coroutineScope.launch { endSession() }
    }

    private fun dismissSummary() {
        coroutineScope.launch { repository.dismissSummary() }
    }

    private suspend fun endSession() {
        backupScheduler.cancel()
        backupNotifier.cancel()
        accountAuth.signOut()
        try {
            accountSignIn.clearCredentialState()
        } catch (_: ClearCredentialException) {
            // Firebase session already ended.
        }
        session.value = SessionUi()
    }

    private data class SessionUi(
        val message: String? = null,
        val confirmSignOut: Boolean = false,
        val signingIn: Boolean = false,
    )
}

private fun WeightBackupStatus.toBackupUi(weightCount: Int): BackupUi {
    val last = lastSuccess
    return when {
        last == null && pending -> BackupUi.Pending
        last == null -> BackupUi.NeverBackedUp
        pending -> BackupUi.PendingSince(last)
        else -> BackupUi.UpToDate(last, weightCount)
    }
}
