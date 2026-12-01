package gr.deftero.alarm

import android.graphics.Color as AColor
import android.os.Build
import android.os.Bundle
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import gr.deftero.alarm.ui.Pastel
import gr.deftero.alarm.ui.PastelBackground
import gr.deftero.alarm.ui.PastelTheme
import gr.deftero.alarm.ui.formatDuration
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/** Οθόνη που ανοίγει πάνω από την κλειδαριά όταν χτυπάει. */
class AlarmActivity : ComponentActivity() {

    @Suppress("DEPRECATION")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        } else {
            window.addFlags(
                WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED or
                    WindowManager.LayoutParams.FLAG_TURN_SCREEN_ON,
            )
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(AColor.TRANSPARENT, AColor.TRANSPARENT),
        )
        setContent {
            PastelTheme {
                AlarmScreen(
                    onStop = {
                        AlarmService.stop(this, "app")
                        finish()
                    },
                    onGone = { finish() },
                )
            }
        }
    }
}

private val CLOCK = DateTimeFormatter.ofPattern("HH:mm")

@Composable
private fun AlarmScreen(onStop: () -> Unit, onGone: () -> Unit) {
    val state by RingBus.state.collectAsState()
    var clock by remember { mutableStateOf(LocalTime.now()) }

    // Αν το ξυπνητήρι έκλεισε από αλλού (π.χ. ειδοποίηση), κλείνει και η οθόνη.
    LaunchedEffect(state == null) {
        if (state == null) {
            delay(400)
            if (RingBus.state.value == null) onGone()
        }
    }
    LaunchedEffect(Unit) {
        while (true) {
            clock = LocalTime.now()
            delay(1000)
        }
    }

    val pulse = rememberInfiniteTransition(label = "pulse")
    val scale by pulse.animateFloat(
        initialValue = 1f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(1400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "scale",
    )

    Box(Modifier.fillMaxSize()) {
        PastelBackground(top = Pastel.Peach, middle = Pastel.Pink, bottom = Pastel.Lavender)
        Column(
            Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(36.dp))
            Text("Good morning ☀️", fontSize = 22.sp, color = Pastel.InkSoft)
            Text(
                clock.format(CLOCK),
                fontSize = 92.sp,
                fontWeight = FontWeight.Light,
                color = Pastel.Ink,
            )
            val s = state
            if (s != null) {
                val emoji = when (s.phase) {
                    Phase.CONNECTING -> "📶"
                    Phase.BUFFERING -> "⏳"
                    Phase.PLAYING_RADIO -> "📻"
                    Phase.PLAYING_FALLBACK -> "🔔"
                }
                Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.75f)) {
                    Text(
                        "$emoji  ${s.note}",
                        modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                        fontSize = 15.sp,
                        color = Pastel.Ink,
                        textAlign = TextAlign.Center,
                    )
                }
                Spacer(Modifier.height(28.dp))
                LinearProgressIndicator(
                    progress = { s.volume / AlarmService.MAX_VOLUME },
                    modifier = Modifier
                        .fillMaxWidth(0.75f)
                        .height(10.dp)
                        .clip(CircleShape),
                    color = Pastel.PinkDeep,
                    trackColor = Color.White.copy(alpha = 0.7f),
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    "Volume ${(s.volume * 100).roundToInt()}% → 85%",
                    fontSize = 13.sp,
                    color = Pastel.InkSoft,
                )
                val audioAt = s.audioStartedAt
                if (audioAt != null) {
                    // το clock διαβάζεται παραπάνω, άρα ανανεώνεται κάθε δευτερόλεπτο
                    val secs = (System.currentTimeMillis() - audioAt) / 1000
                    Text(
                        "Playing for ${formatDuration(secs)}",
                        fontSize = 13.sp,
                        color = Pastel.InkSoft,
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Box(
                Modifier
                    .size(210.dp)
                    .scale(scale)
                    .clip(CircleShape)
                    .background(Brush.radialGradient(listOf(Pastel.Pink, Pastel.PinkDeep)))
                    .clickable(onClick = onStop),
                contentAlignment = Alignment.Center,
            ) {
                Text("Stop", fontSize = 32.sp, fontWeight = FontWeight.SemiBold, color = Color.White)
            }
            Spacer(Modifier.height(48.dp))
        }
    }
}
