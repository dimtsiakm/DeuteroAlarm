package gr.deftero.alarm.ui

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.LocationManager
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BasicAlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.TimePickerDefaults
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.location.LocationManagerCompat
import gr.deftero.alarm.AlarmConfig
import gr.deftero.alarm.AlarmService
import gr.deftero.alarm.NetHelper
import gr.deftero.alarm.Prefs
import gr.deftero.alarm.RingBus
import gr.deftero.alarm.RingState
import gr.deftero.alarm.Scheduler
import gr.deftero.alarm.StatsStore
import kotlinx.coroutines.delay
import java.time.Duration
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

private val EN = Locale.ENGLISH
private val DAY_LABELS = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val NEXT_FMT = DateTimeFormatter.ofPattern("EEEE, d MMMM, HH:mm", EN)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(resumeTick: Int) {
    val ctx = LocalContext.current
    var cfg by remember { mutableStateOf(Prefs.load(ctx)) }
    val ring by RingBus.state.collectAsState()
    val statsVersion by RingBus.statsVersion.collectAsState()
    var now by remember { mutableStateOf(ZonedDateTime.now()) }
    var showPicker by remember { mutableStateOf(false) }

    // Ξαναδιαβάζει ρυθμίσεις (π.χ. ένα «μία φορά» ξυπνητήρι κλείνει μόνο του).
    LaunchedEffect(resumeTick, ring == null) { cfg = Prefs.load(ctx) }
    // Ρολόι για την αντίστροφη μέτρηση.
    LaunchedEffect(cfg, resumeTick) {
        while (true) {
            now = ZonedDateTime.now()
            delay(10_000)
        }
    }

    fun update(n: AlarmConfig) {
        cfg = n
        Prefs.save(ctx, n)
        Scheduler.schedule(ctx)
    }

    Box(Modifier.fillMaxSize()) {
        PastelBackground()
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .systemBarsPadding()
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Header()
            ring?.let { RingingBanner(it) { AlarmService.stop(ctx, "app") } }
            HeroCard(
                cfg = cfg,
                now = now,
                onToggle = { update(cfg.copy(enabled = it)) },
                onTimeClick = { showPicker = true },
            )
            DaysCard(cfg.daysMask) { update(cfg.copy(daysMask = it)) }
            WifiCard(cfg.ssid, resumeTick) { update(cfg.copy(ssid = it)) }
            HealthCard(resumeTick, needsLocationServices = cfg.ssid.isNotBlank())
            StatsCard(statsVersion + resumeTick)
            OutlinedButton(
                onClick = { AlarmService.start(ctx, System.currentTimeMillis(), test = true) },
                enabled = ring == null,
                modifier = Modifier.fillMaxWidth().height(52.dp),
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, Pastel.LavenderDeep),
            ) {
                Text("🔔  Test now", color = Pastel.Ink, fontSize = 16.sp)
            }
            Text(
                "Tests are not counted in the stats.",
                style = MaterialTheme.typography.bodySmall,
                color = Pastel.InkSoft,
                modifier = Modifier.align(Alignment.CenterHorizontally),
            )
            Spacer(Modifier.height(12.dp))
        }
    }

    if (showPicker) {
        TimeDialog(
            h = cfg.hour,
            m = cfg.minute,
            onDismiss = { showPicker = false },
            onConfirm = { h, m ->
                // Αλλάζοντας ώρα, ενεργοποιείται αυτόματα.
                update(cfg.copy(hour = h, minute = m, enabled = true))
                showPicker = false
            },
        )
    }
}

@Composable
private fun Header() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(Color.White.copy(alpha = 0.85f)),
            contentAlignment = Alignment.Center,
        ) { Text("📻", fontSize = 26.sp) }
        Spacer(Modifier.width(14.dp))
        Column {
            Text("Deftero Alarm", style = MaterialTheme.typography.titleLarge)
            Text(
                "ERT Second Programme · 103.7 · live",
                style = MaterialTheme.typography.bodyMedium,
                color = Pastel.InkSoft,
            )
        }
    }
}

