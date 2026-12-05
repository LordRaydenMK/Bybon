package dev.sanastasov.bybon

import android.app.Application
import android.content.Context
import androidx.work.WorkManager
import dev.sanastasov.bybon.account.AccountModule
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.BodyWeightModule
import dev.sanastasov.bybon.bodyweight.data.FirestoreWeightCloud
import dev.sanastasov.bybon.bodyweight.data.NotificationWeightSyncNotifier
import dev.sanastasov.bybon.bodyweight.data.WorkManagerWeightSyncScheduler
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.data.DbModule
import dev.sanastasov.bybon.firebase.FirebaseBackend
import dev.sanastasov.bybon.firebase.firebaseBackend
import dev.sanastasov.bybon.main.AppScope
import dev.sanastasov.bybon.main.MainModule
import dev.sanastasov.bybon.workout.WorkoutModule

class BybonApplication : Application() {

    private val appScope = AppScope()
    private val backend: FirebaseBackend by lazy(LazyThreadSafetyMode.NONE) {
        firebaseBackend(this)
    }

    val mainModule: MainModule by lazy(LazyThreadSafetyMode.NONE) {
        val dbModule = DbModule.create(this)
        val accountModule = AccountModule.create(backend.auth, backend.signIn)
        val weightSyncScheduler = WorkManagerWeightSyncScheduler(WorkManager.getInstance(this))
        val weightSyncNotifier = NotificationWeightSyncNotifier(this)
        MainModule.create(
            appScope,
            BodyWeightModule.create(
                dbModule,
                FirestoreWeightCloud(backend.firestore),
                weightSyncScheduler,
                weightSyncNotifier,
            ),
            WorkoutModule.create(dbModule, this),
            accountModule,
        )
    }

    override fun onCreate() {
        super.onCreate()
        val uid = backend.auth.currentUser?.uid
        if (uid != null) {
            mainModule.weightSyncScheduler.request(UserId(uid), WeightSyncStart.Incremental)
        }
    }
}

val Context.mainModule: MainModule
    get() = (applicationContext as BybonApplication).mainModule
