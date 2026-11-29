package dev.sanastasov.bybon.firebase

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dev.sanastasov.bybon.account.domain.AccountSignIn

interface FirebaseBackend {
    val auth: FirebaseAuth
    val firestore: FirebaseFirestore
    val signIn: AccountSignIn

    /**
     * Points Google sign-in at the current Activity. Credential Manager shows its sheet from
     * that context, and a configuration change replaces the Activity.
     */
    fun bind(context: Context)
}