@Composable
private fun HeroCard(
    cfg: AlarmConfig,
    now: ZonedDateTime,
    onToggle: (Boolean) -> Unit,
    onTimeClick: () -> Unit,
) {
    PastelCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("WAKE-UP TIME", style = MaterialTheme.typography.labelLarge, color = Pastel.InkSoft)
                Text(
                    String.format(Locale.US, "%02d:%02d", cfg.hour, cfg.minute),
                    fontSize = 72.sp,
                    fontWeight = FontWeight.Light,
                    color = if (cfg.enabled) Pastel.Ink else Pastel.InkSoft.copy(alpha = 0.55f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(onClick = onTimeClick)
                        .padding(horizontal = 4.dp),
                )
            }
            Switch(
                checked = cfg.enabled,
                onCheckedChange = onToggle,
                modifier = Modifier.scale(1.25f).padding(end = 8.dp),
                colors = SwitchDefaults.colors(
                    checkedThumbColor = Color.White,
                    checkedTrackColor = Pastel.MintDeep,
                    checkedBorderColor = Color.Transparent,
                    uncheckedThumbColor = Color.White,
                    uncheckedTrackColor = Pastel.Lavender.copy(alpha = 0.6f),
                    uncheckedBorderColor = Color.Transparent,
                ),
            )
        }
        Spacer(Modifier.height(10.dp))
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = if (cfg.enabled) Pastel.Mint.copy(alpha = 0.75f) else Pastel.Lavender.copy(alpha = 0.3f),
        ) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                if (cfg.enabled) {
                    // το `now` είναι ο «χτύπος» ανανέωσης· η ακριβής ώρα παίρνεται φρέσκια
                    val fresh = remember(now, cfg) { ZonedDateTime.now() }
                    val next = Scheduler.nextTrigger(cfg, fresh)
                    val d = Duration.between(fresh, next)
                    Text("⏳ Waking up in ${formatCountdown(d)}", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(2.dp))
                    Text(
                        "${NEXT_FMT.format(next)} · ≈ ${
                            String.format(EN, "%.1f", d.toMinutes() / 60.0)
                        } hours",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Pastel.InkSoft,
                    )
                } else {
                    Text("😴 Off", style = MaterialTheme.typography.titleMedium, color = Pastel.InkSoft)
                    Text(
                        "Tap the time to change it, or flip the switch.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Pastel.InkSoft,
                    )
                }
            }
        }
    }
}

