package gr.deftero.alarm

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit

/**
 * Στατιστικά σε JSON: filesDir/stats.json
 *
 * {
 *   "version": 1,
 *   "summary": { ... },
 *   "events": [ { "firedAt": "...", "secondsToDismiss": 143, ... }, ... ]
 * }
 */
object StatsStore {
    private const val FILE = "stats.json"

    private fun file(ctx: Context) = File(ctx.applicationContext.filesDir, FILE)

    fun iso(ms: Long): String =
        DateTimeFormatter.ISO_OFFSET_DATE_TIME.format(
            Instant.ofEpochMilli(ms).truncatedTo(ChronoUnit.SECONDS).atZone(ZoneId.systemDefault()),
        )

    @Synchronized
    private fun root(ctx: Context): JSONObject = try {
        JSONObject(file(ctx).readText())
    } catch (e: Exception) {
        JSONObject().put("version", 1).put("events", JSONArray())
    }

    @Synchronized
    fun append(ctx: Context, event: JSONObject) {
        val r = root(ctx)
        val arr = r.optJSONArray("events") ?: JSONArray().also { r.put("events", it) }
        arr.put(event)
        r.put("summary", summarize(arr))
        write(ctx, r)
        RingBus.statsVersion.value = RingBus.statsVersion.value + 1
    }

    @Synchronized
    fun events(ctx: Context): List<JSONObject> {
        val arr = root(ctx).optJSONArray("events") ?: return emptyList()
        return (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
    }

    @Synchronized
    fun rawJson(ctx: Context): String = root(ctx).toString(2)

    @Synchronized
    fun clear(ctx: Context) {
        file(ctx).delete()
        RingBus.statsVersion.value = RingBus.statsVersion.value + 1
    }

    private fun write(ctx: Context, r: JSONObject) {
        val f = file(ctx)
        val tmp = File(f.parentFile, "$FILE.tmp")
        tmp.writeText(r.toString(2))
        if (!tmp.renameTo(f)) {
            f.writeText(r.toString(2))
            tmp.delete()
        }
    }

    /** Πραγματικά ξυπνήματα (όχι δοκιμές) που έχουν κλείσει. */
    fun realEvents(list: List<JSONObject>) =
        list.filter { !it.optBoolean("test", false) && it.has("secondsToDismiss") }

    private fun summarize(arr: JSONArray): JSONObject {
        val all = (0 until arr.length()).mapNotNull { arr.optJSONObject(it) }
        val real = realEvents(all)
        val d = real.map { it.optLong("secondsToDismiss") }.sorted()
        val s = JSONObject()
        s.put("count", real.size)
        s.put("testCount", all.size - real.size)
        if (d.isNotEmpty()) {
            s.put("avgSecondsToDismiss", d.average().toLong())
            s.put("medianSecondsToDismiss", d[d.size / 2])
            s.put("minSecondsToDismiss", d.first())
            s.put("maxSecondsToDismiss", d.last())
            s.put("lastSecondsToDismiss", real.last().optLong("secondsToDismiss"))
        }
        s.put("radioCount", real.count { it.optString("sourceAtDismiss") == "radio" })
        s.put("fallbackCount", real.count { it.optString("sourceAtDismiss").startsWith("fallback") })
        val byDay = JSONObject()
        real.groupBy { it.optString("weekday") }.forEach { (day, evs) ->
            if (day.isNotEmpty()) byDay.put(day, evs.map { it.optLong("secondsToDismiss") }.average().toLong())
        }
        s.put("avgSecondsToDismissByWeekday", byDay)
        s.put("updatedAt", iso(System.currentTimeMillis()))
        return s
    }
}
