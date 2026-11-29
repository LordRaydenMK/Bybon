package dev.sanastasov.bybon.firebase

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dev.sanastasov.bybon.account.data.FirebaseAccountAuth
import dev.sanastasov.bybon.account.data.GoogleAccountSignIn
import dev.sanastasov.bybon.account.domain.AccountSignIn

class DefaultFirebaseBackend(
    appContext: Context,
) : FirebaseBackend {

    override val auth: FirebaseAuth = FirebaseAuth.getInstance()

    override val firestore: FirebaseFirestore = FirebaseFirestore.getInstance()

    override val signIn: AccountSignIn = GoogleAccountSignIn(
        appContext,
        FirebaseAccountAuth(auth),
    )
}
