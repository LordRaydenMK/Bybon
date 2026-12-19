package dev.sanastasov.bybon.bodyweight.data

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import dev.sanastasov.bybon.MainActivity
import dev.sanastasov.bybon.R
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncIssue
import dev.sanastasov.bybon.bodyweight.domain.WeightSyncNotifier

class NotificationWeightSyncNotifier(
    private val context: Context,
) : WeightSyncNotifier {

    private val notificationManager: NotificationManager =
        context.getSystemService() ?: error("Failed to get NotificationManager")

    override fun show(issue: WeightSyncIssue) {
        post(issue.title(), issue.body())
    }

    override fun showFailure() {
        post(
            context.getString(R.string.weight_sync_failed_notification_title),
            context.getString(R.string.weight_sync_failed_notification_text),
        )
    }

    private fun post(title: String, body: String) {
        notificationManager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.weight_sync_notification_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT,
            ),
        )
        val openAccount = PendingIntent.getActivity(
            context,
            NOTIFICATION_ID,
            MainActivity.createAccount(context),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_weight_backup)
            .setContentTitle(title)
            .setContentText(body)
            .setContentIntent(openAccount)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        notificationManager.notify(NOTIFICATION_ID, notification)
    }

    override fun cancel() {
        notificationManager.cancel(NOTIFICATION_ID)
    }

    private fun WeightSyncIssue.title(): String = when (this) {
        is WeightSyncIssue.Conflict -> context.getString(
            R.string.weight_sync_conflict_notification_title,
        )
    }

    private fun WeightSyncIssue.body(): String = when (this) {
        is WeightSyncIssue.Conflict -> when (conflict) {
            is WeightConflict.DifferentAccount -> context.getString(
                R.string.weight_sync_conflict_different_account,
            )

            WeightConflict.OverlappingDates -> context.getString(
                R.string.weight_sync_conflict_overlapping,
            )
        }
    }

    companion object {
        const val CHANNEL_ID = "weight_sync"
        const val NOTIFICATION_ID = 1002
    }
}