@Composable
private fun DaysCard(mask: Int, onChange: (Int) -> Unit) {
    PastelCard {
        Text("DAYS", style = MaterialTheme.typography.labelLarge, color = Pastel.InkSoft)
        Spacer(Modifier.height(12.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            DAY_LABELS.forEachIndexed { i, label ->
                val on = (mask and (1 shl i)) != 0
                val tint = if (i >= 5) Pastel.Peach else Pastel.Lavender
                Box(
                    Modifier
                        .size(42.dp)
                        .clip(CircleShape)
                        .background(if (on) tint else Color.White)
                        .border(1.5.dp, if (on) Color.Transparent else tint, CircleShape)
                        .clickable { onChange(mask xor (1 shl i)) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        label,
                        fontSize = 12.sp,
                        fontWeight = if (on) FontWeight.SemiBold else FontWeight.Normal,
                        color = if (on) Pastel.Ink else Pastel.InkSoft,
                    )
                }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            QuickChip("Weekdays", mask == Prefs.WEEKDAYS) { onChange(Prefs.WEEKDAYS) }
            QuickChip("Every day", mask == Prefs.EVERY_DAY) { onChange(Prefs.EVERY_DAY) }
            QuickChip("Weekend", mask == Prefs.WEEKEND) { onChange(Prefs.WEEKEND) }
            QuickChip("Once", mask == 0) { onChange(0) }
        }
    }
}

@Composable
private fun QuickChip(text: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (selected) Pastel.Pink else Color.White.copy(alpha = 0.8f),
        border = if (selected) null else androidx.compose.foundation.BorderStroke(1.dp, Pastel.Pink),
    ) {
        Text(
            text,
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
            fontSize = 13.sp,
            color = Pastel.Ink,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
        )
    }
}

@Composable
private fun WifiCard(ssid: String, tick: Int, onChange: (String) -> Unit) {
    val ctx = LocalContext.current
    val current = remember(tick) { NetHelper(ctx).currentSsid() }
    PastelCard(tint = Pastel.Blue, alpha = 0.5f) {
        Text("WIFI AT ALARM TIME", style = MaterialTheme.typography.labelLarge, color = Pastel.InkSoft)
        Spacer(Modifier.height(10.dp))
        OutlinedTextField(
            value = ssid,
            onValueChange = onChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Network name (SSID)") },
            placeholder = { Text("Empty = any known network") },
            leadingIcon = { Text("📶", fontSize = 18.sp) },
            trailingIcon = {
                if (ssid.isNotEmpty()) {
                    IconButton(onClick = { onChange("") }) {
                        Icon(Icons.Filled.Close, contentDescription = "Clear", tint = Pastel.InkSoft)
                    }
                }
            },
            shape = RoundedCornerShape(18.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = Pastel.LavenderDeep,
                unfocusedBorderColor = Pastel.Lavender,
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White.copy(alpha = 0.85f),
                focusedLabelColor = Pastel.LavenderDeep,
                cursorColor = Pastel.LavenderDeep,
            ),
        )
        Spacer(Modifier.height(8.dp))
        Text(
            if (ssid.isBlank()) {
                "If there is no internet, WiFi is turned on and the app waits for any known network."
            } else {
                "If there is no internet, WiFi is turned on and the app connects to “${ssid.trim()}”. " +
                    "It must already be saved on the phone."
            },
            style = MaterialTheme.typography.bodySmall,
            color = Pastel.InkSoft,
        )
        if (current != null && current != ssid.trim()) {
            TextButton(onClick = { onChange(current) }) {
                Text("Use current: $current", color = Pastel.LavenderDeep)
            }
        }
    }
}

private class Check(val title: String, val desc: String, val action: () -> Unit)

@Composable
private fun HealthCard(tick: Int, needsLocationServices: Boolean) {
    val ctx = LocalContext.current
    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { /* ο έλεγχος ανανεώνεται στο onResume */ }

    val problems = remember(tick, needsLocationServices) {
        buildList {
            val pkg = ctx.packageName
            val hasLoc = ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
                PackageManager.PERMISSION_GRANTED
            if (!hasLoc) {
                add(
                    Check("Location permission", "Android requires it to read WiFi names and saved networks.") {
                        permLauncher.launch(
                            arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION),
                        )
                    },
                )
            }
            val lm = ctx.getSystemService(LocationManager::class.java)
            if (needsLocationServices && !LocationManagerCompat.isLocationEnabled(lm)) {
                add(
                    Check("Location is off", "It must be on to recognise the WiFi by name.") {
                        ctx.safeStart(Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))
                    },
                )
            }
            if (!NotificationManagerCompat.from(ctx).areNotificationsEnabled()) {
                add(
                    Check("Notifications", "Without them the alarm screen can't appear.") {
                        ctx.safeStart(
                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, pkg),
                        )
                    },
                )
            }
            if (Build.VERSION.SDK_INT >= 34 &&
                !ctx.getSystemService(NotificationManager::class.java).canUseFullScreenIntent()
            ) {
                add(
                    Check("Alarm screen", "Allow full-screen notifications so it shows over the lock screen.") {
                        ctx.safeStart(Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT, Uri.parse("package:$pkg")))
                    },
                )
            }
            if (!ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(pkg)) {
                add(
                    Check("Battery optimisation", "Exempt the app so it isn't killed overnight.") {
                        ctx.safeStart(
                            Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:$pkg")),
                        )
                    },
                )
            }
        }
    }

    if (problems.isEmpty()) {
        PastelCard(tint = Pastel.Mint, alpha = 0.6f) {
            Text("✅  All set for a reliable wake-up", style = MaterialTheme.typography.titleMedium)
        }
        return
    }
    PastelCard(tint = Pastel.Butter, alpha = 0.75f) {
        Text("SETUP NEEDED", style = MaterialTheme.typography.labelLarge, color = Pastel.InkSoft)
        problems.forEach { c ->
            Spacer(Modifier.height(10.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(c.title, style = MaterialTheme.typography.titleMedium)
                    Text(c.desc, style = MaterialTheme.typography.bodySmall, color = Pastel.InkSoft)
                }
                Spacer(Modifier.width(8.dp))
                Button(
                    onClick = c.action,
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = Pastel.PeachDeep),
                ) { Text("Open") }
            }
        }
    }
}

