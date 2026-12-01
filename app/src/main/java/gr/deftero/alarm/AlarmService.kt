package gr.deftero.alarm

import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.media.RingtoneManager
import android.net.Uri
import android.net.wifi.WifiManager
import android.os.IBinder
import android.os.PowerManager
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToInt

/**
 * Η «καρδιά» του ξυπνητηριού:
 * 1. Αν δεν υπάρχει internet → ανοίγει WiFi, περιμένει γνωστό δίκτυο (ή το συγκεκριμένο SSID).
 * 2. Παίζει live το Δεύτερο Πρόγραμμα.
 * 3. Ένταση γραμμικά 0% → 85% σε 10 λεπτά.
 * 4. Αν σε 2 λεπτά δεν ακούγεται τίποτα → εφεδρικός ήχος ξυπνητηριού.
 * 5. Στο «Κλείσε» γράφει στατιστικά στο stats.json.
 */
@Suppress("DEPRECATION")
class AlarmService : Service() {

    companion object {
        const val ACTION_START = "gr.deftero.alarm.START"
        const val ACTION_STOP = "gr.deftero.alarm.STOP"
        const val EXTRA_SCHEDULED = "scheduled"
        const val EXTRA_TEST = "test"
        const val EXTRA_VIA = "via"

        const val STREAM_URL = "https://radiostreaming.ert.gr/ert-deftero"
        const val RAMP_MS = 10 * 60 * 1000L        // 10 λεπτά
        const val MAX_VOLUME = 0.85f                // 85%
        private const val RAMP_START_DB = -45f       // αρχή της αύξησης (σχεδόν σιωπή)
        const val FALLBACK_AFTER_MS = 2 * 60 * 1000L // 2 λεπτά
        const val AUTO_STOP_MS = 60 * 60 * 1000L     // ασφάλεια: σβήνει μόνο του σε 1 ώρα
        private const val ACCEPT_ANY_NETWORK_AFTER_MS = 60 * 1000L
        private const val STALL_MS = 45 * 1000L

        fun start(ctx: Context, scheduled: Long, test: Boolean) {
            val i = Intent(ctx, AlarmService::class.java)
                .setAction(ACTION_START)
                .putExtra(EXTRA_SCHEDULED, scheduled)
                .putExtra(EXTRA_TEST, test)
            ContextCompat.startForegroundService(ctx, i)
        }

        fun stop(ctx: Context, via: String) {
            val i = Intent(ctx, AlarmService::class.java)
                .setAction(ACTION_STOP)
                .putExtra(EXTRA_VIA, via)
            ctx.startService(i)
        }
    }

    private enum class Source(val key: String) {
        RADIO("radio"),
        FALLBACK_SYSTEM("fallback_system"),
        FALLBACK_CHIME("fallback_chime"),
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var net: NetHelper
    private var player: ExoPlayer? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var rampJob: Job? = null

    private var running = false
    private var event = JSONObject()
    private var startAt = 0L
    private var audioStartAt = 0L
    private var audioStarted = false
    private var source = Source.RADIO
    private var currentVolume = 0f
    private var consecutiveErrors = 0
    private var totalRadioErrors = 0
    private var bufferingSince = 0L

    private val listener = object : Player.Listener {
        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_BUFFERING) {
                if (bufferingSince == 0L) bufferingSince = System.currentTimeMillis()
            } else {
                bufferingSince = 0L
            }
            if (playbackState == Player.STATE_READY) onAudioReady()
        }

