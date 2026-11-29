package dev.sanastasov.bybon.firebase

import android.content.Context

fun firebaseBackend(context: Context): FirebaseBackend = DefaultFirebaseBackend(context)
