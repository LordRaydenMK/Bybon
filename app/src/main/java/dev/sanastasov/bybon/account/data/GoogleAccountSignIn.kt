package dev.sanastasov.bybon.account.data

import android.content.Context
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.account.domain.AccountSignIn

class GoogleAccountSignIn(
    private val appContext: Context,
    private val accountAuth: AccountAuth,
) : AccountSignIn {

    override val buttonLabel: String = "Sign in with Google"

    override suspend fun signIn(idToken: suspend () -> String) {
        accountAuth.signInWithIdToken(idToken())
    }

    override suspend fun clearCredentialState() {
        CredentialManager.create(appContext).clearCredentialState(ClearCredentialStateRequest())
    }
}
