package dev.sanastasov.bybon.account

import com.google.firebase.auth.FirebaseAuth
import dev.sanastasov.bybon.account.data.FirebaseAccountAuth
import dev.sanastasov.bybon.account.domain.AccountAuth
import dev.sanastasov.bybon.account.domain.AccountSignIn

interface AccountModule {
    val accountAuth: AccountAuth
    val accountSignIn: AccountSignIn

    companion object {
        fun create(auth: FirebaseAuth, signIn: AccountSignIn): AccountModule =
            object : AccountModule {
                override val accountAuth: AccountAuth = FirebaseAccountAuth(auth)
                override val accountSignIn: AccountSignIn = signIn
            }
    }
}
