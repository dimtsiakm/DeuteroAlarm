package gr.deftero.alarm

import android.content.Context

/**
 * Ρυθμίσεις ξυπνητηριού.
 * daysMask: bit 0 = Δευτέρα ... bit 6 = Κυριακή. 0 = μία φορά.
 */
data class AlarmConfig(
    val enabled: Boolean,
    val hour: Int,
    val minute: Int,
    val daysMask: Int,
    val ssid: String,
)

object Prefs {
    private const val NAME = "alarm_prefs"
    const val WEEKDAYS = 0b0011111
    const val WEEKEND = 0b1100000
    const val EVERY_DAY = 0b1111111

    private fun sp(c: Context) = c.applicationContext.getSharedPreferences(NAME, Context.MODE_PRIVATE)

    fun load(c: Context): AlarmConfig {
        val p = sp(c)
        return AlarmConfig(
            enabled = p.getBoolean("enabled", false),
            hour = p.getInt("hour", 7),
            minute = p.getInt("minute", 0),
            daysMask = p.getInt("days", WEEKDAYS),
            ssid = p.getString("ssid", "") ?: "",
        )
    }

    fun save(c: Context, cfg: AlarmConfig) {
        sp(c).edit()
            .putBoolean("enabled", cfg.enabled)
            .putInt("hour", cfg.hour)
            .putInt("minute", cfg.minute)
            .putInt("days", cfg.daysMask)
            .putString("ssid", cfg.ssid)
            .apply()
    }
}