        override fun onPlayerError(error: PlaybackException) {
            onPlaybackError(error)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> finish(intent.getStringExtra(EXTRA_VIA) ?: "app")
            ACTION_START -> {
                // Κάθε startForegroundService πρέπει να ακολουθείται από startForeground.
                startForeground(Notifications.ID_RING, Notifications.ringing(this, "Getting Deftero ready…"))
                if (!running) {
                    begin(
                        intent.getLongExtra(EXTRA_SCHEDULED, System.currentTimeMillis()),
                        intent.getBooleanExtra(EXTRA_TEST, false),
                    )
                }
            }
            else -> if (!running) stopSelf()
        }
        return START_NOT_STICKY
    }

    private fun begin(scheduled: Long, test: Boolean) {
        running = true
        startAt = System.currentTimeMillis()
        net = NetHelper(this)
        event = JSONObject().apply {
            put("id", startAt)
            put("test", test)
            put("scheduledFor", StatsStore.iso(scheduled))
            put("firedAt", StatsStore.iso(startAt))
            put(
                "weekday",
                LocalDate.now().dayOfWeek.getDisplayName(TextStyle.FULL, Locale.ENGLISH),
            )
        }
        RingBus.state.value = RingState(Phase.CONNECTING, "Starting…", 0f, startAt, null, test)

        val pm = getSystemService(PowerManager::class.java)
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "deftero:alarm").apply {
            setReferenceCounted(false)
            acquire(AUTO_STOP_MS + 60_000L)
        }
        val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
        wifiLock = wm.createWifiLock(WifiManager.WIFI_MODE_FULL_HIGH_PERF, "deftero:wifi").apply {
            setReferenceCounted(false)
            acquire()
        }

        // Η ένταση του καναλιού ξυπνητηριού μένει όπως την έχει ο χρήστης·
        // το 0→85% γίνεται μόνο στην ένταση του player.
        buildPlayer()
        showAlarmScreen()

        scope.launch { connectAndPlay() }
        scope.launch {
            delay(AUTO_STOP_MS)
            finish("timeout")
        }
    }

    private fun showAlarmScreen() {
        try {
            startActivity(Intent(this, AlarmActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } catch (e: Exception) {
            // Σε νεότερα Android ανοίγει μέσω του full-screen notification.
        }
    }

    // ---------- Δίκτυο & αναπαραγωγή ----------

    private fun buildPlayer() {
        val attrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_ALARM)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()
        player = ExoPlayer.Builder(this)
            .setAudioAttributes(attrs, false) // false: να μην το σταματάει άλλη εφαρμογή
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
            .also {
                it.volume = 0f
                it.addListener(listener)
            }
    }

    private suspend fun connectAndPlay() {
        val target = Prefs.load(this).ssid.trim()
        val deadline = startAt + FALLBACK_AFTER_MS
        val hadInternet = net.hasInternet()
        event.put("internetAtStart", hadInternet)
        event.put("wifiWasEnabled", net.wifiEnabled())
        event.put("ssidWanted", target)

        if (!hadInternet) {
            setPhase(
                Phase.CONNECTING,
                if (target.isEmpty()) "Waiting for a known WiFi…" else "Connecting to “$target”…",
            )
            if (!net.wifiEnabled()) {
                event.put("wifiTurnedOn", net.enableWifi())
                delay(2500)
            }
            var lastKick = 0L
            while (running && System.currentTimeMillis() < deadline) {
                val now = System.currentTimeMillis()
                val ssidNow = net.currentSsid()
                if (target.isNotEmpty() && ssidNow != target && now - lastKick > 15_000L) {
                    net.connectTo(target)
                    lastKick = now
                }
                val acceptable = target.isEmpty() || ssidNow == target ||
                    now - startAt > ACCEPT_ANY_NETWORK_AFTER_MS
                if (net.hasInternet() && acceptable) break
                delay(1000)
            }
            if (net.hasInternet()) {
                event.put("secondsToNetwork", (System.currentTimeMillis() - startAt) / 1000)
            }
        }
        if (!running) return
        event.put("ssidConnected", net.currentSsid() ?: "")

        if (net.hasInternet()) {
            playRadio()
            // Φύλακας: αν μέχρι την προθεσμία δεν έχει ακουστεί τίποτα → εφεδρικός ήχος.
            delay(maxOf(deadline - System.currentTimeMillis(), 30_000L))
            if (running && !audioStarted) startFallback("stream_timeout")
        } else {
            startFallback("no_network")
        }
    }

    private fun playRadio() {
        source = Source.RADIO
        setPhase(Phase.BUFFERING, "Loading Second Programme…")
        play(MediaItem.fromUri(STREAM_URL), loop = false)
    }

    private fun play(item: MediaItem, loop: Boolean) {
        val p = player ?: return
        p.stop()
        p.clearMediaItems()
        p.setMediaItem(item)
        p.repeatMode = if (loop) Player.REPEAT_MODE_ALL else Player.REPEAT_MODE_OFF
        p.volume = if (audioStarted) currentVolume else 0f
        p.prepare()
        p.playWhenReady = true
    }

    private fun onAudioReady() {
        if (!running) return
        consecutiveErrors = 0
        if (!audioStarted) {
            audioStarted = true
            audioStartAt = System.currentTimeMillis()
            event.put("secondsToAudio", (audioStartAt - startAt) / 1000)
            event.put("firstSource", source.key)
            RingBus.state.value = RingBus.state.value?.copy(audioStartedAt = audioStartAt)
            startRamp()
        }
        if (source == Source.RADIO) {
            setPhase(Phase.PLAYING_RADIO, "Second Programme · Live")
        } else {
            setPhase(Phase.PLAYING_FALLBACK, "No connection — backup sound")
        }
    }

    /**
     * Αύξηση 0 → 85% σε 10 λεπτά, από τη στιγμή που ακούγεται ήχος.
     * Γραμμική σε dB (−45 dB → 0 dB), ώστε η ακουστική ένταση να ανεβαίνει ομοιόμορφα·
     * μια γραμμική αύξηση του πλάτους ακούγεται δυνατά ήδη από το πρώτο λεπτό.
     */
    private fun startRamp() {
        rampJob?.cancel()
        rampJob = scope.launch {
            while (isActive && running) {
                val now = System.currentTimeMillis()
                val f = ((now - audioStartAt).toFloat() / RAMP_MS).coerceIn(0f, 1f)
                val db = RAMP_START_DB * (1f - f)
                currentVolume = MAX_VOLUME * 10f.pow(db / 20f)
                player?.volume = currentVolume
                RingBus.state.value = RingBus.state.value?.copy(volume = currentVolume)

                // Κόλλησε το stream σε buffering; → ξαναδοκίμασε / εφεδρικός ήχος
                if (source == Source.RADIO && bufferingSince > 0L && now - bufferingSince > STALL_MS) {
                    bufferingSince = 0L
                    totalRadioErrors++
                    event.put("radioErrors", totalRadioErrors)
                    retryOrFallback("stream_stall")
                }
                delay(500)
            }
        }
    }

    private fun onPlaybackError(e: PlaybackException) {
        if (!running) return
        when (source) {
            Source.RADIO -> {
                totalRadioErrors++
                event.put("radioErrors", totalRadioErrors)
                event.put("lastError", e.errorCodeName)
                retryOrFallback("stream_error")
            }
            Source.FALLBACK_SYSTEM -> playChime()
            Source.FALLBACK_CHIME -> Unit
        }
    }

    private fun retryOrFallback(reason: String) {
        consecutiveErrors++
        val giveUp = if (audioStarted) {
            consecutiveErrors > 3
        } else {
            System.currentTimeMillis() > startAt + FALLBACK_AFTER_MS
        }
        if (giveUp) {
            startFallback(reason)
            return
        }
        setPhase(Phase.BUFFERING, "Reconnecting to stream… ($consecutiveErrors)")
        scope.launch {
            delay(3000)
            if (running && source == Source.RADIO) play(MediaItem.fromUri(STREAM_URL), loop = false)
        }
    }

    private fun startFallback(reason: String) {
        if (!running || source != Source.RADIO) return
        event.put("fallbackReason", reason)
        source = Source.FALLBACK_SYSTEM
        setPhase(Phase.PLAYING_FALLBACK, "No connection — backup sound")
        val uri = RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM)
            ?: RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)
        if (uri == null) playChime() else play(MediaItem.fromUri(uri), loop = true)
    }

    /** Τελευταία λύση: το δικό μας απαλό «ντιν-νταν» από τα resources. */
    private fun playChime() {
        source = Source.FALLBACK_CHIME
        play(MediaItem.fromUri(Uri.parse("android.resource://$packageName/${R.raw.chime}")), loop = true)
    }

    private fun setPhase(phase: Phase, note: String) {
        val cur = RingBus.state.value ?: return
        if (cur.phase == phase && cur.note == note) return
        RingBus.state.value = cur.copy(phase = phase, note = note)
        if (running) {
            getSystemService(NotificationManager::class.java)
                .notify(Notifications.ID_RING, Notifications.ringing(this, note))
        }
    }

    // ---------- Κλείσιμο ----------

    private fun finish(via: String) {
        if (!running) {
            stopSelf()
            return
        }
        running = false
        val now = System.currentTimeMillis()
        event.put("dismissedAt", StatsStore.iso(now))
        event.put("dismissedVia", via)
        event.put("secondsToDismiss", (now - startAt) / 1000)
        if (audioStarted) event.put("secondsListened", (now - audioStartAt) / 1000)
        event.put("volumePercentAtDismiss", (currentVolume * 100).roundToInt())
        event.put("sourceAtDismiss", if (audioStarted) source.key else "none")
        try {
            StatsStore.append(this, event)
        } catch (e: Exception) {
            // δεν πρέπει ποτέ να εμποδίσει το κλείσιμο
        }

        rampJob?.cancel()
        player?.let {
            it.removeListener(listener)
            it.stop()
            it.release()
        }
        player = null
        wifiLock?.let { if (it.isHeld) it.release() }
        wakeLock?.let { if (it.isHeld) it.release() }
        RingBus.state.value = null

        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onDestroy() {
        if (running) finish("killed")
        scope.cancel()
        super.onDestroy()
    }
}
