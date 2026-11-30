package dev.sanastasov.bybon.bodyweight.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.mainModule
import kotlinx.coroutines.flow.first

internal const val WEIGHT_SYNC_WORK = "weight-sync"
internal const val WEIGHT_SYNC_START = "start"

class WeightSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val start = inputData.getString(WEIGHT_SYNC_START)?.toSyncStart()
        val module = applicationContext.mainModule
        val uid = module.accountAuth.user().first()?.uid
        return when {
            start == null -> Result.failure()
            uid == null -> Result.success()
            else -> module.bodyWeightRepository.sync(WeightSyncCommand(uid, start)).toWorkResult()
        }
    }
}

internal enum class WeightSyncWorkOutcome { Done, Retry }

internal fun WeightSyncResult.toWorkOutcome(): WeightSyncWorkOutcome = when (this) {
    WeightSyncResult.Completed,
    is WeightSyncResult.Conflict,
    -> WeightSyncWorkOutcome.Done

    WeightSyncResult.Unavailable -> WeightSyncWorkOutcome.Retry
}

private fun WeightSyncResult.toWorkResult(): Result = when (toWorkOutcome()) {
    WeightSyncWorkOutcome.Done -> Result.success()
    WeightSyncWorkOutcome.Retry -> Result.retry()
}

private fun String.toSyncStart(): WeightSyncStart? =
    WeightSyncStart.entries.firstOrNull { it.name == this }
