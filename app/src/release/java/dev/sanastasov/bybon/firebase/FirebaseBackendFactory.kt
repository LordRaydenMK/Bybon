package dev.sanastasov.bybon.firebase

import android.content.Context
import android.content.Intent

fun firebaseBackend(context: Context, ignored: Intent?): FirebaseBackend {
    val backend = DefaultFirebaseBackend()
    backend.bind(context)
    return backend
}
