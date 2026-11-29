package dev.sanastasov.bybon.account.domain

interface AccountSignIn {
    val buttonLabel: String

    suspend fun signIn(idToken: suspend () -> String)

    suspend fun clearCredentialState()
}
