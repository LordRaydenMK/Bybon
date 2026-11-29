package dev.sanastasov.bybon.bodyweight.sync

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import androidx.core.app.NotificationCompat
import androidx.core.content.getSystemService
import dev.sanastasov.bybon.MainActivity
import dev.sanastasov.bybon.R
import dev.sanastasov.bybon.bodyweight.domain.WeightConflict

class NotificationWeightConflictNotifier(
    private val context: Context,
) : WeightConflictNotifier {

    override fun show(conflict: WeightConflict) {
        val manager = context.getSystemService<NotificationManager>() ?: return
        manager.createNotificationChannel(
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
            .setSmallIcon(R.drawable.ic_workout_notification)
            .setContentTitle(context.getString(R.string.weight_sync_conflict_notification_title))
            .setContentText(conflict.detail())
            .setContentIntent(openAccount)
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        manager.notify(NOTIFICATION_ID, notification)
    }

    override fun cancel() {
        context.getSystemService<NotificationManager>()?.cancel(NOTIFICATION_ID)
    }

    companion object {
        const val CHANNEL_ID = "weight_sync"
        const val NOTIFICATION_ID = 1002
    }
}
