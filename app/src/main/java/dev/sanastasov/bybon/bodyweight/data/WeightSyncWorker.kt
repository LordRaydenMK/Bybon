package dev.sanastasov.bybon.bodyweight.data

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ListenableWorker.Result
import androidx.work.WorkerParameters
import dev.sanastasov.bybon.account.domain.UserId
import dev.sanastasov.bybon.bodyweight.domain.BodyWeightRepository
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncCommand
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncException
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncNotifier
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncResult
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncStart
import dev.sanastasov.bybon.bodyweight.domain.toSyncIssue
import dev.sanastasov.bybon.mainModule

internal const val WEIGHT_SYNC_WORK = "weight-sync"
internal const val WEIGHT_SYNC_START = "start"
internal const val WEIGHT_SYNC_UID = "uid"

class WeightSyncWorker(
    context: Context,
    params: WorkerParameters,
) : CoroutineWorker(context, params) {

    private val bodyWeightRepository: BodyWeightRepository =
        applicationContext.mainModule.bodyWeightRepository

    private val weightSyncNotifier: WeightSyncNotifier =
        applicationContext.mainModule.weightSyncNotifier

    override suspend fun doWork(): Result {
        val start = requireNotNull(inputData.getString(WEIGHT_SYNC_START)?.toSyncStart()) {
            "Weight sync start is missing"
        }
        val uid = UserId(
            requireNotNull(inputData.getString(WEIGHT_SYNC_UID)) {
                "Signed-in user is missing"
            },
        )
        val result = try {
            bodyWeightRepository.sync(WeightSyncCommand(uid, start))
        } catch (_: WeightSyncException) {
            weightSyncNotifier.showFailure()
            return Result.retry()
        }
        val issue = result.toSyncIssue()
        if (issue == null) {
            weightSyncNotifier.cancel()
        } else {
            weightSyncNotifier.show(issue)
        }
        return result.toWorkResult()
    }
}

internal fun WeightSyncResult.toWorkResult(): Result = when (this) {
    WeightSyncResult.Completed,
    is WeightSyncResult.Conflict,
    -> Result.success()
}

private fun String.toSyncStart(): WeightSyncStart? =
    WeightSyncStart.entries.firstOrNull { it.name == this }