@Composable
private fun StatsCard(key: Int) {
    val ctx = LocalContext.current
    val events = remember(key) { StatsStore.events(ctx) }
    val real = StatsStore.realEvents(events)
    val secs = real.map { it.optLong("secondsToDismiss") }
    var confirmClear by remember { mutableStateOf(false) }

    PastelCard {
        Text("STATS", style = MaterialTheme.typography.labelLarge, color = Pastel.InkSoft)
        Spacer(Modifier.height(12.dp))
        if (real.isEmpty()) {
            Text(
                "No wake-ups yet. After the first one you'll see here how long it takes you to stop it.",
                style = MaterialTheme.typography.bodyMedium,
                color = Pastel.InkSoft,
            )
        } else {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StatTile("Avg. to stop", formatDuration(secs.average().toLong()), Pastel.Lavender)
                StatTile("Last", formatDuration(secs.last()), Pastel.Pink)
                StatTile("Wake-ups", "${real.size}", Pastel.Blue)
            }
            Spacer(Modifier.height(16.dp))
            Text(
                "Time until “Stop” · last ${minOf(secs.size, 14)}",
                style = MaterialTheme.typography.bodySmall,
                color = Pastel.InkSoft,
            )
            DismissChart(secs.takeLast(14))
            val radio = real.count { it.optString("sourceAtDismiss") == "radio" }
            val fallback = real.count { it.optString("sourceAtDismiss").startsWith("fallback") }
            Text(
                "📻 Radio: $radio   ·   🔔 Backup sound: $fallback   ·   - - average",
                style = MaterialTheme.typography.bodySmall,
                color = Pastel.InkSoft,
            )
        }
        Spacer(Modifier.height(8.dp))
        Row {
            TextButton(onClick = {
                val send = Intent(Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "stats.json")
                    .putExtra(Intent.EXTRA_TEXT, StatsStore.rawJson(ctx))
                ctx.safeStart(Intent.createChooser(send, "Stats JSON"))
            }) { Text("Share JSON", color = Pastel.LavenderDeep) }
            if (events.isNotEmpty()) {
                TextButton(onClick = { confirmClear = true }) { Text("Delete", color = Pastel.PinkDeep) }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Delete stats?") },
            text = { Text("This erases stats.json and all history.") },
            confirmButton = {
                TextButton(onClick = {
                    StatsStore.clear(ctx)
                    confirmClear = false
                }) { Text("Delete", color = Pastel.PinkDeep) }
            },
            dismissButton = { TextButton(onClick = { confirmClear = false }) { Text("Cancel") } },
            containerColor = Pastel.Cream,
        )
    }
}

@Composable
private fun RowScope.StatTile(label: String, value: String, tint: Color) {
    Column(
        Modifier
            .weight(1f)
            .clip(RoundedCornerShape(18.dp))
            .background(tint.copy(alpha = 0.55f))
            .padding(horizontal = 12.dp, vertical = 12.dp),
    ) {
        Text(value, fontSize = 20.sp, fontWeight = FontWeight.SemiBold, color = Pastel.Ink)
        Text(label, fontSize = 11.sp, color = Pastel.InkSoft)
    }
}

@Composable
private fun DismissChart(values: List<Long>) {
    if (values.isEmpty()) return
    val avg = values.average().toFloat()
    Canvas(
        Modifier
            .fillMaxWidth()
            .height(120.dp)
            .padding(vertical = 8.dp),
    ) {
        val n = 14
        val gap = 6.dp.toPx()
        val bw = (size.width - gap * (n - 1)) / n
        val maxV = max(values.max().toFloat(), 60f) * 1.1f
        values.forEachIndexed { i, v ->
            val h = ((v / maxV) * size.height).coerceIn(4.dp.toPx(), size.height)
            drawRoundRect(
                color = Pastel.bars[i % Pastel.bars.size],
                topLeft = Offset(i * (bw + gap), size.height - h),
                size = Size(bw, h),
                cornerRadius = CornerRadius(bw / 2.5f, bw / 2.5f),
            )
        }
        val y = size.height - (avg / maxV) * size.height
        drawLine(
            color = Pastel.LavenderDeep,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 2.dp.toPx(),
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 10f)),
        )
    }
}

