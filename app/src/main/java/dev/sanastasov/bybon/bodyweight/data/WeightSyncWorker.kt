package dev.sanastasov.bybon.bodyweight.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.bodyweight.domain.publishWeightSyncNotice
import dev.sanastasov.bybon.mainModule

internal const val WEIGHT_SYNC_WORK = "weight-sync"
internal const val WEIGHT_SYNC_START = "start"
internal const val WEIGHT_SYNC_UID = "uid"

class WeightSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val start = requireNotNull(inputData.getString(WEIGHT_SYNC_START)?.toSyncStart()) {
            "Weight sync start is missing"
        }
        val uid = UserId(
            requireNotNull(inputData.getString(WEIGHT_SYNC_UID)) {
                "Signed-in user is missing"
            },
        )
        val module = applicationContext.mainModule
        val result = module.bodyWeightRepository.sync(WeightSyncCommand(uid, start))
        publishWeightSyncNotice(result, module.weightSyncNotifier)
        return result.toWorkResult()
    }
}

internal fun WeightSyncResult.toWorkResult(): Result = when (this) {
    is WeightSyncResult.Completed,
    is WeightSyncResult.Conflict,
    -> Result.success()

    WeightSyncResult.Unavailable -> Result.retry()
}

private fun String.toSyncStart(): WeightSyncStart? =
    WeightSyncStart.entries.firstOrNull { it.name == this }
