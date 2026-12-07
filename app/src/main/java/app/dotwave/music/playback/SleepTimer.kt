package app.dotwave.music.playback

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

/** Pauses playback after N minutes. Lives for the whole process so the UI, service and widget share it. */
object SleepTimer {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var job: Job? = null
    private val _endsAt = MutableStateFlow<Long?>(null)
    /** Wall-clock millis when playback stops, or null when the timer is off. */
    val endsAt: StateFlow<Long?> = _endsAt

    /** Set by the playback service: what to do when time is up. */
    @Volatile var onFire: (() -> Unit)? = null
    /** Set by the playback service: player volume 0..1, used to fade out before stopping. */
    @Volatile var onVolume: ((Float) -> Unit)? = null
    /** Called whenever the timer changes, e.g. to refresh the home-screen widget. */
    @Volatile var onChange: (() -> Unit)? = null

    val isOn: Boolean get() = _endsAt.value != null

    fun start(minutes: Int) {
        job?.cancel()
        val end = System.currentTimeMillis() + minutes * 60_000L
        _endsAt.value = end
        job = scope.launch {
            try {
                // Play normally, then fade the volume out over the last 30 seconds.
                delay((end - System.currentTimeMillis() - FADE_MS).coerceAtLeast(0))
                while (true) {
                    val left = end - System.currentTimeMillis()
                    if (left <= 0) break
                    onVolume?.invoke((left.toFloat() / FADE_MS).coerceIn(0f, 1f))
                    delay(200)
                }
                _endsAt.value = null
                onFire?.invoke()
                onChange?.invoke()
            } finally {
                onVolume?.invoke(1f) // back to full volume for next time (also on cancel)
            }
        }
        onChange?.invoke()
    }

    fun cancel() {
        job?.cancel()
        job = null
        _endsAt.value = null
        onChange?.invoke()
    }

    fun toggle(minutes: Int) = if (isOn) cancel() else start(minutes)

    private const val FADE_MS = 30_000L
}
