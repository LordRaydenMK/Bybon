package dev.sanastasov.bybon

import android.app.Application
import android.content.Context
import androidx.work.WorkManager
import dev.sanastasov.bybon.account.AccountModule
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.backup.BackupModule
import dev.sanastasov.bybon.backup.data.NotificationBackupNotifier
import dev.sanastasov.bybon.backup.data.WorkManagerBackupScheduler
import dev.sanastasov.bybon.backup.domain.BackupScope
import dev.sanastasov.bybon.backup.domain.BackupStart
import dev.sanastasov.bybon.bodyweight.BodyWeightModule
import dev.sanastasov.bybon.bodyweight.data.FirestoreWeightCloud
import dev.sanastasov.bybon.data.DbModule
import dev.sanastasov.bybon.firebase.FirebaseBackend
import dev.sanastasov.bybon.firebase.firebaseBackend
import dev.sanastasov.bybon.main.AppScope
import dev.sanastasov.bybon.main.MainModule
import dev.sanastasov.bybon.workout.WorkoutModule
import dev.sanastasov.bybon.workout.data.FirestoreExerciseCloud

class BybonApplication : Application() {

    private val appScope = AppScope()
    private val backend: FirebaseBackend by lazy(LazyThreadSafetyMode.NONE) {
        firebaseBackend(this)
    }

    val mainModule: MainModule by lazy(LazyThreadSafetyMode.NONE) {
        val dbModule = DbModule.create(this)
        val accountModule = AccountModule.create(backend.auth, backend.signIn)
        val bodyWeightModule = BodyWeightModule.create(
            dbModule,
            FirestoreWeightCloud(backend.firestore),
        )
        val workoutModule = WorkoutModule.create(dbModule, this)
        val backupScheduler = WorkManagerBackupScheduler(WorkManager.getInstance(this))
        val backupNotifier = NotificationBackupNotifier(this)
        MainModule.create(
            appScope,
            bodyWeightModule,
            workoutModule,
            accountModule,
            BackupModule.create(
                dbModule,
                bodyWeightModule.bodyWeightRepository,
                workoutModule.workoutsRepository,
                FirestoreExerciseCloud(backend.firestore),
                backupScheduler,
                backupNotifier,
            ),
        )
    }

    override fun onCreate() {
        super.onCreate()
        val uid = backend.auth.currentUser?.uid
        if (uid != null) {
            mainModule.backupScheduler.request(
                UserId(uid),
                BackupStart.Incremental,
                BackupScope.Full,
            )
        }
    }
}

val Context.mainModule: MainModule
    get() = (applicationContext as BybonApplication).mainModule
