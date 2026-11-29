package dev.sanastasov.bybon.bodyweight.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import dev.sanastasov.bybon.BybonApplication
import dev.sanastasov.bybon.account.domain.AccountUser
import dev.sanastasov.bybon.bodyweight.domain.BodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import kotlinx.coroutines.flow.first

class WeightSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val module = (applicationContext as BybonApplication).mainModule
        val result = runWeightSync(
            user = module.accountAuth.user().first(),
            signIn = inputData.getBoolean(KEY_SIGN_IN, false),
            repository = module.bodyWeightRepository,
        )
        publishConflictNotice(result, NotificationWeightConflictNotifier(applicationContext))
        return Result.success()
    }

    companion object {
        const val KEY_SIGN_IN = "signIn"
    }
}

suspend fun runWeightSync(
    user: AccountUser?,
    signIn: Boolean,
    repository: BodyWeightRepository,
): WeightSyncResult? {
    val signedIn = user ?: return null
    return repository.sync(
        WeightSyncCommand(
            uid = signedIn.uid,
            start = if (signIn) WeightSyncStart.SignIn else WeightSyncStart.Incremental,
        ),
    )
}
