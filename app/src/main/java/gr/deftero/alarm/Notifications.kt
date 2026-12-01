package gr.deftero.alarm

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat

object Notifications {
    const val CHANNEL_RING = "ring"
    const val ID_RING = 42
    private const val MESSAGE =
        "Καλημέρα"

    fun ensureChannel(ctx: Context) {
        val nm = ctx.getSystemService(NotificationManager::class.java)
        if (nm.getNotificationChannel(CHANNEL_RING) != null) return
        val ch = NotificationChannel(CHANNEL_RING, "Alarm", NotificationManager.IMPORTANCE_HIGH).apply {
            description = "Shown while the alarm is ringing"
            setSound(null, null) // τον ήχο τον παίζουμε εμείς
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            setShowBadge(false)
        }
        nm.createNotificationChannel(ch)
    }

    fun ringing(ctx: Context, text: String): Notification {
        ensureChannel(ctx)
        val fullScreen = PendingIntent.getActivity(
            ctx, 10,
            Intent(ctx, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val stop = PendingIntent.getService(
            ctx, 11,
            Intent(ctx, AlarmService::class.java)
                .setAction(AlarmService.ACTION_STOP)
                .putExtra(AlarmService.EXTRA_VIA, "notification"),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        return NotificationCompat.Builder(ctx, CHANNEL_RING)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(0xFFF497B6.toInt())
            .setContentTitle("Good morning ☀️")
            .setContentText(MESSAGE)
            .setStyle(NotificationCompat.BigTextStyle().bigText(MESSAGE))
            .setSubText(text)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setVisibility(NotificationCompat.VISIBILITY_PUBLIC)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(fullScreen)
            .setFullScreenIntent(fullScreen, true)
            .addAction(0, "Stop", stop)
            .build()
    }
}