@Composable
fun RingingBanner(state: RingState, onStop: () -> Unit) {
    PastelCard(tint = Pastel.Pink, alpha = 0.8f) {
        Text(
            if (state.test) "🔔 Ringing now (test)" else "🔔 Ringing now",
            style = MaterialTheme.typography.titleMedium,
        )
        Text(state.note, style = MaterialTheme.typography.bodyMedium, color = Pastel.InkSoft)
        Spacer(Modifier.height(10.dp))
        LinearProgressIndicator(
            progress = { state.volume / AlarmService.MAX_VOLUME },
            modifier = Modifier.fillMaxWidth().height(8.dp).clip(CircleShape),
            color = Pastel.PinkDeep,
            trackColor = Color.White.copy(alpha = 0.7f),
        )
        Text(
            "Volume ${(state.volume * 100).roundToInt()}% / 85%",
            style = MaterialTheme.typography.bodySmall,
            color = Pastel.InkSoft,
            modifier = Modifier.padding(top = 4.dp),
        )
        Spacer(Modifier.height(12.dp))
        Button(
            onClick = onStop,
            modifier = Modifier.fillMaxWidth().height(56.dp),
            shape = RoundedCornerShape(20.dp),
            colors = ButtonDefaults.buttonColors(containerColor = Pastel.PinkDeep),
        ) { Text("Stop", fontSize = 18.sp, fontWeight = FontWeight.SemiBold) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TimeDialog(h: Int, m: Int, onDismiss: () -> Unit, onConfirm: (Int, Int) -> Unit) {
    val st = rememberTimePickerState(initialHour = h, initialMinute = m, is24Hour = true)
    BasicAlertDialog(onDismissRequest = onDismiss) {
        Surface(shape = RoundedCornerShape(32.dp), color = Pastel.Cream) {
            Column(Modifier.padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    "Wake-up time",
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.align(Alignment.Start).padding(bottom = 16.dp),
                )
                TimePicker(
                    state = st,
                    colors = TimePickerDefaults.colors(
                        clockDialColor = Pastel.Lavender.copy(alpha = 0.35f),
                        selectorColor = Pastel.LavenderDeep,
                        timeSelectorSelectedContainerColor = Pastel.Pink,
                        timeSelectorUnselectedContainerColor = Pastel.Lavender.copy(alpha = 0.3f),
                        timeSelectorSelectedContentColor = Pastel.Ink,
                        timeSelectorUnselectedContentColor = Pastel.Ink,
                    ),
                )
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    TextButton(onClick = onDismiss) { Text("Cancel", color = Pastel.InkSoft) }
                    TextButton(onClick = { onConfirm(st.hour, st.minute) }) {
                        Text("OK", color = Pastel.LavenderDeep, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }
    }
}

// ---------- βοηθητικά ----------

private fun Context.safeStart(i: Intent) {
    try {
        startActivity(i)
    } catch (e: Exception) {
        // δεν υπάρχει η οθόνη σε αυτή τη συσκευή
    }
}

/** "7 hours and 23 minutes" */
fun formatCountdown(d: Duration): String {
    val totalMin = ceil(d.seconds / 60.0).toLong().coerceAtLeast(0)
    val days = totalMin / 1440
    val hours = (totalMin % 1440) / 60
    val mins = totalMin % 60
    val parts = buildList {
        if (days > 0) add(if (days == 1L) "1 day" else "$days days")
        if (hours > 0) add(if (hours == 1L) "1 hour" else "$hours hours")
        if (mins > 0 || isEmpty()) add(if (mins == 1L) "1 minute" else "$mins minutes")
    }
    return when (parts.size) {
        1 -> parts[0]
        else -> parts.dropLast(1).joinToString(", ") + " and " + parts.last()
    }
}

/** "4m 12s" */
fun formatDuration(sec: Long): String {
    val m = sec / 60
    val s = sec % 60
    return if (m == 0L) "${s}s" else "${m}m ${s}s"
}
