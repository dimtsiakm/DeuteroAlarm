package gr.deftero.alarm

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

object Scheduler {
    private const val REQ_ALARM = 1001
    private const val REQ_SHOW = 1002

    /** Η επόμενη στιγμή που πρέπει να χτυπήσει, σύμφωνα με ώρα και ημέρες. */
    fun nextTrigger(cfg: AlarmConfig, now: ZonedDateTime = ZonedDateTime.now()): ZonedDateTime {
        val base = now.withHour(cfg.hour).withMinute(cfg.minute).withSecond(0).withNano(0)
        for (i in 0..7) {
            val cand = base.plusDays(i.toLong())
            if (!cand.isAfter(now)) continue
            if (cfg.daysMask == 0) return cand
            val bit = 1 shl (cand.dayOfWeek.value - 1)
            if ((cfg.daysMask and bit) != 0) return cand
        }
        return base.plusDays(1)
    }

    /** (Επανα)προγραμματίζει ή ακυρώνει το ξυπνητήρι με βάση τις τρέχουσες ρυθμίσεις. */
    fun schedule(ctx: Context) {
        val cfg = Prefs.load(ctx)
        val am = ctx.getSystemService(AlarmManager::class.java)
        if (!cfg.enabled) {
            am.cancel(operation(ctx, 0L))
            return
        }
        val at = nextTrigger(cfg).toInstant().toEpochMilli()
        val show = PendingIntent.getActivity(
            ctx, REQ_SHOW, Intent(ctx, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        // setAlarmClock: ακριβής ώρα, ξυπνά τη συσκευή ακόμα και σε Doze,
        // και εμφανίζει το εικονίδιο ξυπνητηριού στη γραμμή κατάστασης.
        am.setAlarmClock(AlarmManager.AlarmClockInfo(at, show), operation(ctx, at))
    }

    private fun operation(ctx: Context, at: Long): PendingIntent {
        val i = Intent(ctx, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_FIRE)
            .putExtra(AlarmReceiver.EXTRA_SCHEDULED, at)
        return PendingIntent.getBroadcast(
            ctx, REQ_ALARM, i,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
    }
}
