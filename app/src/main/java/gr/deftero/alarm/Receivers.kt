package gr.deftero.alarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/** Καλείται από το AlarmManager την ώρα του ξυπνητηριού. */
class AlarmReceiver : BroadcastReceiver() {
    companion object {
        const val ACTION_FIRE = "gr.deftero.alarm.FIRE"
        const val EXTRA_SCHEDULED = "scheduled"
    }

    override fun onReceive(ctx: Context, intent: Intent) {
        if (intent.action != ACTION_FIRE) return
        val scheduled = intent.getLongExtra(EXTRA_SCHEDULED, System.currentTimeMillis())
        val cfg = Prefs.load(ctx)
        if (cfg.daysMask == 0) {
            // Μίας χρήσης: κλείνει το toggle μόλις χτυπήσει.
            Prefs.save(ctx, cfg.copy(enabled = false))
        }
        Scheduler.schedule(ctx) // το επόμενο
        AlarmService.start(ctx, scheduled, test = false)
    }
}

/** Μετά από επανεκκίνηση / αλλαγή ώρας, ξαναπρογραμματίζει. */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(ctx: Context, intent: Intent) {
        Scheduler.schedule(ctx)
    }
}
