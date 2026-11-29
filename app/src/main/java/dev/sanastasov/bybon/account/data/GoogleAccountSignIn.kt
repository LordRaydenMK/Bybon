package dev.sanastasov.bybon.account.data

import android.content.Context
import dev.sanastasov.bybon.account.ActivitySignInHost
import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.account.domain.AccountSignIn
import dev.sanastasov.bybon.account.domain.AccountSignInHost

class GoogleAccountSignIn(
    private val appContext: Context,
    private val accountAuth: AccountAuth,
) : AccountSignIn {

    override val buttonLabel: String = "Sign in with Google"

    override suspend fun signIn(host: AccountSignInHost) {
        val activity = (host as ActivitySignInHost).context
        accountAuth.signInWithIdToken(CredentialManagerGoogleSignIn(activity).idToken())
    }

    override suspend fun clearCredentialState() {
        CredentialManagerGoogleSignIn(appContext).clearCredentialState()
    }
}
