package dev.sanastasov.bybon.firebase

import android.content.Context
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import dev.sanastasov.bybon.account.data.EmulatorAccountSignIn
import dev.sanastasov.bybon.account.domain.AccountSignIn

/**
 * Auth and Firestore on the host machine, as seen from the Android emulator.
 * useEmulator runs before any other use of these instances.
 */
class EmulatorFirebaseBackend : FirebaseBackend {

    override val auth: FirebaseAuth = FirebaseAuth.getInstance().also { firebaseAuth ->
        firebaseAuth.useEmulator(HOST, AUTH_PORT)
    }

    override val firestore: FirebaseFirestore = FirebaseFirestore.getInstance().also { firestore ->
        firestore.useEmulator(HOST, FIRESTORE_PORT)
    }

    override val signIn: AccountSignIn = EmulatorAccountSignIn(auth)

    override fun bind(context: Context) = Unit

    private companion object {
        const val HOST = "10.0.2.2"
        const val AUTH_PORT = 9099
        const val FIRESTORE_PORT = 8080
    }
}
