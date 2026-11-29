package dev.sanastasov.bybon.account.data

import android.content.Context
import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.account.domain.AccountSignIn

class GoogleAccountSignIn(
    private val context: () -> Context,
    private val accountAuth: AccountAuth,
) : AccountSignIn {

    override val buttonLabel: String = "Sign in with Google"

    override suspend fun signIn() {
        accountAuth.signInWithIdToken(CredentialManagerGoogleSignIn(context()).idToken())
    }

    override suspend fun clearCredentialState() {
        CredentialManagerGoogleSignIn(context()).clearCredentialState()
    }
}
