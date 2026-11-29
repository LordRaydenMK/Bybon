package dev.sanastasov.bybon.account.ui

import androidx.credentials.exceptions.ClearCredentialException
import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.account.domain.AccountSignIn
import dev.sanastasov.bybon.account.domain.SignInFailure
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.domain.BodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightBackupStatus
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.bodyweight.sync.WeightConflictNotifier
import dev.sanastasov.bybon.bodyweight.sync.WeightSyncScheduler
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
    private val weightSyncScheduler: WeightSyncScheduler,
    private val conflictNotifier: WeightConflictNotifier,
    private val coroutineScope: CoroutineScope,
) {

    private val session = MutableStateFlow(SessionUi())

    val uiState = combine(
        accountAuth.user(),
        session,
        repository.backupStatus(),
    ) { user, sessionUi, backupStatus ->
        when {
            user != null -> AccountUiState.SignedIn(
                email = user.email,
                backup = backupStatus.toBackupUi(),
                confirmSignOut = sessionUi.confirmSignOut,
                conflict = backupStatus.conflict,
            )

            sessionUi.signingIn -> AccountUiState.SigningIn

            else -> AccountUiState.SignedOut(sessionUi.message)
        }
    }.stateInWhileInForeground(
        coroutineScope,
        AccountUiState.SignedOut(),
    )

    init {
        coroutineScope.launch {
            val uid = accountAuth.user().first()?.uid ?: return@launch
            syncWeights(uid, WeightSyncStart.Incremental)
        }
    }

    fun onConflictShown() {
        conflictNotifier.cancel()
    }

    fun onAction(action: AccountAction) {
        when (action) {
            is AccountAction.OnSignInClicked -> signIn(action.idToken)
            AccountAction.OnSignOutClicked -> session.update { it.copy(confirmSignOut = true) }
            AccountAction.OnSignOutConfirmed -> signOut()
            AccountAction.OnSignOutDismissed -> session.update { it.copy(confirmSignOut = false) }
        }
    }

    private fun signIn(idToken: suspend () -> String) {
        if (session.value.signingIn) return
        session.update { it.copy(signingIn = true, message = null) }
        coroutineScope.launch {
            try {
                accountSignIn.signIn(idToken)
                val uid = accountAuth.user().first()?.uid
                if (uid != null) {
                    weightSyncScheduler.enqueueImmediate(signIn = true)
                    syncWeights(uid, WeightSyncStart.SignIn)
                }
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

    private suspend fun syncWeights(uid: UserId, start: WeightSyncStart) {
        when (repository.sync(WeightSyncCommand(uid, start))) {
            WeightSyncResult.Completed -> conflictNotifier.cancel()
            is WeightSyncResult.Conflict, WeightSyncResult.Unavailable -> Unit
        }
    }

    private suspend fun endSession() {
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

private fun WeightBackupStatus.toBackupUi(): BackupUi {
    val last = lastSuccess
    return when {
        last == null && pending -> BackupUi.Pending
        last == null -> BackupUi.NeverBackedUp
        pending -> BackupUi.PendingSince(last)
        else -> BackupUi.UpToDate(last)
    }
}
