package dev.sanastasov.bybon.firebase

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dev.sanastasov.bybon.account.data.FirebaseAccountAuth
import dev.sanastasov.bybon.account.data.GoogleAccountSignIn
import dev.sanastasov.bybon.account.domain.AccountSignIn

class DefaultFirebaseBackend : FirebaseBackend {

    override val auth: FirebaseAuth = FirebaseAuth.getInstance()

    override val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()

    private var host: Context? = null

    override fun bind(context: Context) {
        host = context
    }

    override val signIn: AccountSignIn = GoogleAccountSignIn(
        context = { checkNotNull(host) { "Account sign-in is not bound to a screen" } },
        accountAuth = FirebaseAccountAuth(auth),
    )
}
