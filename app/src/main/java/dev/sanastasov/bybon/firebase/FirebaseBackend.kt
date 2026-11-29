package dev.sanastasov.bybon.firebase

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dev.sanastasov.bybon.account.domain.AccountSignIn

interface FirebaseBackend {
    val auth: FirebaseAuth
    val firestore: FirebaseFirestore
    val signIn: AccountSignIn

    fun bind(context: Context)
}
