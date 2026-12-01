package gr.deftero.alarm

import kotlinx.coroutines.flow.MutableStateFlow

enum class Phase { CONNECTING, BUFFERING, PLAYING_RADIO, PLAYING_FALLBACK }

data class RingState(
    val phase: Phase,
    val note: String,
    /** 0f..0.85f */
    val volume: Float,
    val startedAt: Long,
    val audioStartedAt: Long?,
    val test: Boolean,
)

/** Κοινή κατάσταση μεταξύ service και οθονών (ίδιο process). */
object RingBus {
    val state = MutableStateFlow<RingState?>(null)
    val statsVersion = MutableStateFlow(0)
}
